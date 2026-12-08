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
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.provider.Settings
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.transition.ChangeBounds
import android.transition.Fade
import android.transition.TransitionManager
import android.transition.TransitionSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import app.orbitune.MainActivity
import app.orbitune.R
import app.orbitune.data.model.DynamicIslandConfig
import app.orbitune.data.model.DynamicIslandStyle
import app.orbitune.data.model.LyricLineUi
import app.orbitune.data.model.LyricsState
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.IndonesianStrings
import app.orbitune.playback.PlaybackManager
import app.orbitune.playback.PlayerUiState
import app.orbitune.ui.components.formatMillis
import app.orbitune.ui.components.formatRemainingMillis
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
 *
 * Visual layout follows the minimalist iOS Dynamic Island design:
 * - Collapsed pill: rounded-square artwork on left + crisp spectrum bars on right
 * - Expanded card: artwork + title/artist + spectrum header, timestamped capsule seekbar,
 *   centered transport controls + bottom-right Lyrics toggle button
 * - Lyrics mode (when user taps Lyrics icon): hides timestamps and reveals 1-line synced lyrics
 *   with progressive white/muted-gray highlighting above the seekbar.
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
    private var showLyricsInIsland = false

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

                if (!snap.config.showMiniLyrics) {
                    showLyricsInIsland = false
                }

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
                if (!isExpanded) {
                    showLyricsInIsland = false
                }
                updateOverlayUi()
            },
            onToggleLyrics = {
                if (latestConfig.showMiniLyrics) {
                    showLyricsInIsland = !showLyricsInIsland
                    updateOverlayUi()
                }
            },
            onOpenApp = {
                isExpanded = false
                showLyricsInIsland = false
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
        showLyricsInIsland = false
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

        view.bind(
            expanded = isExpanded,
            lyricsOpen = showLyricsInIsland && latestConfig.showMiniLyrics,
            player = latestPlayer,
            lyrics = latestLyrics,
            config = latestConfig,
            strings = latestStrings,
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
    private val onToggleLyrics: () -> Unit,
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

    private var lastBoundExpanded: Boolean? = null
    private var lastBoundLyricsOpen: Boolean? = null

    private val cardContainer: LinearLayout
    private val collapsedRow: LinearLayout
    private val collapsedArtwork: IslandArtworkView
    private val collapsedSpacer: View
    private val collapsedSpectrum: IslandSpectrumView

    private val expandedCol: LinearLayout
    private val expandedArtwork: IslandArtworkView
    private val expandedTitle: TextView
    private val expandedArtist: TextView
    private val expandedSpectrum: IslandSpectrumView

    private val expandedLyric: TextView
    private val progressRow: LinearLayout
    private val posLabel: TextView
    private val seekBar: SeekBar
    private val remLabel: TextView
    private val lyricSeekContainer: FrameLayout

    private val prevBtn: ImageButton
    private val playPauseBtn: ImageButton
    private val nextBtn: ImageButton
    private val lyricsToggleBtn: ImageButton

    private var currentDurationMs: Long = 1L

    init {
        cardContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            elevation = dp(12f).toFloat()
        }

        // --- Collapsed Pill (Ref Image 4: Rounded-square artwork left + spacer + spectrum bars right) ---
        collapsedRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        collapsedArtwork = IslandArtworkView(context, cornerDp = 9f)
        collapsedSpacer = View(context)
        collapsedSpectrum = IslandSpectrumView(context, barCount = 5)

        collapsedRow.addView(
            collapsedArtwork,
            LinearLayout.LayoutParams(dp(28f), dp(28f)),
        )
        collapsedRow.addView(
            collapsedSpacer,
            LinearLayout.LayoutParams(0, dp(1f), 1f),
        )
        collapsedRow.addView(
            collapsedSpectrum,
            LinearLayout.LayoutParams(dp(28f), dp(16f)),
        )

        // --- Expanded Card (Ref Images 3 & 5) ---
        expandedCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        expandedArtwork = IslandArtworkView(context, cornerDp = 12f).apply {
            setOnClickListener { onOpenApp() }
        }
        val headerMetaCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setOnClickListener { onOpenApp() }
        }
        expandedTitle = TextView(context).apply {
            textSize = 15f
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        expandedArtist = TextView(context).apply {
            textSize = 13f
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        headerMetaCol.addView(expandedTitle)
        headerMetaCol.addView(expandedArtist)

        expandedSpectrum = IslandSpectrumView(context, barCount = 5)

        headerRow.addView(
            expandedArtwork,
            LinearLayout.LayoutParams(dp(48f), dp(48f)).apply { marginEnd = dp(12f) },
        )
        headerRow.addView(
            headerMetaCol,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(10f)
            },
        )
        headerRow.addView(
            expandedSpectrum,
            LinearLayout.LayoutParams(dp(30f), dp(20f)),
        )

        // Lyric Line shown ONLY when user taps bottom-right lyrics icon (Ref Image 5)
        expandedLyric = TextView(context).apply {
            textSize = 13.5f
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            visibility = View.GONE
        }

        // Sleek capsule SeekBar
        seekBar = SeekBar(context).apply {
            max = 1000
            splitTrack = false
            setPadding(dp(2f), 0, dp(2f), 0)
            thumb = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setSize(dp(8f), dp(8f))
                setColor(Color.TRANSPARENT)
            }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        val previewPos = (progress / 1000f * currentDurationMs).toLong()
                        posLabel.text = formatMillis(previewPos)
                        remLabel.text = formatRemainingMillis(previewPos, currentDurationMs)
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

        // Default Progress Row: elapsed | seekBar | -remaining (Ref Image 3)
        progressRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        posLabel = TextView(context).apply {
            textSize = 11.5f
            setTypeface(typeface, android.graphics.Typeface.NORMAL)
        }
        remLabel = TextView(context).apply {
            textSize = 11.5f
            setTypeface(typeface, android.graphics.Typeface.NORMAL)
        }
        lyricSeekContainer = FrameLayout(context)
        lyricSeekContainer.addView(
            seekBar,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(16f),
                Gravity.CENTER_VERTICAL,
            ),
        )

        progressRow.addView(posLabel, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginEnd = dp(10f)
        })
        progressRow.addView(
            lyricSeekContainer,
            LinearLayout.LayoutParams(0, dp(18f), 1f),
        )
        progressRow.addView(remLabel, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginStart = dp(10f)
        })

        // Bottom Controls Row: [spacer 40dp] [Prev | PlayPause | Next] [Lyrics Toggle 40dp] (Ref Images 3 & 5)
        val controlsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val leftBalanceSpacer = View(context)

        val transportBox = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        prevBtn = ImageButton(context).apply {
            background = null
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setImageResource(R.drawable.ic_island_prev)
            setOnClickListener { onSkipPrev() }
        }
        playPauseBtn = ImageButton(context).apply {
            background = null
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setImageResource(R.drawable.ic_island_pause)
            setOnClickListener { onTogglePlayPause() }
        }
        nextBtn = ImageButton(context).apply {
            background = null
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setImageResource(R.drawable.ic_island_next)
            setOnClickListener { onSkipNext() }
        }
        transportBox.addView(prevBtn, LinearLayout.LayoutParams(dp(42f), dp(42f)))
        transportBox.addView(
            playPauseBtn,
            LinearLayout.LayoutParams(dp(48f), dp(48f)).apply {
                marginStart = dp(16f)
                marginEnd = dp(16f)
            },
        )
        transportBox.addView(nextBtn, LinearLayout.LayoutParams(dp(42f), dp(42f)))

        lyricsToggleBtn = ImageButton(context).apply {
            background = null
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setImageResource(R.drawable.ic_island_lyrics)
            setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
            setOnClickListener { onToggleLyrics() }
        }

        controlsRow.addView(leftBalanceSpacer, LinearLayout.LayoutParams(dp(40f), dp(40f)))
        controlsRow.addView(
            transportBox,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        controlsRow.addView(lyricsToggleBtn, LinearLayout.LayoutParams(dp(40f), dp(40f)))

        expandedCol.addView(headerRow)
        expandedCol.addView(
            expandedLyric,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(12f) },
        )
        expandedCol.addView(
            progressRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(12f) },
        )
        expandedCol.addView(
            controlsRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(8f) },
        )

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
        collapsedArtwork.setArtwork(bitmap)
        expandedArtwork.setArtwork(bitmap)
    }

    fun updateSpectrum(bands: List<Float>) {
        collapsedSpectrum.setLevels(bands.take(5))
        expandedSpectrum.setLevels(bands.take(5))
    }

    fun stopVinylSpin() {
        collapsedArtwork.setPlaying(false, false)
        expandedArtwork.setPlaying(false, false)
    }

    fun bind(
        expanded: Boolean,
        lyricsOpen: Boolean,
        player: PlayerUiState,
        lyrics: LyricsState,
        config: DynamicIslandConfig,
        strings: AppStrings,
        artworkBitmap: Bitmap?,
    ) {
        val track = player.currentTrack ?: return
        val structuralChange =
            lastBoundExpanded != null &&
                (lastBoundExpanded != expanded || lastBoundLyricsOpen != lyricsOpen)

        if (structuralChange) {
            val transition = TransitionSet().apply {
                ordering = TransitionSet.ORDERING_TOGETHER
                addTransition(ChangeBounds().setDuration(240))
                addTransition(Fade().setDuration(180))
                interpolator = DecelerateInterpolator(1.4f)
            }
            TransitionManager.beginDelayedTransition(cardContainer, transition)
        }
        lastBoundExpanded = expanded
        lastBoundLyricsOpen = lyricsOpen

        val accent1 = config.accentColorArgb.toInt()
        val accent2 = config.accentSecondaryArgb.toInt()
        val textColor = config.fontColorArgb.toInt()

        val bgColors = when (config.style) {
            DynamicIslandStyle.IOS_CLASSIC -> intArrayOf(0xF8060709.toInt(), 0xF80B0C10.toInt())
            DynamicIslandStyle.GRADIENT_DUO -> intArrayOf(
                ColorUtils.setAlphaComponent(accent1, 240),
                ColorUtils.setAlphaComponent(accent2, 232),
            )
            DynamicIslandStyle.LIQUID_GLASS -> intArrayOf(
                0xF20B0D12.toInt(),
                ColorUtils.blendARGB(0xF20B0D12.toInt(), accent1, 0.24f),
                0xF207090D.toInt(),
            )
            DynamicIslandStyle.VINYL_NEON -> intArrayOf(
                0xF7080A10.toInt(),
                ColorUtils.blendARGB(0xF7131B2C.toInt(), accent1, 0.28f),
            )
        }
        val strokeColor = when (config.style) {
            DynamicIslandStyle.VINYL_NEON -> accent1
            DynamicIslandStyle.LIQUID_GLASS -> ColorUtils.setAlphaComponent(Color.WHITE, 64)
            else -> ColorUtils.setAlphaComponent(Color.WHITE, 36)
        }

        val radius = dp(if (expanded) 28f else 22f).toFloat()
        cardContainer.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            bgColors,
        ).apply {
            cornerRadius = radius
            setStroke(dp(1f), strokeColor)
        }

        val screenWidthPx = resources.displayMetrics.widthPixels
        val baseWidth = if (expanded) 348f else 208f
        val targetWidth = dp(baseWidth * config.scale).coerceAtMost(screenWidthPx - dp(20f))
        cardContainer.layoutParams = (cardContainer.layoutParams as LayoutParams).apply {
            width = targetWidth
        }

        val padH = dp(if (expanded) 18f else 10f)
        val padV = dp(if (expanded) 16f else 8f)
        cardContainer.setPadding(padH, padV, padH, padV)

        collapsedRow.visibility = if (expanded) View.GONE else View.VISIBLE
        expandedCol.visibility = if (expanded) View.VISIBLE else View.GONE

        val isVinylMode = config.style == DynamicIslandStyle.VINYL_NEON && config.showVinylDisc
        collapsedArtwork.setMode(vinylMode = isVinylMode)
        expandedArtwork.setMode(vinylMode = isVinylMode)
        collapsedArtwork.visibility = if (config.showVinylDisc) View.VISIBLE else View.INVISIBLE
        expandedArtwork.visibility = if (config.showVinylDisc) View.VISIBLE else View.GONE
        collapsedArtwork.setArtwork(artworkBitmap)
        expandedArtwork.setArtwork(artworkBitmap)
        collapsedArtwork.setPlaying(!expanded && isVinylMode && player.isPlaying, isVinylMode)
        expandedArtwork.setPlaying(expanded && isVinylMode && player.isPlaying, isVinylMode)

        collapsedSpectrum.visibility = if (config.showSpectrum) View.VISIBLE else View.INVISIBLE
        collapsedSpectrum.setColors(accent2, accent1)

        expandedTitle.text = track.title
        expandedTitle.setTextColor(textColor)
        expandedArtist.text = track.artist
        expandedArtist.setTextColor(ColorUtils.setAlphaComponent(textColor, 172))
        expandedSpectrum.visibility = if (config.showSpectrum) View.VISIBLE else View.INVISIBLE
        expandedSpectrum.setColors(accent2, accent1)

        // SeekBar capsule look
        val trackBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(3f).toFloat()
            setColor(ColorUtils.setAlphaComponent(textColor, 55))
        }
        val trackProgressFill = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(3f).toFloat()
            setColor(if (config.style == DynamicIslandStyle.IOS_CLASSIC) textColor else accent2)
        }
        seekBar.progressDrawable = LayerDrawable(
            arrayOf(
                trackBg,
                ClipDrawable(trackProgressFill, Gravity.START, ClipDrawable.HORIZONTAL),
            ),
        ).apply {
            setId(0, android.R.id.background)
            setId(1, android.R.id.progress)
        }

        currentDurationMs = player.durationMs.coerceAtLeast(1L)
        val pos = player.positionMs.coerceIn(0L, currentDurationMs)
        posLabel.text = formatMillis(pos)
        posLabel.setTextColor(ColorUtils.setAlphaComponent(textColor, 165))
        remLabel.text = formatRemainingMillis(pos, currentDurationMs)
        remLabel.setTextColor(ColorUtils.setAlphaComponent(textColor, 165))
        if (!userSeeking) {
            seekBar.progress = ((pos.toFloat() / currentDurationMs.toFloat()) * 1000f).roundToInt().coerceIn(0, 1000)
        }

        // Toggle between Default Timestamps (Ref Image 3) vs Progressive Synced Lyric (Ref Image 5)
        if (lyricsOpen && expanded) {
            posLabel.visibility = View.GONE
            remLabel.visibility = View.GONE
            expandedLyric.visibility = View.VISIBLE
            expandedLyric.text = buildProgressiveLyricSpannable(
                lyrics = lyrics,
                positionMs = pos,
                litColor = textColor,
                mutedColor = ColorUtils.setAlphaComponent(textColor, 95),
                fallbackText = lyrics.plainFallback?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() }
                    ?: strings.lyricsUnavailable,
            )
            (progressRow.layoutParams as LinearLayout.LayoutParams).topMargin = dp(8f)
        } else {
            posLabel.visibility = View.VISIBLE
            remLabel.visibility = View.VISIBLE
            expandedLyric.visibility = View.GONE
            (progressRow.layoutParams as LinearLayout.LayoutParams).topMargin = dp(12f)
        }

        prevBtn.setColorFilter(textColor)
        prevBtn.contentDescription = strings.previous
        nextBtn.setColorFilter(textColor)
        nextBtn.contentDescription = strings.next
        playPauseBtn.setColorFilter(textColor)
        playPauseBtn.contentDescription = if (player.isPlaying) strings.pause else strings.play
        playPauseBtn.setImageResource(
            if (player.isPlaying) R.drawable.ic_island_pause else R.drawable.ic_island_play,
        )

        lyricsToggleBtn.visibility = if (config.showMiniLyrics) View.VISIBLE else View.INVISIBLE
        lyricsToggleBtn.contentDescription = strings.lyricsLabel
        lyricsToggleBtn.setColorFilter(
            if (lyricsOpen) textColor else ColorUtils.setAlphaComponent(textColor, 145),
        )
    }

    private fun buildProgressiveLyricSpannable(
        lyrics: LyricsState,
        positionMs: Long,
        litColor: Int,
        mutedColor: Int,
        fallbackText: String,
    ): CharSequence {
        val activeIdx = lyrics.activeLineIndex
        val line: LyricLineUi = lyrics.lines.getOrNull(activeIdx)
            ?: lyrics.lines.firstOrNull()
            ?: return SpannableString(fallbackText).apply {
                setSpan(ForegroundColorSpan(mutedColor), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

        if (activeIdx < 0) {
            return SpannableString(line.text).apply {
                setSpan(ForegroundColorSpan(mutedColor), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }

        if (line.words.isNotEmpty()) {
            val full = buildString {
                line.words.forEach { append(it.text) }
            }
            val span = SpannableString(full)
            var cursor = 0
            line.words.forEachIndexed { wIdx, word ->
                val end = (cursor + word.text.length).coerceAtMost(full.length)
                val color = if (wIdx <= lyrics.activeWordIndex) litColor else mutedColor
                span.setSpan(ForegroundColorSpan(color), cursor, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                cursor = end
            }
            return span
        }

        val text = line.text
        if (text.isEmpty()) return ""
        val nextStartMs = lyrics.lines.getOrNull(activeIdx + 1)?.startMs ?: (line.startMs + 4200L)
        val lineDuration = (nextStartMs - line.startMs).coerceIn(800L, 9000L)
        val frac = ((positionMs - line.startMs).toFloat() / lineDuration.toFloat()).coerceIn(0.08f, 1.0f)
        val litCharCount = (text.length * frac).roundToInt().coerceIn(0, text.length)
        return SpannableString(text).apply {
            if (litCharCount > 0) {
                setSpan(ForegroundColorSpan(litColor), 0, litCharCount, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (litCharCount < text.length) {
                setSpan(ForegroundColorSpan(mutedColor), litCharCount, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }
}

private class IslandArtworkView(
    context: Context,
    private val cornerDp: Float,
) : FrameLayout(context) {
    private val imageView: ImageView
    private val centerHole: View
    private var spinAnimator: ObjectAnimator? = null
    private var spinning = false
    private var isVinylMode = false

    init {
        setMode(vinylMode = false)
        imageView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(R.drawable.ic_island_play)
            setColorFilter(Color.WHITE)
        }
        centerHole = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF0A0B0E.toInt())
                setStroke(1, ColorUtils.setAlphaComponent(Color.WHITE, 160))
            }
            visibility = View.GONE
        }
        addView(imageView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val holeSize = (7f * resources.displayMetrics.density).roundToInt().coerceAtLeast(6)
        addView(
            centerHole,
            LayoutParams(holeSize, holeSize).apply { gravity = Gravity.CENTER },
        )
    }

    fun setMode(vinylMode: Boolean) {
        if (vinylMode == isVinylMode && outlineProvider != null) return
        isVinylMode = vinylMode
        clipToOutline = true
        val radiusPx = cornerDp * resources.displayMetrics.density
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                if (vinylMode) {
                    outline.setOval(0, 0, view.width, view.height)
                } else {
                    outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
                }
            }
        }
        background = GradientDrawable().apply {
            shape = if (vinylMode) GradientDrawable.OVAL else GradientDrawable.RECTANGLE
            if (!vinylMode) this.cornerRadius = radiusPx
            setColor(0xFF1A1C22.toInt())
        }
        centerHole.visibility = if (vinylMode) View.VISIBLE else View.GONE
        if (!vinylMode) {
            rotation = 0f
        }
        invalidateOutline()
    }

    fun setArtwork(bitmap: Bitmap?) {
        if (bitmap != null) {
            imageView.clearColorFilter()
            imageView.setImageBitmap(bitmap)
        } else {
            imageView.setImageResource(R.drawable.ic_island_play)
            imageView.setColorFilter(Color.WHITE)
        }
    }

    fun setPlaying(playing: Boolean, vinylMode: Boolean) {
        val shouldSpin = playing && vinylMode
        if (shouldSpin == spinning) return
        spinning = shouldSpin
        if (shouldSpin) {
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
    private var levels: List<Float> = List(barCount) { 0.25f }
    private var primaryColor = 0xFFD9C7BD.toInt()
    private var secondaryColor = 0xFFA38F85.toInt()

    fun setLevels(newLevels: List<Float>) {
        levels = if (newLevels.isEmpty()) List(barCount) { 0.25f } else newLevels.take(barCount)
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
        val gap = (totalW / count) * 0.36f
        val barW = ((totalW - gap * (count - 1)) / count).coerceAtLeast(2.2f)

        levels.forEachIndexed { idx, raw ->
            val level = raw.coerceIn(0.18f, 1.0f)
            val barH = totalH * level
            val x = idx * (barW + gap)
            val y = (totalH - barH) / 2f
            paint.color = ColorUtils.blendARGB(primaryColor, secondaryColor, idx / count.toFloat())
            canvas.drawRoundRect(x, y, x + barW, y + barH, barW / 2f, barW / 2f, paint)
        }
    }
}
