package app.wiiuupload

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder

/** Mantém o servidor vivo em segundo plano (com notificação fixa, exigida pelo Android). */
class ServidorService : Service() {
    companion object {
        const val PORTA = 3000
        const val ACAO_PARAR = "app.wiiuupload.PARAR"
        @Volatile var servidor: Servidor? = null
        @Volatile var erro: String? = null
    }

    private var wifiLock: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACAO_PARAR) { parar(); return START_NOT_STICKY }

        val gerente = getSystemService(NotificationManager::class.java)
        gerente.createNotificationChannel(NotificationChannel("servidor", "Servidor", NotificationManager.IMPORTANCE_LOW))
        val parar = android.app.PendingIntent.getService(
            this, 0, Intent(this, ServidorService::class.java).setAction(ACAO_PARAR), android.app.PendingIntent.FLAG_IMMUTABLE)
        val abrir = android.app.PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), android.app.PendingIntent.FLAG_IMMUTABLE)
        val notificacao = Notification.Builder(this, "servidor")
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("Wii U Upload ligado")
            .setContentText("Recebendo imagens na porta $PORTA")
            .setContentIntent(abrir)
            .addAction(Notification.Action.Builder(null, "Parar", parar).build())
            .setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, notificacao, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, notificacao)

        if (servidor == null) {
            try {
                val s = Servidor(applicationContext, PORTA)
                System.setProperty("java.io.tmpdir", cacheDir.path) // arquivos temporários do upload
                s.start(15000, false)
                servidor = s
                erro = null
                @Suppress("DEPRECATION")
                wifiLock = (applicationContext.getSystemService(WIFI_SERVICE) as WifiManager)
                    .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "wiiuupload").also { it.acquire() }
            } catch (e: Exception) {
                erro = "Não foi possível abrir a porta $PORTA: ${e.message}"
                parar()
            }
        }
        return START_NOT_STICKY
    }

    private fun parar() {
        servidor?.stop(); servidor = null
        wifiLock?.let { if (it.isHeld) it.release() }; wifiLock = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() { servidor?.stop(); servidor = null; super.onDestroy() }
}
