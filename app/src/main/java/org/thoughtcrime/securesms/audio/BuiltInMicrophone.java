package org.thoughtcrime.securesms.audio;

import android.content.Context;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Voice notes should use the phone's built-in microphone. Without an explicit
 * preference some devices route recording to a disconnected Bluetooth/wired
 * headset mic, which produces silence or fails to start.
 */
final class BuiltInMicrophone {

  private BuiltInMicrophone() {}

  @Nullable
  private static AudioDeviceInfo find(@NonNull Context context) {
    AudioManager audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
    if (audioManager == null) return null;
    for (AudioDeviceInfo device : audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)) {
      if (device.getType() == AudioDeviceInfo.TYPE_BUILTIN_MIC) {
        return device;
      }
    }
    return null;
  }

  static void prefer(@NonNull Context context, @NonNull MediaRecorder recorder) {
    if (Build.VERSION.SDK_INT < 28) return;
    try {
      AudioDeviceInfo device = find(context);
      if (device != null) recorder.setPreferredDevice(device);
    } catch (Exception ignored) {
      // Fall back to the system default input.
    }
  }

  static void prefer(@NonNull Context context, @NonNull AudioRecord recorder) {
    try {
      AudioDeviceInfo device = find(context);
      if (device != null) recorder.setPreferredDevice(device);
    } catch (Exception ignored) {
      // Fall back to the system default input.
    }
  }
}
