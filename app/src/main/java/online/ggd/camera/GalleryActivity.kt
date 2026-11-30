package online.ggd.camera

import android.app.Activity
import android.content.ContentUris
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class GalleryActivity : AppCompatActivity() {
    private data class MediaItem(val uri: android.net.Uri, val isVideo: Boolean, val date: Long)
    private val items = mutableListOf<MediaItem>()
    private lateinit var grid: GridView

    private val deleteRequest = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            Toast.makeText(this, "Файл удалён", Toast.LENGTH_SHORT).show()
            loadMedia()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF101214.toInt())
        }
        root.addView(TextView(this).apply {
            text = "Галерея · GG Камера"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(-1)
            setPadding(8, 22, 8, 22)
        })
        grid = GridView(this).apply { numColumns = 3; verticalSpacing = 4; horizontalSpacing = 4 }
        root.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        loadMedia()
    }

    override fun onResume() {
        super.onResume()
        if (::grid.isInitialized) loadMedia()
    }

    private fun loadMedia() {
        items.clear()
        queryCollection(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false, "Pictures/GG Камера")
        queryCollection(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, "Movies/GG Камера")
        items.sortByDescending { it.date }

        grid.adapter = object : BaseAdapter() {
            override fun getCount() = items.size
            override fun getItem(position: Int) = items[position]
            override fun getItemId(position: Int) = position.toLong()

            override fun getView(position: Int, old: View?, parent: ViewGroup): View {
                val cell = (old as? FrameLayout) ?: FrameLayout(this@GalleryActivity).apply {
                    layoutParams = AbsListView.LayoutParams(-1, dp(142))
                }
                val item = items[position]
                val preview = (cell.getChildAt(0) as? ImageView) ?: ImageView(this@GalleryActivity).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    layoutParams = FrameLayout.LayoutParams(-1, -1)
                }
                preview.setImageDrawable(null)
                if (item.isVideo) {
                    preview.setImageResource(android.R.drawable.ic_media_play)
                    preview.setBackgroundColor(0xFF263746.toInt())
                    preview.setPadding(dp(24), dp(24), dp(24), dp(24))
                } else {
                    preview.setBackgroundColor(0xFF202428.toInt())
                    preview.setPadding(0, 0, 0, 0)
                    preview.setImageURI(item.uri)
                }
                preview.setOnClickListener {
                    if (item.isVideo) {
                        startActivity(Intent(this@GalleryActivity, VideoPlayerActivity::class.java).setData(item.uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                    } else {
                        startActivity(Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(item.uri, "image/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        })
                    }
                }
                if (cell.childCount == 0) cell.addView(preview) else if (cell.getChildAt(0) !== preview) cell.addView(preview, 0)

                val label = (cell.getChildAt(1) as? TextView) ?: TextView(this@GalleryActivity).apply {
                    textSize = 11f
                    gravity = Gravity.CENTER
                    setTextColor(-1)
                    setBackgroundColor(0xAA000000.toInt())
                    layoutParams = FrameLayout.LayoutParams(-1, dp(24), Gravity.TOP)
                }
                label.text = if (item.isVideo) "▶ ВИДЕО · нажми для просмотра" else ""
                label.visibility = if (item.isVideo) View.VISIBLE else View.GONE
                if (cell.childCount < 2) cell.addView(label)

                val delete = (cell.getChildAt(2) as? Button) ?: Button(this@GalleryActivity).apply {
                    text = "Удалить"
                    isAllCaps = false
                    textSize = 10f
                    setTextColor(-1)
                    backgroundTintList = android.content.res.ColorStateList.valueOf(0xCC9E3030.toInt())
                    layoutParams = FrameLayout.LayoutParams(dp(76), dp(38), Gravity.BOTTOM or Gravity.END)
                }
                delete.setOnClickListener { confirmDelete(item) }
                if (cell.childCount < 3) cell.addView(delete)
                return cell
            }
        }
        if (items.isEmpty()) Toast.makeText(this, "Фото и видео пока нет", Toast.LENGTH_SHORT).show()
    }

    private fun queryCollection(collection: android.net.Uri, isVideo: Boolean, folder: String) {
        val idColumn = MediaStore.MediaColumns._ID
        val dateColumn = MediaStore.MediaColumns.DATE_ADDED
        contentResolver.query(
            collection,
            arrayOf(idColumn, dateColumn),
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
            arrayOf("%$folder%"),
            "$dateColumn DESC"
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(idColumn)
            val dateIndex = cursor.getColumnIndexOrThrow(dateColumn)
            while (cursor.moveToNext()) {
                items.add(MediaItem(ContentUris.withAppendedId(collection, cursor.getLong(idIndex)), isVideo, cursor.getLong(dateIndex)))
            }
        }
    }

    private fun confirmDelete(item: MediaItem) {
        AlertDialog.Builder(this)
            .setTitle(if (item.isVideo) "Удалить видео?" else "Удалить фото?")
            .setMessage("Этот файл будет удалён из галереи устройства.")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить") { _, _ -> deleteMedia(item.uri) }
            .show()
    }

    private fun deleteMedia(uri: android.net.Uri) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val request = MediaStore.createDeleteRequest(contentResolver, listOf(uri))
                deleteRequest.launch(androidx.activity.result.IntentSenderRequest.Builder(request.intentSender).build())
            } else {
                val deleted = contentResolver.delete(uri, null, null)
                if (deleted > 0) {
                    Toast.makeText(this, "Файл удалён", Toast.LENGTH_SHORT).show()
                    loadMedia()
                } else Toast.makeText(this, "Не удалось удалить файл", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Не удалось удалить файл", Toast.LENGTH_SHORT).show()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
