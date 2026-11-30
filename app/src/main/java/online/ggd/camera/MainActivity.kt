package online.ggd.camera

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var info: TextView
    private var capture: ImageCapture? = null
    private var camera: Camera? = null
    private var front = false
    private val executor = Executors.newSingleThreadExecutor()
    private val permissionCode = 41

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        makeUi()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera()
        else ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), permissionCode)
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
            textSize = 13f
            setTextColor(0xFFFFFFFF.toInt())
            includeFontPadding = true
            gravity = Gravity.CENTER
            maxLines = 2
            minLines = 1
            setPadding(dp(4), dp(4), dp(4), dp(4))
            minHeight = dp(52)
            backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF39434B.toInt())
            setOnClickListener { action() }
        }
        row.addView(button("Сменить камеру") { front = !front; startCamera() },
            LinearLayout.LayoutParams(0, dp(56), 1f).apply { marginEnd = dp(4) })
        row.addView(button("Снять фото") { takePhoto() },
            LinearLayout.LayoutParams(0, dp(56), 1f).apply { marginStart = dp(2); marginEnd = dp(2) })
        row.addView(button("Галерея") { startActivity(android.content.Intent(this, GalleryActivity::class.java)) },
            LinearLayout.LayoutParams(0, dp(56), 1f).apply { marginStart = dp(4) })
        root.addView(row, LinearLayout.LayoutParams(-1, dp(60)))

        setContentView(root)
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val selector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            capture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
            try {
                provider.unbindAll()
                camera = provider.bindToLifecycle(this, selector, preview, capture)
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
                runOnUiThread { info.text = "Фото сохранено · Pictures/GG Камера" }
            }
            override fun onError(error: ImageCaptureException) {
                runOnUiThread { info.text = "Ошибка сохранения фото" }
            }
        })
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (code == permissionCode && results.isNotEmpty() && results[0] == PackageManager.PERMISSION_GRANTED) startCamera()
        else info.text = "Разреши доступ к камере в настройках"
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
    }
}
