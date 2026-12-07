package app.orbitune.overlay

import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import app.orbitune.MainActivity
import app.orbitune.data.model.DynamicIslandConfig
import app.orbitune.data.model.DynamicIslandStyle
import app.orbitune.data.model.LyricsState
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.IndonesianStrings
import app.orbitune.playback.PlaybackManager
import app.orbitune.playback.PlayerUiState
import app.orbitune.ui.components.formatMillis
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

fun canDrawSystemOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

/**
 * Renders the Dynamic Island floating capsule OUTSIDE the OrbiTune app via Android WindowManager
 * whenever the user switches to other apps while music is playing.
 */
class SystemDynamicIslandController(
    private val context: Context,
    private val playbackManager: PlaybackManager,
    private val configFlow: StateFlow<DynamicIslandConfig>,
    private val foregroundFlow: StateFlow<Boolean>,
    private val stringsFlow: StateFlow<AppStrings>,
) {
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, _ ->
            removeOverlay()
        },
    )
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val imageLoader = ImageLoader(context)

    private var rootView: IslandOverlayView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var spectrumJob: Job? = null
    private var imageJob: Job? = null
    private var lastLoadedArtworkUrl: String? = null
    private var cachedBitmap: Bitmap? = null
    private var isExpanded = false

    private var latestPlayer = PlayerUiState()
    private var latestLyrics = LyricsState()
    private var latestConfig = DynamicIslandConfig()
    private var latestStrings: AppStrings = IndonesianStrings

    fun startObserving() {
        scope.launch {
            combine(
                playbackManager.playerState,
                playbackManager.lyricsState,
                configFlow,
                foregroundFlow,
                stringsFlow,
            ) { player, lyrics, config, inForeground, strings ->
                OverlaySnapshot(player, lyrics, config, inForeground, strings)
            }.collectLatest { snap ->
                latestPlayer = snap.player
                latestLyrics = snap.lyrics
                latestConfig = snap.config
                latestStrings = snap.strings

                val canOverlay = Settings.canDrawOverlays(context)
                val shouldShow = !snap.inForeground &&
                    snap.config.enabled &&
                    canOverlay &&
                    snap.player.currentTrack != null

                if (shouldShow) {
                    ensureAttached()
                    updateOverlayUi()
                } else {
                    removeOverlay()
                }
            }
        }
    }

    private fun ensureAttached() {
        val wm = windowManager ?: return
        if (rootView != null) return

        val statusBarHeight = runCatching {
            val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
            if (resId > 0) context.resources.getDimensionPixelSize(resId) else dp(28)
        }.getOrDefault(dp(28))

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = statusBarHeight + dp(6)
        }

        val view = IslandOverlayView(
            context = context,
            onToggleExpand = {
                isExpanded = !isExpanded
                updateOverlayUi()
            },
            onCollapse = {
                isExpanded = false
                updateOverlayUi()
            },
            onOpenApp = {
                isExpanded = false
                removeOverlay()
                val intent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                runCatching { context.startActivity(intent) }
            },
            onTogglePlayPause = { playbackManager.togglePlayPause() },
            onSkipPrev = { playbackManager.skipPrevious() },
            onSkipNext = { playbackManager.skipNext() },
            onSeekTo = { playbackManager.seekTo(it) },
            onDragBy = { dx, dy ->
                val curLp = layoutParams ?: return@IslandOverlayView
                curLp.x += dx
                curLp.y = (curLp.y + dy).coerceAtLeast(dp(8))
                rootView?.let { v ->
                    runCatching { wm.updateViewLayout(v, curLp) }
                }
            },
        )

        runCatching {
            wm.addView(view, lp)
            rootView = view
            layoutParams = lp
            startSpectrumCollection()
        }.onFailure {
            rootView = null
            layoutParams = null
        }
    }

    private fun startSpectrumCollection() {
        spectrumJob?.cancel()
        spectrumJob = scope.launch {
            playbackManager.spectrumProcessor.spectrumFlow.collectLatest { bands ->
                rootView?.updateSpectrum(bands)
            }
        }
    }

    private fun removeOverlay() {
        spectrumJob?.cancel()
        spectrumJob = null
        isExpanded = false
        val v = rootView ?: return
        v.stopVinylSpin()
        runCatching { windowManager?.removeViewImmediate(v) }
        rootView = null
        layoutParams = null
    }

    private fun updateOverlayUi() {
        val view = rootView ?: return
        val track = latestPlayer.currentTrack ?: return
        if (track.thumbnailUrl != lastLoadedArtworkUrl) {
            lastLoadedArtworkUrl = track.thumbnailUrl
            cachedBitmap = null
            imageJob?.cancel()
            if (track.thumbnailUrl.isNotBlank()) {
                imageJob = scope.launch(Dispatchers.IO) {
                    val bmp = runCatching {
                        val req = ImageRequest.Builder(context)
                            .data(track.thumbnailUrl)
                            .size(160, 160)
                            .allowHardware(false)
                            .build()
                        val res = imageLoader.execute(req) as? SuccessResult
                        (res?.drawable as? BitmapDrawable)?.bitmap
                    }.getOrNull()
                    if (bmp != null && track.thumbnailUrl == lastLoadedArtworkUrl) {
                        scope.launch(Dispatchers.Main.immediate) {
                            cachedBitmap = bmp
                            rootView?.setArtworkBitmap(bmp)
                        }
                    }
                }
            }
        }

        val activeLyric = latestLyrics.lines.getOrNull(latestLyrics.activeLineIndex)?.text
        view.bind(
            expanded = isExpanded,
            player = latestPlayer,
            config = latestConfig,
            strings = latestStrings,
            activeLyric = activeLyric,
            artworkBitmap = cachedBitmap,
        )
        layoutParams?.let { lp ->
            runCatching { windowManager?.updateViewLayout(view, lp) }
        }
    }

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).roundToInt()

    private data class OverlaySnapshot(
        val player: PlayerUiState,
        val lyrics: LyricsState,
        val config: DynamicIslandConfig,
        val inForeground: Boolean,
        val strings: AppStrings,
    )
}

