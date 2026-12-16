package in.rahulja.materialhn.widget;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.test.core.app.ApplicationProvider;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class MaterialWebViewTouchTest {

  private static class RecordingParent extends FrameLayout {
    Boolean disallowIntercept;

    RecordingParent(Context context) {
      super(context);
    }

    @Override
    public void requestDisallowInterceptTouchEvent(boolean disallow) {
      disallowIntercept = disallow;
      super.requestDisallowInterceptTouchEvent(disallow);
    }
  }

  private static class PanningWebView extends MaterialWebView {
    boolean canPanLeft;
    boolean canPanRight;

    PanningWebView(Context context) {
      super(context);
    }

    @Override
    public boolean canScrollHorizontally(int direction) {
      return direction < 0 ? canPanLeft : canPanRight;
    }
  }

  /** WebView that records every action it receives inside a pager hierarchy. */
  private static class RecordingWebView extends PanningWebView {
    final List<Integer> actions = new ArrayList<>();

    RecordingWebView(Context context) {
      super(context);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
      actions.add(event.getActionMasked());
      super.onTouchEvent(event);
      // A real WebView consumes touches it handles; Robolectric's does not,
      // which would make the parent the touch target instead.
      return true;
    }

    boolean receivedCancel() {
      return actions.contains(MotionEvent.ACTION_CANCEL);
    }
  }

  /**
   * Fake pager parent replicating RecyclerView 1.4.0 onInterceptTouchEvent: cumulative-from-DOWN
   * |dx| > slop intercepts, no dy-dominance check. Real ViewGroup dispatch supplies
   * disallow-intercept propagation, and motion-event splitting is disabled exactly as RecyclerView
   * disables it. Minimal model only: no velocity, fling, or nested-scroll fidelity.
   */
  private static class FakePager extends FrameLayout {
    private final int touchSlop;
    private float downX;
    boolean dragging;

    FakePager(Context context) {
      super(context);
      setMotionEventSplittingEnabled(false);
      touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
      switch (event.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          downX = event.getX();
          dragging = false;
          return false;
        case MotionEvent.ACTION_MOVE:
          if (!dragging && Math.abs(event.getX() - downX) > touchSlop) {
            dragging = true;
          }
          return dragging;
        default:
          return false;
      }
    }
  }

  private RecordingParent mParent;
  private PanningWebView mWebView;
  private FakePager mPager;
  private RecordingWebView mPagerWebView;

  @Before
  public void setUp() {
    Context context = ApplicationProvider.getApplicationContext();
    mParent = new RecordingParent(context);
    mWebView = new PanningWebView(context);
    mParent.addView(mWebView);
  }

  private void dispatchDown() {
    dispatchDown(10f, 10f);
  }

  private void dispatchDown(float x, float y) {
    MotionEvent event = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, x, y, 0);
    try {
      mWebView.onTouchEvent(event);
    } finally {
      event.recycle();
    }
  }

  private void dispatchMoveAsPointer(int pointerId, float x, float y) {
    MotionEvent.PointerProperties[] props = {new MotionEvent.PointerProperties()};
    props[0].id = pointerId;
    props[0].toolType = MotionEvent.TOOL_TYPE_FINGER;
    MotionEvent.PointerCoords[] coords = {new MotionEvent.PointerCoords()};
    coords[0].x = x;
    coords[0].y = y;
    coords[0].pressure = 1f;
    MotionEvent event =
        MotionEvent.obtain(
            0, 0, MotionEvent.ACTION_MOVE, 1, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0);
    try {
      mWebView.onTouchEvent(event);
    } finally {
      event.recycle();
    }
  }

  private void dispatchMove(float x, float y) {
    MotionEvent event = MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, x, y, 0);
    try {
      mWebView.onTouchEvent(event);
    } finally {
      event.recycle();
    }
  }

  private void dispatchPointerDown() {
    MotionEvent event = obtainTwoPointer(MotionEvent.ACTION_POINTER_DOWN, 160f, 102f, 300f, 102f);
    try {
      mWebView.onTouchEvent(event);
    } finally {
      event.recycle();
    }
  }

  private void dispatchTwoPointerMove(float firstX) {
    MotionEvent event =
        obtainTwoPointer(MotionEvent.ACTION_MOVE, firstX, 102f, firstX + 140f, 102f);
    try {
      mWebView.onTouchEvent(event);
    } finally {
      event.recycle();
    }
  }

  private void dispatchPointerDownAt(float x0, float y0, float x1, float y1) {
    MotionEvent event = obtainTwoPointer(MotionEvent.ACTION_POINTER_DOWN, x0, y0, x1, y1);
    try {
      mWebView.onTouchEvent(event);
    } finally {
      event.recycle();
    }
  }

  private void dispatchPointerUpFirst(float x0, float y0, float x1, float y1) {
    MotionEvent event = obtainTwoPointer(MotionEvent.ACTION_POINTER_UP, x0, y0, x1, y1);
    try {
      mWebView.onTouchEvent(event);
    } finally {
      event.recycle();
    }
  }

  // ACTION_POINTER_DOWN encodes the new pointer index in the action bits;
  // ACTION_MOVE / ACTION_POINTER_UP (index 0) need no masking.
  private static MotionEvent obtainTwoPointer(int action, float x0, float y0, float x1, float y1) {
    MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[2];
    MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[2];
    for (int i = 0; i < 2; i++) {
      props[i] = new MotionEvent.PointerProperties();
      props[i].id = i;
      props[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
      coords[i] = new MotionEvent.PointerCoords();
      coords[i].x = i == 0 ? x0 : x1;
      coords[i].y = i == 0 ? y0 : y1;
      coords[i].pressure = 1f;
    }
    int masked =
        action == MotionEvent.ACTION_POINTER_DOWN
            ? action | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT)
            : action;
    return MotionEvent.obtain(0, 0, masked, 2, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0);
  }

  @Test
  public void downClaimsGestureWhenPageCanPanHorizontally() {
    mWebView.canPanRight = true;

    dispatchDown();

    assertTrue("a pannable page must keep the gesture from the pager", mParent.disallowIntercept);
  }

  @Test
  public void downReleasesGestureWhenPageCannotPan() {
    mParent.disallowIntercept = true;

    dispatchDown();

    assertFalse("an unzoomed page must still swipe between tabs", mParent.disallowIntercept);
  }

  @Test
  public void blockedDownClaimsGestureWhenPageCannotPan() {
    mWebView.setBlockForwardSwipe(true);

    dispatchDown(100f, 100f);

    assertTrue(
        "last article page must keep the gesture from the pager on down",
        mParent.disallowIntercept);
  }

  @Test
  public void blockedRightToLeftMoveStaysClaimed() {
    mWebView.setBlockForwardSwipe(true);
    dispatchDown(100f, 100f);

    dispatchMove(40f, 102f);

    assertTrue("right-to-left must never hand the gesture to the pager", mParent.disallowIntercept);
  }

  @Test
  public void blockedTowardPreviousPageReleasesGesture() {
    mWebView.setBlockForwardSwipe(true);
    dispatchDown(100f, 100f);

    dispatchMove(180f, 102f);

    assertFalse(
        "horizontal-dominant left-to-right must release to comments tab",
        mParent.disallowIntercept);
  }

  @Test
  public void blockedDiagonalTowardPreviousPageStaysClaimed() {
    mWebView.setBlockForwardSwipe(true);
    dispatchDown(100f, 100f);

    dispatchMove(160f, 300f);

    assertTrue("mostly-vertical gesture must stay with the article", mParent.disallowIntercept);
  }

  @Test
  public void blockedWigglyGestureReclaimsAfterRelease() {
    mWebView.setBlockForwardSwipe(true);
    dispatchDown(100f, 100f);
    dispatchMove(180f, 102f);
    assertFalse(mParent.disallowIntercept);

    dispatchMove(105f, 300f);

    assertTrue(
        "retreating to vertical must actively reclaim from the pager", mParent.disallowIntercept);
  }

  @Test
  public void blockedPannableTowardPreviousPageStaysClaimed() {
    mWebView.setBlockForwardSwipe(true);
    mWebView.canPanLeft = true;
    dispatchDown(100f, 100f);

    dispatchMove(180f, 102f);

    assertTrue(
        "website pan toward previous must win over pager release", mParent.disallowIntercept);
  }

  @Test
  public void blockedPannableRightToLeftStaysClaimed() {
    mWebView.setBlockForwardSwipe(true);
    mWebView.canPanRight = true;
    dispatchDown(100f, 100f);

    dispatchMove(20f, 102f);

    assertTrue("website right-to-left pan must keep the gesture", mParent.disallowIntercept);
  }

  @Test
  public void blockedTwoPointerMoveDoesNotRelease() {
    mWebView.setBlockForwardSwipe(true);
    dispatchDown(100f, 100f);

    dispatchTwoPointerMove(220f);

    assertTrue("pinch move must never release the gesture to the pager", mParent.disallowIntercept);

    dispatchMove(240f, 104f);

    assertFalse("single-pointer move after pinch may release normally", mParent.disallowIntercept);
  }

  @Test
  public void blockedPointerDownReclaimsAfterRelease() {
    mWebView.setBlockForwardSwipe(true);
    dispatchDown(100f, 100f);
    dispatchMove(180f, 102f);
    assertFalse(mParent.disallowIntercept);

    dispatchPointerDown();

    assertTrue(
        "second finger down must reclaim the gesture from the pager", mParent.disallowIntercept);
  }

  @Test
  public void unblockedPointerDownClaimsGesture() {
    dispatchDown(100f, 100f);
    assertFalse(mParent.disallowIntercept);

    dispatchPointerDownAt(100f, 100f, 300f, 110f);

    assertTrue("second finger down must claim the gesture on any page", mParent.disallowIntercept);
  }

  @Test
  public void unblockedPinchReleasesTowardPreviousAfterLift() {
    // Flag off (non-article page): pinch claims on second finger, and the
    // toward-previous release after the lift hands the gesture back so the
    // tab switch still works (release is symmetric with the pinch claim).
    dispatchDown(100f, 100f);
    assertFalse(mParent.disallowIntercept);
    dispatchPointerDownAt(100f, 100f, 360f, 110f);
    assertTrue(mParent.disallowIntercept);
    dispatchTwoPointerMove(220f);
    dispatchPointerUpFirst(340f, 105f, 360f, 110f);

    // Remaining finger (id 1) at (360, 110); dominant move toward previous.
    dispatchMoveAsPointer(1, 450f, 160f);

    assertFalse(
        "post-pinch toward-previous move must release to the pager", mParent.disallowIntercept);
  }

  @Test
  public void pointerUpRebasesDownPointOnRemainingFinger() {
    mWebView.setBlockForwardSwipe(true);
    dispatchDown(100f, 100f);
    dispatchPointerDownAt(100f, 100f, 300f, 110f);
    // First finger lifts; remaining finger is at (300, 110) and becomes tracked.
    dispatchPointerUpFirst(280f, 105f, 300f, 110f);

    // From the re-based point this is diagonal (dx 30, dy 40): stay claimed.
    // From the stale DOWN point it would look horizontal-dominant and release.
    // The remaining finger keeps its original pointer id (1).
    dispatchMoveAsPointer(1, 330f, 150f);
    assertTrue(
        "dx/dy must be measured from the remaining finger's lift point", mParent.disallowIntercept);

    // A truly dominant move from the re-based point still releases.
    dispatchMoveAsPointer(1, 390f, 160f);
    assertFalse(mParent.disallowIntercept);
  }

  @Test
  public void moveWithoutDownAdoptsPointerAndReclaims() {
    mWebView.setBlockForwardSwipe(true);
    mParent.disallowIntercept = false;

    dispatchMove(200f, 100f);

    assertTrue("first MOVE without DOWN adopts the finger and claims", mParent.disallowIntercept);
  }

  // ---- Hierarchy tests: real ViewGroup dispatch through a fake pager. ----

  private void buildPagerHierarchy() {
    Context context = ApplicationProvider.getApplicationContext();
    mPager = new FakePager(context);
    FrameLayout item = new FrameLayout(context);
    item.setMotionEventSplittingEnabled(false);
    mPagerWebView = new RecordingWebView(context);
    mPagerWebView.setBlockForwardSwipe(true);
    item.addView(
        mPagerWebView,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    mPager.addView(
        item,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    int spec = View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY);
    mPager.measure(spec, spec);
    mPager.layout(0, 0, 400, 400);
    // Robolectric leaves the shadow WebView at 0x0 and layout() does not stick
    // (verified: measured 400 but right stayed 0); set bounds fields directly
    // so hit-testing behaves like a laid-out view.
    try {
      setBoundsField(mPagerWebView, "mRight", 400);
      setBoundsField(mPagerWebView, "mBottom", 400);
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
  }

  private static void setBoundsField(View view, String name, int value)
      throws ReflectiveOperationException {
    java.lang.reflect.Field field = View.class.getDeclaredField(name);
    field.setAccessible(true);
    field.setInt(view, value);
  }

  private void dispatchToPager(MotionEvent event) {
    try {
      mPager.dispatchTouchEvent(event);
    } finally {
      event.recycle();
    }
  }

  private static MotionEvent singleEvent(int action, float x, float y) {
    return MotionEvent.obtain(0, 0, action, x, y, 0);
  }

  @Test
  public void hierarchyVerticalDriftIsNeverIntercepted() {
    buildPagerHierarchy();

    dispatchToPager(singleEvent(MotionEvent.ACTION_DOWN, 200f, 200f));
    dispatchToPager(singleEvent(MotionEvent.ACTION_MOVE, 170f, 390f));

    assertFalse("pager must not cancel a mostly-vertical scroll", mPagerWebView.receivedCancel());
    assertTrue("pager must stay idle", !mPager.dragging);
  }

  @Test
  public void hierarchyTowardPreviousInterceptsOnNextMove() {
    buildPagerHierarchy();

    dispatchToPager(singleEvent(MotionEvent.ACTION_DOWN, 100f, 100f));
    dispatchToPager(singleEvent(MotionEvent.ACTION_MOVE, 220f, 110f));
    assertFalse("release cannot intercept the same move", mPagerWebView.receivedCancel());

    dispatchToPager(singleEvent(MotionEvent.ACTION_MOVE, 240f, 112f));

    assertTrue("pager intercepts the move after release", mPagerWebView.receivedCancel());
    assertTrue("pager is dragging", mPager.dragging);
  }

  @Test
  public void hierarchyRightToLeftPanIsNeverIntercepted() {
    buildPagerHierarchy();
    mPagerWebView.canPanRight = true;

    dispatchToPager(singleEvent(MotionEvent.ACTION_DOWN, 300f, 100f));
    dispatchToPager(singleEvent(MotionEvent.ACTION_MOVE, 150f, 115f));
    dispatchToPager(singleEvent(MotionEvent.ACTION_MOVE, 100f, 118f));

    assertFalse("website pan must not be cancelled by the pager", mPagerWebView.receivedCancel());
    assertTrue("pager must stay idle", !mPager.dragging);
  }

  @Test
  public void hierarchyPinchMoveDoesNotReleaseThenNextMoveReleasesOnly() {
    buildPagerHierarchy();

    dispatchToPager(singleEvent(MotionEvent.ACTION_DOWN, 100f, 100f));
    dispatchToPager(obtainTwoPointer(MotionEvent.ACTION_MOVE, 250f, 102f, 390f, 102f));
    dispatchToPager(singleEvent(MotionEvent.ACTION_MOVE, 280f, 112f));

    assertFalse(
        "pinch must not hand the gesture to the pager next move", mPagerWebView.receivedCancel());
    assertTrue("pager must stay idle", !mPager.dragging);

    // The single-pointer move above released during its own dispatch, so the
    // following move is the first one the pager may intercept.
    dispatchToPager(singleEvent(MotionEvent.ACTION_MOVE, 300f, 114f));
    assertTrue(
        "pager intercepts the move after the post-pinch release", mPagerWebView.receivedCancel());
    assertTrue("pager is dragging", mPager.dragging);
  }
}
