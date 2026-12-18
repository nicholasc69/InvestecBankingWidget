package com.example.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass

/**
 * Logical width tiers calibrated to Android WindowSizeClass breakpoints and the
 * Samsung Galaxy Z Fold 8 displays:
 * - [COMPACT_COVER]: 5.5" Cover Screen portrait (~416-475dp width, < 600dp)
 * - [MEDIUM_UNFOLDED]: 7.6" Main Inner Screen portrait (~704dp width, 600..839dp) & Cover landscape
 * - [EXPANDED_UNFOLDED]: 7.6" Main Inner Screen landscape (~932dp width, >= 840dp) & DeX
 */
enum class FoldableLayoutMode {
    COMPACT_COVER,
    MEDIUM_UNFOLDED,
    EXPANDED_UNFOLDED
}

/**
 * Physical hinge posture of the Galaxy Z Fold 8.
 */
@Immutable
sealed interface FoldPosture {
    /** Fully folded (Cover Screen) or fully flat unfolded (Main Inner Screen). */
    data object Flat : FoldPosture

    /** Half-opened vertically like a book; hinge divides left and right regions. */
    data class BookMode(
        val hingeWidthDp: Dp = 0.dp,
        val hingeLeftFraction: Float = 0.5f
    ) : FoldPosture

    /** Half-opened horizontally on a surface (Samsung Flex Mode); hinge divides top and bottom. */
    data class TabletopMode(
        val hingeHeightDp: Dp = 0.dp,
        val hingeTopFraction: Float = 0.5f
    ) : FoldPosture
}

/**
 * Unified adaptive window state driving layouts across Cover Screen, Main Inner Screen,
 * Book Mode, and Flex/Tabletop Mode on the Samsung Galaxy Z Fold 8.
 */
@Immutable
data class FoldableWindowState(
    val layoutMode: FoldableLayoutMode,
    val posture: FoldPosture,
    val isCompactHeight: Boolean,
    val windowWidthDp: Dp,
    val windowHeightDp: Dp
) {
    /** True when operating on a narrow single-pane surface such as the 5.5" Cover Screen. */
    val isCoverCompact: Boolean
        get() = layoutMode == FoldableLayoutMode.COMPACT_COVER && posture !is FoldPosture.BookMode

    /**
     * True when the window has enough horizontal real estate (or a vertical book-mode fold)
     * for side-by-side two-pane / Bento layouts, provided height isn't ultra-cramped Cover landscape.
     */
    val isDualPaneCapable: Boolean
        get() = (layoutMode != FoldableLayoutMode.COMPACT_COVER && !isCompactHeight) ||
            posture is FoldPosture.BookMode

    /** True when unfolded in landscape or desktop/DeX width (>= 840dp). */
    val isExpandedUnfolded: Boolean
        get() = layoutMode == FoldableLayoutMode.EXPANDED_UNFOLDED

    /** True when half-folded horizontally in Samsung Flex / Tabletop posture. */
    val isTabletop: Boolean
        get() = posture is FoldPosture.TabletopMode

    /** True when the left NavigationRail should be used instead of a bottom NavigationBar. */
    val shouldUseNavigationRail: Boolean
        get() = layoutMode != FoldableLayoutMode.COMPACT_COVER || posture != FoldPosture.Flat

    /** Outer horizontal screen gutter tailored to Cover vs Main displays. */
    val horizontalPadding: Dp
        get() = when (layoutMode) {
            FoldableLayoutMode.COMPACT_COVER -> 12.dp
            FoldableLayoutMode.MEDIUM_UNFOLDED -> 20.dp
            FoldableLayoutMode.EXPANDED_UNFOLDED -> 24.dp
        }

    /** Spacing between side-by-side panes, respecting any physical vertical hinge width. */
    val paneSpacing: Dp
        get() = when (val currentPosture = posture) {
            is FoldPosture.BookMode -> maxOf(currentPosture.hingeWidthDp, 16.dp)
            else -> if (layoutMode == FoldableLayoutMode.EXPANDED_UNFOLDED) 20.dp else 16.dp
        }
}

/**
 * Optional override CompositionLocal so [com.example.MainActivity] can compute once at the root
 * and UI tests can inject deterministic Cover, Unfolded, BookMode, or TabletopMode states.
 */
val LocalFoldableWindowState = compositionLocalOf<FoldableWindowState?> { null }

