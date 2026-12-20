package novel.reader

import android.app.*
import android.content.Intent
import android.media.projection.*
import android.os.*
import androidx.compose.runtime.mutableStateOf
import novel.reader.overlay.Controls

class ReaderService : Service() {
    companion object { val active = mutableStateOf(false) }
    private var projection: MediaProjection? = null
    private var controls: Controls? = null
    private var paused = false
    private val callback = object : MediaProjection.Callback() {
        override fun onStop() = stopSelf()
    }

    override fun onBind(intent: Intent?) = null
    override fun onStartCommand(intent: Intent?, flags: Int, id: Int): Int {
        val grant = intent?.getParcelableExtra<Intent>("grant")
        if (grant == null) stopSelf()
        else if (!active.value) runCatching {
            getSystemService(NotificationManager::class.java)!!.createNotificationChannel(
                NotificationChannel("reader", "Reading", NotificationManager.IMPORTANCE_LOW))
            val stop = PendingIntent.getService(this, 0, Intent(this, ReaderService::class.java),
                PendingIntent.FLAG_IMMUTABLE)
            startForeground(1, Notification.Builder(this, "reader")
                .setSmallIcon(R.drawable.book).setContentTitle("Novel Reader • screen sharing")
                .setOngoing(true).addAction(0, "Stop", stop).build())
            projection = getSystemService(MediaProjectionManager::class.java)!!
                .getMediaProjection(Activity.RESULT_OK, grant) ?: error("Expired grant")
            projection!!.registerCallback(callback, Handler(mainLooper))
            controls = Controls(this, { paused = it }, { stopSelf() }, { repeatLine() }, { select() })
            active.value = true
        }.onFailure {
            android.util.Log.e("Reader", "Start failed", it)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun select() {}
    private fun repeatLine() {}

    override fun onDestroy() {
        active.value = false
        controls?.close()
        projection?.unregisterCallback(callback)
        projection?.stop()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
