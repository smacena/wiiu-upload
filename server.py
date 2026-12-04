"""Servidor do Wii U / 3DS Upload (Flask).

- Serve as páginas de layout-estatico/ (e uma versão estreita para o 3DS).
- Recebe a imagem em POST /enviar, descobre o jogo, grava o EXIF e guarda em uploads/<jogo>/.
- Registra em logs/ tudo o que o navegador do console manda (Etapa 5.1, investigação).
"""
import html
import json
import re
from datetime import datetime, timezone
from pathlib import Path
from urllib.parse import quote

from flask import Flask, Response, abort, redirect, request, send_from_directory

import armazenamento

RAIZ = Path(__file__).parent
PASTA_LAYOUT = RAIZ / "layout-estatico"
PASTA_LOGS = RAIZ / "logs"

app = Flask(__name__, static_folder=str(PASTA_LAYOUT), static_url_path="")
app.config["MAX_CONTENT_LENGTH"] = 20 * 1024 * 1024  # 20 MB por imagem


def _registrar(arquivo, dados):
    """Acrescenta uma linha JSON em logs/<arquivo>."""
    PASTA_LOGS.mkdir(exist_ok=True)
    linha = dict({"em": datetime.now(timezone.utc).isoformat(timespec="seconds")}, **dados)
    with open(PASTA_LOGS / arquivo, "a", encoding="utf-8") as saida:
        saida.write(json.dumps(linha, ensure_ascii=False) + "\n")


@app.before_request
def registrar_acesso():
    # Só as páginas (não as imagens e o CSS), para o log ficar legível
    if request.method == "GET" and (request.path in ("/", "/publicado") or request.path.endswith(".html")):
        agente = request.headers.get("User-Agent")
        print(request.remote_addr, request.path, "| User-Agent:", agente, flush=True)
        _registrar("acessos.jsonl", {"ip": request.remote_addr, "caminho": request.path,
                                     "cabecalhos": dict(request.headers)})


def _adaptar(texto_html):
    """Para o 3DS: viewport estreito e folha de estilo extra (3ds.css)."""
    agente = request.headers.get("User-Agent", "")
    if "Nintendo 3DS" in agente:  # cobre também "New Nintendo 3DS"
        largura = "width=device-width" if "New Nintendo 3DS" in agente else "width=320"
        texto_html = texto_html.replace('content="width=854"', 'content="%s"' % largura)
        texto_html = texto_html.replace("</head>", '  <link rel="stylesheet" href="/3ds.css">\n</head>', 1)
    return texto_html


def _resposta(texto_html, status=200):
    resposta = Response(_adaptar(texto_html), status=status, mimetype="text/html")
    resposta.headers["Cache-Control"] = "no-store"  # navegadores antigos guardam demais
    return resposta


def _pagina(nome):
    return _resposta((PASTA_LAYOUT / nome).read_text(encoding="utf-8"))


@app.route("/")
@app.route("/index.html")
def inicio():
    return _pagina("index.html")


@app.route("/enviar.html")
def formulario():
    return _pagina("enviar.html")


def _mensagem(titulo, texto, status=200, voltar="index.html", extra=""):
    """Reaproveita a página 'enviado' com outro título e texto."""
    pagina = (PASTA_LAYOUT / "publicado.html").read_text(encoding="utf-8")
    pagina = pagina.replace("Imagem enviada.", html.escape(titulo))
    corpo = '<p class="texto" style="margin-bottom:0">%s</p>%s' % (html.escape(texto), extra)
    pagina = re.sub(r'<p class="texto".*?</p>', lambda _: corpo, pagina, count=1, flags=re.S)
    pagina = pagina.replace('href="index.html">Voltar', 'href="%s">Voltar' % voltar)
    return _resposta(pagina, status)


@app.route("/publicado")
@app.route("/publicado.html")
def publicado():
    jogo = request.args.get("j", "")
    extra = '<p class="texto" style="margin:10px 0 0">Jogo: <b>%s</b></p>' % html.escape(jogo) if jogo else ""
    if request.args.get("d") == "1":
        return _mensagem("Imagem já enviada.", "Esta imagem já estava guardada, então não foi duplicada.", extra=extra)
    return _mensagem("Imagem enviada.", "Aperte o botão HOME para voltar ao menu HOME e aperte-o outra vez para retornar a um software suspenso.", extra=extra)


# ---------- galeria (Etapa 8) ----------
POR_PAGINA = 12  # poucas imagens por página: o navegador do Wii U/3DS tem pouca memória


def _pagina_com_conteudo(titulo, conteudo, voltar="index.html"):
    """Usa a moldura de publicado.html (cabeçalho, rodapé) com outro conteúdo no cartão."""
    pagina = (PASTA_LAYOUT / "publicado.html").read_text(encoding="utf-8")
    pagina = pagina.replace("<title>Imagem enviada</title>", "<title>%s</title>" % html.escape(titulo))
    pagina = re.sub(r'<div class="cartao">.*?\n  </div>', lambda _: '<div class="cartao">\n%s\n  </div>' % conteudo,
                    pagina, count=1, flags=re.S)
    return _resposta(pagina)