/**
 * Returns the active [FoldableWindowState], reading from [LocalFoldableWindowState] when provided
 * or computing dynamically from [currentWindowAdaptiveInfoV2] otherwise.
 */
@Composable
fun currentFoldableWindowState(): FoldableWindowState {
    LocalFoldableWindowState.current?.let { return it }
    return rememberFoldableWindowState()
}

/**
 * Observes live [WindowAdaptiveInfo] and window container metrics to produce [FoldableWindowState].
 */
@Composable
fun rememberFoldableWindowState(): FoldableWindowState {
    val adaptiveInfo = currentWindowAdaptiveInfoV2()
    val containerSize = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current.density

    return remember(adaptiveInfo, containerSize, density) {
        computeFoldableWindowState(
            adaptiveInfo = adaptiveInfo,
            containerWidthPx = containerSize.width,
            containerHeightPx = containerSize.height,
            density = density
        )
    }
}

/**
 * Computes [FoldableWindowState] from Jetpack [WindowAdaptiveInfo] and pixel container bounds.
 */
fun computeFoldableWindowState(
    adaptiveInfo: WindowAdaptiveInfo,
    containerWidthPx: Int,
    containerHeightPx: Int,
    density: Float
): FoldableWindowState {
    val safeDensity = density.coerceAtLeast(1f)
    val sizeClass = adaptiveInfo.windowSizeClass

    val fallbackWidthDp = when {
        sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) -> 932f
        sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) -> 704f
        else -> 450f
    }
    val fallbackHeightDp = when {
        sizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_EXPANDED_LOWER_BOUND) -> 932f
        sizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND) -> 704f
        else -> 450f
    }

    val widthDp = if (containerWidthPx > 0) containerWidthPx / safeDensity else fallbackWidthDp
    val heightDp = if (containerHeightPx > 0) containerHeightPx / safeDensity else fallbackHeightDp

    val layoutMode = when {
        sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) ->
            FoldableLayoutMode.EXPANDED_UNFOLDED
        sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) ->
            FoldableLayoutMode.MEDIUM_UNFOLDED
        else -> FoldableLayoutMode.COMPACT_COVER
    }
    val isCompactHeight = !sizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)

    val windowPosture = adaptiveInfo.windowPosture
    val verticalHinge = windowPosture.hingeList.firstOrNull { hinge ->
        !hinge.isFlat && hinge.isVertical && (hinge.isSeparating || hinge.isOccluding)
    }
    val horizontalHinge = windowPosture.hingeList.firstOrNull { hinge ->
        !hinge.isFlat && !hinge.isVertical && (hinge.isSeparating || hinge.isOccluding)
    }

    val posture: FoldPosture = when {
        windowPosture.isTabletop || horizontalHinge != null -> {
            val hingeHeightDp = ((horizontalHinge?.bounds?.height ?: 0f) / safeDensity).dp
            val topFraction = if (containerHeightPx > 0 && horizontalHinge != null) {
                (horizontalHinge.bounds.top / containerHeightPx.toFloat()).coerceIn(0.28f, 0.72f)
            } else {
                0.5f
            }
            FoldPosture.TabletopMode(
                hingeHeightDp = hingeHeightDp,
                hingeTopFraction = topFraction
            )
        }
        verticalHinge != null -> {
            val hingeWidthDp = (verticalHinge.bounds.width / safeDensity).dp
            val leftFraction = if (containerWidthPx > 0) {
                (verticalHinge.bounds.left / containerWidthPx.toFloat()).coerceIn(0.28f, 0.72f)
            } else {
                0.5f
            }
            FoldPosture.BookMode(
                hingeWidthDp = hingeWidthDp,
                hingeLeftFraction = leftFraction
            )
        }
        else -> FoldPosture.Flat
    }

    return FoldableWindowState(
        layoutMode = layoutMode,
        posture = posture,
        isCompactHeight = isCompactHeight,
        windowWidthDp = widthDp.dp,
        windowHeightDp = heightDp.dp
    )
}

/**
 * Pure deterministic factory for unit tests and Compose previews simulating Galaxy Z Fold 8 states.
 */
