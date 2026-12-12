"""Testes automáticos (sem console): python testes.py
Usa imagens sintéticas e uma pasta temporária; não toca em uploads/ nem logs/."""
import io
import json
import sys
import tempfile
from pathlib import Path

import piexif
from PIL import Image

import armazenamento
import server

tmp = Path(tempfile.mkdtemp())
armazenamento.PASTA_UPLOADS = tmp / "uploads"
server.PASTA_LOGS = tmp / "logs"
cliente = server.app.test_client()
falhas = []


def confere(nome, condicao):
    print(("OK    " if condicao else "FALHA ") + nome)
    if not condicao:
        falhas.append(nome)


def jpeg(cor=(10, 20, 30), exif=None):
    buf = io.BytesIO()
    kw = {"exif": piexif.dump(exif)} if exif else {}
    Image.new("RGB", (64, 36), cor).save(buf, "JPEG", **kw)
    return buf.getvalue()


def enviar(dados, nome, jogo="", ua="Mozilla/5.0 (Nintendo WiiU) AppleWebKit/536.28"):
    return cliente.post("/enviar", data={"imagem": (io.BytesIO(dados), nome), "jogo": jogo},
                        headers={"User-Agent": ua}, content_type="multipart/form-data")


# páginas
for caminho in ("/", "/enviar.html", "/publicado", "/style.css", "/img/post.png", "/3ds.css"):
    confere("GET " + caminho, cliente.get(caminho).status_code == 200)
r3 = cliente.get("/", headers={"User-Agent": "Mozilla/5.0 (Nintendo 3DS; U; ; en) Version/1.7498.US"})
confere("3DS antigo: viewport 320 + 3ds.css", b'content="width=320"' in r3.data and b"3ds.css" in r3.data)
rn = cliente.get("/", headers={"User-Agent": "Mozilla/5.0 (New Nintendo 3DS like iPhone) Version/1.0 NintendoBrowser/1.0 New Nintendo 3DS"})
confere("New 3DS: device-width", b"width=device-width" in rn.data)
confere("Wii U: viewport 854 sem 3ds.css", b"width=854" in cliente.get("/").data and b"3ds.css" not in cliente.get("/").data)

# Wii U: jogo vem do nome do arquivo (010ED = Mario Kart 8 segundo a tabela)
r = enviar(jpeg(), "WiiU_screenshot_TV_010ED.jpg")
confere("Wii U: redireciona para /publicado", r.status_code == 302 and "/publicado?j=" in r.headers["Location"])
indice = json.loads((armazenamento.PASTA_UPLOADS / "indice.json").read_text(encoding="utf-8"))
reg = next(iter(indice.values()))
print("   ->", reg)
confere("Wii U: console e pasta", reg["console"] == "Wii U" and reg["pasta"] != "sem-jogo")
arq = armazenamento.PASTA_UPLOADS / reg["arquivo"]
exif = piexif.load(str(arq))
confere("Wii U: EXIF tem descrição", reg["titulo"].encode() in exif["0th"][piexif.ImageIFD.ImageDescription])
confere("Wii U: UserComment em JSON", b"010ED" in exif["Exif"][piexif.ExifIFD.UserComment])
confere("Wii U: pixels preservados", Image.open(arq).size == (64, 36))

# duplicata
r = enviar(jpeg(), "WiiU_screenshot_TV_010ED.jpg")
confere("duplicata detectada", "d=1" in r.headers["Location"])
confere("duplicata não cria 2º arquivo", len(list(armazenamento.PASTA_UPLOADS.glob("*/*.jpg"))) == 1)

# o jogo detectado vence o texto digitado (a pasta continua a do jogo reconhecido)
r = enviar(jpeg((7, 7, 7)), "WiiU_screenshot_TV_010ED.jpg", jogo="texto qualquer")
confere("jogo detectado vence o texto digitado", not (armazenamento.PASTA_UPLOADS / "texto-qualquer").exists())
confere("texto digitado não cria pasta nem muda a do jogo", (armazenamento.PASTA_UPLOADS / reg["pasta"]).is_dir()
        and len(list((armazenamento.PASTA_UPLOADS / reg["pasta"]).glob("*.jpg"))) == 2)

