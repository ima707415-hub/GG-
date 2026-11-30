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
import androidx.core.app.ActivityOptionsCompat

class GalleryActivity : AppCompatActivity() {
    private val photos = mutableListOf<android.net.Uri>()
    private lateinit var grid: GridView

    private val deleteRequest = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            Toast.makeText(this, "Фото удалено", Toast.LENGTH_SHORT).show()
            loadPhotos()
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
        loadPhotos()
    }

    override fun onResume() {
        super.onResume()
        if (::grid.isInitialized) loadPhotos()
    }

    private fun loadPhotos() {
        photos.clear()
        val projection = arrayOf(MediaStore.Images.Media._ID)
        val selection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
        contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            arrayOf("%Pictures/GG Камера%"),
            "${MediaStore.Images.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val column = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            while (cursor.moveToNext()) {
                photos.add(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cursor.getLong(column)))
            }
        }
        grid.adapter = object : BaseAdapter() {
            override fun getCount() = photos.size
            override fun getItem(position: Int) = photos[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, old: View?, parent: ViewGroup): View {
                val cell = (old as? FrameLayout) ?: FrameLayout(this@GalleryActivity).apply {
                    layoutParams = AbsListView.LayoutParams(-1, dp(132))
                }
                val image = (cell.getChildAt(0) as? ImageView) ?: ImageView(this@GalleryActivity).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    layoutParams = FrameLayout.LayoutParams(-1, -1)
                }
                val uri = photos[position]
                image.setImageURI(uri)
                image.setOnClickListener {
                    startActivity(Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "image/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    })
                }
                if (cell.childCount == 0) cell.addView(image) else if (cell.getChildAt(0) !== image) cell.addView(image, 0)
                val delete = (cell.getChildAt(1) as? Button) ?: Button(this@GalleryActivity).apply {
                    text = "Удалить"
                    isAllCaps = false
                    textSize = 10f
                    setTextColor(-1)
                    backgroundTintList = android.content.res.ColorStateList.valueOf(0xCC9E3030.toInt())
                    layoutParams = FrameLayout.LayoutParams(dp(76), dp(38), Gravity.BOTTOM or Gravity.END)
                }
                delete.setOnClickListener { confirmDelete(uri) }
                if (cell.childCount < 2) cell.addView(delete)
                return cell
            }
        }
        if (photos.isEmpty()) Toast.makeText(this, "Снимков пока нет", Toast.LENGTH_SHORT).show()
    }

    private fun confirmDelete(uri: android.net.Uri) {
        AlertDialog.Builder(this)
            .setTitle("Удалить фото?")
            .setMessage("Это фото будет удалено из галереи устройства.")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить") { _, _ -> deletePhoto(uri) }
            .show()
    }

    private fun deletePhoto(uri: android.net.Uri) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val request = MediaStore.createDeleteRequest(contentResolver, listOf(uri))
                deleteRequest.launch(androidx.activity.result.IntentSenderRequest.Builder(request.intentSender).build())
            } else {
                val deleted = contentResolver.delete(uri, null, null)
                if (deleted > 0) {
                    Toast.makeText(this, "Фото удалено", Toast.LENGTH_SHORT).show()
                    loadPhotos()
                } else Toast.makeText(this, "Не удалось удалить фото", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Не удалось удалить фото", Toast.LENGTH_SHORT).show()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
