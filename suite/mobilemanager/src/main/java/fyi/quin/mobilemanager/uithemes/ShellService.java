package fyi.quin.mobilemanager.uithemes;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Shizuku user service. It runs in a process of its own as the shell user and runs only the fixed
 * power-menu commands below. Nothing here is run without the user's confirmation in the UI.
 */
public class ShellService extends IShellService.Stub {
  private static final Set<String> ALLOWED =
      new HashSet<>(
          Arrays.asList(
              "input keyevent 26",
              "input keyevent 120",
              "input keyevent --longpress 26",
              "svc power reboot",
              "svc power shutdown",
              "reboot",
              "reboot -p"));

  @Override
  public String run(String command) {
    if (command == null || !ALLOWED.contains(command)) {
      return "ERROR: command not allowed";
    }
    Process process = null;
    try {
      process = new ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start();
      if (!process.waitFor(8, TimeUnit.SECONDS)) {
        process.destroyForcibly();
        return "ERROR: timed out";
      }
      StringBuilder output = new StringBuilder();
      try (BufferedReader reader =
          new BufferedReader(
              new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
        String line;
        while ((line = reader.readLine()) != null) {
          if (output.length() < 400) {
            output.append(line).append('\n');
          }
        }
      }
      if (process.exitValue() == 0) {
        return "OK " + output.toString().trim();
      }
      return "ERROR: " + output.toString().trim();
    } catch (Exception e) {
      return "ERROR: " + e;
    } finally {
      if (process != null) {
        process.destroy();
      }
    }
  }

  @Override
  public void destroy() {
    System.exit(0);
  }
}
