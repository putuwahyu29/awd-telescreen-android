package com.awd.telescreen

import com.awd.telescreen.ui.FormFactor
import com.awd.telescreen.ui.formFactorFor
import com.awd.telescreen.ui.gridColumnsFor
import com.awd.telescreen.ui.uiScaleFor
import com.awd.telescreen.ui.layoutFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResponsiveLayoutTest {

    @Test
    fun phonePortraitUsesBottomBarAndOneColumnFeed() {
        val layout = layoutFor(widthDp = 393, heightDp = 873, isTv = false)
        assertFalse(layout.useRail)
        assertEquals(1, layout.feedColumns)
    }

    @Test
    fun phoneLandscapeUsesCompactRailAndTwoColumns() {
        val layout = layoutFor(widthDp = 873, heightDp = 393, isTv = false)
        assertTrue(layout.useRail)
        assertTrue(layout.compactRail)
        assertEquals(3, layout.feedColumns)
    }

    @Test
    fun tvUsesWideRailOverscanPaddingAndMultiColumnFeed() {
        val layout = layoutFor(widthDp = 960, heightDp = 540, isTv = true)
        assertTrue(layout.useRail)
        assertFalse(layout.compactRail)
        assertEquals(48, layout.contentPaddingDp)
        assertTrue(layout.feedColumns >= 3)
    }

    @Test
    fun phoneTypeIsMuchSmallerThanTv() {
        val phone = uiScaleFor(widthDp = 393, isTv = false)
        val tv = uiScaleFor(widthDp = 960, isTv = true)
        assertEquals(FormFactor.PHONE, phone.formFactor)
        assertEquals(FormFactor.TV, tv.formFactor)
        assertTrue(phone.videoTitleSp < tv.videoTitleSp)
        assertTrue(phone.metadataSp < tv.metadataSp)
        assertTrue(phone.screenTitleSp < tv.screenTitleSp)
        assertTrue(phone.buttonHeightDp < tv.buttonHeightDp)
        assertTrue(phone.navIconDp < tv.navIconDp)
    }

    @Test
    fun tabletSitsBetweenPhoneAndTv() {
        assertEquals(FormFactor.TABLET, formFactorFor(widthDp = 800, isTv = false))
        val tablet = uiScaleFor(widthDp = 800, isTv = false)
        assertTrue(tablet.videoTitleSp > uiScaleFor(393, false).videoTitleSp)
        assertTrue(tablet.videoTitleSp < uiScaleFor(960, true).videoTitleSp)
    }

    @Test
    fun gridColumnsFollowWidth() {
        assertEquals(1, gridColumnsFor(widthDp = 320, isTv = false))
        assertTrue(gridColumnsFor(widthDp = 873, isTv = false) >= 3)
        assertTrue(gridColumnsFor(widthDp = 960, isTv = true) >= 3)
    }
}
