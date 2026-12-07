package com.jayden.motionstudio.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Simpan hasil ke Galeri (MediaStore) dan bagikan. Dipanggil dari background thread. */
object Exporter {
    private const val FOLDER = "JaydenMotionStudio"

    @Throws(IOException::class)
    fun saveToGallery(ctx: Context, bmp: Bitmap, png: Boolean = false): Uri {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val name = "JaydenMotion_$stamp." + if (png) "png" else "jpg"
        val mime = if (png) "image/png" else "image/jpeg"
        val cr = ctx.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + FOLDER)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), FOLDER)
                if (!dir.exists() && !dir.mkdirs()) throw IOException("Folder Pictures tidak bisa dibuat")
                @Suppress("DEPRECATION")
                put(MediaStore.Images.Media.DATA, File(dir, name).absolutePath)
            }
        }
        val uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Galeri menolak file baru")
        try {
            val ok = cr.openOutputStream(uri)?.use { out ->
                bmp.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, out)
            } ?: throw IOException("Tidak bisa menulis ke Galeri")
            if (!ok) throw IOException("Gagal mengompres gambar")
            if (Build.VERSION.SDK_INT >= 29) {
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                cr.update(uri, done, null, null)
            }
        } catch (e: Throwable) {
            runCatching { cr.delete(uri, null, null) }
            if (e is IOException) throw e
            throw IOException(e.message ?: e.javaClass.simpleName)
        }
        return uri
    }

    fun share(ctx: Context, uri: Uri) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Bagikan hasil").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(chooser) }
    }
}
