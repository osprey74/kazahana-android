package com.kazahana.app.data.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.kazahana.app.data.model.EmbedViewRecord
import com.kazahana.app.data.model.PostRecord
import com.kazahana.app.data.model.PostView
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.statement.readBytes
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.decodeFromJsonElement
import java.io.File
import java.net.URI
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Draws a post as a shareable PNG card, the Android counterpart of the Desktop
 * client's `src/lib/postImage.ts`.
 *
 * The card carries the author, the text, any images or video thumbnail, the link
 * card and the quoted post, plus the post's date. Media that moderation would blur
 * is left out, as on Desktop. The official client's empty-background and Instagram
 * Stories variants are out of scope.
 */
object PostImageRenderer {

    private const val WIDTH = 1080
    private const val PAD = 48f
    private const val AVATAR = 96f
    private const val GAP = 24f
    private const val MAX_MEDIA_HEIGHT = 760f
    private const val QUOTE_MAX_LINES = 6

    private val httpClient = HttpClient(OkHttp)

    private val contentWidth get() = WIDTH - PAD * 2

    /**
     * Renders [post] to a bitmap, or returns null when the card could not be built.
     *
     * [includeMedia] is false when moderation hides or blurs this post's media.
     */
    suspend fun render(
        post: PostView,
        record: PostRecord?,
        quoted: EmbedViewRecord?,
        includeMedia: Boolean,
        dark: Boolean,
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val theme = if (dark) DarkTheme else LightTheme
            val blocks = buildBlocks(post, record, quoted, includeMedia, theme)
            val height = PAD * 2 + blocks.sumOf { it.height.toDouble() }.toFloat()
            val bitmap = Bitmap.createBitmap(WIDTH, height.toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(theme.background)
            var y = PAD
            for (block in blocks) {
                block.draw(canvas, y)
                y += block.height
            }
            bitmap
        } catch (e: Exception) {
            null
        }
    }

    /** Writes [bitmap] to the cache and returns a FileProvider URI other apps can read. */
    fun cacheAsSharableFile(context: Context, bitmap: Bitmap): android.net.Uri? {
        return try {
            val file = File(context.cacheDir, "post_${System.currentTimeMillis()}.png")
            file.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (e: Exception) {
            null
        }
    }

    // ---- drawing ----------------------------------------------------------

    private class Theme(
        val background: Int,
        val text: Int,
        val muted: Int,
        val border: Int,
        val surface: Int,
    )

    private val LightTheme = Theme(
        background = Color.WHITE,
        text = Color.parseColor("#111418"),
        muted = Color.parseColor("#6B7280"),
        border = Color.parseColor("#D8DEE5"),
        surface = Color.parseColor("#F5F7F9"),
    )

    private val DarkTheme = Theme(
        background = Color.parseColor("#15202B"),
        text = Color.parseColor("#F2F5F7"),
        muted = Color.parseColor("#8A99A8"),
        border = Color.parseColor("#33414D"),
        surface = Color.parseColor("#1E2A36"),
    )

    /** A stripe of the card that knows its own height and how to paint itself. */
    private class Block(val height: Float, val draw: (Canvas, Float) -> Unit)

    private fun textPaint(size: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = if (bold) {
            android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        } else {
            android.graphics.Typeface.DEFAULT
        }
    }

    private suspend fun buildBlocks(
        post: PostView,
        record: PostRecord?,
        quoted: EmbedViewRecord?,
        includeMedia: Boolean,
        theme: Theme,
    ): List<Block> {
        val blocks = mutableListOf<Block>()

        blocks += headerBlock(post, theme)

        val text = record?.text.orEmpty()
        if (text.isNotBlank()) {
            blocks += spacer(24f)
            blocks += textBlock(text, textPaint(40f, theme.text), contentWidth.toInt())
        }

        if (includeMedia) {
            val embed = post.embed
            val images = embed?.displayImages ?: embed?.media?.displayImages
            val video = embed?.displayVideo
            if (!images.isNullOrEmpty()) {
                imagesBlock(images.map { it.thumb }, theme)?.let {
                    blocks += spacer(24f)
                    blocks += it
                }
            } else if (video?.thumbnail != null) {
                imagesBlock(listOf(video.thumbnail), theme)?.let {
                    blocks += spacer(24f)
                    blocks += it
                }
            }

            val external = embed?.external ?: embed?.media?.external
            if (external != null) {
                blocks += spacer(24f)
                blocks += linkCardBlock(external.title, external.uri, external.thumb, theme)
            }
        }

        if (quoted != null) {
            blocks += spacer(24f)
            blocks += quoteBlock(quoted, theme)
        }

        blocks += spacer(28f)
        blocks += footerBlock(post.indexedAt, theme)
        return blocks
    }

    private fun spacer(height: Float) = Block(height) { _, _ -> }

    private suspend fun headerBlock(post: PostView, theme: Theme): Block {
        val avatar = post.author.avatar?.let { downloadBitmap(it) }
        val name = post.author.displayName?.takeIf { it.isNotBlank() } ?: post.author.handle
        val namePaint = textPaint(42f, theme.text, bold = true)
        val handlePaint = textPaint(34f, theme.muted)
        val textX = PAD + AVATAR + GAP
        val maxTextWidth = (WIDTH - textX - PAD).toInt()
        val shownName = TextUtils.ellipsize(name, namePaint, maxTextWidth.toFloat(), TextUtils.TruncateAt.END)
        val shownHandle = TextUtils.ellipsize(
            "@${post.author.handle}", handlePaint, maxTextWidth.toFloat(), TextUtils.TruncateAt.END,
        )
        return Block(AVATAR) { canvas, top ->
            if (avatar != null) {
                drawCircleBitmap(canvas, avatar, PAD, top, AVATAR)
            } else {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.surface }
                canvas.drawCircle(PAD + AVATAR / 2, top + AVATAR / 2, AVATAR / 2, paint)
            }
            canvas.drawText(shownName, 0, shownName.length, textX, top + 40f, namePaint)
            canvas.drawText(shownHandle, 0, shownHandle.length, textX, top + 88f, handlePaint)
        }
    }

