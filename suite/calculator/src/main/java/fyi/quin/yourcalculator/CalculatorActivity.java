package fyi.quin.yourcalculator;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import fyi.quin.suite.common.Ui;
import java.text.DecimalFormat;

public class CalculatorActivity extends Activity {
  private TextView display;
  private double acc = 0;
  private String pendingOp = null;
  private boolean startNew = true;
  private String current = "0";

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    LinearLayout root = Ui.screen(this, "Your Calculator");

    display = new TextView(this);
    display.setTextSize(40);
    display.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
    display.setFocusable(true);
    display.setContentDescription("Display");
    display.setText(current);
    root.addView(display);

    String[][] rows = {
      {"7", "8", "9", "÷"},
      {"4", "5", "6", "×"},
      {"1", "2", "3", "−"},
      {"0", ".", "=", "+"},
      {"C", "⌫"}
    };
    for (String[] row : rows) {
      LinearLayout line = new LinearLayout(this);
      line.setOrientation(LinearLayout.HORIZONTAL);
      for (String key : row) {
        android.widget.Button b = Ui.button(this, key, v -> press(key));
        LinearLayout.LayoutParams lp =
            new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2));
        b.setLayoutParams(lp);
        b.setTextSize(22);
        line.addView(b);
      }
      root.addView(line);
    }
  }

  private void press(String key) {
    if (key.length() == 1 && "0123456789".contains(key)) {
      if (startNew) {
        current = key;
        startNew = false;
      } else {
        current = current.equals("0") ? key : current + key;
      }
    } else if (key.equals(".")) {
      if (startNew) {
        current = "0.";
        startNew = false;
      } else if (!current.contains(".")) {
        current = current + ".";
      }
    } else if (key.equals("C")) {
      acc = 0;
      current = "0";
      pendingOp = null;
      startNew = true;
    } else if (key.equals("⌫")) {
      if (!startNew && current.length() > 1) {
        current = current.substring(0, current.length() - 1);
      } else {
        current = "0";
        startNew = true;
      }
    } else if (key.equals("=")) {
      compute();
      pendingOp = null;
      startNew = true;
    } else {
      compute();
      pendingOp = key;
      current = format(acc);
      startNew = true;
    }
    display.setText(current);
    display.announceForAccessibility(current.equals("0") ? "Zero" : current);
  }

  private void compute() {
    double value;
    try {
      value = Double.parseDouble(current);
    } catch (NumberFormatException e) {
      value = 0;
    }
    if (pendingOp == null) {
      acc = value;
    } else if (pendingOp.equals("+")) {
      acc = acc + value;
    } else if (pendingOp.equals("−")) {
      acc = acc - value;
    } else if (pendingOp.equals("×")) {
      acc = acc * value;
    } else if (pendingOp.equals("÷")) {
      acc = value == 0 ? 0 : acc / value;
    }
    current = format(acc);
  }

  private static String format(double value) {
    if (value == Math.rint(value) && Math.abs(value) < 1e15) {
      return String.valueOf((long) value);
    }
    return new DecimalFormat("0.##########").format(value);
  }
}
