package app.skypix.tools;

import app.skypix.core.*;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.imageio.ImageIO;

/**
 * Dev tool: one sheet of widgets at the sizes phones really give them.
 * Args: out.png then any of kinds=0,14 sizes=338x158,158x158 sky=clear,rain look=light,black,clear,you at=2026-11-15T15:30 t=1200 (or 0-3000/100) opts=f,24,mph,nocats,fest,xmas,long,none u=1.5 cols=3
 */
public final class WidgetBoard {
    static Cards.Data data(String sky, String look, String at, String opts, int t) {
        boolean f = has(opts, "f"), h24 = has(opts, "24");
        Cards.Data d = Samples.data(sky, f, h24);
        if (at.length() > 0) d.nowSec = Fmt.parseLocal(at, d.weather.utcOffset);
        d.tzOffset = d.weather.utcOffset;
        d.recap = Preview.sampleRecap();
        d.anim = t < 0 ? -1 : t / 1000f;
        d.transparentDark = look.equals("clear");
        if (look.equals("glass")) d.bgAlpha = .6f;
        if (look.equals("you")) { d.youTop = 0xFF5B5F8E; d.youBottom = 0xFF434A78; d.youP0 = 0xFFBFC2FF; d.youP1 = 0xFFE0E0FF; }
        if (has(opts, "fest") || has(opts, "xmas")) d.festive = Festive.on(2026, 12, has(opts, "xmas") ? 25 : 10);
        if (has(opts, "xmas")) d.event = "xmas";
        for (String o : opts.split(",")) if (o.startsWith("ev:")) d.event = o.substring(3);
        if (has(opts, "long")) { d.place.city = "Llanfairpwllgwyngyllgogerychwyrn"; d.place.region = "Isle of Anglesey"; d.place.country = "United Kingdom"; }
        if (has(opts, "none")) d.weather = null;
        return d;
    }

    static boolean has(String list, String one) { return ("," + list + ",").contains("," + one + ","); }

    public static void main(String[] a) throws Exception {
        java.util.Map<String, String> o = new java.util.HashMap<String, String>();
        for (int i = 1; i < a.length; i++) o.put(a[i].substring(0, a[i].indexOf('=')), a[i].substring(a[i].indexOf('=') + 1));
        String opts = get(o, "opts", "");
        Glyphs.cats = !has(opts, "nocats");
        Glyphs.festiveLook = has(opts, "xmas") || has(opts, "fest") ? Festive.heroLook(Festive.on(2026, 12, has(opts, "xmas") ? 25 : 10)) : -1;
        String all = "0,2,3,4,5,6,7,9,10,11,12,13,14,15,16,18,19,20,21,22";
        java.util.List<BufferedImage> img = new java.util.ArrayList<BufferedImage>();
        java.util.List<String> name = new java.util.ArrayList<String>();
        float u = Float.parseFloat(get(o, "u", "1.5"));
        String[] ts = get(o, "t", "-1").split(",");
        if (o.containsKey("frames")) {
            String[] q = o.get("frames").split(",");
            java.util.List<String> l = new java.util.ArrayList<String>();
            for (int i = Integer.parseInt(q[0]); i <= Integer.parseInt(q[1]); i += Integer.parseInt(q[2])) l.add("" + i);
            ts = l.toArray(new String[0]);
        }
        for (String kind : get(o, "kinds", all).split(",")) for (String size : get(o, "sizes", "338x158").split(",")) for (String sky : get(o, "sky", "partly").split(","))
            for (String look : get(o, "look", "light").split(",")) for (String at : get(o, "at", "").split(",")) for (String t : ts) {
                int k = Integer.parseInt(kind), w = Integer.parseInt(size.split("x")[0]), h = Integer.parseInt(size.split("x")[1]);
                Cards.Data d = data(sky, look, at, opts, Integer.parseInt(t));
                boolean dark = look.equals("black") || look.equals("clear");
                BufferedImage b = Preview.backdrop(Math.round(w * u), Math.round(h * u), dark, dark), c = Preview.render(k, w, h, u, dark, d);
                Graphics2D g = b.createGraphics();
                g.drawImage(c, 0, 0, null);
                g.dispose();
                img.add(b);
                name.add(Cards.title(k) + " " + size + " " + sky + (look.equals("light") ? "" : " " + look) + (at.length() > 0 ? " " + at.substring(11) : "") + (t.equals("-1") ? "" : " " + t));
            }
        int cols = Integer.parseInt(get(o, "cols", "3")), W = 0, H = 0;
        java.util.List<int[]> pos = new java.util.ArrayList<int[]>();
        for (int i = 0; i < img.size(); i += cols) {
            int x = 8, tall = 0;
            for (int j = i; j < Math.min(img.size(), i + cols); j++) { pos.add(new int[]{x, H + 18}); x += img.get(j).getWidth() + 10; tall = Math.max(tall, img.get(j).getHeight()); }
            W = Math.max(W, x);
            H += tall + 24;
        }
        BufferedImage out = new BufferedImage(W, H + 6, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(0x777777));
        g.fillRect(0, 0, W, H + 6);
        g.setColor(Color.WHITE);
        for (int i = 0; i < img.size(); i++) { g.drawImage(img.get(i), pos.get(i)[0], pos.get(i)[1], null); g.drawString(name.get(i), pos.get(i)[0], pos.get(i)[1] - 4); }
        g.dispose();
        ImageIO.write(out, "png", new File(a[0]));
    }

    private static String get(java.util.Map<String, String> o, String k, String def) { return o.containsKey(k) ? o.get(k) : def; }
}