@SuppressLint("ViewConstructor")
private class IslandOverlayView(
    context: Context,
    private val onToggleExpand: () -> Unit,
    private val onCollapse: () -> Unit,
    private val onOpenApp: () -> Unit,
    private val onTogglePlayPause: () -> Unit,
    private val onSkipPrev: () -> Unit,
    private val onSkipNext: () -> Unit,
    private val onSeekTo: (Long) -> Unit,
    private val onDragBy: (Int, Int) -> Unit,
) : FrameLayout(context) {

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density).roundToInt()

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var dragging = false
    private var userSeeking = false

    private val cardContainer: LinearLayout
    private val collapsedRow: LinearLayout
    private val collapsedVinyl: VinylDiscView
    private val collapsedTitle: TextView
    private val collapsedLyric: TextView
    private val collapsedSpectrum: IslandSpectrumView

    private val expandedCol: LinearLayout
    private val expandedVinyl: VinylDiscView
    private val expandedTitle: TextView
    private val expandedArtist: TextView
    private val openBtn: ImageButton
    private val collapseBtn: ImageButton
    private val expandedLyric: TextView
    private val expandedSpectrum: IslandSpectrumView
    private val seekBar: SeekBar
    private val posLabel: TextView
    private val durLabel: TextView
    private val prevBtn: ImageButton
    private val playPauseBtn: ImageButton
    private val nextBtn: ImageButton

    private var currentDurationMs: Long = 1L

    init {
        cardContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            elevation = dp(10f).toFloat()
        }

        // --- Collapsed capsule row ---
        collapsedRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        collapsedVinyl = VinylDiscView(context)
        val collapsedTextCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        collapsedTitle = TextView(context).apply {
            textSize = 12f
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        collapsedLyric = TextView(context).apply {
            textSize = 10f
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            visibility = View.GONE
        }
        collapsedTextCol.addView(collapsedTitle)
        collapsedTextCol.addView(collapsedLyric)

        collapsedSpectrum = IslandSpectrumView(context, barCount = 6)

        collapsedRow.addView(
            collapsedVinyl,
            LinearLayout.LayoutParams(dp(26f), dp(26f)).apply { marginEnd = dp(8f) },
        )
        collapsedRow.addView(
            collapsedTextCol,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8f)
            },
        )
        collapsedRow.addView(
            collapsedSpectrum,
            LinearLayout.LayoutParams(dp(30f), dp(16f)),
        )

        // --- Expanded column ---
        expandedCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        expandedVinyl = VinylDiscView(context)
        val headerMetaCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        expandedTitle = TextView(context).apply {
            textSize = 14f
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        expandedArtist = TextView(context).apply {
            textSize = 12f
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        headerMetaCol.addView(expandedTitle)
        headerMetaCol.addView(expandedArtist)

        openBtn = ImageButton(context).apply {
            background = null
            setImageResource(android.R.drawable.ic_menu_view)
            setOnClickListener { onOpenApp() }
        }
        collapseBtn = ImageButton(context).apply {
            background = null
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setOnClickListener { onCollapse() }
        }

        headerRow.addView(
            expandedVinyl,
            LinearLayout.LayoutParams(dp(46f), dp(46f)).apply { marginEnd = dp(10f) },
        )
        headerRow.addView(
            headerMetaCol,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        headerRow.addView(openBtn, LinearLayout.LayoutParams(dp(38f), dp(38f)))
        headerRow.addView(collapseBtn, LinearLayout.LayoutParams(dp(38f), dp(38f)))

        expandedLyric = TextView(context).apply {
            textSize = 12f
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            visibility = View.GONE
        }

        expandedSpectrum = IslandSpectrumView(context, barCount = 16)

        seekBar = SeekBar(context).apply {
            max = 1000
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        val previewPos = (progress / 1000f * currentDurationMs).toLong()
                        posLabel.text = formatMillis(previewPos)
                    }
                }

                override fun onStartTrackingTouch(sb: SeekBar?) {
                    userSeeking = true
                }

                override fun onStopTrackingTouch(sb: SeekBar?) {
                    userSeeking = false
                    val target = ((sb?.progress ?: 0) / 1000f * currentDurationMs).toLong()
                    onSeekTo(target)
                }
            })
        }

        val controlsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        posLabel = TextView(context).apply { textSize = 11f }
        durLabel = TextView(context).apply { textSize = 11f }

        val transportBox = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        prevBtn = ImageButton(context).apply {
            background = null
            setImageResource(android.R.drawable.ic_media_previous)
            setOnClickListener { onSkipPrev() }
        }
        playPauseBtn = ImageButton(context).apply {
            setImageResource(android.R.drawable.ic_media_pause)
            setOnClickListener { onTogglePlayPause() }
        }
        nextBtn = ImageButton(context).apply {
            background = null
            setImageResource(android.R.drawable.ic_media_next)
            setOnClickListener { onSkipNext() }
        }
        transportBox.addView(prevBtn, LinearLayout.LayoutParams(dp(42f), dp(42f)))
        transportBox.addView(
            playPauseBtn,
            LinearLayout.LayoutParams(dp(46f), dp(46f)).apply {
                marginStart = dp(10f)
                marginEnd = dp(10f)
            },
        )
        transportBox.addView(nextBtn, LinearLayout.LayoutParams(dp(42f), dp(42f)))

        controlsRow.addView(posLabel)
        controlsRow.addView(
            transportBox,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        controlsRow.addView(durLabel)

        expandedCol.addView(headerRow)
        expandedCol.addView(
            expandedLyric,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(8f) },
        )
        expandedCol.addView(
            expandedSpectrum,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(22f),
            ).apply { topMargin = dp(8f) },
        )
        expandedCol.addView(
            seekBar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(6f) },
        )
        expandedCol.addView(controlsRow)

        cardContainer.addView(collapsedRow)
        cardContainer.addView(expandedCol)
        addView(cardContainer)

        cardContainer.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val totalDx = event.rawX - downRawX
                    val totalDy = event.rawY - downRawY
                    if (!dragging && (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop)) {
                        dragging = true
                    }
                    if (dragging) {
                        val stepDx = (event.rawX - lastRawX).roundToInt()
                        val stepDy = (event.rawY - lastRawY).roundToInt()
                        lastRawX = event.rawX
                        lastRawY = event.rawY
                        onDragBy(stepDx, stepDy)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragging) {
                        onToggleExpand()
                    }
                    dragging = false
                    true
                }
                else -> false
            }
        }
    }

    fun setArtworkBitmap(bitmap: Bitmap?) {
        collapsedVinyl.setArtwork(bitmap)
        expandedVinyl.setArtwork(bitmap)
    }

    fun updateSpectrum(bands: List<Float>) {
        collapsedSpectrum.setLevels(bands.take(6))
        expandedSpectrum.setLevels(bands)
    }

    fun stopVinylSpin() {
        collapsedVinyl.setPlaying(false)
        expandedVinyl.setPlaying(false)
    }

    fun bind(
        expanded: Boolean,
        player: PlayerUiState,
        config: DynamicIslandConfig,
        strings: AppStrings,
        activeLyric: String?,
        artworkBitmap: Bitmap?,
    ) {
        val track = player.currentTrack ?: return
        val accent1 = config.accentColorArgb.toInt()
        val accent2 = config.accentSecondaryArgb.toInt()
        val textColor = config.fontColorArgb.toInt()

        val bgColors = when (config.style) {
            DynamicIslandStyle.IOS_CLASSIC -> intArrayOf(0xF00A0B0E.toInt(), 0xF013151B.toInt())
            DynamicIslandStyle.GRADIENT_DUO -> intArrayOf(
                ColorUtils.setAlphaComponent(accent1, 238),
                ColorUtils.setAlphaComponent(accent2, 230),
            )
            DynamicIslandStyle.LIQUID_GLASS -> intArrayOf(
                0xEC141A26.toInt(),
                ColorUtils.blendARGB(0xEC141A26.toInt(), accent1, 0.38f),
                0xEC10141E.toInt(),
            )
            DynamicIslandStyle.VINYL_NEON -> intArrayOf(
                0xF50B0E17.toInt(),
                ColorUtils.blendARGB(0xF5192338.toInt(), accent1, 0.30f),
            )
        }
        val strokeColor = when (config.style) {
            DynamicIslandStyle.VINYL_NEON -> accent1
            DynamicIslandStyle.LIQUID_GLASS -> ColorUtils.setAlphaComponent(Color.WHITE, 115)
            else -> ColorUtils.setAlphaComponent(Color.WHITE, 55)
        }

        val radius = dp(if (expanded) 28f else 24f).toFloat()
        cardContainer.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            bgColors,
        ).apply {
            cornerRadius = radius
            setStroke(dp(1f), strokeColor)
        }

        val screenWidthPx = resources.displayMetrics.widthPixels
        val baseWidth = if (expanded) 348f else 232f
        val targetWidth = dp(baseWidth * config.scale).coerceAtMost(screenWidthPx - dp(24f))
        cardContainer.layoutParams = (cardContainer.layoutParams as LayoutParams).apply {
            width = targetWidth
        }

        val padH = dp(if (expanded) 16f else 12f)
        val padV = dp(if (expanded) 14f else 8f)
        cardContainer.setPadding(padH, padV, padH, padV)

        collapsedRow.visibility = if (expanded) View.GONE else View.VISIBLE
        expandedCol.visibility = if (expanded) View.VISIBLE else View.GONE

        collapsedTitle.text = track.title
        collapsedTitle.setTextColor(textColor)
        collapsedLyric.text = activeLyric.orEmpty()
        collapsedLyric.setTextColor(accent2)
        collapsedLyric.visibility = if (config.showMiniLyrics && !activeLyric.isNullOrBlank()) View.VISIBLE else View.GONE
        collapsedVinyl.visibility = if (config.showVinylDisc) View.VISIBLE else View.GONE
        collapsedSpectrum.visibility = if (config.showSpectrum) View.VISIBLE else View.GONE
        collapsedSpectrum.setColors(accent2, accent1)

        expandedTitle.text = track.title
        expandedTitle.setTextColor(textColor)
        expandedArtist.text = track.artist
        expandedArtist.setTextColor(ColorUtils.setAlphaComponent(textColor, 200))
        expandedLyric.text = activeLyric.orEmpty()
        expandedLyric.setTextColor(accent2)
        expandedLyric.visibility = if (config.showMiniLyrics && !activeLyric.isNullOrBlank()) View.VISIBLE else View.GONE
        expandedVinyl.visibility = if (config.showVinylDisc) View.VISIBLE else View.GONE
        expandedSpectrum.visibility = if (config.showSpectrum) View.VISIBLE else View.GONE
        expandedSpectrum.setColors(accent2, accent1)

        collapsedVinyl.setArtwork(artworkBitmap)
        expandedVinyl.setArtwork(artworkBitmap)
        collapsedVinyl.setPlaying(!expanded && config.showVinylDisc && player.isPlaying)
        expandedVinyl.setPlaying(expanded && config.showVinylDisc && player.isPlaying)

        openBtn.setColorFilter(textColor)
        openBtn.contentDescription = strings.diOpenPlayerCd
        collapseBtn.setColorFilter(ColorUtils.setAlphaComponent(textColor, 190))
        collapseBtn.contentDescription = strings.close
        prevBtn.setColorFilter(textColor)
        prevBtn.contentDescription = strings.previous
        nextBtn.setColorFilter(textColor)
        nextBtn.contentDescription = strings.next
        playPauseBtn.setColorFilter(textColor)
        playPauseBtn.contentDescription = if (player.isPlaying) strings.pause else strings.play
        playPauseBtn.setImageResource(
            if (player.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
        )
        playPauseBtn.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(ColorUtils.setAlphaComponent(accent1, 95))
        }

        currentDurationMs = player.durationMs.coerceAtLeast(1L)
        val pos = player.positionMs.coerceIn(0L, currentDurationMs)
        posLabel.text = formatMillis(pos)
        posLabel.setTextColor(ColorUtils.setAlphaComponent(textColor, 185))
        durLabel.text = formatMillis(currentDurationMs)
        durLabel.setTextColor(ColorUtils.setAlphaComponent(textColor, 185))
        if (!userSeeking) {
            seekBar.progress = ((pos.toFloat() / currentDurationMs.toFloat()) * 1000f).roundToInt().coerceIn(0, 1000)
        }
        seekBar.thumb?.setTint(accent2)
        seekBar.progressDrawable?.setTint(accent2)
    }
}

