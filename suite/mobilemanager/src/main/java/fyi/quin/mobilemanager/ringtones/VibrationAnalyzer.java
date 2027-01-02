package fyi.quin.mobilemanager.ringtones;

import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Makes a vibration pattern from the loudness pulses of a sound, for sounds that have no vibration
 * metadata. WAV files are read as PCM; OGG files are decoded with MediaCodec. If analysis fails, a
 * steady periodic pattern is returned.
 */
final class VibrationAnalyzer {
  private static final int WINDOW_MS = 50;
  private static final long MAX_ANALYSIS_MS = 8_000;
  private static final int MAX_PULSES = 24;

  private VibrationAnalyzer() {}

  static long[] analyze(AssetManager assets, String assetPath) {
    try (InputStream stream = assets.open(assetPath)) {
      List<Double> envelope =
          assetPath.toLowerCase().endsWith(".wav")
              ? envelopeFromWav(stream)
              : envelopeFromDecoded(assets, assetPath);
      long[] pattern = patternFromEnvelope(envelope);
      if (pattern.length >= 4) {
        return pattern;
      }
    } catch (Throwable ignored) {
      // Fall through to the periodic fallback.
    }
    return fallbackPattern();
  }

  private static long[] fallbackPattern() {
    return new long[] {0, 140, 860, 140, 860, 140, 860, 140, 860};
  }

  private static List<Double> envelopeFromWav(InputStream stream) throws IOException {
    ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    byte[] chunk = new byte[8192];
    int read;
    while ((read = stream.read(chunk)) != -1) {
      buffer.write(chunk, 0, read);
    }
    byte[] data = buffer.toByteArray();
    int dataStart = -1;
    int dataLength = data.length;
    for (int i = 0; i + 8 < data.length; ) {
      int size = (data[i + 4] & 0xff)
          | ((data[i + 5] & 0xff) << 8)
          | ((data[i + 6] & 0xff) << 16)
          | ((data[i + 7] & 0xff) << 24);
      if (size < 0) {
        break;
      }
      String id = new String(data, i, 4, java.nio.charset.StandardCharsets.US_ASCII);
      if ("data".equals(id)) {
        dataStart = i + 8;
        dataLength = Math.min(size, data.length - dataStart);
        break;
      }
      i += 8 + size + (size & 1);
    }
    if (dataStart < 0) {
      // Some WAV files have a different layout; start after the common 44-byte header.
      dataStart = Math.min(44, data.length);
      dataLength = data.length - dataStart;
    }
    if (dataLength <= 0) {
      return new ArrayList<>();
    }
    List<Double> envelope = new ArrayList<>();
    int samplesPerWindow = 2205; // about 50 ms at 44.1 kHz
    double sum = 0;
    int count = 0;
    int end = dataStart + dataLength;
    // Skip 44-byte header offset if data was found early.
    for (int i = dataStart; i + 1 < end; i += 2) {
      short sample = (short) ((data[i] & 0xff) | (data[i + 1] << 8));
      double value = sample / 32768.0;
      sum += value * value;
      count++;
      if (count >= samplesPerWindow) {
        envelope.add(Math.sqrt(sum / count));
        sum = 0;
        count = 0;
        if (envelope.size() * WINDOW_MS >= MAX_ANALYSIS_MS) {
          break;
        }
      }
    }
    if (count > 0) {
      envelope.add(Math.sqrt(sum / count));
    }
    return envelope;
  }

