package fyi.quin.suite.common;

import android.app.Activity;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Simple accessible view helpers shared by the Your Suite apps. */
public final class Ui {
  private Ui() {}

  public static int dp(android.content.Context c, int v) {
    return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
  }

  /** Sets a vertical scrolling screen with a heading and returns the container to add views to. */
  public static LinearLayout screen(Activity activity, String title) {
    ScrollView scroll = new ScrollView(activity);
    scroll.setFillViewport(true);
    LinearLayout root = new LinearLayout(activity);
    root.setOrientation(LinearLayout.VERTICAL);
    int p = dp(activity, 16);
    root.setPadding(p, p, p, p * 2);
    scroll.addView(
        root,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    activity.setContentView(scroll);
    if (title != null) {
      root.addView(heading(activity, title));
    }
    return root;
  }

  public static TextView heading(android.content.Context c, String text) {
    TextView v = new TextView(c);
    v.setText(text);
    v.setTextSize(24);
    v.setTypeface(Typeface.DEFAULT_BOLD);
    v.setPadding(0, 0, 0, dp(c, 8));
    return v;
  }

  public static TextView section(android.content.Context c, String text) {
    TextView v = new TextView(c);
    v.setText(text);
    v.setTextSize(19);
    v.setTypeface(Typeface.DEFAULT_BOLD);
    v.setPadding(0, dp(c, 16), 0, dp(c, 4));
    return v;
  }

  public static TextView text(android.content.Context c, String text) {
    TextView v = new TextView(c);
    v.setText(text);
    v.setTextSize(16);
    v.setPadding(0, dp(c, 4), 0, dp(c, 4));
    return v;
  }

  /** Text view whose changes TalkBack reads on their own. */
  public static TextView status(android.content.Context c) {
    TextView v = text(c, "");
    v.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    return v;
  }

  public static Button button(android.content.Context c, String text, View.OnClickListener click) {
    Button b = new Button(c);
    b.setText(text);
    b.setContentDescription(text);
    b.setOnClickListener(click);
    b.setPadding(dp(c, 8), dp(c, 4), dp(c, 8), dp(c, 4));
    return b;
  }

  public static Button button(android.content.Context c, int textRes, View.OnClickListener click) {
    return button(c, c.getString(textRes), click);
  }

  public static EditText input(android.content.Context c, String hint, int inputType) {
    EditText e = new EditText(c);
    e.setHint(hint);
    e.setContentDescription(hint);
    e.setInputType(inputType);
    e.setSingleLine(true);
    return e;
  }

  public static EditText numberInput(android.content.Context c, String hint) {
    return input(c, hint, InputType.TYPE_CLASS_NUMBER);
  }

  public static void announce(View v, String message) {
    v.announceForAccessibility(message);
  }
}
