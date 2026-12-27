import javazoom.jl.player.Player;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;

/**
 * Dual-engine audio playback controller:
 *  - MP3 playback via JLayer (javazoom.jl.player.Player)
 *  - WAV playback via Java Sound API (javax.sound.sampled.Clip)
 */
public class AudioEngine {
    public enum State {
        STOPPED,
        PLAYING,
        PAUSED
    }

    public interface PlaybackListener {
        void onStateChanged(State newState, Track track);
        void onTrackFinished(Track track);
        void onError(String message);
    }

    private State state = State.STOPPED;
    private Track currentTrack;
    private PlaybackListener listener;

    // JLayer MP3 state
    private Player mp3Player;
    private FileInputStream mp3FileStream;
    private Thread mp3Thread;
    private long mp3TotalBytes = 0;
    private long mp3PausedBytesRemaining = 0;
    private volatile boolean mp3StopRequested = false;

    // WAV Clip state
    private Clip wavClip;
    private long wavPausedMicros = 0;
    private volatile boolean wavStopRequested = false;

    // Timing & volume
    private long playStartMillis = 0;
    private long accumulatedMillis = 0;
    private long estimatedDurationMillis = 0;
    private float volume = 0.8f; // 0.0 to 1.0
    private boolean muted = false;

    public void setListener(PlaybackListener listener) {
        this.listener = listener;
    }

    public synchronized State getState() {
        return state;
    }

    public synchronized Track getCurrentTrack() {
        return currentTrack;
    }

    public synchronized boolean isPlaying() {
        return state == State.PLAYING;
    }

    public synchronized boolean isPaused() {
        return state == State.PAUSED;
    }

    public synchronized float getVolume() {
        return volume;
    }

    public synchronized boolean isMuted() {
        return muted;
    }

    public synchronized void setMuted(boolean muted) {
        this.muted = muted;
        applyWavVolume();
    }

    public synchronized void setVolume(float volume) {
        this.volume = Math.max(0f, Math.min(1f, volume));
        if (this.volume > 0f && this.muted) {
            this.muted = false;
        }
        applyWavVolume();
    }

