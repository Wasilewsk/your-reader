package fyi.quin.suite.common;

import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;

/** Sends an image and a question to the Gemini API with the key from Your Reader settings. */
public final class Gemini {
  private Gemini() {}

  /** Used when Your Reader has no model set. */
  public static final String DEFAULT_MODEL = "gemini-flash-latest";

  public interface Callback {
    void onResult(String text, boolean error);
  }

  /** Removes spaces, line breaks and other characters that an API key cannot contain. */
  public static String clean(String key) {
    if (key == null) {
      return "";
    }
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < key.length(); i++) {
      char ch = key.charAt(i);
      if (ch >= '!' && ch <= '~') {
        sb.append(ch);
      }
    }
    return sb.toString();
  }

  private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

  public static void describe(
      String apiKey, String model, String prompt, byte[] jpeg, Callback callback) {
    EXECUTOR.execute(
        () -> {
          String text;
          boolean error;
          try {
            String m = model == null ? "" : model.trim().replace("models/", "");
            if (m.isEmpty()) {
              m = DEFAULT_MODEL;
            }
            URL url =
                new URL(
                    "https://generativelanguage.googleapis.com/v1beta/models/"
                        + m
                        + ":generateContent");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(120000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("x-goog-api-key", apiKey);

            JSONObject body = new JSONObject();
            JSONArray contents = new JSONArray();
            JSONObject content = new JSONObject();
            JSONArray parts = new JSONArray();
            parts.put(new JSONObject().put("text", prompt));
            if (jpeg != null) {
              JSONObject inline = new JSONObject();
              inline.put("mime_type", "image/jpeg");
              inline.put("data", Base64.encodeToString(jpeg, Base64.NO_WRAP));
              parts.put(new JSONObject().put("inline_data", inline));
            }
            content.put("parts", parts);
            contents.put(content);
            body.put("contents", contents);
            byte[] out = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
              os.write(out);
            }

            int code = conn.getResponseCode();
            InputStream is = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            String resp = readAll(is);
            if (code < 200 || code >= 300) {
              error = true;
              text = errorText(resp, code);
            } else {
              JSONObject json = new JSONObject(resp);
              JSONArray cands = json.optJSONArray("candidates");
              StringBuilder sb = new StringBuilder();
              if (cands != null && cands.length() > 0) {
                JSONObject c0 = cands.getJSONObject(0);
                JSONObject cont = c0.optJSONObject("content");
                if (cont != null) {
                  JSONArray ps = cont.optJSONArray("parts");
                  if (ps != null) {
                    for (int i = 0; i < ps.length(); i++) {
                      String t = ps.getJSONObject(i).optString("text", "");
                      if (!t.isEmpty()) {
                        sb.append(t);
                      }
                    }
                  }
                }
              }
              text = sb.toString().trim();
              if (text.isEmpty()) {
                text = "No description came back.";
              }
              error = false;
            }
          } catch (Exception e) {
            text = "Could not reach the AI service. " + e.getMessage();
            error = true;
          }
          final String finalText = text;
          final boolean finalError = error;
          new Handler(Looper.getMainLooper())
              .post(() -> callback.onResult(finalText, finalError));
        });
  }

  private static String readAll(InputStream is) throws Exception {
    if (is == null) {
      return "";
    }
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    byte[] buf = new byte[8192];
    int n;
    while ((n = is.read(buf)) != -1) {
      bos.write(buf, 0, n);
    }
    return bos.toString("UTF-8");
  }

  private static String errorText(String resp, int code) {
    try {
      JSONObject json = new JSONObject(resp);
      JSONObject err = json.optJSONObject("error");
      if (err != null) {
        return "AI error: " + err.optString("message", "code " + code);
      }
    } catch (Exception ignored) {
      // Use the plain code below.
    }
    return "AI error: code " + code;
  }
}
