package novel.reader

import android.app.*
import android.content.Intent
import android.media.projection.*
import android.os.*
import androidx.compose.runtime.mutableStateOf
import novel.reader.overlay.Controls
import novel.reader.overlay.Selection
import novel.reader.capture.Screen
import android.content.*
import android.graphics.RectF
import android.widget.Toast
import kotlinx.coroutines.*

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
            controls = Controls(this, { paused = it; refresh() }, { stopSelf() }, { repeatLine() }, { select() })
            active.value = true
            screen = Screen(this, projection!!, ::process)
        }.onFailure {
            android.util.Log.e("Reader", "Start failed", it)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private var last = ""
    private var stable = novel.reader.detection.Stability()
    private val speech by lazy { novel.reader.speech.Speech(this) { _, _ -> } }
    private fun repeatLine() {
        if (last.isNotBlank() && !paused) speech.read(last, MainActivity.selected)
    }
    private val scope = MainScope()
    private var screen: Screen? = null
    private var selection: Selection? = null
    private var area: RectF? = null
    private val power by lazy { getSystemService(PowerManager::class.java)!! }
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refresh()
    }

    override fun onCreate() {
        super.onCreate()
        registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_OFF).apply {
            addAction(Intent.ACTION_SCREEN_ON)
        })
    }

    override fun onConfigurationChanged(config: android.content.res.Configuration) {
        super.onConfigurationChanged(config)
        selection?.close()
        selection = null
        refresh()
    }

    private fun refresh() {
        screen?.pause()
        stable.interrupt()
        speech.stop()
        if (paused || !power.isInteractive || selection != null) return
        val box = area ?: return
        runCatching { screen?.start(scope, box) }.onFailure { stopSelf() }
    }

    private fun select() {
        selection = Selection(this) { box ->
            selection?.close()
            selection = null
            if (box != null) {
                area = box
                Toast.makeText(this, "Dialogue area selected", Toast.LENGTH_SHORT).show()
            }
            refresh()
        }
        refresh()
    }

    private val recognizer by lazy { novel.reader.ocr.Recognizer(applicationContext) }
    private suspend fun process(bitmap: android.graphics.Bitmap): Boolean {
        val language = MainActivity.selected.language
        val text = try {
            withContext(Dispatchers.Default) { recognizer.read(bitmap, language) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Toast.makeText(this, "OCR unavailable", Toast.LENGTH_SHORT).show()
            stopSelf()
            return false
        }
        stable.accept(text)?.let {
            last = it
            repeatLine()
        }
        return stable.changed
    }

    override fun onDestroy() {
        active.value = false
        unregisterReceiver(receiver)
        scope.cancel()
        speech.close()
        selection?.close()
        screen?.close()
        Thread { recognizer.close() }.start()
        controls?.close()
        projection?.unregisterCallback(callback)
        projection?.stop()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
