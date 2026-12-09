package app.orbitune.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import app.orbitune.data.model.LyricLineUi
import app.orbitune.data.model.LyricsState
import app.orbitune.data.model.Track
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.i18n.formatLocalized
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private enum class ShareGlassStyle {
    FROSTED_DARK,
    FROSTED_LIGHT,
    CLEAR_GLASS,
    DEEP_BLUR,
    COVER_TINT,
}

private fun ShareGlassStyle.label(s: AppStrings): String = when (this) {
    ShareGlassStyle.FROSTED_DARK -> s.shareStyleFrostedDark
    ShareGlassStyle.FROSTED_LIGHT -> s.shareStyleFrostedLight
    ShareGlassStyle.CLEAR_GLASS -> s.shareStyleClearGlass
    ShareGlassStyle.DEEP_BLUR -> s.shareStyleDeepBlur
    ShareGlassStyle.COVER_TINT -> s.shareStyleCoverTint
}

private data class ShareCardVisualSpec(
    val bgTop: Color,
    val bgBottom: Color,
    val glassPanelFill: Color,
    val glassBorder: Color,
    val inkColor: Color,
)

private fun resolveShareCardVisuals(
    style: ShareGlassStyle,
    primaryColor: Color,
    secondaryColor: Color,
): ShareCardVisualSpec {
    return when (style) {
        ShareGlassStyle.FROSTED_DARK -> ShareCardVisualSpec(
            bgTop = Color(0xFF151923),
            bgBottom = Color(0xFF0B0E14),
            glassPanelFill = Color(0xFF232938).copy(alpha = 0.72f),
            glassBorder = Color.White.copy(alpha = 0.18f),
            inkColor = Color.White,
        )
        ShareGlassStyle.FROSTED_LIGHT -> ShareCardVisualSpec(
            bgTop = Color(0xFFF3F6FB),
            bgBottom = Color(0xFFE0E7F3),
            glassPanelFill = Color.White.copy(alpha = 0.80f),
            glassBorder = Color(0xFF12151B).copy(alpha = 0.12f),
            inkColor = Color(0xFF12151B),
        )
        ShareGlassStyle.CLEAR_GLASS -> ShareCardVisualSpec(
            bgTop = primaryColor.copy(alpha = 0.88f),
            bgBottom = secondaryColor.copy(alpha = 0.94f),
            glassPanelFill = Color.White.copy(alpha = 0.14f),
            glassBorder = Color.White.copy(alpha = 0.34f),
            inkColor = if (ColorUtils.calculateLuminance(primaryColor.toArgb()) > 0.56) {
                Color(0xFF12151B)
            } else {
                Color.White
            },
        )
        ShareGlassStyle.DEEP_BLUR -> ShareCardVisualSpec(
            bgTop = Color(0xFF1A142B),
            bgBottom = Color(0xFF0A0D18),
            glassPanelFill = primaryColor.copy(alpha = 0.24f),
            glassBorder = Color.White.copy(alpha = 0.16f),
            inkColor = Color.White,
        )
        ShareGlassStyle.COVER_TINT -> {
            val isLight = ColorUtils.calculateLuminance(primaryColor.toArgb()) > 0.45
            ShareCardVisualSpec(
                bgTop = primaryColor,
                bgBottom = secondaryColor,
                glassPanelFill = if (isLight) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.20f),
                glassBorder = Color.White.copy(alpha = 0.20f),
                inkColor = if (isLight) Color(0xFF12151B) else Color.White,
            )
        }
    }
}

