package online.ggd.camera

import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.MediaController
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity

class VideoPlayerActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri: Uri = intent.data ?: run { finish(); return }
        val video = VideoView(this)
        val controls = MediaController(this).apply { setAnchorView(video) }
        video.setMediaController(controls)
        video.setVideoURI(uri)
        val root = FrameLayout(this).apply {
            setBackgroundColor(0xFF000000.toInt())
            addView(video, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        }
        setContentView(root)
        video.setOnPreparedListener { it.isLooping = false; video.start() }
    }
}
