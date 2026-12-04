package app.wiiuupload

import android.content.Context
import androidx.exifinterface.media.ExifInterface
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.temporal.ChronoUnit

/** Descobre o jogo de uma imagem do Wii U ou do 3DS e grava os dados no EXIF (igual ao jogos.py). */
object Jogos {
    class Info(
        var console: String? = null,
        var codigo: String? = null,
        var titulo: String? = null,
        var regiao: String? = null,
        var tela: String? = null,
    )

    // WiiU_screenshot_TV_010ED.jpg  ou  WiiU_screenshot_GamePad_010ED.jpg
    private val PADRAO_WIIU = Regex("^WiiU_screenshot_(TV|GamePad)_([0-9A-Fa-f]{5})\\.", RegexOption.IGNORE_CASE)
    private const val CODIGO_3DS_IGNORADO = "0008f"
    const val CODIGO_IGNORADO = CODIGO_3DS_IGNORADO

    private var tabelaWiiU = JSONObject()
    private var tabela3ds = JSONObject()

    @Synchronized
    fun carregar(ctx: Context) {
        if (tabelaWiiU.length() > 0) return
        tabelaWiiU = JSONObject(ctx.assets.open("wiiu_titulos.json").bufferedReader().use { it.readText() })
        tabela3ds = JSONObject(ctx.assets.open("3ds_titulos.json").bufferedReader().use { it.readText() })
    }

    fun detectar(nomeOriginal: String?, arquivo: File): Info {
        val info = Info()
        val achou = PADRAO_WIIU.find(nomeOriginal ?: "")
        val titulo: JSONArray?
        if (achou != null) {
            info.console = "Wii U"
            info.tela = achou.groupValues[1]
            info.codigo = achou.groupValues[2].uppercase()
            titulo = tabelaWiiU.optJSONArray(info.codigo!!)
        } else {
            val exif = try { ExifInterface(arquivo) } catch (e: Exception) { return info }
            if (exif.getAttribute(ExifInterface.TAG_MODEL)?.trim { it <= ' ' } != "Nintendo 3DS") return info
            info.console = "Nintendo 3DS"
            info.codigo = exif.getAttribute(ExifInterface.TAG_SOFTWARE)?.trim { it <= ' ' }?.lowercase()?.ifEmpty { null }
            titulo = if (info.codigo != null && info.codigo != CODIGO_3DS_IGNORADO) tabela3ds.optJSONArray(info.codigo!!) else null
        }
        if (titulo != null) {
            info.titulo = titulo.optString(0)
            info.regiao = titulo.optString(1)
        }
        return info
    }

    /** JSON só com ASCII: o que não for ASCII vira \uXXXX (o campo UserComment do EXIF é ASCII). */
    private fun jsonAscii(o: JSONObject): String {
        val sb = StringBuilder()
        for (c in o.toString()) if (c.code < 128) sb.append(c) else sb.append("\\u%04x".format(c.code))
        return sb.toString()
    }

    /** Grava os dados no EXIF do JPEG, sem recomprimir. Devolve false se não deu (a imagem fica como veio). */
    fun gravarExif(arquivo: File, info: Info, nomeOriginal: String?, tituloManual: String?, userAgent: String?): Boolean {
        return try {
            val exif = ExifInterface(arquivo)
            val titulo = tituloManual ?: info.titulo
            if (titulo != null) exif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, titulo)
            if (info.console == "Wii U") { // screenshots do Wii U vêm sem EXIF
                if (exif.getAttribute(ExifInterface.TAG_MAKE) == null) exif.setAttribute(ExifInterface.TAG_MAKE, "Nintendo")
                if (exif.getAttribute(ExifInterface.TAG_MODEL) == null) exif.setAttribute(ExifInterface.TAG_MODEL, "Nintendo Wii U")
            }
            val c = JSONObject()
            fun poe(k: String, v: String?) { if (!v.isNullOrEmpty()) c.put(k, v) }
            poe("console", info.console); poe("codigo_jogo", info.codigo); poe("regiao", info.regiao)
            poe("tela", info.tela); poe("arquivo_original", nomeOriginal); poe("jogo_detectado", info.titulo)
            poe("jogo_informado", tituloManual)
            poe("enviado_em", Instant.now().truncatedTo(ChronoUnit.SECONDS).toString()); poe("user_agent", userAgent)
            exif.setAttribute(ExifInterface.TAG_USER_COMMENT, jsonAscii(c))
            exif.saveAttributes()
            true
        } catch (e: Exception) {
            false
        }
    }
}
