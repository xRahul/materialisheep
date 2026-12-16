package `in`.rahulja.materialhn.widget

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureIntentTest {

    private val slop = 8

    @Test
    fun verticalGestureIsNotClaimed() {
        assertFalse(
            GestureIntent.claimsHorizontal(
                dx = 2f,
                dy = 40f,
                canScrollLeft = true,
                canScrollRight = true,
                touchSlop = slop,
            ),
        )
    }

    @Test
    fun horizontalGestureWithRoomToTheRightIsClaimed() {
        assertTrue(
            GestureIntent.claimsHorizontal(
                dx = -40f,
                dy = 2f,
                canScrollLeft = true,
                canScrollRight = true,
                touchSlop = slop,
            ),
        )
    }

    @Test
    fun horizontalGestureWithNoRoomToTheRightIsNotClaimed() {
        assertFalse(
            GestureIntent.claimsHorizontal(
                dx = -40f,
                dy = 2f,
                canScrollLeft = true,
                canScrollRight = false,
                touchSlop = slop,
            ),
        )
    }

    @Test
    fun horizontalGestureWithRoomToTheLeftIsClaimed() {
        assertTrue(
            GestureIntent.claimsHorizontal(
                dx = 40f,
                dy = 2f,
                canScrollLeft = true,
                canScrollRight = false,
                touchSlop = slop,
            ),
        )
    }

    @Test
    fun horizontalGestureWithNoRoomToTheLeftIsNotClaimed() {
        assertFalse(
            GestureIntent.claimsHorizontal(
                dx = 40f,
                dy = 2f,
                canScrollLeft = false,
                canScrollRight = true,
                touchSlop = slop,
            ),
        )
    }

    @Test
    fun swipeTowardPreviousPageWhenRightwardAndDominant() {
        assertTrue(
            GestureIntent.swipeTowardPreviousPage(
                dx = 40f,
                dy = 2f,
                touchSlop = slop,
            ),
        )
    }

    @Test
    fun diagonalRightwardIsNotTowardPreviousPage() {
        assertFalse(
            GestureIntent.swipeTowardPreviousPage(
                dx = 40f,
                dy = 80f,
                touchSlop = slop,
            ),
        )
    }

    @Test
    fun rightwardAtSlopBoundaryIsNotTowardPreviousPage() {
        assertFalse(
            GestureIntent.swipeTowardPreviousPage(
                dx = 8f,
                dy = 0f,
                touchSlop = slop,
            ),
        )
    }

    @Test
    fun rightwardEqualToVerticalIsNotTowardPreviousPage() {
        assertFalse(
            GestureIntent.swipeTowardPreviousPage(
                dx = 40f,
                dy = 40f,
                touchSlop = slop,
            ),
        )
    }

    @Test
    fun leftwardIsNeverTowardPreviousPage() {
        assertFalse(
            GestureIntent.swipeTowardPreviousPage(
                dx = -40f,
                dy = 2f,
                touchSlop = slop,
            ),
        )
    }

    @Test
    fun panAtExactSlopBoundaryIsNotClaimed() {
        assertFalse(
            GestureIntent.claimsHorizontal(
                dx = 8f,
                dy = 0f,
                canScrollLeft = true,
                canScrollRight = true,
                touchSlop = slop,
            ),
        )
    }

    @Test
    fun panAtExactDiagonalBoundaryIsNotClaimed() {
        assertFalse(
            GestureIntent.claimsHorizontal(
                dx = 10f,
                dy = 10f,
                canScrollLeft = true,
                canScrollRight = true,
                touchSlop = slop,
            ),
        )
    }

    @Test
    fun gestureBelowSlopIsNotClaimed() {
        assertFalse(
            GestureIntent.claimsHorizontal(
                dx = 4f,
                dy = 0f,
                canScrollLeft = true,
                canScrollRight = true,
                touchSlop = slop,
            ),
        )
    }
}
