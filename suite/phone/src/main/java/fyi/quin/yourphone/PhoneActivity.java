package fyi.quin.yourphone;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import fyi.quin.suite.common.Ui;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class PhoneActivity extends Activity {
  private static final int REQ_CONTACTS = 1;
  private static final int REQ_CALL_LOG = 2;
  private static final int REQ_CALL = 3;

  private EditText numberInput;
  private ListView list;
  private TextView status;
  private String pendingNumber;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    LinearLayout root = Ui.screen(this, "Your Phone");

    root.addView(Ui.text(this, "Phone number"));
    numberInput = Ui.input(this, "Phone number", InputType.TYPE_CLASS_PHONE);
    root.addView(numberInput);
    root.addView(Ui.button(this, "Call", v -> call(numberInput.getText().toString().trim())));
    root.addView(Ui.button(this, "Contacts", v -> showContacts()));
    root.addView(Ui.button(this, "Recent calls", v -> showRecentCalls()));

    status = Ui.status(this);
    root.addView(status);

    list = new ListView(this);
    list.setContentDescription("List");
    list.setOnItemClickListener(
        (parent, view, position, id) -> {
          String item = (String) parent.getItemAtPosition(position);
          String number = phoneOf(item);
          if (!number.isEmpty()) {
            numberInput.setText(number);
            call(number);
          }
        });
    root.addView(list);
  }

  private void call(String number) {
    if (number.isEmpty()) {
      say("Type a phone number first.");
      return;
    }
    Intent intent = new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(number)));
    if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
      pendingNumber = number;
      requestPermissions(new String[] {Manifest.permission.CALL_PHONE}, REQ_CALL);
      return;
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    try {
      startActivity(intent);
      say("Calling " + number);
    } catch (Exception e) {
      Intent dial = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)));
      dial.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      try {
        startActivity(dial);
      } catch (Exception e2) {
        say("No phone app found.");
      }
    }
  }

  private void showContacts() {
    if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
      requestPermissions(new String[] {Manifest.permission.READ_CONTACTS}, REQ_CONTACTS);
      return;
    }
    List<String> rows = new ArrayList<>();
    Cursor c = null;
    try {
      c =
          getContentResolver()
              .query(
                  ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                  new String[] {
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                  },
                  null,
                  null,
                  ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC");
      if (c != null) {
        while (c.moveToNext() && rows.size() < 300) {
          String name = c.getString(0);
          String number = c.getString(1);
          if (name == null || name.isEmpty()) {
            name = "Unknown";
          }
          rows.add(name + ", " + number);
        }
      }
    } catch (SecurityException e) {
      say("Allow contacts access to see your contacts.");
      return;
    } finally {
      if (c != null) {
        c.close();
      }
    }
    showList(rows, rows.isEmpty() ? "No contacts found." : rows.size() + " contacts");
  }

  private void showRecentCalls() {
    if (checkSelfPermission(Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
      requestPermissions(new String[] {Manifest.permission.READ_CALL_LOG}, REQ_CALL_LOG);
      return;
    }
    List<String> rows = new ArrayList<>();
    Cursor c = null;
    try {
      c =
          getContentResolver()
              .query(
                  CallLog.Calls.CONTENT_URI,
                  new String[] {CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.DATE},
                  null,
                  null,
                  CallLog.Calls.DATE + " DESC");
      if (c != null) {
        DateFormat format = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
        while (c.moveToNext() && rows.size() < 100) {
          String number = c.getString(0);
          String name = c.getString(1);
          long date = c.getLong(2);
          if (number == null || number.isEmpty()) {
            number = "Unknown number";
          }
          rows.add(
              (name == null || name.isEmpty() ? "" : name + ", ")
                  + number
                  + ", "
                  + format.format(new Date(date)));
        }
      }
    } catch (SecurityException e) {
      say("Allow call log access to see recent calls.");
      return;
    } finally {
      if (c != null) {
        c.close();
      }
    }
    showList(rows, rows.isEmpty() ? "No recent calls found." : rows.size() + " recent calls");
  }

  private void showList(List<String> rows, String summary) {
    list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, rows));
    say(summary);
    if (!rows.isEmpty()) {
      list.requestFocus();
    }
  }

  private static String phoneOf(String row) {
    // Rows look like "Name, 555-1234" or "Name, 555-1234, date". Pick the first number-like part.
    String[] parts = row.split(",");
    for (int i = parts.length - 1; i >= 0; i--) {
      String part = parts[i].trim();
      if (part.matches("[+0-9()\\- ]{3,}")) {
        return part;
      }
    }
    return "";
  }

  @Override
  public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
    super.onRequestPermissionsResult(requestCode, permissions, results);
    boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
    if (requestCode == REQ_CONTACTS) {
      if (granted) {
        showContacts();
      } else {
        say("Contacts access was not allowed.");
      }
    } else if (requestCode == REQ_CALL_LOG) {
      if (granted) {
        showRecentCalls();
      } else {
        say("Call log access was not allowed.");
      }
    } else if (requestCode == REQ_CALL) {
      if (granted && pendingNumber != null) {
        String n = pendingNumber;
        pendingNumber = null;
        call(n);
      } else {
        say("Call permission was not allowed. Opening the dialer instead.");
        if (pendingNumber != null) {
          Intent dial = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(pendingNumber)));
          dial.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
          try {
            startActivity(dial);
          } catch (Exception ignored) {
            say("No phone app found.");
          }
        }
      }
    }
  }

  private void say(String message) {
    status.setText(message);
    status.announceForAccessibility(message);
  }
}