fun computeFoldableWindowState(
    widthDp: Float,
    heightDp: Float,
    isTabletop: Boolean = false,
    verticalHingeWidthDp: Float? = null,
    verticalHingeLeftFraction: Float = 0.5f,
    horizontalHingeHeightDp: Float? = null,
    horizontalHingeTopFraction: Float = 0.5f
): FoldableWindowState {
    val layoutMode = when {
        widthDp >= WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND -> FoldableLayoutMode.EXPANDED_UNFOLDED
        widthDp >= WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND -> FoldableLayoutMode.MEDIUM_UNFOLDED
        else -> FoldableLayoutMode.COMPACT_COVER
    }
    val isCompactHeight = heightDp < WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND

    val posture: FoldPosture = when {
        isTabletop || horizontalHingeHeightDp != null -> FoldPosture.TabletopMode(
            hingeHeightDp = (horizontalHingeHeightDp ?: 0f).dp,
            hingeTopFraction = horizontalHingeTopFraction.coerceIn(0.28f, 0.72f)
        )
        verticalHingeWidthDp != null -> FoldPosture.BookMode(
            hingeWidthDp = verticalHingeWidthDp.dp,
            hingeLeftFraction = verticalHingeLeftFraction.coerceIn(0.28f, 0.72f)
        )
        else -> FoldPosture.Flat
    }

    return FoldableWindowState(
        layoutMode = layoutMode,
        posture = posture,
        isCompactHeight = isCompactHeight,
        windowWidthDp = widthDp.dp,
        windowHeightDp = heightDp.dp
    )
}

/**
 * Full-height two-pane layout for the Galaxy Z Fold 8 Main Inner Screen and Book Mode.
 * Automatically aligns pane weights and center gutter to avoid any physical vertical hinge.
 */
@Composable
fun HingeAwareTwoPane(
    state: FoldableWindowState,
    modifier: Modifier = Modifier,
    defaultStartWeight: Float = 0.45f,
    startPane: @Composable () -> Unit,
    endPane: @Composable () -> Unit
) {
    val startWeight = when (val posture = state.posture) {
        is FoldPosture.BookMode -> posture.hingeLeftFraction.coerceIn(0.3f, 0.7f)
        else -> defaultStartWeight.coerceIn(0.25f, 0.75f)
    }
    val endWeight = (1f - startWeight).coerceAtLeast(0.25f)
    val gutter = state.paneSpacing

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .weight(startWeight)
                .fillMaxHeight()
        ) {
            startPane()
        }
        Spacer(modifier = Modifier.width(gutter))
        Box(
            modifier = Modifier
                .weight(endWeight)
                .fillMaxHeight()
        ) {
            endPane()
        }
    }
}

/**
 * Intrinsic-height two-column Bento row for pairing side-by-side cards inside scrollable lists
 * on the Galaxy Z Fold 8 Main Inner Screen while respecting Book Mode hinge gutters.
 */
@Composable
fun HingeAwareBentoRow(
    state: FoldableWindowState,
    modifier: Modifier = Modifier,
    startCard: @Composable () -> Unit,
    endCard: @Composable () -> Unit
) {
    val startWeight = when (val posture = state.posture) {
        is FoldPosture.BookMode -> posture.hingeLeftFraction.coerceIn(0.35f, 0.65f)
        else -> 0.5f
    }
    val endWeight = (1f - startWeight).coerceAtLeast(0.35f)
    val gutter = state.paneSpacing

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max)
    ) {
        Box(
            modifier = Modifier
                .weight(startWeight)
                .fillMaxHeight()
        ) {
            startCard()
        }
        Spacer(modifier = Modifier.width(gutter))
        Box(
            modifier = Modifier
                .weight(endWeight)
                .fillMaxHeight()
        ) {
            endCard()
        }
    }
}

/**
 * Vertical split layout for Samsung Flex / Tabletop Mode (half-folded horizontally),
 * keeping visual display content on the angled upper screen and interactive controls on the flat lower half.
 */
@Composable
fun TabletopSplitLayout(
    state: FoldableWindowState,
    modifier: Modifier = Modifier,
    topContent: @Composable () -> Unit,
    bottomContent: @Composable () -> Unit
) {
    val tabletop = state.posture as? FoldPosture.TabletopMode
    val topWeight = (tabletop?.hingeTopFraction ?: 0.48f).coerceIn(0.32f, 0.68f)
    val bottomWeight = (1f - topWeight).coerceAtLeast(0.32f)
    val hingeClearance = maxOf(tabletop?.hingeHeightDp ?: 0.dp, 14.dp)

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(topWeight)
        ) {
            topContent()
        }
        Spacer(modifier = Modifier.height(hingeClearance))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(bottomWeight)
        ) {
            bottomContent()
        }
    }
}
