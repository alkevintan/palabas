import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Draws the cinema marquee: java tools/Marquee.java <font.ttf> <banner.png> <icon.png> */
public class Marquee {
    static final Color CURTAIN = new Color(0x2A0A12), FRAME = new Color(0x5C1524), BULB = new Color(0xFFC247),
            LIGHTBOX = new Color(0xFFF6E0), LETTER = new Color(0x2A0A12);

    /** A bulb-lined frame around a lit panel; returns the panel. */
    static Rectangle2D sign(Graphics2D g, double x, double y, double w, double h, double edge, int across, int down) {
        g.setColor(FRAME);
        g.fill(new RoundRectangle2D.Double(x, y, w, h, edge, edge));
        g.setColor(BULB);
        double c = edge / 2, r = edge * 0.2;
        for (int i = 0; i < across; i++) {
            double bx = x + c + (w - edge) * i / (across - 1);
            g.fill(new Ellipse2D.Double(bx - r, y + c - r, 2 * r, 2 * r));
            g.fill(new Ellipse2D.Double(bx - r, y + h - c - r, 2 * r, 2 * r));
        }
        for (int i = 1; i < down - 1; i++) {
            double by = y + c + (h - edge) * i / (down - 1);
            g.fill(new Ellipse2D.Double(x + c - r, by - r, 2 * r, 2 * r));
            g.fill(new Ellipse2D.Double(x + w - c - r, by - r, 2 * r, 2 * r));
        }
        Rectangle2D panel = new Rectangle2D.Double(x + edge, y + edge, w - 2 * edge, h - 2 * edge);
        g.setColor(LIGHTBOX);
        g.fill(panel);
        return panel;
    }

    static Graphics2D canvas(BufferedImage image) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(CURTAIN);
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        return g;
    }

    public static void main(String[] args) throws Exception {
        Font font = Font.createFont(Font.TRUETYPE_FONT, new File(args[0]));

        BufferedImage banner = new BufferedImage(640, 360, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas(banner);
        Rectangle2D panel = sign(g, 50, 75, 540, 210, 36, 14, 6);
        Shape word = font.deriveFont(118f).createGlyphVector(g.getFontRenderContext(), "PALABAS").getOutline();
        Rectangle2D b = word.getBounds2D();
        g.setColor(LETTER);
        g.translate(panel.getCenterX() - b.getCenterX(), panel.getCenterY() - b.getCenterY());
        g.fill(word);
        ImageIO.write(banner, "png", new File(args[1]));

        BufferedImage icon = new BufferedImage(320, 320, BufferedImage.TYPE_INT_RGB);
        g = canvas(icon);
        panel = sign(g, 36, 56, 248, 208, 32, 8, 7);
        double cx = panel.getCenterX() + 6, cy = panel.getCenterY();
        Path2D play = new Path2D.Double();
        play.moveTo(cx - 36, cy - 46);
        play.lineTo(cx + 42, cy);
        play.lineTo(cx - 36, cy + 46);
        play.closePath();
        g.setColor(LETTER);
        g.fill(play);
        ImageIO.write(icon, "png", new File(args[2]));
    }
}
