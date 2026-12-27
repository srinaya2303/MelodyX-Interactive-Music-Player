import java.awt.BasicStroke;
import java.awt.Canvas;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/**
 * Custom double-buffered AWT Canvas showing a vinyl disc animation,
 * track title, format badge, status indicator, and animated equalizer bars.
 */
public class VisualizerCanvas extends Canvas {
    private static final Color BG_DARK = new Color(18, 18, 28);
    private static final Color CARD_TOP = new Color(34, 32, 54);
    private static final Color CARD_BOTTOM = new Color(22, 22, 36);
    private static final Color ACCENT_VIOLET = new Color(124, 92, 255);
    private static final Color ACCENT_TEAL = new Color(0, 212, 170);
    private static final Color TEXT_PRIMARY = new Color(242, 242, 250);
    private static final Color TEXT_MUTED = new Color(156, 158, 184);

    private BufferedImage buffer;
    private Track track;
    private AudioEngine.State state = AudioEngine.State.STOPPED;
    private double discAngle = 0.0;
    private final double[] barHeights = new double[28];
    private final double[] barTargets = new double[28];
    private long frameCount = 0;

    public VisualizerCanvas() {
        setPreferredSize(new Dimension(460, 320));
        setBackground(BG_DARK);
        for (int i = 0; i < barHeights.length; i++) {
            barHeights[i] = 0.08;
            barTargets[i] = 0.08;
        }
    }

