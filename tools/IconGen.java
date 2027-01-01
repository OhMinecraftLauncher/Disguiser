import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Host-side icon generator for Disguiser.
 * Draws the droplet-with-eyes glyph on a rounded purple squircle.
 * Usage: java IconGen <size> <out.png> [rounded]
 */
public class IconGen {

    public static void main(String[] args) throws Exception {
        int size = Integer.parseInt(args[0]);
        String out = args[1];
        boolean rounded = args.length < 3 || !"square".equals(args[2]);
        BufferedImage img = render(size, rounded);
        File f = new File(out);
        if (f.getParentFile() != null) f.getParentFile().mkdirs();
        ImageIO.write(img, "png", f);
        System.out.println("wrote " + out + " " + size + "x" + size);
    }

    public static BufferedImage render(int size, boolean rounded) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        Shape clip = rounded
                ? new RoundRectangle2D.Float(0, 0, size, size, size * 0.44f, size * 0.44f)
                : new java.awt.Rectangle(0, 0, size, size);
        g.setClip(clip);

        // background gradient
        GradientPaint bg = new GradientPaint(0, 0, new Color(0xFF8B6CFF, true), size, size, new Color(0xFF4433C4, true));
        g.setPaint(bg);
        g.fill(new java.awt.Rectangle(0, 0, size, size));

        // subtle top-left glow
        RadialGradientPaint glow = new RadialGradientPaint(
                new Point2D(size * 0.22f, size * 0.14f), size * 0.8f,
                new float[]{0f, 1f}, new Color[]{new Color(255, 255, 255, 46), new Color(255, 255, 255, 0)});
        g.setPaint(glow);
        g.fill(new java.awt.Rectangle(0, 0, size, size));

        // droplet body
        float cx = size * 0.5f;
        Ellipse2D circle = new Ellipse2D.Float(cx - size * 0.235f, size * 0.355f, size * 0.47f, size * 0.47f);
        Path2D tip = new Path2D.Float();
        tip.moveTo(cx, size * 0.155f);
        tip.curveTo(cx + size * 0.09f, size * 0.24f, cx + size * 0.235f, size * 0.40f, cx + size * 0.235f, size * 0.59f);
        tip.lineTo(cx - size * 0.235f, size * 0.59f);
        tip.curveTo(cx - size * 0.235f, size * 0.40f, cx - size * 0.09f, size * 0.24f, cx, size * 0.155f);
        tip.closePath();
        Area drop = new Area(circle);
        drop.add(new Area(tip));

        g.setColor(new Color(255, 255, 255, 245));
        g.fill(drop);

        // eyes (cut in background colour)
        g.setColor(new Color(0xFF4C3BD0, true));
        float eyeR = size * 0.048f;
        g.fill(new Ellipse2D.Float(cx - size * 0.095f - eyeR, size * 0.585f - eyeR, eyeR * 2, eyeR * 2));
        g.fill(new Ellipse2D.Float(cx + size * 0.095f - eyeR, size * 0.585f - eyeR, eyeR * 2, eyeR * 2));

        g.dispose();
        return img;
    }

    static class Point2D extends java.awt.geom.Point2D.Float {
        Point2D(float x, float y) { super(x, y); }
    }
}
