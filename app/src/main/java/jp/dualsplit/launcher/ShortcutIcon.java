package jp.dualsplit.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Process;
import android.os.UserHandle;

/**
 * ショートカット用のアイコンを、選んだゲームのアイコンから作る。
 * 左に個人側、右に仕事用（カバンマーク付き）のゲームアイコンを並べ、
 * 下にアプリのオレンジ／水色のバーを付ける。
 */
final class ShortcutIcon {
    // アダプティブアイコンは 108 単位のうち中央 66 単位が見える範囲
    private static final int SIZE = 432;
    private static final float ICON = 112f;
    private static final float GAP = 12f;

    private ShortcutIcon() {}

    static Icon build(Context c) {
        Drawable left = loadIcon(c, Prefs.myGame(c), Process.myUserHandle());
        UserHandle work = Prefs.workProfile(c);
        Drawable right = loadIcon(c, Prefs.workGame(c), work);
        if (left == null && right == null) {
            return Icon.createWithResource(c, R.mipmap.ic_launcher);
        }
        if (left == null) left = right;
        if (right == null) right = left;

        Bitmap bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        cv.drawColor(0xFF1F2A44);

        float total = ICON * 2 + GAP;
        float x0 = (SIZE - total) / 2f;
        float y0 = (SIZE - ICON) / 2f - 10f;
        drawRounded(cv, left, x0, y0);
        drawRounded(cv, right, x0 + ICON + GAP, y0);

        Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        float by = y0 + ICON + 12f;
        float inset = 18f;
        bar.setColor(0xFFFF9A3C);
        cv.drawRoundRect(new RectF(x0 + inset, by, x0 + ICON - inset, by + 9f), 5f, 5f, bar);
        bar.setColor(0xFF4FC3F7);
        float rx = x0 + ICON + GAP;
        cv.drawRoundRect(new RectF(rx + inset, by, rx + ICON - inset, by + 9f), 5f, 5f, bar);

        return Icon.createWithAdaptiveBitmap(bmp);
    }

    private static void drawRounded(Canvas cv, Drawable d, float x, float y) {
        cv.save();
        Path clip = new Path();
        clip.addRoundRect(new RectF(x, y, x + ICON, y + ICON), 24f, 24f, Path.Direction.CW);
        cv.clipPath(clip);
        cv.drawColor(Color.WHITE);
        d.setBounds((int) x, (int) y, (int) (x + ICON), (int) (y + ICON));
        d.draw(cv);
        cv.restore();
    }

    /** 仕事用プロファイルのアプリはカバンマーク付きのアイコンになる */
    private static Drawable loadIcon(Context c, ComponentName cn, UserHandle user) {
        if (cn == null || user == null) return null;
        try {
            LauncherApps la = c.getSystemService(LauncherApps.class);
            for (LauncherActivityInfo i : la.getActivityList(cn.getPackageName(), user)) {
                if (i.getComponentName().equals(cn)) return i.getBadgedIcon(0);
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
