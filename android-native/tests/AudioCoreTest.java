package com.appdevmanwill.ntkrecorder;

import java.io.File;
import java.io.RandomAccessFile;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public class AudioCoreTest {
    private static final int RATE = AudioCore.RATE;
    public static void main(String[] args) throws Exception {
        short[] calibration = new short[2 * RATE];
        short[] mixed = new short[4 * RATE];
        for (int i = 0; i < calibration.length; i++) calibration[i] = (short) (5000 * Math.sin(2 * Math.PI * 50.25 * i / RATE));
        for (int i = 0; i < mixed.length; i++) {
            double t = 2 * Math.PI * i / RATE;
            mixed[i] = (short) (5000 * Math.sin(t * 50.25) + 2500 * Math.sin(t * 100.5) + 4500 * Math.sin(t * 440));
        }
        double detected = AudioCore.estimate(calibration, calibration.length);
        check(Math.abs(detected - 50.25) <= .25, "found expected hum: " + detected);
        check(Double.isNaN(AudioCore.estimate(new short[2 * RATE], 2 * RATE)), "silence not a profile");
        short[] voiceOnly = new short[2 * RATE];
        for (int i = 0; i < voiceOnly.length; i++) voiceOnly[i] = (short) (6000 * Math.sin(2 * Math.PI * 440 * i / RATE));
        check(Double.isNaN(AudioCore.estimate(voiceOnly, voiceOnly.length)), "reference tone not a profile");
        check(AudioCore.scale((short) 20000, 175) == Short.MAX_VALUE, "positive clip");
        check(AudioCore.scale((short) -20000, 175) == Short.MIN_VALUE, "negative clip");
        check(AudioCore.scale((short) 12345, 100) == 12345, "unity gain");

        short[] original = mixed.clone();
        short[] cleaned = new short[mixed.length];
        AudioCore filter = new AudioCore(detected);
        for (int i = 0; i < mixed.length; i++) cleaned[i] = filter.clean(mixed[i]);
        check(Arrays.equals(original, mixed), "original remains intact");
        double f1 = reduction(original, cleaned, 50.25);
        double f2 = reduction(original, cleaned, 100.5);
        double tone = reduction(original, cleaned, 440);
        check(f1 > 25 && f2 > 25 && Math.abs(tone) < 1, "hum and reference frequencies");

        Path dir = Files.createTempDirectory("ntk-recorder-audiocore-");
        File raw = dir.resolve("original.part").toFile();
        File flat = dir.resolve("cleaned.part").toFile();
        File broken = dir.resolve("interrupted.part").toFile();
        File foreign = dir.resolve("foreign.part").toFile();
        try {
            try (AudioCore.Wav w = new AudioCore.Wav(raw)) {
                w.write(original, 4096); w.checkpoint();
                check(header(raw).getInt(40) == 8192, "checkpoint header points at flushed payload");
                try (AudioCore.Wav ignored = new AudioCore.Wav(raw)) {
                    throw new AssertionError("existing file overwritten");
                } catch (IOException expected) { }
                short[] remainder = Arrays.copyOfRange(original, 4096, original.length);
                w.write(remainder, remainder.length);
                check(w.frames() == original.length, "frame count");
            }
            try (AudioCore.Wav w = new AudioCore.Wav(flat)) { w.write(cleaned, cleaned.length); }
            validate(raw, original);
            validate(flat, cleaned);

            Files.copy(raw.toPath(), broken.toPath());
            short[] expected = Arrays.copyOf(original, 12345);
            try (RandomAccessFile f = new RandomAccessFile(broken, "rw")) {
                f.setLength(44 + expected.length * 2L + 1);
                f.seek(4); f.writeInt(0);
                f.seek(40); f.writeInt(0);
            }
            check(AudioCore.repair(broken), "repair interrupted WAV");
            validate(broken, expected);
            Files.write(foreign.toPath(), new byte[64]);
            check(!AudioCore.repair(foreign), "reject foreign file");
        } finally {
            for (File file : new File[]{raw, flat, broken, foreign}) Files.deleteIfExists(file.toPath());
            Files.deleteIfExists(dir);
        }
        System.out.printf(java.util.Locale.ROOT, "PASS: 50.25 Hz detected; fundamental %.1f dB and harmonic %.1f dB reduced; 440 Hz change %.3f dB; original WAV, checkpoint, saturation, odd-length recovery and foreign rejection verified.%n", f1, f2, tone);
    }

    private static ByteBuffer header(File file) throws IOException {
        return ByteBuffer.wrap(Files.readAllBytes(file.toPath())).order(ByteOrder.LITTLE_ENDIAN);
    }

    private static void validate(File file, short[] pcm) throws IOException {
        ByteBuffer b = header(file);
        check(b.capacity() == 44 + pcm.length * 2 && b.getInt(4) == 36 + pcm.length * 2 &&
            b.getShort(20) == 1 && b.getShort(22) == 1 && b.getInt(24) == RATE &&
            b.getShort(34) == 16 && b.getInt(40) == pcm.length * 2, "valid PCM WAV header");
        for (int i = 0; i < pcm.length; i++) if (b.getShort(44 + i * 2) != pcm[i]) throw new AssertionError("PCM mismatch at frame " + i);
    }

    private static double reduction(short[] original, short[] clean, double f) {
        return 20 * Math.log10(amplitude(original, f) / amplitude(clean, f));
    }

    private static double amplitude(short[] pcm, double f) {
        double x = 0, y = 0;
        int start = 2 * RATE, n = pcm.length - start;
        for (int i = 0; i < n; i++) {
            double sample = pcm[i + start] * (.5 - .5 * Math.cos(2 * Math.PI * i / (n - 1)));
            double angle = 2 * Math.PI * f * i / RATE;
            x += sample * Math.cos(angle); y += sample * Math.sin(angle);
        }
        return Math.hypot(x, y);
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}

