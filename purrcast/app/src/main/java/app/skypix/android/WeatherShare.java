package app.skypix.android;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.widget.Toast;

import app.skypix.core.Cards;
import app.skypix.core.Weather;
import app.skypix.core.Wmo;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * "Share this weather": draws a portrait weather card as a picture and opens the system share sheet.
 * The picture goes to Pictures/Purrcast (Android 10+, no permission needed); older phones share the text only.
 */
final class WeatherShare {
    private WeatherShare() {}

    static final int W = 1080, H = 1500;

    static void share(Activity a) {
        Cards.Data d = Store.data(a);
        if (!d.ready()) {
            Toast.makeText(a, "No weather to share yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        String text = text(d);
        try {
            if (Build.VERSION.SDK_INT < 29) throw new UnsupportedOperationException("needs MediaStore pending-free insert");
            Bitmap b = render(a, d);
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, "purrcast-" + new SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(new Date()) + ".png");
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Purrcast");
            Uri u = a.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            OutputStream os = a.getContentResolver().openOutputStream(u);
            try {
                b.compress(Bitmap.CompressFormat.PNG, 100, os);
            } finally {
                os.close();
            }
            Intent send = new Intent(Intent.ACTION_SEND).setType("image/png")
                    .putExtra(Intent.EXTRA_STREAM, u)
                    .putExtra(Intent.EXTRA_TEXT, text)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(Intent.createChooser(send, "Share this weather"));
        } catch (Throwable t) {
            try {
                a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share this weather"));
            } catch (Throwable t2) {
                Toast.makeText(a, "No app found to share with.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    static String text(Cards.Data d) {
        Weather.Now n = d.weather.now(d.nowSec);
        return d.place.shortName() + ": " + d.units.tUnit(n.temp) + ", " + Wmo.label(n.code).toLowerCase(Locale.US)
                + ". High " + d.units.t(d.weather.todayMax(d.nowSec)) + ", low " + d.units.t(d.weather.todayMin(d.nowSec)) + ". Sent from Purrcast.";
    }

    /** The portrait picture: a sky-tinted backdrop, the big Now card, and a quiet footer. */
    static Bitmap render(Context c, Cards.Data d) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        int sky = Cards.skyTop(d);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, H, (sky & 0x00FFFFFF) | 0xFF000000, 0xFF05070C, Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, W, H, p);
        p.setShader(null);
        float u = 3f;
        cv.save();
        cv.translate(90, 110);
        Cards.Data cd = d;
        cd.anim = -1;
        cd.transparentDark = false;   // a picture has no wallpaper to look through to
        cd.bgAlpha = 1;
        Cards.render(new AndroidGfx(cv).ownFonts(c), Cards.NOW, 300, 400, u, false, cd);
        cv.restore();
        p.setColor(0xCCFFFFFF);
        p.setTypeface(Kit.display(c));
        p.setTextSize(44);
        cv.drawText("Purrcast", 90, H - 96, p);
        p.setColor(0x99FFFFFF);
        p.setTypeface(Kit.face(c, false));
        p.setTextSize(34);
        cv.drawText(new SimpleDateFormat("EEEE d MMMM, h:mm a", Locale.getDefault()).format(new Date()), 90, H - 48, p);
        return b;
    }
}
