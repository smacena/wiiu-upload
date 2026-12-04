package app.wiiuupload

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.net.Inet4Address
import java.net.NetworkInterface

/** Tela única: liga/desliga o servidor e mostra o endereço para digitar no Wii U / 3DS. */
class MainActivity : Activity() {
    private lateinit var estado: TextView
    private lateinit var endereco: TextView
    private lateinit var ultimo: TextView
    private lateinit var botao: Button
    private val tela = Handler(Looper.getMainLooper())
    private val atualizar = object : Runnable {
        override fun run() { mostrar(); tela.postDelayed(this, 1000) }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(48, 96, 48, 48)
        }
        fun texto(tam: Float, negrito: Boolean = false) = TextView(this).apply {
            textSize = tam; gravity = Gravity.CENTER; if (negrito) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 16, 0, 16); raiz.addView(this)
        }
        texto(24f, true).text = "Wii U Upload"
        estado = texto(18f)
        endereco = texto(26f, true)
        ultimo = texto(15f)
        botao = Button(this).also { raiz.addView(it) }
        botao.setOnClickListener { alternar() }
        texto(14f).text = "Digite o endereço acima no navegador do Wii U ou do 3DS (mesma rede Wi-Fi).\n" +
            "As imagens ficam em Fotos > WiiU-Upload > nome do jogo.\n" +
            "Logs para investigação: abra o endereço + /log no navegador."
        setContentView(raiz)

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() { super.onResume(); tela.post(atualizar) }
    override fun onPause() { super.onPause(); tela.removeCallbacks(atualizar) }

    private fun alternar() {
        val i = Intent(this, ServidorService::class.java)
        if (ServidorService.servidor != null) i.action = ServidorService.ACAO_PARAR
        startForegroundService(i)
    }

    private fun ipLocal(): String? = try {
        NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }.filterIsInstance<Inet4Address>()
            .map { it.hostAddress }.firstOrNull { it != null && (it.startsWith("192.168.") || it.startsWith("10.") || it.startsWith("172.")) }
    } catch (e: Exception) { null }

    private fun mostrar() {
        val s = ServidorService.servidor
        val ligado = s != null
        estado.text = ServidorService.erro ?: if (ligado) "Servidor ligado" else "Servidor desligado"
        endereco.text = if (ligado) "http://${ipLocal() ?: "(sem Wi-Fi)"}:${ServidorService.PORTA}" else ""
        ultimo.text = s?.ultimoEnvio ?: ""
        botao.text = if (ligado) "Desligar" else "Ligar"
    }
}
