package com.vknxworks.askctrl.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.provider.OpenableColumns
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.data.core.AttachKind
import com.vknxworks.askctrl.data.core.Attachment
import com.vknxworks.askctrl.data.store.ChatStore
import java.io.ByteArrayOutputStream

/** A file that can't be attached, with the reason to show. */
class AttachException(msg: String) : Exception(msg)

/**
 * Reads a file you picked or shared into an attachment (sealed in the store): images (larger than 1568 pixels are
 * made smaller first, as the models see no more; HEIC and other types the phone can open become JPEG), PDFs up to
 * 30 MB and text files up to 1 MB. Call off the main thread.
 */
object Attachments {
    const val MAX_IMAGE_SIDE = 1568
    const val MAX_PDF = 30L * 1024 * 1024
    const val MAX_TEXT = 1024L * 1024
    const val MAX_PER_MESSAGE = 20
    private const val SMALL_IMAGE = 3_500_000L
    private val SENT_AS_IS = setOf("image/png", "image/jpeg", "image/gif", "image/webp")
    private val TEXT_EXT = setOf(
        "txt", "md", "markdown", "csv", "tsv", "json", "xml", "yaml", "yml", "toml", "ini", "log", "rs", "py", "js", "ts", "c", "h", "cpp", "hpp",
        "java", "kt", "go", "rb", "php", "sh", "html", "css", "sql", "swift", "lua", "conf", "srt", "vtt", "tex",
    )
    private val TEXT_MIMES = setOf("application/json", "application/xml", "application/x-yaml", "application/toml", "application/x-shellscript", "application/javascript", "application/sql")

    fun isTextName(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in TEXT_EXT

    private fun readLimited(context: Context, uri: Uri, limit: Long): ByteArray? =
        context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                if (out.size() > limit) return null
            }
            out.toByteArray()
        }

    fun attach(context: Context, store: ChatStore, uri: Uri): Attachment {
        val r = context.resources
        var name = "file"
        var size = -1L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    c.getString(0)?.let { name = it }
                    if (!c.isNull(1)) size = c.getLong(1)
                }
            }
        }
        val mime = (context.contentResolver.getType(uri) ?: "application/octet-stream").lowercase()
        val unreadable = AttachException(r.getString(R.string.attach_unreadable))
        val (kind, outMime, bytes) = when {
            mime.startsWith("image/") -> {
                val raw = readLimited(context, uri, 64L * 1024 * 1024) ?: throw AttachException(r.getString(R.string.attach_bad_image))
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
                val w = bounds.outWidth
                val h = bounds.outHeight
                if (w <= 0 || h <= 0) {
                    // Not something the phone can open: sent as it is when it's a type the models take and small.
                    if (mime in SENT_AS_IS && raw.size <= SMALL_IMAGE) Triple(AttachKind.IMAGE, mime, raw)
                    else throw AttachException(r.getString(if (mime in SENT_AS_IS) R.string.attach_bad_image else R.string.attach_image_type))
                } else if (mime in SENT_AS_IS && w <= MAX_IMAGE_SIDE && h <= MAX_IMAGE_SIDE && raw.size <= SMALL_IMAGE) {
                    Triple(AttachKind.IMAGE, mime, raw)
                } else {
                    Triple(AttachKind.IMAGE, "image/jpeg", toJpeg(raw, w, h) ?: throw AttachException(r.getString(R.string.attach_bad_image)))
                }
            }
            mime == "application/pdf" || name.lowercase().endsWith(".pdf") -> {
                if (size > MAX_PDF) throw AttachException(r.getString(R.string.attach_pdf_too_big))
                val b = readLimited(context, uri, MAX_PDF) ?: throw AttachException(r.getString(R.string.attach_pdf_too_big))
                Triple(AttachKind.PDF, "application/pdf", b)
            }
            else -> {
                if (size > MAX_TEXT) throw AttachException(r.getString(R.string.attach_text_too_big))
                val b = readLimited(context, uri, MAX_TEXT) ?: throw AttachException(r.getString(R.string.attach_text_too_big))
                val textish = mime.startsWith("text/") || isTextName(name) || mime in TEXT_MIMES
                val utf8 = runCatching { Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(b)) }.isSuccess
                if (!textish || !utf8) throw AttachException(r.getString(R.string.attach_only))
                Triple(AttachKind.TEXT, "text/plain", b)
            }
        }
        if (bytes.isEmpty() && kind != AttachKind.TEXT) throw unreadable
        val blob = store.putBlob(bytes) ?: throw AttachException(r.getString(R.string.attach_save_failed))
        return Attachment(blob, name, outMime, bytes.size.toLong(), kind)
    }

    /** The picture at most [MAX_IMAGE_SIDE] pixels on its longer side, as JPEG (quality 85, white behind transparency). */
    private fun toJpeg(raw: ByteArray, w: Int, h: Int): ByteArray? {
        var sample = 1
        while (maxOf(w, h) / (sample * 2) >= MAX_IMAGE_SIDE) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val scale = minOf(1.0, MAX_IMAGE_SIDE.toDouble() / maxOf(decoded.width, decoded.height))
        val tw = maxOf(1, (decoded.width * scale).toInt())
        val th = maxOf(1, (decoded.height * scale).toInt())
        val scaled = if (tw != decoded.width || th != decoded.height) Bitmap.createScaledBitmap(decoded, tw, th, true) else decoded
        val flat = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        Canvas(flat).apply {
            drawColor(Color.WHITE)
            drawBitmap(scaled, 0f, 0f, null)
        }
        val out = ByteArrayOutputStream()
        flat.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return out.toByteArray()
    }

    /** A small picture of an image attachment, for its chip. */
    fun thumbnail(bytes: ByteArray, side: Int = 160): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= side) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    fun humanSize(n: Long): String = if (n < 1024 * 1024) "${maxOf(n / 1024, 1)} kB" else String.format(java.util.Locale.ROOT, "%.1f MB", n / 1048576.0)
}
