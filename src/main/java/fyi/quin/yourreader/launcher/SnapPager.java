package fyi.quin.yourreader.launcher;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import java.util.List;

/** Horizontal page view: one page fills the screen and snaps after a swipe, like iOS home pages. */
public class SnapPager extends HorizontalScrollView {
  public interface OnPageChangedListener {
    void onPageChanged(int page, int total);
  }

  private final LinearLayout container;
  private int pageWidth;
  private boolean flingHandled;
  private int lastPage = -1;
  private OnPageChangedListener listener;

  public SnapPager(Context context) {
    super(context);
    setFillViewport(true);
    setHorizontalScrollBarEnabled(false);
    setOverScrollMode(OVER_SCROLL_NEVER);
    container = new LinearLayout(context);
    container.setOrientation(LinearLayout.HORIZONTAL);
    addView(
        container,
        new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
    setOnScrollChangeListener(
        (v, scrollX, scrollY, oldScrollX, oldScrollY) -> notifyScroll());
  }

  public void setPageWidth(int width) {
    pageWidth = width;
  }

  public int getPageCount() {
    return container.getChildCount();
  }

  public void setPages(List<View> pages) {
    container.removeAllViews();
    for (View page : pages) {
      container.addView(
          page,
          new ViewGroup.LayoutParams(pageWidth, ViewGroup.LayoutParams.MATCH_PARENT));
    }
    lastPage = -1;
    if (getPageCount() > 0) {
      notifyScroll();
    }
  }

  public int getCurrentPage() {
    return pageAt(getScrollX());
  }

  private int pageAt(int x) {
    if (pageWidth <= 0 || getPageCount() == 0) {
      return 0;
    }
    int p = Math.round((float) x / pageWidth);
    return Math.max(0, Math.min(getPageCount() - 1, p));
  }

  public void goToPage(int page, boolean smooth) {
    if (pageWidth <= 0 || getPageCount() == 0) {
      return;
    }
    int target = Math.max(0, Math.min(getPageCount() - 1, page));
    int x = target * pageWidth;
    if (smooth) {
      smoothScrollTo(x, 0);
    } else {
      scrollTo(x, 0);
    }
  }

  private void snapToNearest() {
    goToPage(pageAt(getScrollX()), true);
  }

  @Override
  public boolean onTouchEvent(MotionEvent ev) {
    int action = ev.getActionMasked();
    if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
      boolean handled = flingHandled;
      flingHandled = false;
      boolean result = super.onTouchEvent(ev);
      if (!handled) {
        snapToNearest();
      }
      return result;
    }
    return super.onTouchEvent(ev);
  }

  @Override
  public void fling(int velocityX) {
    int page = pageAt(getScrollX());
    int target = velocityX > 0 ? page + 1 : page - 1;
    target = Math.max(0, Math.min(getPageCount() - 1, target));
    flingHandled = true;
    goToPage(target, true);
  }

  private void notifyScroll() {
    int count = getPageCount();
    if (count <= 0) {
      return;
    }
    int page = pageAt(getScrollX());
    if (page != lastPage) {
      lastPage = page;
      if (listener != null) {
        listener.onPageChanged(page, count);
      }
    }
  }

  public void setOnPageChangedListener(OnPageChangedListener l) {
    listener = l;
    if (getPageCount() > 0) {
      lastPage = -1;
      notifyScroll();
    }
  }
}
