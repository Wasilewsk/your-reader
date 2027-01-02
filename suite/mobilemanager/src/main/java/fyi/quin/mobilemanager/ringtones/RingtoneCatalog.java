package fyi.quin.mobilemanager.ringtones;

import android.content.Context;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Loads the bundled Windows Phone 8.1 and Windows 10 Mobile sound catalog. */
public final class RingtoneCatalog {
  public static final class Entry {
    public final String packId;
    public final String packLabel;
    public final String file;
    public final String displayName;
    public final String category;
    public final String assetPath;

    Entry(String packId, String packLabel, String file, String displayName, String category) {
      this.packId = packId;
      this.packLabel = packLabel;
      this.file = file;
      this.displayName = displayName;
      this.category = category;
      this.assetPath = packId + "/" + file;
    }

    public String mimeType() {
      String low = file.toLowerCase();
      if (low.endsWith(".wav")) {
        return "audio/x-wav";
      }
      if (low.endsWith(".oga")) {
        return "audio/ogg";
      }
      return "audio/ogg";
    }

    public String extension() {
      int dot = file.lastIndexOf('.');
      return dot >= 0 ? file.substring(dot) : ".ogg";
    }

    public String categoryLabel() {
      if ("ringtone".equals(category)) {
        return "Ringtone";
      }
      if ("notification".equals(category)) {
        return "Notification";
      }
      if ("alarm".equals(category)) {
        return "Alarm";
      }
      if ("ui".equals(category)) {
        return "UI sound";
      }
      return "Other sound";
    }
  }

  private static final String[] PACKS = {"windows_phone_81", "windows_10_mobile"};

  private RingtoneCatalog() {}

  public static List<Entry> load(Context context) {
    List<Entry> out = new ArrayList<>();
    for (String pack : PACKS) {
      try (BufferedReader reader =
          new BufferedReader(
              new InputStreamReader(
                  context.getAssets().open(pack + "/catalog.tsv"), StandardCharsets.UTF_8))) {
        String line = reader.readLine();
        while ((line = reader.readLine()) != null) {
          if (line.isEmpty()) {
            continue;
          }
          String[] parts = line.split("\t", -1);
          if (parts.length < 4) {
            continue;
          }
          String category = parts[2];
          if ("telephony".equals(category)) {
            continue;
          }
          out.add(new Entry(pack, parts[3], parts[0], parts[1], category));
        }
      } catch (Exception ignored) {
        // A missing catalog leaves that pack out.
      }
    }
    out.sort(
        new Comparator<Entry>() {
          @Override
          public int compare(Entry a, Entry b) {
            int pack = a.packLabel.compareTo(b.packLabel);
            if (pack != 0) {
              return pack;
            }
            int cat = categoryOrder(a.category) - categoryOrder(b.category);
            if (cat != 0) {
              return cat;
            }
            return a.displayName.compareToIgnoreCase(b.displayName);
          }
        });
    return out;
  }

  private static int categoryOrder(String category) {
    if ("ringtone".equals(category)) {
      return 0;
    }
    if ("notification".equals(category)) {
      return 1;
    }
    if ("alarm".equals(category)) {
      return 2;
    }
    if ("other".equals(category)) {
      return 3;
    }
    return 4;
  }
}
