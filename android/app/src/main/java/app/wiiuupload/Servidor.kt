package app.wiiuupload

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import fi.iki.elonen.NanoHTTPD
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.time.Instant
import java.time.temporal.ChronoUnit

/** Mesmas rotas do server.py: /, /enviar.html, /enviar (POST), /publicado, /jogos, /galeria, /arquivo. */
class Servidor(private val ctx: Context, porta: Int) : NanoHTTPD(porta) {
    private val armazenamento = Armazenamento(ctx)
    private val pastaLogs = File(ctx.filesDir, "logs").apply { mkdirs() }
    private val limite = 20L * 1024 * 1024
    private val porPagina = 12

    @Volatile var ultimoEnvio: String = "Nenhum envio ainda."

    init { Jogos.carregar(ctx) }

    // ---------- utilidades ----------
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun q(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    private fun asset(nome: String) = ctx.assets.open(nome).bufferedReader().use { it.readText() }

    private fun registrar(arquivo: String, dados: JSONObject) {
        try {
            dados.put("em", Instant.now().truncatedTo(ChronoUnit.SECONDS).toString())
            File(pastaLogs, arquivo).appendText(dados.toString() + "\n")
        } catch (_: Exception) {}
    }

    private fun ua(s: IHTTPSession) = s.headers["user-agent"] ?: ""

    /** 3DS: viewport estreito e folha de estilo extra (3ds.css). */
    private fun adaptar(html: String, agente: String): String {
        if (!agente.contains("Nintendo 3DS")) return html
        val largura = if (agente.contains("New Nintendo 3DS")) "width=device-width" else "width=320"
        return html.replace("content=\"width=854\"", "content=\"$largura\"")
            .replaceFirst("</head>", "  <link rel=\"stylesheet\" href=\"/3ds.css\">\n</head>")
    }

    private fun html(texto: String, agente: String, status: Response.IStatus = Response.Status.OK): Response {
        val r = newFixedLengthResponse(status, "text/html; charset=utf-8", adaptar(texto, agente))
        r.addHeader("Cache-Control", "no-store")
        return r
    }

    /** Troca a 1ª ocorrência de `padrao` por `novo`, sem interpretar $ nem \ do texto novo. */
    private fun trocar(texto: String, padrao: Regex, novo: String): String =
        padrao.find(texto)?.let { texto.replaceRange(it.range, novo) } ?: texto

    private fun mensagem(titulo: String, texto: String, agente: String, status: Response.IStatus = Response.Status.OK,
                         voltar: String = "index.html", extra: String = ""): Response {
        var pagina = asset("publicado.html").replace("Imagem enviada.", esc(titulo))
        val corpo = "<p class=\"texto\" style=\"margin-bottom:0\">${esc(texto)}</p>$extra"
        pagina = trocar(pagina, Regex("<p class=\"texto\".*?</p>", RegexOption.DOT_MATCHES_ALL), corpo)
        pagina = pagina.replace("href=\"index.html\">Voltar", "href=\"$voltar\">Voltar")
        return html(pagina, agente, status)
    }

    private fun comConteudo(titulo: String, conteudo: String, agente: String): Response {
        var pagina = asset("publicado.html").replace("<title>Imagem enviada</title>", "<title>${esc(titulo)}</title>")
        pagina = trocar(pagina, Regex("<div class=\"cartao\">.*?\n  </div>", RegexOption.DOT_MATCHES_ALL),
            "<div class=\"cartao\">\n$conteudo\n  </div>")
        return html(pagina, agente)
    }

    private fun formatoDe(f: File): String {
        val b = ByteArray(8)
        val n = f.inputStream().use { it.read(b) }
        val jpeg = n >= 3 && b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte() && b[2] == 0xFF.toByte()
        val png = n >= 4 && b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte() && b[2] == 'N'.code.toByte() && b[3] == 'G'.code.toByte()
        if (!jpeg && !png) throw IllegalArgumentException("O arquivo não é uma imagem JPEG ou PNG.")
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        if (o.outWidth <= 0) throw IllegalArgumentException("O arquivo não é uma imagem válida.")
        return if (jpeg) "JPEG" else "PNG"
    }

    // ---------- rotas ----------
    override fun serve(s: IHTTPSession): Response {
        val agente = ua(s)
        val caminho = s.uri
        return try {
            when {
                s.method == Method.POST && caminho == "/enviar" -> enviar(s, agente)
                s.method != Method.GET -> newFixedLengthResponse(Response.Status.METHOD_NOT_ALLOWED, "text/plain", "Método não permitido")
                caminho == "/" || caminho == "/index.html" -> pagina("index.html", s, agente)
                caminho == "/enviar.html" -> pagina("enviar.html", s, agente)
                caminho == "/publicado" || caminho == "/publicado.html" -> publicado(s, agente)
                caminho == "/jogos" -> jogos(agente)
                caminho == "/galeria" -> galeria(s, agente)
                caminho == "/log" -> log()
                caminho.startsWith("/arquivo/") -> arquivo(caminho.removePrefix("/arquivo/"))
                else -> estatico(caminho.removePrefix("/"))
            }
        } catch (e: Exception) {
            newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "text/plain; charset=utf-8", "Erro: ${e.message}")
        }
    }