  private static List<Double> envelopeFromDecoded(AssetManager assets, String assetPath)
      throws IOException {
    List<Double> envelope = new ArrayList<>();
    MediaExtractor extractor = new MediaExtractor();
    MediaCodec codec = null;
    AssetFileDescriptor afd = null;
    try {
      afd = assets.openFd(assetPath);
      extractor.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
      int track = -1;
      MediaFormat format = null;
      for (int i = 0; i < extractor.getTrackCount(); i++) {
        MediaFormat candidate = extractor.getTrackFormat(i);
        String mime = candidate.getString(MediaFormat.KEY_MIME);
        if (mime != null && mime.startsWith("audio/")) {
          track = i;
          format = candidate;
          break;
        }
      }
      if (track < 0 || format == null) {
        return envelope;
      }
      extractor.selectTrack(track);
      String mime = format.getString(MediaFormat.KEY_MIME);
      codec = MediaCodec.createDecoderByType(mime);
      codec.configure(format, null, null, 0);
      codec.start();
      int sampleRate = format.containsKey(MediaFormat.KEY_SAMPLE_RATE)
          ? format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
          : 44100;
      int channels = format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)
          ? format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
          : 2;
      int samplesPerWindow = Math.max(1, sampleRate * WINDOW_MS / 1000);
      int totalSamples = 0;
      double sum = 0;
      int count = 0;
      MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
      boolean inputDone = false;
      boolean outputDone = false;
      long deadline = System.currentTimeMillis() + 3000;
      while (!outputDone && System.currentTimeMillis() < deadline) {
        if (!inputDone) {
          int inIndex = codec.dequeueInputBuffer(10_000);
          if (inIndex >= 0) {
            ByteBuffer input = codec.getInputBuffer(inIndex);
            int size = extractor.readSampleData(input, 0);
            if (size < 0) {
              codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
              inputDone = true;
            } else {
              codec.queueInputBuffer(inIndex, 0, size, extractor.getSampleTime(), 0);
              extractor.advance();
            }
          }
        }
        int outIndex = codec.dequeueOutputBuffer(info, 10_000);
        if (outIndex >= 0) {
          if (info.size > 0) {
            ByteBuffer output = codec.getOutputBuffer(outIndex);
            if (output != null) {
              output.position(info.offset);
              output.limit(info.offset + info.size);
              ShortBuffer shorts = output.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
              while (shorts.hasRemaining()) {
                short sample = shorts.get();
                if ((totalSamples % Math.max(1, channels)) == 0) {
                  double value = sample / 32768.0;
                  sum += value * value;
                  count++;
                }
                totalSamples++;
                if (count >= samplesPerWindow) {
                  envelope.add(Math.sqrt(sum / count));
                  sum = 0;
                  count = 0;
                  if (envelope.size() * WINDOW_MS >= MAX_ANALYSIS_MS) {
                    outputDone = true;
                    break;
                  }
                }
              }
            }
          }
          codec.releaseOutputBuffer(outIndex, false);
          if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
            outputDone = true;
          }
        } else if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
          MediaFormat outFormat = codec.getOutputFormat();
          if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            samplesPerWindow = Math.max(1, sampleRate * WINDOW_MS / 1000);
          }
          if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
          }
        }
      }
      if (count > 0) {
        envelope.add(Math.sqrt(sum / count));
      }
    } finally {
      if (codec != null) {
        try {
          codec.stop();
        } catch (Exception ignored) {
        }
        codec.release();
      }
      extractor.release();
      if (afd != null) {
        try {
          afd.close();
        } catch (IOException ignored) {
        }
      }
    }
    return envelope;
  }

  private static long[] patternFromEnvelope(List<Double> envelope) {
    if (envelope.size() < 4) {
      return new long[0];
    }
    double max = 0;
    double sum = 0;
    for (double v : envelope) {
      max = Math.max(max, v);
      sum += v;
    }
    if (max <= 0.002) {
      return new long[0];
    }
    double avg = sum / envelope.size();
    double threshold = Math.max(max * 0.22, avg * 1.20);
    List<int[]> pulses = new ArrayList<>(); // start window, length in windows
    boolean inPulse = false;
    int start = 0;
    for (int i = 0; i < envelope.size(); i++) {
      boolean loud = envelope.get(i) >= threshold;
      if (loud && !inPulse) {
        inPulse = true;
        start = i;
      } else if (!loud && inPulse) {
        inPulse = false;
        pulses.add(new int[] {start, i - start});
      }
    }
    if (inPulse) {
      pulses.add(new int[] {start, envelope.size() - start});
    }
    if (pulses.size() < 2) {
      // Steady sound: vibrate in a steady rhythm.
      return fallbackPattern();
    }
    int count = Math.min(pulses.size(), MAX_PULSES);
    long[] starts = new long[count];
    long[] durations = new long[count];
    for (int i = 0; i < count; i++) {
      int[] pulse = pulses.get(i);
      starts[i] = pulse[0] * (long) WINDOW_MS;
      long endMs = (pulse[0] + pulse[1]) * (long) WINDOW_MS;
      durations[i] = Math.max(60, Math.min(180, endMs - starts[i]));
    }
    List<Long> timings = new ArrayList<>();
    timings.add(Math.min(400, starts[0]));
    for (int i = 0; i < count; i++) {
      timings.add(durations[i]);
      if (i + 1 < count) {
        long gap = starts[i + 1] - (starts[i] + durations[i]);
        timings.add(Math.max(40, Math.min(600, gap)));
      } else {
        timings.add(500L);
      }
    }
    if (timings.size() < 4) {
      return new long[0];
    }
    long[] pattern = new long[timings.size()];
    for (int i = 0; i < pattern.length; i++) {
      pattern[i] = timings.get(i);
    }
    return pattern;
  }
}
