package app.skypix.tools;

import app.skypix.core.Gfx;

import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Deque;

/** JVM backend for {@link Gfx}, used only by the preview/icon tools. */
final class AwtGfx implements Gfx {
    final BufferedImage img;
    private final Graphics2D g;
    private final Deque<Shape> clips = new ArrayDeque<Shape>();
    private final String family;

    AwtGfx(int w, int h, String family) {
        this.family = family;
        img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    private static Color c(int argb) {
        return new Color(argb, true);
    }

    private static final Font[] OWN = new Font[3];

    /** The fonts the app ships, read from its resources. */
    private static Font own(int font) {
        int i = font == FONT_BLACK ? 0 : font == FONT_BOLD ? 1 : 2;
        try {
            if (OWN[i] == null) OWN[i] = Font.createFont(Font.TRUETYPE_FONT, new java.io.File("app/src/main/res/font/" + new String[]{"anybody", "recursive_bold", "recursive"}[i] + ".ttf"));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return OWN[i];
    }

    private Font font(int font, float size) {
        if (family.equals("own")) return own(font).deriveFont(size);
        int style = (font == FONT_BOLD || font == FONT_BLACK) ? Font.BOLD : Font.PLAIN;
        return new Font(family, style, 1).deriveFont(style, size);
    }

    @Override public void fillRect(float l, float t, float r, float b, int argb) {
        g.setPaint(c(argb));
        // like Android: bands of colour meet without a seam
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.fill(new Rectangle2D.Float(l, t, r - l, b - t));
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    @Override public void fillRoundRect(float l, float t, float r, float b, float rad, int argb) {
        g.setPaint(c(argb));
        g.fill(new RoundRectangle2D.Float(l, t, r - l, b - t, rad * 2, rad * 2));
    }

    @Override public void strokeRoundRect(float l, float t, float r, float b, float rad, float width, int argb) {
        g.setPaint(c(argb));
        g.setStroke(new java.awt.BasicStroke(width));
        g.draw(new RoundRectangle2D.Float(l, t, r - l, b - t, rad * 2, rad * 2));
    }

    @Override public void fillRoundRectGradient(float l, float t, float r, float b, float rad, int top, int bottom) {
        g.setPaint(new GradientPaint(0, t, c(top), 0, b, c(bottom)));
        g.fill(new RoundRectangle2D.Float(l, t, r - l, b - t, rad * 2, rad * 2));
    }

    @Override public void fillCircle(float cx, float cy, float r, int argb) {
        g.setPaint(c(argb));
        g.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
    }

    @Override public void glow(float cx, float cy, float r, int argb) {
        Color a = c(argb);
        Color z = new Color(a.getRed(), a.getGreen(), a.getBlue(), 0);
        g.setPaint(new RadialGradientPaint(cx, cy, r, new float[]{0f, 1f}, new Color[]{a, z}));
        g.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
    }

    @Override public void line(float x1, float y1, float x2, float y2, float width, int argb) {
        g.setPaint(c(argb));
        g.setStroke(new java.awt.BasicStroke(width, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Float(x1, y1, x2, y2));
    }

    private static final java.util.HashMap<String, java.awt.image.BufferedImage> EMOJI = new java.util.HashMap<String, java.awt.image.BufferedImage>();

    @Override public void emoji(String name, float x, float y, float size) {
        java.awt.image.BufferedImage b = EMOJI.get(name);
        if (b == null) {
            try {
                b = javax.imageio.ImageIO.read(new java.io.File("app/src/main/res/drawable-nodpi/cat_" + name + ".png"));
            } catch (Exception e) {
                return;
            }
            EMOJI.put(name, b);
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        picture(b, x, y, size, size);
    }

    @Override public boolean hasEmoji(String name) {
        return EMOJI.get(name) != null || new java.io.File("app/src/main/res/drawable-nodpi/cat_" + name + ".png").exists();
    }

    @Override public void emojiFit(String name, float x, float y, float w, float h) {
        java.awt.image.BufferedImage b = EMOJI.get(name);
        if (b == null) {
            try {
                b = javax.imageio.ImageIO.read(new java.io.File("app/src/main/res/drawable-nodpi/cat_" + name + ".png"));
            } catch (Exception e) {
                return;
            }
            EMOJI.put(name, b);
        }
        float k = Math.min(w / b.getWidth(), h / b.getHeight());
        float dw = b.getWidth() * k, dh = b.getHeight() * k;
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        picture(b, x + (w - dw) / 2f, y + (h - dh) / 2f, dw, dh);
    }

    @Override public void fillPolygon(float[] xs, float[] ys, int argb) {
        java.awt.geom.Path2D.Float pp = new java.awt.geom.Path2D.Float();
        pp.moveTo(xs[0], ys[0]);
        for (int i = 1; i < xs.length; i++) pp.lineTo(xs[i], ys[i]);
        pp.closePath();
        g.setPaint(c(argb));
        g.fill(pp);
    }

    @Override public void crescent(float cx, float cy, float r, int argb) {
        java.awt.geom.Area a = new java.awt.geom.Area(new java.awt.geom.Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
        float r2 = r * 0.82f, cx2 = cx + r * 0.52f, cy2 = cy - r * 0.26f;
        a.subtract(new java.awt.geom.Area(new java.awt.geom.Ellipse2D.Float(cx2 - r2, cy2 - r2, 2 * r2, 2 * r2)));
        g.setPaint(c(argb));
        g.fill(a);
    }

    @Override public void text(String s, float x, float y, float size, int font, int align, int argb) {
        Font f = font(font, size);
        g.setFont(f);
        g.setPaint(c(argb));
        float w = textWidth(s, size, font);
        float ox = align == CENTER ? x - w / 2 : align == RIGHT ? x - w : x;
        g.drawString(s, ox, y);
    }

    @Override public float textWidth(String s, float size, int font) {
        Font f = font(font, size);
        return (float) f.getStringBounds(s, new FontRenderContext(null, true, true)).getWidth();
    }

    @Override public void sprite(int[] argb, int w, int h, float x, float y, int cell) {
        BufferedImage tmp = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        tmp.setRGB(0, 0, w, h, argb, 0, w);
        Object old = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(tmp, Math.round(x), Math.round(y), w * cell, h * cell, null);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, old == null ? RenderingHints.VALUE_INTERPOLATION_BILINEAR : old);
    }

    @Override public void clipRoundRect(float l, float t, float r, float b, float rad) {
        clips.push(g.getClip() == null ? new Rectangle2D.Float(-1e6f, -1e6f, 2e6f, 2e6f) : g.getClip());
        RoundRectangle2D.Float box = new RoundRectangle2D.Float(l, t, r - l, b - t, rad * 2, rad * 2);
        // the outline of the whole card is cut smoothly at the end; Java's own clip has jagged corners
        if (clips.size() == 1) round = g.getTransform().createTransformedShape(box);
        else g.clip(box);
    }

    private Shape round;

    @Override public void restoreClip() {
        if (clips.isEmpty()) return;
        g.setClip(clips.pop());
        if (!clips.isEmpty() || round == null) return;
        BufferedImage mask = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D m = mask.createGraphics();
        m.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        m.fill(round);
        m.dispose();
        Graphics2D q = img.createGraphics();
        q.setComposite(java.awt.AlphaComposite.DstIn);
        q.drawImage(mask, 0, 0, null);
        q.dispose();
        round = null;
    }

    /** Shrinks in halves first, so small pictures stay clean. */
    private void picture(BufferedImage b, float x, float y, float w, float h) {
        double real = w * Math.abs(g.getTransform().getScaleX());
        while (b.getWidth() > real * 2 && b.getWidth() > 16) {
            BufferedImage half = new BufferedImage(b.getWidth() / 2, b.getHeight() / 2, BufferedImage.TYPE_INT_ARGB);
            Graphics2D q = half.createGraphics();
            q.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            q.drawImage(b, 0, 0, half.getWidth(), half.getHeight(), null);
            q.dispose();
            b = half;
        }
        java.awt.geom.AffineTransform at = java.awt.geom.AffineTransform.getTranslateInstance(x, y);
        at.scale(w / b.getWidth(), h / b.getHeight());
        g.drawImage(b, at, null);
    }

    private final Deque<Object[]> saved = new ArrayDeque<Object[]>();

    @Override public void push(float dx, float dy, float sx, float sy, float degrees) {
        saved.push(new Object[]{g.getTransform(), g.getClip()});
        g.translate(dx, dy);
        if (degrees != 0) g.rotate(Math.toRadians(degrees));
        g.scale(sx, sy);
    }

    @Override public void pop() {
        Object[] o = saved.pop();
        g.setTransform((java.awt.geom.AffineTransform) o[0]);
        g.setClip((Shape) o[1]);
    }

    int depth() { return saved.size() + clips.size(); }

    @Override public void clipRect(float l, float t, float r, float b) { g.clip(new Rectangle2D.Float(l, t, r - l, b - t)); }

    private static final java.util.HashMap<String, java.awt.geom.Path2D.Float> PATHS = new java.util.HashMap<String, java.awt.geom.Path2D.Float>();

    static java.awt.geom.Path2D.Float path(String d) {
        java.awt.geom.Path2D.Float p = PATHS.get(d);
        if (p != null) return p;
        final java.awt.geom.Path2D.Float q = new java.awt.geom.Path2D.Float(java.awt.geom.Path2D.WIND_NON_ZERO);
        app.skypix.core.PathText.read(d, new app.skypix.core.PathText.Sink() {
            @Override public void move(float x, float y) { q.moveTo(x, y); }
            @Override public void line(float x, float y) { q.lineTo(x, y); }
            @Override public void quad(float ax, float ay, float x, float y) { q.quadTo(ax, ay, x, y); }
            @Override public void cubic(float ax, float ay, float bx, float by, float x, float y) { q.curveTo(ax, ay, bx, by, x, y); }
            @Override public void close() { q.closePath(); }
        });
        PATHS.put(d, q);
        return q;
    }

    @Override public void fillPath(String d, int argb) {
        g.setPaint(c(argb));
        g.fill(path(d));
    }

    @Override public void strokePath(String d, float width, int argb) {
        g.setPaint(c(argb));
        g.setStroke(new java.awt.BasicStroke(width, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
        g.draw(path(d));
    }

    void dispose() {
        g.dispose();
    }
}