    private fun pagina(nome: String, s: IHTTPSession, agente: String): Response {
        registrar("acessos.jsonl", JSONObject().put("ip", s.remoteIpAddress).put("caminho", s.uri).put("cabecalhos", JSONObject(s.headers as Map<*, *>)))
        return html(asset(nome), agente)
    }

    private fun estatico(nome: String): Response {
        // só arquivos de layout (css/imagens); nada de ".." nem das tabelas de dados
        if (nome.contains("..") || nome.isEmpty() || nome.endsWith(".json") || nome.endsWith(".html"))
            return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Não encontrado")
        return try {
            newChunkedResponse(Response.Status.OK, getMimeTypeForFile(nome), ctx.assets.open(nome))
        } catch (_: Exception) {
            newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Não encontrado")
        }
    }

    private fun publicado(s: IHTTPSession, agente: String): Response {
        val jogo = s.parameters["j"]?.firstOrNull() ?: ""
        val extra = if (jogo.isNotEmpty()) "<p class=\"texto\" style=\"margin:10px 0 0\">Jogo: <b>${esc(jogo)}</b></p>" else ""
        if (s.parameters["d"]?.firstOrNull() == "1")
            return mensagem("Imagem já enviada.", "Esta imagem já estava guardada, então não foi duplicada.", agente, extra = extra)
        return mensagem("Imagem enviada.", "Aperte o botão HOME para voltar ao menu HOME e aperte-o outra vez para retornar a um software suspenso.", agente, extra = extra)
    }

    private fun enviar(s: IHTTPSession, agente: String): Response {
        val tamanho = s.headers["content-length"]?.toLongOrNull() ?: 0L
        if (tamanho > limite)
            return mensagem("Imagem grande demais.", "O limite é de 20 MB por imagem.", agente, Response.Status.lookup(413) ?: Response.Status.BAD_REQUEST, "enviar.html")

        val arquivos = HashMap<String, String>()
        s.parseBody(arquivos)
        val temp = arquivos["imagem"]?.let { File(it) }
        val nomeOriginal = s.parameters["imagem"]?.firstOrNull() // nome do arquivo EXATAMENTE como o console mandou
        val tituloManual = s.parameters["jogo"]?.firstOrNull()?.trim()?.take(80)?.ifEmpty { null }

        val registro = JSONObject().put("ip", s.remoteIpAddress).put("arquivo_original", nomeOriginal ?: JSONObject.NULL)
            .put("bytes", temp?.length() ?: 0).put("form", JSONObject().put("jogo", tituloManual ?: ""))
            .put("cabecalhos", JSONObject(s.headers as Map<*, *>))

        if (temp == null || temp.length() == 0L) {
            registro.put("resultado", "sem arquivo"); registrar("envios.jsonl", registro)
            return mensagem("Nenhuma imagem.", "Escolha uma imagem antes de enviar.", agente, Response.Status.BAD_REQUEST, "enviar.html")
        }
        val formato = try { formatoDe(temp) } catch (e: IllegalArgumentException) {
            registro.put("resultado", "recusada: ${e.message}"); registrar("envios.jsonl", registro)
            temp.delete()
            return mensagem("Imagem recusada.", e.message ?: "", agente, Response.Status.BAD_REQUEST, "enviar.html")
        }

        val r = armazenamento.guardar(temp, formato, nomeOriginal, tituloManual, agente)
        temp.delete()
        registro.put("resultado", JSONObject().put("duplicado", r.duplicado).put("pasta", r.pasta)
            .put("titulo", r.titulo ?: JSONObject.NULL).put("console", r.console ?: JSONObject.NULL).put("codigo", r.codigo ?: JSONObject.NULL))
        registrar("envios.jsonl", registro)
        ultimoEnvio = "Último envio: ${r.titulo ?: "sem jogo"} (${r.console ?: "console desconhecido"})" + if (r.duplicado) " — duplicada" else ""

        var destino = "/publicado?j=" + q(r.titulo ?: "")
        if (r.duplicado) destino += "&d=1"
        val resp = newFixedLengthResponse(Response.Status.REDIRECT_SEE_OTHER, "text/plain", "")
        resp.addHeader("Location", destino)
        return resp
    }