# jogo não reconhecido: o texto digitado vale, e é seguro como pasta
r = enviar(jpeg((1, 2, 3)), "qualquer-nome.jpg", jogo="../../etc/Jogo Teste ção")
confere("nome manual sem path traversal", all(p.resolve().is_relative_to(armazenamento.PASTA_UPLOADS.resolve())
                                               for p in armazenamento.PASTA_UPLOADS.rglob("*")))
confere("pasta do nome manual", (armazenamento.PASTA_UPLOADS / "etc-Jogo-Teste-cao").is_dir())

# 3DS: Model + Software no EXIF
ex = {"0th": {piexif.ImageIFD.Model: b"Nintendo 3DS", piexif.ImageIFD.Software: b"00204"}, "Exif": {}, "GPS": {}, "1st": {}}
r = enviar(jpeg((9, 9, 9), ex), "HNI_0001.JPG", ua="Mozilla/5.0 (Nintendo 3DS; U; ; en)")
confere("3DS: aceito", r.status_code == 302)
confere("3DS: Nintendo 3DS Camera", any(v["console"] == "Nintendo 3DS" for v in json.loads((armazenamento.PASTA_UPLOADS / "indice.json").read_text(encoding="utf-8")).values()))

# sem jogo
r = enviar(jpeg((5, 5, 5)), "qualquer.jpg")
confere("sem jogo -> pasta sem-jogo", (armazenamento.PASTA_UPLOADS / "sem-jogo").is_dir())

# PNG (sem EXIF)
buf = io.BytesIO(); Image.new("RGB", (8, 8), (1, 1, 1)).save(buf, "PNG")
confere("PNG aceito", enviar(buf.getvalue(), "x.png").status_code == 302)

# erros
confere("sem arquivo -> 400", cliente.post("/enviar", data={}, content_type="multipart/form-data").status_code == 400)
confere("não-imagem -> 400", enviar(b"isto nao e imagem", "a.jpg").status_code == 400)
confere("GIF recusado", enviar(b"GIF89a" + b"\0" * 20, "a.gif").status_code == 400)
server.app.config["MAX_CONTENT_LENGTH"] = 1000
confere("grande demais -> 413", enviar(jpeg(), "g.jpg").status_code == 413 or enviar(b"0" * 5000, "g.jpg").status_code == 413)

# páginas finais e log
pg = cliente.get("/publicado?j=Mario+Kart+8").data.decode()
confere("publicado mostra o jogo", "Mario Kart 8" in pg)
confere("log de envios gravado", (server.PASTA_LOGS / "envios.jsonl").exists()
        and "WiiU_screenshot_TV_010ED.jpg" in (server.PASTA_LOGS / "envios.jsonl").read_text(encoding="utf-8"))

# galeria
server.app.config["MAX_CONTENT_LENGTH"] = 20 * 1024 * 1024
confere("/jogos lista o jogo", b"MARIO KART 8" in cliente.get("/jogos").data)
g = cliente.get("/galeria").data.decode()
confere("/galeria mostra miniaturas", "/arquivo/" in g)
caminho = g.split('href="/arquivo/')[1].split('"')[0]
rf = cliente.get("/arquivo/" + caminho)
confere("/arquivo serve a imagem", rf.status_code == 200 and rf.data[:2] == b"\xff\xd8")
confere("/arquivo recusa ..", cliente.get("/arquivo/../server.py").status_code in (400, 404))
confere("/galeria por jogo", cliente.get("/galeria?j=MARIO-KART-8").status_code == 200)
confere("/galeria?p=abc não quebra", cliente.get("/galeria?p=abc").status_code == 200)

print("\n%d falha(s)" % len(falhas))
sys.exit(1 if falhas else 0)