private class VinylDiscView(context: Context) : FrameLayout(context) {
    private val imageView: ImageView
    private val centerHole: View
    private var spinAnimator: ObjectAnimator? = null
    private var spinning = false

    init {
        val stroke = (1.5f * resources.displayMetrics.density).roundToInt().coerceAtLeast(1)
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFF121318.toInt())
            setStroke(stroke, ColorUtils.setAlphaComponent(Color.WHITE, 90))
        }
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }

        imageView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(android.R.drawable.ic_media_play)
            setColorFilter(Color.WHITE)
        }
        centerHole = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF0A0B0E.toInt())
                setStroke(1, ColorUtils.setAlphaComponent(Color.WHITE, 160))
            }
        }
        addView(imageView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val holeSize = (7f * resources.displayMetrics.density).roundToInt().coerceAtLeast(6)
        addView(
            centerHole,
            LayoutParams(holeSize, holeSize).apply { gravity = Gravity.CENTER },
        )
    }

    fun setArtwork(bitmap: Bitmap?) {
        if (bitmap != null) {
            imageView.clearColorFilter()
            imageView.setImageBitmap(bitmap)
        } else {
            imageView.setImageResource(android.R.drawable.ic_media_play)
            imageView.setColorFilter(Color.WHITE)
        }
    }

    fun setPlaying(playing: Boolean) {
        if (playing == spinning) return
        spinning = playing
        if (playing) {
            val anim = spinAnimator ?: ObjectAnimator.ofFloat(this, ROTATION, rotation, rotation + 360f).apply {
                duration = 8000L
                repeatCount = ObjectAnimator.INFINITE
                interpolator = LinearInterpolator()
            }.also { spinAnimator = it }
            anim.start()
        } else {
            spinAnimator?.cancel()
            spinAnimator = null
        }
    }
}

