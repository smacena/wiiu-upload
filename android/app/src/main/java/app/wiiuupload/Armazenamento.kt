package app.wiiuupload

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.Normalizer
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

/** Guarda as imagens em Pictures/WiiU-Upload/<jogo>/ (aparecem na Galeria do celular) e evita duplicatas. */
class Armazenamento(private val ctx: Context) {
    class Resultado(
        val duplicado: Boolean, val uri: String, val pasta: String, val titulo: String?,
        val console: String?, val codigo: String?, val enviadoEm: String,
    )

    private val arquivoIndice = File(ctx.filesDir, "indice.json")

    companion object {
        const val SEM_JOGO = "sem-jogo"

        /** 'Pokémon X' -> 'Pokemon-X'. Só letras, números, '-', '_' e '.', nunca '/' nem '..'. */
        fun nomeDePasta(titulo: String?, codigo: String?): String {
            val semAcento = Normalizer.normalize(titulo ?: "", Normalizer.Form.NFKD).filter { it.code < 128 }
            var limpo = semAcento.replace(Regex("[^A-Za-z0-9._-]+"), "-").trim('-', '.', '_').take(60).trim('-', '.', '_')
            if (limpo.isNotEmpty()) return limpo
            if (!codigo.isNullOrEmpty()) {
                limpo = codigo.replace(Regex("[^A-Za-z0-9]"), "").take(10)
                if (limpo.isNotEmpty()) return "jogo-$limpo"
            }
            return SEM_JOGO
        }
    }

    @Synchronized
    fun indice(): JSONObject = try { JSONObject(arquivoIndice.readText()) } catch (e: Exception) { JSONObject() }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { ins -> val b = ByteArray(65536); while (true) { val n = ins.read(b); if (n < 0) break; md.update(b, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun resultado(r: JSONObject, dup: Boolean) = Resultado(
        dup, r.getString("uri"), r.getString("pasta"), r.optString("titulo").ifEmpty { null },
        r.optString("console").ifEmpty { null }, r.optString("codigo").ifEmpty { null }, r.getString("enviado_em"),
    )

    /** `temp` é o arquivo recebido (será alterado: EXIF). Detecta o jogo, grava o EXIF e guarda. */
    @Synchronized
    fun guardar(temp: File, formato: String, nomeOriginal: String?, tituloManual: String?, userAgent: String?): Resultado {
        val sha = sha256(temp) // da imagem ORIGINAL, antes de gravar o EXIF
        val idx = indice()
        idx.optJSONObject(sha)?.let { return resultado(it, true) }

        val info = Jogos.detectar(nomeOriginal, temp)
        val titulo = info.titulo ?: tituloManual // o jogo detectado manda; o texto digitado é só reserva
        val codigoUtil = if (info.codigo == Jogos.CODIGO_IGNORADO) null else info.codigo
        val pasta = nomeDePasta(titulo, codigoUtil)
        if (formato == "JPEG") Jogos.gravarExif(temp, info, nomeOriginal, tituloManual, userAgent)

        val agora = Instant.now().truncatedTo(ChronoUnit.SECONDS)
        val ext = if (formato == "JPEG") "jpg" else "png"
        val nome = agora.toString().replace(Regex("[-:]"), "").replace("T", "-").removeSuffix("Z") + "_" + sha.take(8) + "." + ext
        val valores = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, nome)
            put(MediaStore.Images.Media.MIME_TYPE, if (formato == "JPEG") "image/jpeg" else "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/WiiU-Upload/$pasta")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, valores)
            ?: throw IllegalStateException("Não foi possível criar o arquivo na Galeria.")
        ctx.contentResolver.openOutputStream(uri)!!.use { out -> temp.inputStream().use { it.copyTo(out) } }
        ctx.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)

        val reg = JSONObject()
            .put("uri", uri.toString()).put("pasta", pasta).put("titulo", titulo ?: "")
            .put("console", info.console ?: "").put("codigo", info.codigo ?: "").put("enviado_em", agora.toString())
        idx.put(sha, reg)
        val tmp = File(ctx.filesDir, "indice.tmp")
        tmp.writeText(idx.toString(1))
        tmp.renameTo(arquivoIndice)
        return resultado(reg, false)
    }

    fun novoTemporario(): File = File(ctx.cacheDir, UUID.randomUUID().toString() + ".tmp")
}
