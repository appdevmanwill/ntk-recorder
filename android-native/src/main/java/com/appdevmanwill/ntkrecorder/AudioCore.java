package com.appdevmanwill.ntkrecorder;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;

/** Dependency-free mono PCM helpers; this class does not access the microphone. */
public final class AudioCore {
    public static final int RATE = 48000;
    private static final long MAX_WAV_BYTES = 0xffff_ffffL - 37;
    private final Notch[] filters = new Notch[4];

    public AudioCore(double humHz) {
        double f = Double.isFinite(humHz) && humHz >= 47 && humHz <= 53 ? humHz : 50;
        for (int i = 0; i < filters.length; i++) filters[i] = new Notch(f * (i + 1));
    }

    private static short clip(double v) {
        return (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(v)));
    }

    public static short scale(short sample, int levelPercent) {
        return clip(sample * (Math.max(0, Math.min(175, levelPercent)) / 100.0));
    }

    public short clean(short sample) {
        double y = sample;
        for (Notch stage : filters) y = stage.apply(y);
        return clip(y);
    }

    private static final class Notch {
        private final double b0, b1, b2, a1, a2;
        private double s1, s2;
        Notch(double frequency) {
            double w = 2 * Math.PI * frequency / RATE;
            double alpha = Math.sin(w) / (2 * 22);
            double a0 = 1 + alpha;
            b0 = 1 / a0;
            b1 = a1 = -2 * Math.cos(w) / a0;
            b2 = b0;
            a2 = (1 - alpha) / a0;
        }
        double apply(double x) {
            double y = b0 * x + s1;
            s1 = b1 * x - a1 * y + s2;
            s2 = b2 * x - a2 * y;
            return y;
        }
    }

    /** Estimate a near-50 Hz stationary tone from a short original PCM calibration. */
    public static double estimate(short[] pcm, int count) {
        if (pcm == null || count < RATE || count > pcm.length) return Double.NaN;
        int n = Math.min(count, 4 * RATE) / 8;
        double[] windowed = new double[n];
        for (int i = 0; i < n; i++) {
            int sum = 0;
            for (int k = 0; k < 8; k++) sum += pcm[i * 8 + k];
            windowed[i] = (sum / (8.0 * 32768)) * (.5 - .5 * Math.cos(2 * Math.PI * i / (n - 1)));
        }
        double noise = (power(windowed, 43) + power(windowed, 57) + power(windowed, 66)) / 3;
        double best = 50, strongest = 0;
        for (double hz = 47; hz <= 53; hz += .25) {
            double p = power(windowed, hz);
            if (p > strongest) { strongest = p; best = hz; }
        }
        return strongest > Math.max((double) n * n * 0.000001, noise * 9) ? best : Double.NaN;
    }

    private static double power(double[] windowed, double hz) {
        double k = 2 * Math.cos(2 * Math.PI * hz / (RATE / 8.0));
        double a = 0, b = 0;
        for (double x : windowed) { double next = x + k * a - b; b = a; a = next; }
        return a * a + b * b - k * a * b;
    }

    public static final class Wav implements AutoCloseable {
        private final RandomAccessFile file;
        private byte[] buffer = new byte[0];
        private long frames;
        private boolean closed;

        public Wav(File part) throws IOException {
            if (!part.createNewFile()) throw new IOException("Recording file already exists");
            file = new RandomAccessFile(part, "rw");
            try {
                header(file, 0);
                file.getFD().sync();
            } catch (IOException e) {
                try { file.close(); } catch (IOException ignored) {}
                throw e;
            }
        }

        public void write(short[] samples, int count) throws IOException {
            if (closed) throw new IOException("Recording is closed");
            if (count < 0 || count > samples.length || count > Integer.MAX_VALUE / 2) {
                throw new IllegalArgumentException("Invalid frame count");
            }
            if ((frames + count) * 2 > MAX_WAV_BYTES) throw new IOException("WAV size limit reached");
            int bytes = count * 2;
            if (buffer.length < bytes) buffer = new byte[bytes];
            for (int i = 0, j = 0; i < count; i++) {
                int value = samples[i];
                buffer[j++] = (byte) value;
                buffer[j++] = (byte) (value >>> 8);
            }
            file.write(buffer, 0, bytes);
            frames += count;
        }

        public long frames() { return frames; }

        public void checkpoint() throws IOException {
            if (closed) return;
            header(file, frames * 2);
            file.seek(44 + frames * 2);
            file.getFD().sync();
        }

        @Override public void close() throws IOException {
            if (closed) return;
            try { checkpoint(); }
            finally { closed = true; file.close(); }
        }
    }

    /** Restore a canonical interrupted spool only; preserve the filename and complete samples. */
    public static boolean repair(File part) throws IOException {
        if (!part.getName().endsWith(".part") || !part.isFile()) return false;
        try (RandomAccessFile f = new RandomAccessFile(part, "rw")) {
            if (f.length() < 46 || f.length() - 44 > MAX_WAV_BYTES + 1) return false;
            byte[] actual = new byte[44];
            f.readFully(actual);
            byte[] canonical = bytes(0);
            for (int i = 0; i < actual.length; i++) {
                // These two size fields may reflect a previous checkpoint.
                if ((i >= 4 && i < 8) || (i >= 40 && i < 44)) continue;
                if (actual[i] != canonical[i]) return false;
            }
            long payload = (f.length() - 44) & ~1L;
            f.setLength(44 + payload);
            header(f, payload);
            f.getFD().sync();
            return true;
        }
    }

    private static void header(RandomAccessFile f, long audioBytes) throws IOException {
        f.seek(0);
        f.write(bytes(audioBytes));
    }

    private static byte[] bytes(long data) {
        byte[] h = new byte[44];
        ascii(h, 0, "RIFF"); number(h, 4, 36 + data, 4); ascii(h, 8, "WAVE");
        ascii(h, 12, "fmt "); number(h, 16, 16, 4); number(h, 20, 1, 2);
        number(h, 22, 1, 2); number(h, 24, RATE, 4); number(h, 28, RATE * 2, 4);
        number(h, 32, 2, 2); number(h, 34, 16, 2); ascii(h, 36, "data");
        number(h, 40, data, 4);
        return h;
    }

    private static void ascii(byte[] dst, int start, String label) {
        byte[] bytes = label.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(bytes, 0, dst, start, bytes.length);
    }

    private static void number(byte[] dst, int start, long value, int count) {
        for (int i = 0; i < count; i++) dst[start + i] = (byte) (value >>> (i * 8));
    }
}

