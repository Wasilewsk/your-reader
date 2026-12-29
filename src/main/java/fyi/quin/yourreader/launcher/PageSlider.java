package fyi.quin.yourreader.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.SeekBar;

/**
 * A page slider that looks like iOS page dots. Drag across it or tap a dot to switch pages.
 * TalkBack users can adjust it with the slider actions.
 */
public class PageSlider extends SeekBar {
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private int pages = 1;

  public PageSlider(Context context) {
    super(context);
    setBackground(null);
    setProgressDrawable(new ColorDrawable(Color.TRANSPARENT));
    setThumb(new ColorDrawable(Color.TRANSPARENT));
    setThumbOffset(0);
    setSplitTrack(false);
    setPadding(dp(26), 0, dp(26), 0);
    setMinimumHeight(dp(34));
    setMax(0);
    setFocusable(true);
    setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
  }

  private int dp(int value) {
    return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
  }

  private float dpf(float value) {
    return value * getResources().getDisplayMetrics().density;
  }

  public void setPages(int total, int current) {
    pages = Math.max(1, total);
    int max = pages - 1;
    if (getMax() != max) {
      setMax(max);
    }
    int progress = Math.max(0, Math.min(max, current));
    if (getProgress() != progress) {
      setProgress(progress);
    }
    String description = "Page " + (progress + 1) + " of " + pages + ". Page slider.";
    setContentDescription(description);
    if (Build.VERSION.SDK_INT >= 30) {
      setStateDescription("Page " + (progress + 1) + " of " + pages);
    }
    invalidate();
  }

  @Override
  protected synchronized void onDraw(Canvas canvas) {
    int max = getMax();
    int width = getWidth() - getPaddingLeft() - getPaddingRight();
    if (width <= 0) {
      return;
    }
    float cy = getHeight() / 2f;
    int progress = getProgress();
    if (max <= 0) {
      paint.setColor(Color.WHITE);
      canvas.drawCircle(getPaddingLeft() + width / 2f, cy, dp(6), paint);
      return;
    }
    for (int i = 0; i <= max; i++) {
      float cx = getPaddingLeft() + (width * (float) i) / max;
      boolean active = i == progress;
      paint.setColor(active ? Color.WHITE : 0x80FFFFFF);
      canvas.drawCircle(cx, cy, dpf(active ? 6.5f : 4f), paint);
    }
  }

  @Override
  public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
    super.onInitializeAccessibilityNodeInfo(info);
    info.setClassName(SeekBar.class.getName());
    info.setContentDescription(
        "Page " + (getProgress() + 1) + " of " + pages + ". Page slider.");
  }

  @Override
  public void setVisibility(int visibility) {
    super.setVisibility(visibility);
  }

  @Override
  protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    if (getMeasuredHeight() < dp(34)) {
      setMeasuredDimension(getMeasuredWidth(), dp(34));
    }
  }

  @Override
  public void setOnSeekBarChangeListener(OnSeekBarChangeListener listener) {
    super.setOnSeekBarChangeListener(listener);
  }

  @Override
  protected void drawableStateChanged() {
    super.drawableStateChanged();
    invalidate();
  }
}