    private fun textBlock(text: String, paint: TextPaint, width: Int, maxLines: Int = Int.MAX_VALUE): Block {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(8f, 1f)
            .setMaxLines(maxLines)
            .setEllipsize(if (maxLines == Int.MAX_VALUE) null else TextUtils.TruncateAt.END)
            .build()
        return Block(layout.height.toFloat()) { canvas, top ->
            canvas.save()
            canvas.translate(PAD, top)
            layout.draw(canvas)
            canvas.restore()
        }
    }

    /** One image fills the content width; several are laid out in a two-column grid. */
    private suspend fun imagesBlock(urls: List<String>, theme: Theme): Block? {
        val bitmaps = urls.take(4).mapNotNull { downloadBitmap(it) }
        if (bitmaps.isEmpty()) return null
        val radius = 24f

        if (bitmaps.size == 1) {
            val bitmap = bitmaps[0]
            val height = (contentWidth * bitmap.height / bitmap.width.toFloat())
                .coerceAtMost(MAX_MEDIA_HEIGHT)
            return Block(height) { canvas, top ->
                drawRoundedBitmap(canvas, bitmap, RectF(PAD, top, PAD + contentWidth, top + height), radius)
            }
        }

        val gap = 16f
        val cellWidth = (contentWidth - gap) / 2
        val cellHeight = cellWidth * 0.75f
        val rows = (bitmaps.size + 1) / 2
        val height = rows * cellHeight + (rows - 1) * gap
        return Block(height) { canvas, top ->
            bitmaps.forEachIndexed { index, bitmap ->
                val left = PAD + (index % 2) * (cellWidth + gap)
                val cellTop = top + (index / 2) * (cellHeight + gap)
                drawRoundedBitmap(
                    canvas, bitmap,
                    RectF(left, cellTop, left + cellWidth, cellTop + cellHeight),
                    radius,
                )
            }
        }
    }

