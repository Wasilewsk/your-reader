package fyi.quin.mobilemanager.ringtones;

import android.content.Context;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Vibration metadata for a sound. A custom file in assets (pack/vibration/file.json) is used when
 * present; otherwise a pattern is generated from the sound and cached in the app's files.
 */
final class VibrationMetadata {
  static final class Pattern {
    final long[] timings;
    final boolean generated;

    Pattern(long[] timings, boolean generated) {
      this.timings = timings;
      this.generated = generated;
    }
  }

  private VibrationMetadata() {}

  static Pattern loadOrGenerate(Context context, RingtoneCatalog.Entry entry) {
    Pattern cached = readCache(context, entry);
    if (cached != null) {
      return cached;
    }
    Pattern custom = readAsset(context, entry);
    if (custom != null) {
      writeCache(context, entry, custom.timings, false);
      return custom;
    }
    long[] timings = VibrationAnalyzer.analyze(context.getAssets(), entry.assetPath);
    Pattern generated = new Pattern(timings, true);
    writeCache(context, entry, timings, true);
    return generated;
  }

  private static Pattern readAsset(Context context, RingtoneCatalog.Entry entry) {
    String base = entry.file;
    int dot = base.lastIndexOf('.');
    if (dot >= 0) {
      base = base.substring(0, dot);
    }
    String path = entry.packId + "/vibration/" + base + ".json";
    try (InputStream in = context.getAssets().open(path)) {
      long[] pattern = parse(in);
      if (pattern != null) {
        return new Pattern(pattern, false);
      }
    } catch (Exception ignored) {
    }
    return null;
  }

  private static File cacheFile(Context context, RingtoneCatalog.Entry entry) {
    File dir = new File(context.getFilesDir(), "vibration_metadata/" + entry.packId);
    return new File(dir, entry.file + ".json");
  }

  private static Pattern readCache(Context context, RingtoneCatalog.Entry entry) {
    File file = cacheFile(context, entry);
    if (!file.isFile()) {
      return null;
    }
    try (InputStream in = new FileInputStream(file)) {
      JSONObject json = new JSONObject(readString(in));
      long[] pattern = fromArray(json.optJSONArray("pattern"));
      boolean generated = json.optBoolean("generated", true);
      if (pattern != null) {
        return new Pattern(pattern, generated);
      }
    } catch (Exception ignored) {
    }
    return null;
  }

  private static void writeCache(
      Context context, RingtoneCatalog.Entry entry, long[] pattern, boolean generated) {
    File file = cacheFile(context, entry);
    File parent = file.getParentFile();
    if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
      return;
    }
    try (FileOutputStream out = new FileOutputStream(file)) {
      JSONObject json = new JSONObject();
      JSONArray array = new JSONArray();
      for (long value : pattern) {
        array.put(value);
      }
      json.put("pattern", array);
      json.put("generated", generated);
      out.write(json.toString().getBytes(StandardCharsets.UTF_8));
    } catch (Exception ignored) {
    }
  }

  private static long[] parse(InputStream in) {
    try {
      JSONObject json = new JSONObject(readString(in));
      return fromArray(json.optJSONArray("pattern"));
    } catch (Exception e) {
      return null;
    }
  }

  private static long[] fromArray(JSONArray array) {
    if (array == null || array.length() < 2) {
      return null;
    }
    long[] out = new long[array.length()];
    for (int i = 0; i < out.length; i++) {
      out[i] = array.optLong(i, -1);
      if (out[i] < 0) {
        return null;
      }
    }
    return out;
  }

  private static String readString(InputStream in) throws Exception {
    StringBuilder builder = new StringBuilder();
    try (BufferedReader reader =
        new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
      String line;
      while ((line = reader.readLine()) != null) {
        builder.append(line);
      }
    }
    return builder.toString();
  }
}
