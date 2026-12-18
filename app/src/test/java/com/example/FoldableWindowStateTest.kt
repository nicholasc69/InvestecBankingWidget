package com.example

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.example.receiver.WidgetLayoutTier
import com.example.receiver.resolveWidgetLayoutTier
import com.example.ui.adaptive.FoldPosture
import com.example.ui.adaptive.FoldableLayoutMode
import com.example.ui.adaptive.computeFoldableWindowState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldableWindowStateTest {

    @Test
    fun fold8CoverPortrait_usesCompactCoverSinglePaneAndBottomBar() {
        val state = computeFoldableWindowState(widthDp = 450f, heightDp = 710f)

        assertEquals(FoldableLayoutMode.COMPACT_COVER, state.layoutMode)
        assertEquals(FoldPosture.Flat, state.posture)
        assertTrue(state.isCoverCompact)
        assertFalse(state.isDualPaneCapable)
        assertFalse(state.shouldUseNavigationRail)
        assertEquals(12.dp, state.horizontalPadding)
    }

    @Test
    fun fold8CoverLandscape_usesRailAndAvoidsCrampedDualPane() {
        val state = computeFoldableWindowState(widthDp = 710f, heightDp = 450f)

        assertEquals(FoldableLayoutMode.MEDIUM_UNFOLDED, state.layoutMode)
        assertTrue(state.isCompactHeight)
        assertFalse(state.isDualPaneCapable)
        assertTrue(state.shouldUseNavigationRail)
    }

    @Test
    fun fold8MainPortrait_usesMediumUnfoldedDualPaneAndRail() {
        val state = computeFoldableWindowState(widthDp = 704f, heightDp = 932f)

        assertEquals(FoldableLayoutMode.MEDIUM_UNFOLDED, state.layoutMode)
        assertFalse(state.isCoverCompact)
        assertTrue(state.isDualPaneCapable)
        assertFalse(state.isExpandedUnfolded)
        assertTrue(state.shouldUseNavigationRail)
        assertEquals(20.dp, state.horizontalPadding)
    }

    @Test
    fun fold8MainLandscape_usesExpandedUnfoldedDualPaneAndRail() {
        val state = computeFoldableWindowState(widthDp = 932f, heightDp = 704f)

        assertEquals(FoldableLayoutMode.EXPANDED_UNFOLDED, state.layoutMode)
        assertTrue(state.isExpandedUnfolded)
        assertTrue(state.isDualPaneCapable)
        assertTrue(state.shouldUseNavigationRail)
        assertEquals(24.dp, state.horizontalPadding)
    }

    @Test
    fun fold8BookMode_preservesHingeWidthAndLeftFraction() {
        val state = computeFoldableWindowState(
            widthDp = 704f,
            heightDp = 932f,
            verticalHingeWidthDp = 24f,
            verticalHingeLeftFraction = 0.48f
        )

        assertTrue(state.posture is FoldPosture.BookMode)
        val book = state.posture as FoldPosture.BookMode
        assertEquals(24.dp, book.hingeWidthDp)
        assertEquals(0.48f, book.hingeLeftFraction, 0.001f)
        assertEquals(24.dp, state.paneSpacing)
        assertTrue(state.isDualPaneCapable)
    }

    @Test
    fun fold8TabletopMode_enablesFlexSplitAndRail() {
        val state = computeFoldableWindowState(
            widthDp = 932f,
            heightDp = 704f,
            isTabletop = true,
            horizontalHingeHeightDp = 18f,
            horizontalHingeTopFraction = 0.5f
        )

        assertTrue(state.isTabletop)
        assertTrue(state.posture is FoldPosture.TabletopMode)
        assertTrue(state.shouldUseNavigationRail)
    }

    @Test
    fun glanceWidgetTier_resolvesCoverMediumAndMainExpandedSizes() {
        assertEquals(
            WidgetLayoutTier.COVER_COMPACT,
            resolveWidgetLayoutTier(DpSize(180.dp, 120.dp))
        )
        assertEquals(
            WidgetLayoutTier.COVER_COMPACT,
            resolveWidgetLayoutTier(DpSize(300.dp, 130.dp))
        )
        assertEquals(
            WidgetLayoutTier.STANDARD_MEDIUM,
            resolveWidgetLayoutTier(DpSize(280.dp, 180.dp))
        )
        assertEquals(
            WidgetLayoutTier.MAIN_EXPANDED,
            resolveWidgetLayoutTier(DpSize(460.dp, 200.dp))
        )
    }
}
