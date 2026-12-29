package fyi.quin.yourcamera;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Camera;
import android.media.MediaPlayer;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import fyi.quin.suite.common.Gemini;
import fyi.quin.suite.common.Speaker;
import fyi.quin.suite.common.Ui;
import java.io.IOException;

/** Your Camera: guides the user, takes a picture, and describes it with the AI key from Your Reader. */
public class CameraActivity extends Activity implements SurfaceHolder.Callback {
  private static final int REQ_CAMERA = 1;
  private static final int REQ_PROJECTION = 2;

  private SurfaceView preview;
  private Camera camera;
  private TextView guidance;
  private TextView resultView;
  private TextView status;
  private Speaker speaker;
  private MediaPlayer loadingPlayer;

  private String apiKey = "";
  private String model = "";
  private String mode = "object";
  private byte[] lastJpeg;
  private boolean describeAfterCapture;
  private boolean describing;
  private boolean surfaceReady;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    apiKey = Gemini.clean(getIntent().getStringExtra("ai_key"));
    String modelExtra = getIntent().getStringExtra("ai_model");
    model = modelExtra == null ? "" : modelExtra;

    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);

    preview = new SurfaceView(this);
    preview.getHolder().addCallback(this);
    preview.setContentDescription("Camera preview");
    root.addView(
        preview, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

    int p = Ui.dp(this, 12);
    LinearLayout panel = new LinearLayout(this);
    panel.setOrientation(LinearLayout.VERTICAL);
    panel.setPadding(p, p, p, p);

    guidance = Ui.text(this, "");
    guidance.setTextSize(18);
    panel.addView(guidance);

    LinearLayout modeRow = new LinearLayout(this);
    modeRow.setOrientation(LinearLayout.HORIZONTAL);
    modeRow.addView(modeButton("Face", "face", "Face mode. Point the camera at your face."));
    modeRow.addView(modeButton("Object", "object", "Object mode. Point the camera at the object."));
    modeRow.addView(
        modeButton("Screen", "screen", "Screen mode. Point the camera at the screen or document."));
    panel.addView(modeRow);

    LinearLayout actionRow = new LinearLayout(this);
    actionRow.setOrientation(LinearLayout.HORIZONTAL);
    actionRow.addView(Ui.button(this, "Take photo", v -> takePhoto(false)));
    actionRow.addView(Ui.button(this, "Describe", v -> describeLast()));
    panel.addView(actionRow);
    panel.addView(Ui.button(this, "Describe screen", v -> describeScreen()));

    resultView = Ui.text(this, "");
    resultView.setTextSize(17);
    panel.addView(resultView);
    status = Ui.status(this);
    panel.addView(status);

    root.addView(panel);
    setContentView(root);

    speaker = new Speaker(this);
    setMode("object");
    if (apiKey.isEmpty()) {
      say("No AI key is set. Set it in Your Reader settings, Automatic descriptions. You can still take photos.");
    }
  }

  private View modeButton(String label, String modeName, String guide) {
    LinearLayout.LayoutParams lp =
        new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    android.widget.Button b =
        Ui.button(this, label, v -> {
          setMode(modeName);
          say(guide);
        });
    b.setLayoutParams(lp);
    return b;
  }

  private void setMode(String newMode) {
    mode = newMode;
    if (newMode.equals("face")) {
      guidance.setText("Face mode. Point the camera at your face and press Take photo, then Describe.");
    } else if (newMode.equals("screen")) {
      guidance.setText("Screen mode. Point the camera at a screen or document and press Take photo, then Describe.");
    } else {
      guidance.setText("Object mode. Point the camera at an object and press Take photo, then Describe.");
    }
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
      requestPermissions(new String[] {Manifest.permission.CAMERA}, REQ_CAMERA);
    } else if (surfaceReady) {
      openCamera();
    }
  }

  @Override
  protected void onPause() {
    closeCamera();
    super.onPause();
  }

  @Override
  protected void onDestroy() {
    stopLoading();
    speaker.shutdown();
    super.onDestroy();
  }

  private void openCamera() {
    if (camera != null) {
      return;
    }
    try {
      camera = Camera.open();
      camera.setDisplayOrientation(90);
      camera.setPreviewDisplay(preview.getHolder());
      camera.startPreview();
    } catch (Exception e) {
      camera = null;
      say("Could not open the camera. " + e.getMessage());
    }
  }

  private void closeCamera() {
    if (camera != null) {
      try {
        camera.stopPreview();
        camera.release();
      } catch (Exception ignored) {
        // Camera was already released.
      }
      camera = null;
    }
  }

  @Override
  public void surfaceCreated(SurfaceHolder holder) {
    surfaceReady = true;
    if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
      openCamera();
    }
  }

  @Override
  public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
    if (camera != null) {
      try {
        camera.setPreviewDisplay(holder);
        camera.startPreview();
      } catch (IOException ignored) {
        // The next frame will show when the surface is ready.
      }
    }
  }

  @Override
  public void surfaceDestroyed(SurfaceHolder holder) {
    surfaceReady = false;
    closeCamera();
  }

  private void takePhoto(boolean forDescription) {
    if (camera == null) {
      say("The camera is not ready.");
      return;
    }
    describeAfterCapture = forDescription;
    try {
      camera.takePicture(
          null,
          null,
          (data, cam) -> {
            lastJpeg = data;
            runOnUiThread(
                () -> {
                  if (describeAfterCapture) {
                    describe(lastJpeg);
                  } else {
                    say("Photo taken. Press Describe to hear what it shows.");
                  }
                });
          });
    } catch (Exception e) {
      say("Could not take a photo. " + e.getMessage());
    }
  }

  private void describeLast() {
    if (apiKey.isEmpty()) {
      say("No AI key is set. Set it in Your Reader settings, Automatic descriptions.");
      return;
    }
    if (lastJpeg == null) {
      takePhoto(true);
      return;
    }
    describe(lastJpeg);
    // The photo can only be described once. Take a new one next time.
    lastJpeg = null;
  }

  private String promptForMode() {
    if (mode.equals("face")) {
      return "Briefly describe this person's face and expression.";
    }
    if (mode.equals("screen")) {
      return "Read the main text on this screen or document and briefly describe it.";
    }
    return "Briefly describe this object and what it is.";
  }

  private void describe(byte[] jpeg) {
    if (describing) {
      return;
    }
    describing = true;
    startLoading();
    say("Describing. Please wait.");
    Gemini.describe(
        apiKey,
        model,
        promptForMode(),
        jpeg,
        (text, error) -> showResult(text, error));
  }

  private void describeScreen() {
    if (apiKey.isEmpty()) {
      say("No AI key is set. Set it in Your Reader settings, Automatic descriptions.");
      return;
    }
    if (describing) {
      return;
    }
    try {
      MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
      startActivityForResult(mpm.createScreenCaptureIntent(), REQ_PROJECTION);
    } catch (Exception e) {
      say("Could not ask for screen capture permission. " + e.getMessage());
    }
  }

  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    if (requestCode != REQ_PROJECTION) {
      return;
    }
    if (resultCode != RESULT_OK || data == null) {
      say("Screen capture was not allowed.");
      return;
    }
    describing = true;
    startLoading();
    say("Describing the screen. Please wait.");
    ScreenCaptureService.listener = (text, error) -> showResult(text, error);
    Intent service = new Intent(this, ScreenCaptureService.class);
    service.putExtra("result_code", resultCode);
    service.putExtra("data", data);
    service.putExtra("api_key", apiKey);
    service.putExtra("model", model);
    service.putExtra(
        "prompt", "Read the text on this phone screen and briefly describe what is shown.");
    try {
      startForegroundService(service);
    } catch (Exception e) {
      ScreenCaptureService.listener = null;
      showResult("Could not start screen capture. " + e.getMessage(), true);
    }
  }

  private void showResult(String text, boolean error) {
    describing = false;
    stopLoading();
    resultView.setText(text);
    status.setText(error ? "Description failed." : "Description ready.");
    speaker.speak(text);
  }

  private void startLoading() {
    stopLoading();
    try {
      loadingPlayer = MediaPlayer.create(this, R.raw.loading);
      if (loadingPlayer != null) {
        loadingPlayer.setLooping(true);
        loadingPlayer.start();
      }
    } catch (Exception ignored) {
      loadingPlayer = null;
    }
  }

  private void stopLoading() {
    if (loadingPlayer != null) {
      try {
        loadingPlayer.stop();
      } catch (Exception ignored) {
        // Already stopped.
      }
      loadingPlayer.release();
      loadingPlayer = null;
    }
  }

  private void say(String message) {
    status.setText(message);
    status.announceForAccessibility(message);
  }

  @Override
  public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
    super.onRequestPermissionsResult(requestCode, permissions, results);
    if (requestCode == REQ_CAMERA) {
      if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
        openCamera();
      } else {
        say("Camera access was not allowed.");
      }
    }
  }
}
