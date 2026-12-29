package fyi.quin.yourcamera;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Base64;
import android.util.DisplayMetrics;
import fyi.quin.suite.common.Gemini;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

/** Takes one picture of the screen and asks Gemini to describe it. */
public class ScreenCaptureService extends Service {
  public static volatile Gemini.Callback listener;

  private static final String CHANNEL = "screen_capture";
  private static final int NOTIFY_ID = 7;

  private MediaProjection projection;
  private VirtualDisplay virtualDisplay;
  private ImageReader imageReader;
  private MediaProjection.Callback projectionCallback;
  private final Handler handler = new Handler(Looper.getMainLooper());
  private boolean handled;
  private String apiKey;
  private String model;
  private String prompt;

  @Override
  public int onStartCommand(Intent intent, int flags, int startId) {
    if (intent == null) {
      stopSelf();
      return START_NOT_STICKY;
    }
    startForegroundNotification();
    apiKey = intent.getStringExtra("api_key");
    model = intent.getStringExtra("model");
    prompt = intent.getStringExtra("prompt");
    final int resultCode = intent.getIntExtra("result_code", 0);
    final Intent data = intent.getParcelableExtra("data");
    if (data == null || apiKey == null || apiKey.isEmpty()) {
      finish("Could not capture the screen.", true);
      return START_NOT_STICKY;
    }
    try {
      MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
      projection = mpm.getMediaProjection(resultCode, data);
      if (projection == null) {
        finish("Screen capture permission was not granted.", true);
        return START_NOT_STICKY;
      }
      projectionCallback =
          new MediaProjection.Callback() {
            @Override
            public void onStop() {}
          };
      projection.registerCallback(projectionCallback, handler);

      DisplayMetrics metrics = getResources().getDisplayMetrics();
      int width = metrics.widthPixels;
      int height = metrics.heightPixels;
      int density = metrics.densityDpi;
      imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2);
      imageReader.setOnImageAvailableListener(reader -> captureFrame(reader, width, height), handler);
      virtualDisplay =
          projection.createVirtualDisplay(
              "your-camera-screen",
              width,
              height,
              density,
              DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
              imageReader.getSurface(),
              null,
              handler);
      handler.postDelayed(
          () -> {
            if (!handled) {
              finish("Screen capture timed out.", true);
            }
          },
          15000);
    } catch (Exception e) {
      finish("Could not capture the screen. " + e.getMessage(), true);
    }
    return START_NOT_STICKY;
  }

  private void captureFrame(ImageReader reader, int width, int height) {
    if (handled) {
      return;
    }
    Image image = null;
    try {
      image = reader.acquireLatestImage();
      if (image == null) {
        return;
      }
      handled = true;
      Image.Plane plane = image.getPlanes()[0];
      ByteBuffer buffer = plane.getBuffer();
      int pixelStride = plane.getPixelStride();
      int rowStride = plane.getRowStride();
      int rowPadding = rowStride - pixelStride * width;
      Bitmap padded =
          Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888);
      padded.copyPixelsFromBuffer(buffer);
      Bitmap cropped = Bitmap.createBitmap(padded, 0, 0, width, height);
      ByteArrayOutputStream bos = new ByteArrayOutputStream();
      cropped.compress(Bitmap.CompressFormat.JPEG, 85, bos);
      byte[] jpeg = bos.toByteArray();
      releaseProjection();

      String requestPrompt =
          prompt == null || prompt.isEmpty()
              ? "Read the text on this phone screen and briefly describe what is shown."
              : prompt;
      Gemini.describe(
          apiKey,
          model,
          requestPrompt,
          jpeg,
          (text, error) -> finish(text, error));
    } catch (Exception e) {
      finish("Could not read the screen picture. " + e.getMessage(), true);
    } finally {
      if (image != null) {
        image.close();
      }
    }
  }

  private void releaseProjection() {
    if (virtualDisplay != null) {
      virtualDisplay.release();
      virtualDisplay = null;
    }
    if (imageReader != null) {
      imageReader.close();
      imageReader = null;
    }
    if (projection != null) {
      try {
        if (projectionCallback != null) {
          projection.unregisterCallback(projectionCallback);
        }
      } catch (Exception ignored) {
        // Already stopped.
      }
      projection.stop();
      projection = null;
    }
  }

  private void finish(String text, boolean error) {
    handled = true;
    releaseProjection();
    Gemini.Callback cb = listener;
    if (cb != null) {
      cb.onResult(text, error);
    }
    stopSelf();
  }

  private void startForegroundNotification() {
    NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
    NotificationChannel channel =
        new NotificationChannel(CHANNEL, "Screen description", NotificationManager.IMPORTANCE_LOW);
    nm.createNotificationChannel(channel);
    Notification notification =
        new Notification.Builder(this, CHANNEL)
            .setContentTitle("Your Camera")
            .setContentText("Describing the screen")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .build();
    startForeground(NOTIFY_ID, notification);
  }

  @Override
  public void onDestroy() {
    releaseProjection();
    super.onDestroy();
  }

  @Override
  public IBinder onBind(Intent intent) {
    return null;
  }
}
