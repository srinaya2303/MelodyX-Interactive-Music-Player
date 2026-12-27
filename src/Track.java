import java.io.File;

/**
 * Represents a single audio track (MP3 or WAV) in the MelodyX playlist.
 */
public class Track {
    private final File file;
    private final String title;
    private final String format;

    public Track(File file) {
        this.file = file;
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            this.title = name.substring(0, dot).replace('_', ' ');
            this.format = name.substring(dot + 1).toUpperCase();
        } else {
            this.title = name;
            this.format = "AUDIO";
        }
    }

    public File getFile() {
        return file;
    }

    public String getTitle() {
        return title;
    }

    public String getFormat() {
        return format;
    }

    public boolean isMp3() {
        return "MP3".equalsIgnoreCase(format);
    }

    public boolean isWav() {
        return "WAV".equalsIgnoreCase(format);
    }

    public String getDisplaySize() {
        long bytes = file.length();
        if (bytes < 1024) {
            return bytes + " B";
        } else if (bytes < 1024 * 1024) {
            return String.format("%.1f KB", bytes / 1024.0);
        } else {
            return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
        }
    }

    @Override
    public String toString() {
        return "[" + format + "] " + title;
    }
}