private class IslandSpectrumView(
    context: Context,
    private val barCount: Int,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var levels: List<Float> = List(barCount) { 0.1f }
    private var primaryColor = 0xFF9AC5FF.toInt()
    private var secondaryColor = 0xFF5A9DF8.toInt()

    fun setLevels(newLevels: List<Float>) {
        levels = if (newLevels.isEmpty()) List(barCount) { 0.1f } else newLevels.take(barCount)
        invalidate()
    }

    fun setColors(primary: Int, secondary: Int) {
        primaryColor = primary
        secondaryColor = secondary
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val count = levels.size.coerceAtLeast(1)
        val totalW = width.toFloat()
        val totalH = height.toFloat()
        if (totalW <= 0f || totalH <= 0f) return
        val gap = (totalW / count) * 0.32f
        val barW = ((totalW - gap * (count - 1)) / count).coerceAtLeast(2f)

        levels.forEachIndexed { idx, raw ->
            val level = raw.coerceIn(0.12f, 1.0f)
            val barH = totalH * level
            val x = idx * (barW + gap)
            val y = (totalH - barH) / 2f
            paint.color = ColorUtils.blendARGB(primaryColor, secondaryColor, idx / count.toFloat())
            canvas.drawRoundRect(x, y, x + barW, y + barH, barW / 2f, barW / 2f, paint)
        }
    }
}