    private suspend fun linkCardBlock(title: String, url: String, thumbUrl: String?, theme: Theme): Block {
        val thumb = thumbUrl?.let { downloadBitmap(it) }
        val innerPad = 24f
        val thumbHeight = if (thumb != null) 300f else 0f
        val titlePaint = textPaint(34f, theme.text, bold = true)
        val hostPaint = textPaint(30f, theme.muted)
        val textWidth = (contentWidth - innerPad * 2).toInt()
        val titleLayout = StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, textWidth)
            .setMaxLines(2)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        val host = runCatching { URI(url).host?.removePrefix("www.") }.getOrNull() ?: url
        val height = thumbHeight + innerPad + titleLayout.height + 12f + 36f + innerPad
        return Block(height) { canvas, top ->
            val rect = RectF(PAD, top, PAD + contentWidth, top + height)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.surface }
            canvas.drawRoundRect(rect, 24f, 24f, fill)
            if (thumb != null) {
                drawRoundedBitmap(
                    canvas, thumb,
                    RectF(PAD, top, PAD + contentWidth, top + thumbHeight),
                    24f, topOnly = true,
                )
            }
            canvas.save()
            canvas.translate(PAD + innerPad, top + thumbHeight + innerPad)
            titleLayout.draw(canvas)
            canvas.restore()
            canvas.drawText(
                host,
                PAD + innerPad,
                top + thumbHeight + innerPad + titleLayout.height + 12f + 28f,
                hostPaint,
            )
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.border
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            canvas.drawRoundRect(rect, 24f, 24f, stroke)
        }
    }

    private fun quoteBlock(quoted: EmbedViewRecord, theme: Theme): Block {
        val innerPad = 24f
        val author = quoted.author
        val name = author?.displayName?.takeIf { it.isNotBlank() } ?: author?.handle.orEmpty()
        val quotedText = quoted.value?.let {
            runCatching { com.kazahana.app.data.AppJson.decodeFromJsonElement<PostRecord>(it).text }.getOrNull()
        }.orEmpty()
        val namePaint = textPaint(32f, theme.text, bold = true)
        val bodyPaint = textPaint(32f, theme.muted)
        val textWidth = (contentWidth - innerPad * 2).toInt()
        val bodyLayout = StaticLayout.Builder.obtain(quotedText, 0, quotedText.length, bodyPaint, textWidth)
            .setMaxLines(QUOTE_MAX_LINES)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setLineSpacing(6f, 1f)
            .build()
        val headerHeight = 40f
        val height = innerPad + headerHeight + bodyLayout.height + innerPad
        return Block(height) { canvas, top ->
            val rect = RectF(PAD, top, PAD + contentWidth, top + height)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.border
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            canvas.drawRoundRect(rect, 24f, 24f, stroke)
            val shown = TextUtils.ellipsize(name, namePaint, textWidth.toFloat(), TextUtils.TruncateAt.END)
            canvas.drawText(shown, 0, shown.length, PAD + innerPad, top + innerPad + 30f, namePaint)
            canvas.save()
            canvas.translate(PAD + innerPad, top + innerPad + headerHeight)
            bodyLayout.draw(canvas)
            canvas.restore()
        }
    }

    private fun footerBlock(indexedAt: String, theme: Theme): Block {
        val paint = textPaint(30f, theme.muted)
        val formatted = runCatching {
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withZone(ZoneId.systemDefault())
                .format(Instant.parse(indexedAt))
        }.getOrDefault(indexedAt)
        val brandPaint = textPaint(30f, theme.muted)
        return Block(44f) { canvas, top ->
            canvas.drawText(formatted, PAD, top + 32f, paint)
            val brand = "kazahana"
            val brandWidth = brandPaint.measureText(brand)
            canvas.drawText(brand, WIDTH - PAD - brandWidth, top + 32f, brandPaint)
        }
    }

    // ---- helpers ----------------------------------------------------------

    private suspend fun downloadBitmap(url: String): Bitmap? = try {
        val response = httpClient.get(url)
        if (response.status.isSuccess()) {
            val bytes = response.readBytes()
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } else {
            null
        }
    } catch (e: Exception) {
        null
    }

    private fun drawCircleBitmap(canvas: Canvas, bitmap: Bitmap, left: Float, top: Float, size: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val scale = size / minOf(bitmap.width, bitmap.height)
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(
                left - (bitmap.width * scale - size) / 2,
                top - (bitmap.height * scale - size) / 2,
            )
        }
        shader.setLocalMatrix(matrix)
        paint.shader = shader
        canvas.drawCircle(left + size / 2, top + size / 2, size / 2, paint)
    }

    /** Centre-crops [bitmap] into [dest] with rounded corners. */
    private fun drawRoundedBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        dest: RectF,
        radius: Float,
        topOnly: Boolean = false,
    ) {
        val destRatio = dest.width() / dest.height()
        val srcRatio = bitmap.width / bitmap.height.toFloat()
        val src = if (srcRatio > destRatio) {
            val w = (bitmap.height * destRatio).toInt()
            Rect((bitmap.width - w) / 2, 0, (bitmap.width + w) / 2, bitmap.height)
        } else {
            val h = (bitmap.width / destRatio).toInt()
            Rect(0, (bitmap.height - h) / 2, bitmap.width, (bitmap.height + h) / 2)
        }
        val saved = canvas.save()
        val clipPath = android.graphics.Path().apply {
            if (topOnly) {
                addRoundRect(
                    dest,
                    floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f),
                    android.graphics.Path.Direction.CW,
                )
            } else {
                addRoundRect(dest, radius, radius, android.graphics.Path.Direction.CW)
            }
        }
        canvas.clipPath(clipPath)
        canvas.drawBitmap(bitmap, src, dest, Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.restoreToCount(saved)
    }
}
