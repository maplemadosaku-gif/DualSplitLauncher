package jp.dualsplit.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** 設定の保存と、端末内アプリの検索まわり。 */
final class Prefs {
    /** メイプルストーリーMのパッケージ名に含まれる文字（自動選択用） */
    static final String AUTO_KEYWORD = "maplem";

    static final int DEFAULT_DELAY_MS = 1500;

    private static final String KEY_MY_COMPONENT = "my_component";
    private static final String KEY_WORK_COMPONENT = "work_component";
    private static final String KEY_DELAY = "delay_ms";

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("config", Context.MODE_PRIVATE);
    }

    /** このプロファイル（個人側 or 仕事側）で起動するゲーム */
    static ComponentName myGame(Context c) {
        String s = sp(c).getString(KEY_MY_COMPONENT, null);
        if (s == null) {
            LauncherActivityInfo auto = findAuto(listApps(c, Process.myUserHandle()));
            if (auto != null) {
                setMyGame(c, auto.getComponentName());
                return auto.getComponentName();
            }
            return null;
        }
        return ComponentName.unflattenFromString(s);
    }

    static void setMyGame(Context c, ComponentName cn) {
        sp(c).edit().putString(KEY_MY_COMPONENT, cn.flattenToString()).apply();
    }

    /** 個人側から起動する、仕事用プロファイルのゲーム */
    static ComponentName workGame(Context c) {
        String s = sp(c).getString(KEY_WORK_COMPONENT, null);
        if (s == null) {
            UserHandle work = workProfile(c);
            if (work == null) return null;
            LauncherActivityInfo auto = findAuto(listApps(c, work));
            if (auto != null) {
                setWorkGame(c, auto.getComponentName());
                return auto.getComponentName();
            }
            return null;
        }
        return ComponentName.unflattenFromString(s);
    }

    static void setWorkGame(Context c, ComponentName cn) {
        sp(c).edit().putString(KEY_WORK_COMPONENT, cn.flattenToString()).apply();
    }

    static int delayMs(Context c) {
        return sp(c).getInt(KEY_DELAY, DEFAULT_DELAY_MS);
    }

    static void setDelayMs(Context c, int ms) {
        sp(c).edit().putInt(KEY_DELAY, ms).apply();
    }

    /** 自分以外のプロファイル（＝仕事用プロファイル）を探す */
    static UserHandle workProfile(Context c) {
        LauncherApps la = c.getSystemService(LauncherApps.class);
        UserHandle me = Process.myUserHandle();
        for (UserHandle u : la.getProfiles()) {
            if (!u.equals(me)) return u;
        }
        return null;
    }

    static boolean isWorkSide(Context c) {
        return c.getSystemService(UserManager.class).isManagedProfile();
    }

    /** 指定プロファイルのホームに出てくるアプリ一覧（ゲーム候補を先頭、残りは名前順） */
    static List<LauncherActivityInfo> listApps(Context c, UserHandle user) {
        LauncherApps la = c.getSystemService(LauncherApps.class);
        List<LauncherActivityInfo> list;
        try {
            list = new ArrayList<>(la.getActivityList(null, user));
        } catch (Exception e) {
            return new ArrayList<>();
        }
        String self = c.getPackageName();
        list.removeIf(i -> i.getComponentName().getPackageName().equals(self));
        Collections.sort(list, (a, b) -> {
            boolean ma = matches(a), mb = matches(b);
            if (ma != mb) return ma ? -1 : 1;
            return a.getLabel().toString().compareToIgnoreCase(b.getLabel().toString());
        });
        return list;
    }

    private static boolean matches(LauncherActivityInfo i) {
        return i.getComponentName().getPackageName().toLowerCase(Locale.ROOT).contains(AUTO_KEYWORD);
    }

    private static LauncherActivityInfo findAuto(List<LauncherActivityInfo> list) {
        for (LauncherActivityInfo i : list) if (matches(i)) return i;
        return null;
    }

    static String label(Context c, ComponentName cn, UserHandle user) {
        if (cn == null || user == null) return "未設定";
        for (LauncherActivityInfo i : listApps(c, user)) {
            if (i.getComponentName().equals(cn)) return i.getLabel().toString();
        }
        return cn.getPackageName() + "（見つかりません）";
    }
}
