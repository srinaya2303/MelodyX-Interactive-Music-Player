import java.awt.Canvas;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;

/**
 * Interactive AWT Canvas progress & seek bar with MM:SS timestamps.
 */
public class ProgressCanvas extends Canvas {
    public interface SeekListener {
        void onSeek(double fraction);
    }

    private static final Color BG_DOCK = new Color(22, 22, 34);
    private static final Color TRACK_BG = new Color(50, 50, 74);
    private static final Color ACCENT_VIOLET = new Color(124, 92, 255);
    private static final Color ACCENT_TEAL = new Color(0, 212, 170);
    private static final Color TEXT_MUTED = new Color(165, 168, 192);

    private BufferedImage buffer;
    private double progress = 0.0;
    private long elapsedMillis = 0;
    private long durationMillis = 0;
    private SeekListener seekListener;

    public ProgressCanvas() {
        setPreferredSize(new Dimension(600, 32));
        setBackground(BG_DOCK);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                triggerSeek(e.getX());
            }
        });
    }

    public void setSeekListener(SeekListener listener) {
        this.seekListener = listener;
    }

    public void updateProgress(long elapsedMillis, long durationMillis, double progress) {
        this.elapsedMillis = elapsedMillis;
        this.durationMillis = durationMillis;
        this.progress = Math.max(0.0, Math.min(1.0, progress));
        repaint();
    }

    private void triggerSeek(int mouseX) {
        int barLeft = 56;
        int barRight = getWidth() - 56;
        int barW = barRight - barLeft;
        if (barW <= 0) {
            return;
        }
        double fraction = (double) (mouseX - barLeft) / barW;
        fraction = Math.max(0.0, Math.min(0.99, fraction));
        if (seekListener != null) {
            seekListener.onSeek(fraction);
        }
    }

    @Override
    public void update(Graphics g) {
        paint(g);
    }

    @Override
    public void paint(Graphics g) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        if (buffer == null || buffer.getWidth() != w || buffer.getHeight() != h) {
            buffer = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        }

        Graphics2D g2 = buffer.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g2.setColor(BG_DOCK);
        g2.fillRect(0, 0, w, h);

        int barLeft = 56;
        int barRight = w - 56;
        int barW = Math.max(10, barRight - barLeft);
        int barH = 6;
        int barY = (h - barH) / 2;

        // Track background
        g2.setColor(TRACK_BG);
        g2.fillRoundRect(barLeft, barY, barW, barH, 6, 6);

        // Filled progress
        int fillW = (int) Math.round(barW * progress);
        if (fillW > 0) {
            g2.setPaint(new GradientPaint(barLeft, barY, ACCENT_VIOLET, barLeft + barW, barY, ACCENT_TEAL));
            g2.fillRoundRect(barLeft, barY, fillW, barH, 6, 6);
        }

        // Thumb knob
        int knobX = barLeft + fillW;
        int knobY = h / 2;
        g2.setColor(Color.WHITE);
        g2.fill(new Ellipse2D.Double(knobX - 6, knobY - 6, 12, 12));
        g2.setColor(ACCENT_TEAL);
        g2.fill(new Ellipse2D.Double(knobX - 3, knobY - 3, 6, 6));

        // Timestamps
        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g2.setColor(TEXT_MUTED);
        FontMetrics fm = g2.getFontMetrics();
        String leftTime = formatTime(elapsedMillis);
        String rightTime = formatTime(durationMillis);
        int textY = (h + fm.getAscent() - fm.getDescent()) / 2;
        g2.drawString(leftTime, 12, textY);
        g2.drawString(rightTime, w - fm.stringWidth(rightTime) - 12, textY);

        g2.dispose();
        g.drawImage(buffer, 0, 0, null);
    }

    public static String formatTime(long millis) {
        long totalSeconds = Math.max(0, millis / 1000L);
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }
}
