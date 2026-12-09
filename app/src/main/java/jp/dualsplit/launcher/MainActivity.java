package jp.dualsplit.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.CrossProfileApps;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.os.Process;
import android.os.UserHandle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.function.Consumer;

/** 設定画面 */
public class MainActivity extends Activity {
    private static final String SHORTCUT_ID = "dual_split_launch";
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScrollView sv = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = dp(20);
        root.setPadding(p, p, p, p);
        sv.addView(root);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }

    private void build() {
        root.removeAllViews();
        if (Prefs.isWorkSide(this)) {
            buildWorkSide();
        } else {
            buildPersonalSide();
            refreshPinnedShortcut();
        }
    }

    // ---------- 個人側（メイン） ----------

    private void buildPersonalSide() {
        title("2窓ランチャー");
        text("個人アカウントと仕事用プロファイルのゲームを、分割画面で同時に起動します。");

        UserHandle me = Process.myUserHandle();
        UserHandle work = Prefs.workProfile(this);

        section("① 個人側のゲーム");
        text(Prefs.label(this, Prefs.myGame(this), me));
        button("選び直す", v -> pickApp(me, cn -> { Prefs.setMyGame(this, cn); build(); }));

        section("② 仕事用プロファイルのゲーム");
        if (work == null) {
            text("仕事用プロファイルが見つかりません。");
        } else {
            text(Prefs.label(this, Prefs.workGame(this), work));
            button("選び直す", v -> pickApp(work, cn -> { Prefs.setWorkGame(this, cn); build(); }));
        }

        section("③ 2つ目を起動するまでの待ち時間");
        TextView delayText = text("");
        SeekBar bar = new SeekBar(this);
        bar.setMax(45); // 500ms〜5000ms（100ms刻み）
        bar.setProgress((Prefs.delayMs(this) - 500) / 100);
        delayText.setText(delayLabel(Prefs.delayMs(this)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) {
                int ms = 500 + v * 100;
                delayText.setText(delayLabel(ms));
                if (user) Prefs.setDelayMs(MainActivity.this, ms);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        root.addView(bar);
        text("仕事用を先に開いて、この時間のあとに個人側を隣に開きます。"
                + "\n個人側が全画面で開く／開かない時は長めにしてみてください。");

        section("④ 重ねて表示の許可");
        boolean overlay = Settings.canDrawOverlays(this);
        text(overlay
                ? "許可済み ✓"
                : "未許可：個人側のゲームが開かない場合は、ここを許可してください（後から2つ目を開くために使います）");
        if (!overlay) {
            button("許可する画面を開く", v -> startActivity(new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()))));
        }

        section("⑤ 起動");
        button("テスト起動", v -> startActivity(new Intent(this, LaunchActivity.class)));
        button("ホーム画面にショートカットを作る", v -> pinShortcut());

        section("状態");
        boolean helper = !getSystemService(CrossProfileApps.class).getTargetUserProfiles().isEmpty();
        text("仕事用プロファイル：" + (work == null ? "なし" : "あり")
                + "\n仕事用側にこのアプリ：" + (helper ? "あり（予備ルート使用可）" : "なし（通常は不要）"));
    }

    // ---------- 仕事用プロファイル側（予備ルート用） ----------

    private void buildWorkSide() {
        title("2窓ランチャー（仕事用側）");
        text("こちらは仕事用プロファイル側の設定です。個人側から直接起動できない場合の予備として使います。");
        UserHandle me = Process.myUserHandle();
        section("このプロファイルで起動するゲーム");
        text(Prefs.label(this, Prefs.myGame(this), me));
        button("選び直す", v -> pickApp(me, cn -> { Prefs.setMyGame(this, cn); build(); }));
    }

    // ---------- 共通部品 ----------

    private void pickApp(UserHandle user, Consumer<ComponentName> onPicked) {
        List<LauncherActivityInfo> apps = Prefs.listApps(this, user);
        if (apps.isEmpty()) {
            Toast.makeText(this, "アプリ一覧を取得できませんでした", Toast.LENGTH_LONG).show();
            return;
        }
        String[] labels = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            labels[i] = apps.get(i).getLabel() + "\n" + apps.get(i).getComponentName().getPackageName();
        }
        new AlertDialog.Builder(this)
                .setTitle("ゲームを選択")
                .setItems(labels, (d, which) -> onPicked.accept(apps.get(which).getComponentName()))
                .setNegativeButton("キャンセル", null)
                .show();
    }

    private void pinShortcut() {
        ShortcutManager sm = getSystemService(ShortcutManager.class);
        if (sm == null || !sm.isRequestPinShortcutSupported()) {
            Toast.makeText(this, "このホームアプリはショートカット作成に対応していません", Toast.LENGTH_LONG).show();
            return;
        }
        sm.requestPinShortcut(shortcutInfo(), null);
    }

    private ShortcutInfo shortcutInfo() {
        ComponentName game = Prefs.myGame(this);
        boolean maple = game != null && game.getPackageName().contains(Prefs.AUTO_KEYWORD);
        String shortLabel = maple ? "メイプル2窓" : "2窓起動";

        Intent intent = new Intent(this, LaunchActivity.class).setAction(Intent.ACTION_VIEW);
        return new ShortcutInfo.Builder(this, SHORTCUT_ID)
                .setShortLabel(shortLabel)
                .setLongLabel("個人＋仕事用を2窓で起動")
                .setIcon(ShortcutIcon.build(this))
                .setIntent(intent)
                .build();
    }

    /** 作成済みのショートカットのアイコンを、今のゲーム設定に合わせて更新する */
    private void refreshPinnedShortcut() {
        try {
            ShortcutManager sm = getSystemService(ShortcutManager.class);
            if (sm == null) return;
            for (ShortcutInfo si : sm.getPinnedShortcuts()) {
                if (SHORTCUT_ID.equals(si.getId())) {
                    sm.updateShortcuts(java.util.Collections.singletonList(shortcutInfo()));
                    return;
                }
            }
        } catch (Exception ignored) {
        }
    }

    private String delayLabel(int ms) {
        return String.format("%.1f 秒", ms / 1000f);
    }

    private void title(String s) {
        TextView tv = text(s);
        tv.setTextSize(24);
    }

    private void section(String s) {
        TextView tv = text(s);
        tv.setTextSize(18);
        tv.setPadding(0, dp(24), 0, dp(4));
    }

    private TextView text(String s) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(15);
        tv.setPadding(0, dp(4), 0, dp(4));
        root.addView(tv);
        return tv;
    }

    private void button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        root.addView(b);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