@Composable
fun ShareLyricCardDialog(
    track: Track,
    lyricsState: LyricsState,
    paletteColors: List<Color>,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val lines = remember(lyricsState.lines) {
        lyricsState.lines.filter { !it.isInstrumental && it.text.isNotBlank() }
    }
    val activeOriginalLine = lyricsState.lines.getOrNull(lyricsState.activeLineIndex)
    val initialIdx = remember(lines, activeOriginalLine) {
        val exact = activeOriginalLine?.let { lines.indexOf(it) } ?: -1
        if (exact in lines.indices) exact else 0
    }
    val selectedIndices = remember(track.id, lines.size) {
        mutableStateListOf<Int>().apply {
            if (lines.isNotEmpty()) {
                add(initialIdx)
                if (initialIdx + 1 in lines.indices) add(initialIdx + 1)
            }
        }
    }
    var includeTranslation by remember {
        mutableStateOf(lines.any { !it.translatedText.isNullOrBlank() })
    }
    var selectedStyle by remember { mutableStateOf(ShareGlassStyle.COVER_TINT) }
    var isExporting by remember { mutableStateOf(false) }

    val primaryColor = paletteColors.getOrElse(0) { Color(0xFF1F3B5C) }
    val secondaryColor = paletteColors.getOrElse(2) { Color(0xFF121A2B) }
    val visuals = remember(selectedStyle, primaryColor, secondaryColor) {
        resolveShareCardVisuals(selectedStyle, primaryColor, secondaryColor)
    }
    val cardTextColor = visuals.inkColor

    Dialog(onDismissRequest = { if (!isExporting) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("share_lyric_card_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
            ) {
                Text(
                    text = s.shareLyricCard,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${s.selectLyricsPrompt} • ${formatLocalized(s.selectLyricsHintFmt, selectedIndices.size)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Glass Style Selector Chips
                Text(
                    text = s.shareCardStyleTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ShareGlassStyle.entries.forEach { style ->
                        val active = style == selectedStyle
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            modifier = Modifier
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedStyle = style }
                                .testTag("share_glass_style_${style.name.lowercase()}"),
                        ) {
                            Text(
                                text = style.label(s),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Live Preview Card with Glass Frame
                val orderedSelected = selectedIndices.sorted().mapNotNull { lines.getOrNull(it) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.verticalGradient(listOf(visuals.bgTop, visuals.bgBottom)))
                        .padding(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(visuals.glassPanelFill)
                            .border(1.dp, visuals.glassBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = track.thumbnailUrl,
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(cardTextColor.copy(alpha = 0.12f)),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = cardTextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = track.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cardTextColor.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            if (orderedSelected.isEmpty()) {
                                Text(
                                    text = s.lyricsUnavailable,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cardTextColor.copy(alpha = 0.7f),
                                )
                            } else {
                                orderedSelected.forEach { line ->
                                    Text(
                                        text = line.text,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cardTextColor,
                                    )
                                    if (includeTranslation && !line.translatedText.isNullOrBlank()) {
                                        Text(
                                            text = line.translatedText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cardTextColor.copy(alpha = 0.72f),
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "OrbiTune",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = cardTextColor.copy(alpha = 0.58f),
                            )
                        }
                    }
                }

                if (lines.any { !it.translatedText.isNullOrBlank() }) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { includeTranslation = !includeTranslation }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = includeTranslation,
                            onCheckedChange = { includeTranslation = it },
                        )
                        Text(
                            text = s.includeTranslationToggle,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Line Picker List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(lines, key = { idx, item -> "pick_${idx}_${item.startMs}" }) { idx, line ->
                        val isSelected = idx in selectedIndices
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                )
                                .clickable {
                                    if (isSelected) {
                                        if (selectedIndices.size > 1) selectedIndices.remove(idx)
                                    } else if (selectedIndices.size < 4) {
                                        selectedIndices.add(idx)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isExporting,
                    ) {
                        Text(s.cancel)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (orderedSelected.isEmpty() || isExporting) return@Button
                            isExporting = true
                            scope.launch {
                                val ok = exportAndShareLyricCard(
                                    context = context,
                                    track = track,
                                    lines = orderedSelected,
                                    includeTranslation = includeTranslation,
                                    visuals = visuals,
                                    strings = s,
                                )
                                isExporting = false
                                if (ok) {
                                    onDismiss()
                                } else {
                                    onShowMessage(s.cardExportFailed)
                                }
                            }
                        },
                        enabled = orderedSelected.isNotEmpty() && !isExporting,
                        modifier = Modifier.testTag("confirm_share_lyric_card"),
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(s.generateAndShareCard)
                    }
                }
            }
        }
    }
}

private suspend fun exportAndShareLyricCard(
    context: Context,
    track: Track,
    lines: List<LyricLineUi>,
    includeTranslation: Boolean,
    visuals: ShareCardVisualSpec,
    strings: AppStrings,
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val coverBitmap = loadBitmapForCard(context, track.thumbnailUrl)
        val width = 1080
        val outerMargin = 44f
        val padding = 92f
        val inkColor = visuals.inkColor.toArgb()
        val mutedInk = ColorUtils.setAlphaComponent(inkColor, 185)

        val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val transPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        val textWidth = (width - padding * 2).toInt()
        val layouts = lines.map { line ->
            val qLayout = StaticLayout.Builder.obtain(line.text, 0, line.text.length, quotePaint, textWidth)
                .setLineSpacing(6f, 1.15f)
                .build()
            val tr = line.translatedText?.takeIf { includeTranslation && it.isNotBlank() }
            val tLayout = tr?.let {
                StaticLayout.Builder.obtain(it, 0, it.length, transPaint, textWidth)
                    .setLineSpacing(4f, 1.1f)
                    .build()
            }
            qLayout to tLayout
        }

        val lyricsContentHeight = layouts.sumOf { (q, t) ->
            q.height + (t?.height?.plus(12) ?: 0) + 32
        }
        val height = (420 + lyricsContentHeight).coerceIn(780, 1900)

        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(visuals.bgTop.toArgb(), visuals.bgBottom.toArgb()),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Inner Frosted Glass Panel + Rim
        val glassRect = RectF(
            outerMargin,
            outerMargin,
            width - outerMargin,
            height - outerMargin,
        )
        val glassFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = visuals.glassPanelFill.toArgb()
        }
        canvas.drawRoundRect(glassRect, 48f, 48f, glassFillPaint)

        val glassStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = visuals.glassBorder.toArgb()
        }
        canvas.drawRoundRect(glassRect, 48f, 48f, glassStrokePaint)

        // Header: Artwork + Title + Artist
        val artSize = 132f
        val artRect = RectF(padding, padding, padding + artSize, padding + artSize)
        if (coverBitmap != null) {
            val save = canvas.save()
            val clipPath = android.graphics.Path().apply {
                addRoundRect(artRect, 26f, 26f, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
            canvas.drawBitmap(coverBitmap, null, artRect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restoreToCount(save)
        } else {
            val phPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ColorUtils.setAlphaComponent(inkColor, 36) }
            canvas.drawRoundRect(artRect, 26f, 26f, phPaint)
        }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk
            textSize = 32f
        }
        val metaX = padding + artSize + 32f
        canvas.drawText(track.title.take(36), metaX, padding + 58f, titlePaint)
        canvas.drawText(track.artist.take(40), metaX, padding + 106f, artistPaint)

        // Lyrics Body
        var y = padding + artSize + 76f
        layouts.forEach { (qLayout, tLayout) ->
            canvas.save()
            canvas.translate(padding, y)
            qLayout.draw(canvas)
            canvas.restore()
            y += qLayout.height + 10f
            if (tLayout != null) {
                canvas.save()
                canvas.translate(padding, y)
                tLayout.draw(canvas)
                canvas.restore()
                y += tLayout.height + 24f
            } else {
                y += 18f
            }
        }

        // Footer watermark
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(inkColor, 155)
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("OrbiTune", padding, height - outerMargin - 42f, brandPaint)

        shareBitmapAsPng(
            context = context,
            bitmap = bmp,
            filePrefix = "orbitune_lyric_${System.currentTimeMillis()}",
            chooserTitle = strings.shareLyricCard,
        )
    }.getOrDefault(false)
}

suspend fun loadBitmapForCard(context: Context, url: String): Bitmap? {
    if (url.isBlank()) return null
    return runCatching {
        val loader = ImageLoader(context)
        val req = ImageRequest.Builder(context)
            .data(url)
            .allowHardware(false)
            .build()
        val res = loader.execute(req) as? SuccessResult ?: return null
        (res.drawable as? BitmapDrawable)?.bitmap
    }.getOrNull()
}

fun shareBitmapAsPng(
    context: Context,
    bitmap: Bitmap,
    filePrefix: String,
    chooserTitle: String,
): Boolean {
    return runCatching {
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "$filePrefix.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    }.getOrDefault(false)
}
