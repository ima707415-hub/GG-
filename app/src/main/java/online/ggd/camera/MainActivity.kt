package online.ggd.camera

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.camera.video.*
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var info: TextView
    private lateinit var videoButton: Button
    private var capture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var camera: Camera? = null
    private var front = false
    private val executor = Executors.newSingleThreadExecutor()
    private val permissionCode = 41
    private val notificationPermissionCode = 42
    private val notificationChannelId = "gg_camera_events"

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createNotificationChannel()
        makeUi()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
            askNotificationPermission()
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), permissionCode)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(notificationChannelId, "GG Камера", NotificationManager.IMPORTANCE_DEFAULT)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), notificationPermissionCode)
        }
    }

    private fun showDoneNotification(message: String, id: Int) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val notification = NotificationCompat.Builder(this, notificationChannelId)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("GG Камера")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(this).notify(id, notification)
    }

    private fun makeUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setBackgroundColor(0xFF101214.toInt())
        }
        root.addView(TextView(this).apply {
            text = "GG Камера"
            textSize = 26f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, dp(8), 0, dp(12))
        }, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))

        previewView = PreviewView(this)
        root.addView(previewView, LinearLayout.LayoutParams(-1, 0, 1f))

        info = TextView(this).apply {
            text = "Запуск камеры…"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFFB8C2C8.toInt())
            includeFontPadding = true
            setPadding(dp(4), dp(8), dp(4), dp(4))
        }
        root.addView(info, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))

        val zoomText = TextView(this).apply {
            text = "Приближение"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            includeFontPadding = true
            setPadding(0, dp(2), 0, dp(2))
        }
        root.addView(zoomText, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(SeekBar(this).apply {
            max = 100
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                    val z = camera?.cameraInfo?.zoomState?.value ?: return
                    val ratio = 1f + (z.maxZoomRatio - 1f) * value / 100f
                    camera?.cameraControl?.setZoomRatio(ratio)
                    zoomText.text = "Приближение: %.1f× / максимум %.1f×".format(Locale.US, ratio, z.maxZoomRatio)
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
        }, LinearLayout.LayoutParams(-1, dp(40)))

        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
        }
        fun button(label: String, action: () -> Unit) = Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 11f
            setTextColor(0xFFFFFFFF.toInt())
            includeFontPadding = true
            gravity = Gravity.CENTER
            maxLines = 2
            minLines = 2
            setPadding(dp(2), dp(3), dp(2), dp(3))
            minHeight = dp(52)
            backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF39434B.toInt())
            setOnClickListener { action() }
        }
        row.addView(button("Сменить камеру") { if (recording == null) { front = !front; startCamera() } },
            LinearLayout.LayoutParams(0, dp(58), 1f).apply { marginEnd = dp(3) })
        row.addView(button("Снять фото") { takePhoto() },
            LinearLayout.LayoutParams(0, dp(58), 1f).apply { marginStart = dp(1); marginEnd = dp(1) })
        videoButton = button("Снять видео") { toggleVideo() }
        row.addView(videoButton, LinearLayout.LayoutParams(0, dp(58), 1f).apply { marginStart = dp(1); marginEnd = dp(1) })
        row.addView(button("Галерея") { startActivity(android.content.Intent(this, GalleryActivity::class.java)) },
            LinearLayout.LayoutParams(0, dp(58), 1f).apply { marginStart = dp(3) })
        root.addView(row, LinearLayout.LayoutParams(-1, dp(62)))

        setContentView(root)
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val selector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            capture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
            val recorder = Recorder.Builder()
                .setQualitySelector(QualitySelector.from(Quality.HD, FallbackStrategy.higherQualityOrLowerThan(Quality.SD)))
                .build()
            videoCapture = VideoCapture.withOutput(recorder)
            try {
                provider.unbindAll()
                camera = provider.bindToLifecycle(this, selector, preview, capture, videoCapture)
                val max = camera?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 1f
                info.text = "Готово · зум устройства до %.1f×".format(Locale.US, max)
            } catch (e: Exception) {
                info.text = "Не удалось запустить выбранную камеру"
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val imageCapture = capture ?: return
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "GG_$stamp.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/GG Камера")
        }
        val options = ImageCapture.OutputFileOptions.Builder(contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values).build()
        imageCapture.takePicture(options, executor, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                runOnUiThread {
                    info.text = "Фото сохранено · Pictures/GG Камера"
                    showDoneNotification("снимок сделан", 101)
                }
            }
            override fun onError(error: ImageCaptureException) {
                runOnUiThread { info.text = "Ошибка сохранения фото" }
            }
        })
    }

    private fun toggleVideo() {
        val activeRecording = recording
        if (activeRecording != null) {
            activeRecording.stop()
            videoButton.text = "Снять видео"
            info.text = "Завершение записи…"
            return
        }
        val video = videoCapture ?: run {
            info.text = "Видеозапись пока недоступна"
            return
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "GG_$stamp.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/GG Камера")
        }
        val output = MediaStoreOutputOptions.Builder(contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(values)
            .build()
        recording = video.output.prepareRecording(this, output).start(ContextCompat.getMainExecutor(this)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    videoButton.text = "Остановить видео"
                    info.text = "Идёт запись видео…"
                }
                is VideoRecordEvent.Finalize -> {
                    recording = null
                    videoButton.text = "Снять видео"
                    if (!event.hasError()) {
                        info.text = "Видео сохранено · Movies/GG Камера"
                        showDoneNotification("видео сделано", 102)
                    } else {
                        info.text = "Не удалось сохранить видео"
                    }
                }
            }
        }
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (code == permissionCode) {
            if (results.isNotEmpty() && results[0] == PackageManager.PERMISSION_GRANTED) {
                startCamera()
                askNotificationPermission()
            } else info.text = "Разреши доступ к камере в настройках"
        }
    }

    override fun onDestroy() {
        recording?.stop()
        super.onDestroy()
        executor.shutdown()
    }
}
