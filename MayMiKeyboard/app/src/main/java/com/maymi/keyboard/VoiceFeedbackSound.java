package com.maymi.keyboard;

import android.content.Context;
import android.app.NotificationManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Build;
import android.os.SystemClock;

/** Short, soft two-note feedback for voice capture start/stop. */
public final class VoiceFeedbackSound {
    private static final int SAMPLE_RATE = 44100;
    private static final float VOLUME = 0.28f;
    private static final int FADE_MS = 6;

    private VoiceFeedbackSound() {}

    public static void playStart(Context context) {
        play(context, 523.25, 55, 783.99, 75);
    }

    public static void playStop(Context context) {
        play(context, 783.99, 75, 523.25, 55);
    }

    private static void play(Context context, double firstHz, int firstMs,
                             double secondHz, int secondMs) {
        if (context == null || !isSoundAllowed(context)) return;

        short[] pcm = synthesize(firstHz, firstMs, secondHz, secondMs);
        AudioTrack track = null;
        try {
            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            AudioFormat format = new AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build();
            track = new AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.length * 2)
                    .build();
            if (track.getState() != AudioTrack.STATE_INITIALIZED) return;
            track.setVolume(VOLUME);
            int written = track.write(pcm, 0, pcm.length);
            if (written != pcm.length) return;
            track.play();

            // Finish the tiny cue before the microphone recognizer is opened.
            long deadline = SystemClock.elapsedRealtime() + firstMs + secondMs + 180L;
            while (track.getPlaybackHeadPosition() < pcm.length
                    && SystemClock.elapsedRealtime() < deadline) {
                SystemClock.sleep(3L);
            }
        } catch (Throwable ignored) {
            // Audio feedback must never prevent voice typing from starting/stopping.
        } finally {
            if (track != null) {
                try { if (track.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) track.stop(); }
                catch (Throwable ignored) {}
                try { track.release(); } catch (Throwable ignored) {}
            }
        }
    }

    private static short[] synthesize(double firstHz, int firstMs,
                                      double secondHz, int secondMs) {
        int firstSamples = SAMPLE_RATE * firstMs / 1000;
        int secondSamples = SAMPLE_RATE * secondMs / 1000;
        short[] samples = new short[firstSamples + secondSamples];
        renderNote(samples, 0, firstSamples, firstHz);
        renderNote(samples, firstSamples, secondSamples, secondHz);
        return samples;
    }

    private static void renderNote(short[] output, int offset, int count, double frequency) {
        int fadeSamples = Math.max(1, SAMPLE_RATE * FADE_MS / 1000);
        for (int i = 0; i < count; i++) {
            double envelope = 1.0;
            if (i < fadeSamples) {
                envelope = 0.5 - 0.5 * Math.cos(Math.PI * i / fadeSamples);
            }
            int remaining = count - 1 - i;
            if (remaining < fadeSamples) {
                double fadeOut = 0.5 - 0.5 * Math.cos(Math.PI * remaining / fadeSamples);
                envelope = Math.min(envelope, fadeOut);
            }
            double phase = 2.0 * Math.PI * frequency * i / SAMPLE_RATE;
            double value = Math.sin(phase) * envelope * VOLUME;
            output[offset + i] = (short) Math.round(value * Short.MAX_VALUE);
        }
    }

    private static boolean isSoundAllowed(Context context) {
        try {
            AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (audio == null
                    || audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL
                    || audio.getStreamVolume(AudioManager.STREAM_NOTIFICATION) <= 0) {
                return false;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                NotificationManager notifications =
                        (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
                if (notifications != null
                        && notifications.getCurrentInterruptionFilter()
                        != NotificationManager.INTERRUPTION_FILTER_ALL) {
                    return false;
                }
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
