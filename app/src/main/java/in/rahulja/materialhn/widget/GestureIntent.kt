package `in`.rahulja.materialhn.widget

import kotlin.math.abs

/**
 * Decides when a WebView should keep a horizontal gesture from its parent pager.
 * Only a mostly horizontal gesture that can actually pan the page claims it, so
 * an unzoomed page still swipes between tabs.
 */
object GestureIntent {

    @JvmStatic
    fun claimsHorizontal(
        dx: Float,
        dy: Float,
        canScrollLeft: Boolean,
        canScrollRight: Boolean,
        touchSlop: Int
    ): Boolean {
        if (!isHorizontalDominant(dx, dy, touchSlop)) {
            return false
        }
        return if (dx < 0f) canScrollRight else canScrollLeft
    }

    @JvmStatic
    fun isHorizontalDominant(dx: Float, dy: Float, touchSlop: Int): Boolean {
        return abs(dx) > touchSlop && abs(dx) > abs(dy)
    }

    /**
     * True only for a mostly-horizontal finger move toward the previous page
     * (dx > 0 cumulative from ACTION_DOWN). Assumes LTR: the app sets
     * supportsRtl=false, so the previous page is always on the left.
     */
    @JvmStatic
    fun swipeTowardPreviousPage(dx: Float, dy: Float, touchSlop: Int): Boolean {
        return dx > 0f && isHorizontalDominant(dx, dy, touchSlop)
    }
}
