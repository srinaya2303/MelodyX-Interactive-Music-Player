import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.File;

/**
 * Generates pleasant synthesized WAV demo melodies in songs/
 * so MelodyX can be tested immediately after building.
 */
public class SampleTrackGenerator {
    private static final float SAMPLE_RATE = 44100f;

    public static void main(String[] args) throws Exception {
        File songsDir = new File("songs");
        if (!songsDir.exists()) {
            songsDir.mkdirs();
        }

        // Track 1: Sunrise Lo-Fi Melody (C major pentatonic)
        double[] sunriseNotes = {
                261.63, 329.63, 392.00, 523.25,
                440.00, 392.00, 329.63, 293.66,
                261.63, 329.63, 392.00, 440.00,
                523.25, 392.00, 329.63, 261.63
        };
        double[] sunriseDur = {
                0.45, 0.45, 0.45, 0.65,
                0.45, 0.45, 0.45, 0.65,
                0.45, 0.45, 0.45, 0.45,
                0.65, 0.45, 0.45, 0.90
        };
        writeMelody(new File(songsDir, "MelodyX_Demo_Sunrise.wav"), sunriseNotes, sunriseDur);

        // Track 2: Midnight Synth Arpeggio (A minor)
        double[] midnightNotes = {
                220.00, 261.63, 329.63, 440.00,
                392.00, 329.63, 261.63, 196.00,
                220.00, 261.63, 329.63, 493.88,
                440.00, 329.63, 261.63, 220.00
        };
        double[] midnightDur = {
                0.40, 0.40, 0.40, 0.60,
                0.40, 0.40, 0.40, 0.60,
                0.40, 0.40, 0.40, 0.60,
                0.50, 0.40, 0.40, 0.90
        };
        writeMelody(new File(songsDir, "MelodyX_Demo_Midnight.wav"), midnightNotes, midnightDur);

        System.out.println("Generated demo tracks in " + songsDir.getAbsolutePath());
    }

    private static void writeMelody(File outFile, double[] freqs, double[] durations) throws Exception {
        int totalSamples = 0;
        for (double d : durations) {
            totalSamples += (int) (d * SAMPLE_RATE);
        }
        byte[] pcm = new byte[totalSamples * 2];
        int offset = 0;

        for (int n = 0; n < freqs.length; n++) {
            double freq = freqs[n];
            int samples = (int) (durations[n] * SAMPLE_RATE);
            for (int i = 0; i < samples; i++) {
                double t = i / SAMPLE_RATE;
                double progress = (double) i / samples;
                // Smooth attack & release envelope
                double env = 1.0;
                if (progress < 0.06) {
                    env = progress / 0.06;
                } else if (progress > 0.72) {
                    env = (1.0 - progress) / 0.28;
                }
                // Warm sine + subtle harmonic
                double wave = 0.72 * Math.sin(2.0 * Math.PI * freq * t)
                        + 0.20 * Math.sin(2.0 * Math.PI * freq * 2.0 * t)
                        + 0.08 * Math.sin(2.0 * Math.PI * freq * 0.5 * t);
                short sample = (short) Math.max(-32767, Math.min(32767, wave * env * 14000));
                pcm[offset++] = (byte) (sample & 0xFF);
                pcm[offset++] = (byte) ((sample >> 8) & 0xFF);
            }
        }

        AudioFormat format = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
        try (ByteArrayInputStream bais = new ByteArrayInputStream(pcm);
             AudioInputStream ais = new AudioInputStream(bais, format, totalSamples)) {
            AudioSystem.write(ais, AudioFileFormat.Type.WAVE, outFile);
        }
    }
}