    private void applyWavVolume() {
        if (wavClip != null && wavClip.isOpen() && wavClip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) wavClip.getControl(FloatControl.Type.MASTER_GAIN);
            float effective = muted ? 0.0001f : Math.max(0.0001f, volume);
            float dB = (float) (20.0 * Math.log10(effective));
            dB = Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), dB));
            gain.setValue(dB);
        }
    }

    public synchronized void play(Track track) {
        if (track == null || !track.getFile().exists()) {
            notifyError("Audio file not found.");
            return;
        }
        stopInternal(false);
        this.currentTrack = track;
        this.accumulatedMillis = 0;
        this.mp3PausedBytesRemaining = 0;
        this.wavPausedMicros = 0;

        if (track.isMp3()) {
            startMp3(track, 0);
        } else if (track.isWav()) {
            startWav(track, 0);
        } else {
            notifyError("Unsupported audio format: " + track.getFormat());
        }
    }

    public synchronized void togglePause() {
        if (state == State.PLAYING) {
            pause();
        } else if (state == State.PAUSED) {
            resume();
        }
    }

    public synchronized void pause() {
        if (state != State.PLAYING || currentTrack == null) {
            return;
        }
        accumulatedMillis += Math.max(0, System.currentTimeMillis() - playStartMillis);

        if (currentTrack.isMp3()) {
            mp3StopRequested = true;
            try {
                if (mp3FileStream != null) {
                    mp3PausedBytesRemaining = mp3FileStream.available();
                }
            } catch (Exception ignored) {
                mp3PausedBytesRemaining = 0;
            }
            closeMp3();
        } else if (currentTrack.isWav()) {
            wavStopRequested = true;
            if (wavClip != null && wavClip.isOpen()) {
                wavPausedMicros = wavClip.getMicrosecondPosition();
                wavClip.stop();
            }
        }

        state = State.PAUSED;
        notifyStateChanged();
    }

    public synchronized void resume() {
        if (state != State.PAUSED || currentTrack == null) {
            return;
        }
        if (currentTrack.isMp3()) {
            long skipBytes = Math.max(0, mp3TotalBytes - mp3PausedBytesRemaining);
            startMp3(currentTrack, skipBytes);
        } else if (currentTrack.isWav()) {
            startWav(currentTrack, wavPausedMicros);
        }
    }

    public synchronized void stop() {
        stopInternal(true);
    }

    private void stopInternal(boolean notify) {
        mp3StopRequested = true;
        wavStopRequested = true;
        closeMp3();
        closeWav();
        accumulatedMillis = 0;
        mp3PausedBytesRemaining = 0;
        wavPausedMicros = 0;
        state = State.STOPPED;
        if (notify) {
            notifyStateChanged();
        }
    }

    public synchronized void seekFraction(double fraction) {
        if (currentTrack == null) {
            return;
        }
        fraction = Math.max(0.0, Math.min(0.99, fraction));
        boolean shouldKeepPlaying = (state == State.PLAYING);

        if (currentTrack.isWav() && wavClip != null && wavClip.isOpen()) {
            long targetMicros = (long) (wavClip.getMicrosecondLength() * fraction);
            wavPausedMicros = targetMicros;
            accumulatedMillis = targetMicros / 1000L;
            if (shouldKeepPlaying) {
                wavClip.setMicrosecondPosition(targetMicros);
                playStartMillis = System.currentTimeMillis();
            }
        } else if (currentTrack.isMp3()) {
            long total = currentTrack.getFile().length();
            long skipBytes = (long) (total * fraction);
            mp3TotalBytes = total;
            mp3PausedBytesRemaining = Math.max(0, total - skipBytes);
            accumulatedMillis = (long) (estimatedDurationMillis * fraction);
            mp3StopRequested = true;
            closeMp3();
            if (shouldKeepPlaying) {
                startMp3(currentTrack, skipBytes);
            } else {
                state = State.PAUSED;
                notifyStateChanged();
            }
        }
    }

    public synchronized long getPositionMillis() {
        if (currentTrack == null) {
            return 0;
        }
        if (currentTrack.isWav() && wavClip != null && wavClip.isOpen()) {
            return wavClip.getMicrosecondPosition() / 1000L;
        }
        if (state == State.PLAYING) {
            return accumulatedMillis + Math.max(0, System.currentTimeMillis() - playStartMillis);
        }
        return accumulatedMillis;
    }

    public synchronized long getDurationMillis() {
        if (currentTrack == null) {
            return 0;
        }
        if (currentTrack.isWav() && wavClip != null && wavClip.isOpen()) {
            return wavClip.getMicrosecondLength() / 1000L;
        }
        return estimatedDurationMillis;
    }

    public synchronized double getProgressFraction() {
        long duration = getDurationMillis();
        if (duration <= 0) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, (double) getPositionMillis() / duration));
    }

    private void startMp3(Track track, long skipBytes) {
        try {
            File file = track.getFile();
            mp3TotalBytes = file.length();
            // Estimate duration assuming ~128 kbps average MP3 bitrate (16,000 bytes/sec)
            estimatedDurationMillis = Math.max(1000L, (mp3TotalBytes * 1000L) / 16000L);

            FileInputStream fis = new FileInputStream(file);
            if (skipBytes > 0) {
                long remaining = skipBytes;
                while (remaining > 0) {
                    long skipped = fis.skip(remaining);
                    if (skipped <= 0) break;
                    remaining -= skipped;
                }
            }
            BufferedInputStream bis = new BufferedInputStream(fis);
            Player player = new Player(bis);

            this.mp3FileStream = fis;
            this.mp3Player = player;
            this.mp3StopRequested = false;
            this.playStartMillis = System.currentTimeMillis();
            this.state = State.PLAYING;
            notifyStateChanged();

            final Player localPlayer = player;
            final Track localTrack = track;
            mp3Thread = new Thread(() -> {
                boolean finishedNormally = false;
                try {
                    localPlayer.play();
                    finishedNormally = !mp3StopRequested;
                } catch (Exception ex) {
                    if (!mp3StopRequested) {
                        notifyError("MP3 playback error: " + ex.getMessage());
                    }
                } finally {
                    synchronized (AudioEngine.this) {
                        if (mp3Player == localPlayer) {
                            closeMp3();
                            if (finishedNormally) {
                                state = State.STOPPED;
                                accumulatedMillis = 0;
                                notifyStateChanged();
                                notifyTrackFinished(localTrack);
                            }
                        }
                    }
                }
            }, "MelodyX-MP3-Thread");
            mp3Thread.setDaemon(true);
            mp3Thread.start();
        } catch (Exception ex) {
            state = State.STOPPED;
            notifyError("Unable to play MP3: " + ex.getMessage());
        }
    }

    private void startWav(Track track, long startMicros) {
        try {
            if (wavClip != null && wavClip.isOpen() && currentTrack == track && startMicros > 0) {
                wavStopRequested = false;
                wavClip.setMicrosecondPosition(Math.min(startMicros, wavClip.getMicrosecondLength()));
                applyWavVolume();
                wavClip.start();
                playStartMillis = System.currentTimeMillis();
                state = State.PLAYING;
                notifyStateChanged();
                return;
            }

            closeWav();
            AudioInputStream raw = AudioSystem.getAudioInputStream(track.getFile());
            AudioFormat base = raw.getFormat();
            AudioFormat decoded = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    base.getSampleRate(),
                    16,
                    base.getChannels(),
                    base.getChannels() * 2,
                    base.getSampleRate(),
                    false
            );
            AudioInputStream ais = AudioSystem.isConversionSupported(decoded, base)
                    ? AudioSystem.getAudioInputStream(decoded, raw)
                    : raw;

            Clip clip = AudioSystem.getClip();
            clip.open(ais);
            final Track localTrack = track;
            clip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) {
                    boolean finished = false;
                    synchronized (AudioEngine.this) {
                        if (!wavStopRequested && wavClip == clip
                                && clip.getMicrosecondPosition() >= clip.getMicrosecondLength() - 10_000L) {
                            state = State.STOPPED;
                            accumulatedMillis = 0;
                            wavPausedMicros = 0;
                            finished = true;
                        }
                    }
                    if (finished) {
                        notifyStateChanged();
                        notifyTrackFinished(localTrack);
                    }
                }
            });

            this.wavClip = clip;
            this.estimatedDurationMillis = clip.getMicrosecondLength() / 1000L;
            this.wavStopRequested = false;
            applyWavVolume();
            if (startMicros > 0) {
                clip.setMicrosecondPosition(Math.min(startMicros, clip.getMicrosecondLength()));
            }
            clip.start();
            this.playStartMillis = System.currentTimeMillis();
            this.state = State.PLAYING;
            notifyStateChanged();
        } catch (Exception ex) {
            state = State.STOPPED;
            notifyError("Unable to play WAV: " + ex.getMessage());
        }
    }

    private void closeMp3() {
        try {
            if (mp3Player != null) {
                mp3Player.close();
            }
        } catch (Exception ignored) {
        }
        try {
            if (mp3FileStream != null) {
                mp3FileStream.close();
            }
        } catch (Exception ignored) {
        }
        mp3Player = null;
        mp3FileStream = null;
    }

    private void closeWav() {
        try {
            if (wavClip != null) {
                wavClip.stop();
                wavClip.close();
            }
        } catch (Exception ignored) {
        }
        wavClip = null;
    }

    private void notifyStateChanged() {
        if (listener != null) {
            listener.onStateChanged(state, currentTrack);
        }
    }

    private void notifyTrackFinished(Track track) {
        if (listener != null) {
            listener.onTrackFinished(track);
        }
    }

    private void notifyError(String message) {
        if (listener != null) {
            listener.onError(message);
        }
    }
}