    public void updateState(Track track, AudioEngine.State state) {
        this.track = track;
        this.state = state;
        frameCount++;

        if (state == AudioEngine.State.PLAYING) {
            discAngle += 0.045;
            if (frameCount % 3 == 0) {
                for (int i = 0; i < barTargets.length; i++) {
                    double wave = Math.sin(frameCount * 0.22 + i * 0.45) * 0.35 + 0.45;
                    double jitter = Math.random() * 0.35;
                    barTargets[i] = Math.min(1.0, Math.max(0.12, wave + jitter));
                }
            }
        } else {
            for (int i = 0; i < barTargets.length; i++) {
                barTargets[i] = state == AudioEngine.State.PAUSED ? 0.14 : 0.06;
            }
        }

        for (int i = 0; i < barHeights.length; i++) {
            barHeights[i] += (barTargets[i] - barHeights[i]) * 0.25;
        }
        repaint();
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

        // Background
        g2.setColor(BG_DARK);
        g2.fillRect(0, 0, w, h);

        // Rounded card
        int pad = 12;
        int cw = w - pad * 2;
        int ch = h - pad * 2;
        RoundRectangle2D card = new RoundRectangle2D.Double(pad, pad, cw, ch, 20, 20);
        g2.setPaint(new GradientPaint(pad, pad, CARD_TOP, pad, pad + ch, CARD_BOTTOM));
        g2.fill(card);
        g2.setColor(new Color(60, 56, 92));
        g2.setStroke(new BasicStroke(1.2f));
        g2.draw(card);

        // Vinyl disc center
        int cx = w / 2;
        int cy = pad + (int) (ch * 0.36);
        int radius = Math.min(cw, ch) / 5;
        radius = Math.max(44, Math.min(72, radius));

        // Subtle glow halo behind disc when playing
        if (state == AudioEngine.State.PLAYING) {
            g2.setColor(new Color(124, 92, 255, 40));
            g2.fill(new Ellipse2D.Double(cx - radius - 14, cy - radius - 14, (radius + 14) * 2, (radius + 14) * 2));
            g2.setColor(new Color(0, 212, 170, 28));
            g2.fill(new Ellipse2D.Double(cx - radius - 6, cy - radius - 6, (radius + 6) * 2, (radius + 6) * 2));
        }

        // Rotating disc
        Graphics2D discG = (Graphics2D) g2.create();
        discG.translate(cx, cy);
        discG.rotate(discAngle);

        discG.setColor(new Color(18, 18, 24));
        discG.fill(new Ellipse2D.Double(-radius, -radius, radius * 2, radius * 2));

        // Vinyl grooves
        discG.setColor(new Color(44, 42, 62));
        discG.setStroke(new BasicStroke(1f));
        for (int r = radius - 8; r > radius / 2; r -= 7) {
            discG.draw(new Ellipse2D.Double(-r, -r, r * 2, r * 2));
        }

        // Highlight arc
        discG.setColor(new Color(124, 92, 255, 95));
        discG.setStroke(new BasicStroke(3f));
        discG.drawArc(-radius + 10, -radius + 10, (radius - 10) * 2, (radius - 10) * 2, 20, 50);
        discG.setColor(new Color(0, 212, 170, 85));
        discG.drawArc(-radius + 10, -radius + 10, (radius - 10) * 2, (radius - 10) * 2, 200, 45);

        // Center label
        int labelR = Math.max(18, radius / 2 - 4);
        discG.setPaint(new GradientPaint(-labelR, -labelR, ACCENT_VIOLET, labelR, labelR, ACCENT_TEAL));
        discG.fill(new Ellipse2D.Double(-labelR, -labelR, labelR * 2, labelR * 2));

        discG.setColor(CARD_BOTTOM);
        discG.fill(new Ellipse2D.Double(-6, -6, 12, 12));
        discG.dispose();

        // Status pill top-right
        String statusText = state == AudioEngine.State.PLAYING ? "NOW PLAYING"
                : (state == AudioEngine.State.PAUSED ? "PAUSED" : "READY");
        Color statusColor = state == AudioEngine.State.PLAYING ? ACCENT_TEAL
                : (state == AudioEngine.State.PAUSED ? new Color(255, 196, 61) : TEXT_MUTED);
        g2.setFont(new Font("SansSerif", Font.BOLD, 10));
        FontMetrics sfm = g2.getFontMetrics();
        int sw = sfm.stringWidth(statusText) + 18;
        int sx = w - pad - sw - 14;
        int sy = pad + 14;
        g2.setColor(new Color(statusColor.getRed(), statusColor.getGreen(), statusColor.getBlue(), 34));
        g2.fillRoundRect(sx, sy, sw, 20, 10, 10);
        g2.setColor(statusColor);
        g2.drawString(statusText, sx + 9, sy + 14);

        // Format badge top-left
        String formatText = (track != null) ? track.getFormat() : "MP3 / WAV";
        g2.setFont(new Font("SansSerif", Font.BOLD, 10));
        FontMetrics ffm = g2.getFontMetrics();
        int fw = ffm.stringWidth(formatText) + 16;
        int fx = pad + 14;
        int fy = pad + 14;
        g2.setColor(new Color(124, 92, 255, 45));
        g2.fillRoundRect(fx, fy, fw, 20, 10, 10);
        g2.setColor(new Color(186, 170, 255));
        g2.drawString(formatText, fx + 8, fy + 14);

        // Track title
        String title = (track != null) ? track.getTitle() : "No Track Selected";
        g2.setFont(new Font("SansSerif", Font.BOLD, 18));
        FontMetrics tfm = g2.getFontMetrics();
        title = truncate(title, tfm, cw - 40);
        int tx = (w - tfm.stringWidth(title)) / 2;
        int ty = cy + radius + 34;
        g2.setColor(TEXT_PRIMARY);
        g2.drawString(title, tx, ty);

        // Subtitle
        String subtitle = (track != null)
                ? track.getFile().getName() + "  •  " + track.getDisplaySize()
                : "Add MP3 or WAV files from the playlist panel";
        g2.setFont(new Font("SansSerif", Font.PLAIN, 12));
        FontMetrics subFm = g2.getFontMetrics();
        subtitle = truncate(subtitle, subFm, cw - 40);
        g2.setColor(TEXT_MUTED);
        g2.drawString(subtitle, (w - subFm.stringWidth(subtitle)) / 2, ty + 20);

        // Animated equalizer bars at bottom of card
        int eqTop = ty + 38;
        int eqBottom = pad + ch - 20;
        int maxBarH = Math.max(22, eqBottom - eqTop);
        int count = barHeights.length;
        int eqW = cw - 52;
        int eqX = pad + 26;
        int gap = 4;
        int barW = Math.max(4, (eqW - gap * (count - 1)) / count);
        int totalBarsW = count * barW + (count - 1) * gap;
        int startX = eqX + (eqW - totalBarsW) / 2;

        for (int i = 0; i < count; i++) {
            int bh = Math.max(4, (int) (barHeights[i] * maxBarH));
            int bx = startX + i * (barW + gap);
            int by = eqBottom - bh;
            float ratio = (float) i / Math.max(1, count - 1);
            Color barColor = blend(ACCENT_VIOLET, ACCENT_TEAL, ratio);
            g2.setColor(barColor);
            g2.fillRoundRect(bx, by, barW, bh, 4, 4);
        }

        g2.dispose();
        g.drawImage(buffer, 0, 0, null);
    }

    private String truncate(String text, FontMetrics fm, int maxWidth) {
        if (fm.stringWidth(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int limit = text.length();
        while (limit > 0 && fm.stringWidth(text.substring(0, limit) + ellipsis) > maxWidth) {
            limit--;
        }
        return text.substring(0, limit) + ellipsis;
    }

    private Color blend(Color c1, Color c2, float t) {
        int r = (int) (c1.getRed() + (c2.getRed() - c1.getRed()) * t);
        int g = (int) (c1.getGreen() + (c2.getGreen() - c1.getGreen()) * t);
        int b = (int) (c1.getBlue() + (c2.getBlue() - c1.getBlue()) * t);
        return new Color(r, g, b);
    }
}
