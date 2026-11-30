package online.ggd.camera

import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class GalleryActivity : AppCompatActivity() {
    private val photos = mutableListOf<android.net.Uri>()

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
        val grid = GridView(this).apply { numColumns = 3; verticalSpacing = 4; horizontalSpacing = 4 }
        root.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        loadPhotos(grid)
    }

    private fun loadPhotos(grid: GridView) {
        val projection = arrayOf(MediaStore.Images.Media._ID)
        val selection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
        contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, selection, arrayOf("%Pictures/GG Камера%"), "${MediaStore.Images.Media.DATE_ADDED} DESC")?.use { cursor ->
            val column = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            while (cursor.moveToNext()) {
                photos.add(android.content.ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cursor.getLong(column)))
            }
        }
        grid.adapter = object : BaseAdapter() {
            override fun getCount() = photos.size
            override fun getItem(position: Int) = photos[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, old: View?, parent: ViewGroup): View {
                val image = (old as? ImageView) ?: ImageView(this@GalleryActivity).apply {
                    layoutParams = ViewGroup.LayoutParams(-1, 140)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                image.setImageURI(photos[position])
                image.setOnClickListener {
                    startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                        setDataAndType(photos[position], "image/*")
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    })
                }
                return image
            }
        }
        if (photos.isEmpty()) Toast.makeText(this, "Снимков пока нет", Toast.LENGTH_SHORT).show()
    }
}