    // ---------- galeria ----------
    private data class Reg(val uri: String, val pasta: String, val titulo: String, val em: String)

    private fun registros(): List<Reg> {
        val idx = armazenamento.indice()
        return idx.keys().asSequence().map { idx.getJSONObject(it) }
            .map { Reg(it.getString("uri"), it.getString("pasta"), it.optString("titulo"), it.getString("enviado_em")) }
            .sortedByDescending { it.em }.toList()
    }

    private val voltarInicio = "<a class=\"voltar\" href=\"index.html\">Voltar</a>"

    private fun jogos(agente: String): Response {
        val contagem = LinkedHashMap<String, Pair<String, Int>>()
        for (r in registros()) {
            val atual = contagem[r.pasta]
            contagem[r.pasta] = Pair(atual?.first ?: r.titulo.ifEmpty { "Sem jogo" }, (atual?.second ?: 0) + 1)
        }
        if (contagem.isEmpty()) return comConteudo("Jogos", "<p class=\"texto\" style=\"margin:0\">Nenhuma imagem enviada ainda.</p>$voltarInicio", agente)
        val linhas = contagem.entries.sortedBy { it.value.first.lowercase() }.joinToString("") {
            "<a class=\"botao azul-escuro\" href=\"/galeria?j=${q(it.key)}\">${esc(it.value.first)} (${it.value.second})</a>"
        }
        return comConteudo("Jogos", linhas + voltarInicio, agente)
    }

    private fun galeria(s: IHTTPSession, agente: String): Response {
        val pasta = s.parameters["j"]?.firstOrNull() ?: ""
        val n = maxOf(1, s.parameters["p"]?.firstOrNull()?.toIntOrNull() ?: 1)
        val todos = registros().filter { pasta.isEmpty() || it.pasta == pasta }
        val itens = todos.drop((n - 1) * porPagina).take(porPagina)
        if (itens.isEmpty()) return comConteudo("Galeria", "<p class=\"texto\" style=\"margin:0\">Nenhuma imagem aqui.</p>$voltarInicio", agente)
        val fotos = itens.joinToString("") {
            val u = q(Uri.parse(it.uri).lastPathSegment ?: "")
            "<a class=\"miniatura\" href=\"/arquivo/$u\"><img src=\"/arquivo/$u\" width=\"240\" alt=\"\"></a>"
        }
        val base = "/galeria?j=${q(pasta)}&p="
        var nav = ""
        if (n > 1) nav += "<a class=\"voltar\" style=\"display:inline-block;margin:10px 6px 0\" href=\"$base${n - 1}\">Anterior</a>"
        if (n * porPagina < todos.size) nav += "<a class=\"voltar\" style=\"display:inline-block;margin:10px 6px 0\" href=\"$base${n + 1}\">Próxima</a>"
        val titulo = if (pasta.isNotEmpty()) esc(itens[0].titulo.ifEmpty { "Sem jogo" }) else "Todas as imagens"
        return comConteudo("Galeria", "<p class=\"titulo-ok\">$titulo (${todos.size})</p><div class=\"miniaturas\">$fotos</div>$nav$voltarInicio", agente)
    }

    private fun arquivo(id: String): Response {
        // só serve o que está no índice do app (nada de abrir URIs arbitrárias)
        val reg = registros().firstOrNull { (Uri.parse(it.uri).lastPathSegment ?: "") == id }
            ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Não encontrado")
        return try {
            val entrada = ctx.contentResolver.openInputStream(Uri.parse(reg.uri))!!
            newChunkedResponse(Response.Status.OK, "image/jpeg", entrada)
        } catch (_: Exception) {
            newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Não encontrado")
        }
    }

    /** /log: últimas linhas dos logs, para colar no chat (Etapa 5.1). */
    private fun log(): Response {
        val sb = StringBuilder()
        for (nome in listOf("envios.jsonl", "acessos.jsonl")) {
            sb.append("=== ").append(nome).append(" (últimas 30 linhas) ===\n")
            val f = File(pastaLogs, nome)
            if (f.exists()) f.readLines().takeLast(30).forEach { sb.append(it).append('\n') } else sb.append("(vazio)\n")
        }
        return newFixedLengthResponse(Response.Status.OK, "text/plain; charset=utf-8", sb.toString())
    }
}