def _registros():
    """Todos os envios, do mais recente para o mais antigo."""
    indice = armazenamento._carregar_indice()
    return sorted(indice.values(), key=lambda r: r["enviado_em"], reverse=True)


@app.route("/arquivo/<path:caminho>")
def arquivo(caminho):
    # send_from_directory recusa caminhos que saiam de uploads/ (.. etc.)
    return send_from_directory(armazenamento.PASTA_UPLOADS, caminho)


@app.route("/jogos")
def jogos_lista():
    contagem = {}
    for r in _registros():
        item = contagem.setdefault(r["pasta"], [r["titulo"] or "Sem jogo", 0])
        item[1] += 1
    if not contagem:
        return _pagina_com_conteudo("Jogos", '<p class="texto" style="margin:0">Nenhuma imagem enviada ainda.</p>'
                                    '<a class="voltar" href="index.html">Voltar</a>')
    linhas = "".join('<a class="botao azul-escuro" href="/galeria?j=%s">%s (%d)</a>'
                     % (quote(pasta), html.escape(titulo), n)
                     for pasta, (titulo, n) in sorted(contagem.items(), key=lambda i: i[1][0].lower()))
    return _pagina_com_conteudo("Jogos", linhas + '<a class="voltar" href="index.html">Voltar</a>')


@app.route("/galeria")
def galeria():
    pasta = request.args.get("j", "")
    try:
        pagina_n = max(1, int(request.args.get("p", "1")))
    except ValueError:
        pagina_n = 1
    itens = [r for r in _registros() if not pasta or r["pasta"] == pasta]
    total = len(itens)
    itens = itens[(pagina_n - 1) * POR_PAGINA: pagina_n * POR_PAGINA]
    if not itens:
        return _pagina_com_conteudo("Galeria", '<p class="texto" style="margin:0">Nenhuma imagem aqui.</p>'
                                    '<a class="voltar" href="index.html">Voltar</a>')
    fotos = "".join('<a class="miniatura" href="/arquivo/%s"><img src="/arquivo/%s" width="240" alt=""></a>'
                    % (quote(r["arquivo"]), quote(r["arquivo"])) for r in itens)
    base = "/galeria?j=%s&p=" % quote(pasta)
    nav = ""
    if pagina_n > 1:
        nav += '<a class="voltar" style="display:inline-block;margin:10px 6px 0" href="%s%d">Anterior</a>' % (base, pagina_n - 1)
    if pagina_n * POR_PAGINA < total:
        nav += '<a class="voltar" style="display:inline-block;margin:10px 6px 0" href="%s%d">Próxima</a>' % (base, pagina_n + 1)
    titulo = html.escape(itens[0]["titulo"] or "Sem jogo") if pasta else "Todas as imagens"
    corpo = '<p class="titulo-ok">%s (%d)</p><div class="miniaturas">%s</div>%s<a class="voltar" href="index.html">Voltar</a>' % (titulo, total, fotos, nav)
    return _pagina_com_conteudo("Galeria", corpo)


@app.errorhandler(413)
def grande_demais(_erro):
    return _mensagem("Imagem grande demais.", "O limite é de 20 MB por imagem.", 413, voltar="enviar.html")


@app.post("/enviar")
def enviar():
    arquivo = request.files.get("imagem")
    nome_original = arquivo.filename if arquivo else None  # exatamente como o console mandou
    dados = arquivo.read() if arquivo else b""
    registro = {
        "ip": request.remote_addr,
        "arquivo_original": nome_original,  # pista principal: o Wii U põe o código do jogo aqui
        "tipo": arquivo.mimetype if arquivo else None,
        "bytes": len(dados),
        "form": request.form.to_dict(),
        "cabecalhos": dict(request.headers),
    }
    agente = request.headers.get("User-Agent")

    if not dados:
        registro["resultado"] = "sem arquivo"
        _registrar("envios.jsonl", registro)
        return _mensagem("Nenhuma imagem.", "Escolha uma imagem antes de enviar.", 400, voltar="enviar.html")
    try:
        formato = armazenamento.validar_imagem(dados)
    except ValueError as erro:
        registro["resultado"] = "recusada: %s" % erro
        _registrar("envios.jsonl", registro)
        return _mensagem("Imagem recusada.", str(erro), 400, voltar="enviar.html")

    titulo_manual = (request.form.get("jogo") or "").strip()[:80] or None
    guardado = armazenamento.guardar(dados, formato, nome_original, titulo_manual, agente)
    registro["resultado"] = guardado
    _registrar("envios.jsonl", registro)
    print("ENVIO", request.remote_addr, repr(nome_original), "->", guardado["console"], guardado["codigo"],
          guardado["titulo"], "| duplicada" if guardado["duplicado"] else "", flush=True)

    destino = "/publicado?j=%s" % quote(guardado["titulo"] or "")
    if guardado["duplicado"]:
        destino += "&d=1"
    return redirect(destino)


if __name__ == "__main__":
    # 0.0.0.0 = aceita conexões de outros aparelhos (o Wii U e o 3DS). Nunca usar debug=True aqui.
    app.run(host="0.0.0.0", port=3000)
