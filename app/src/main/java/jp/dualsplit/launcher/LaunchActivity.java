package jp.dualsplit.launcher;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.content.pm.CrossProfileApps;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.os.UserManager;
import android.util.Log;
import android.view.Gravity;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * ショートカットから呼ばれる本体。
 *
 * 流れ：
 *  1. 個人側ゲームを「隣に開く」フラグ付きで起動 → この画面とゲームで分割画面になる
 *  2. 少し待ってから、この画面がいる側に仕事用ゲームを起動 → この画面が仕事用ゲームに置き換わる
 *  3. この画面は役目を終えたら自動で閉じる
 */
public class LaunchActivity extends Activity {
    private static final String TAG = "DualSplit";
    private static final long FIRST_DELAY_MS = 150;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean secondLaunched = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView tv = new TextView(this);
        tv.setText("2窓で起動中…");
        tv.setTextSize(20);
        tv.setGravity(Gravity.CENTER);
        setContentView(tv);

        ComponentName personal = Prefs.myGame(this);
        if (personal == null) {
            toast("個人側のゲームが未設定です。設定画面で選んでください");
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        Intent first = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(personal)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);

        int delay = Prefs.delayMs(this);
        handler.postDelayed(() -> {
            try {
                startActivity(first);
            } catch (Exception e) {
                Log.w(TAG, "first launch failed", e);
                toast("個人側のゲームを起動できませんでした");
                finish();
            }
        }, FIRST_DELAY_MS);

        handler.postDelayed(this::launchSecond, FIRST_DELAY_MS + delay);
        // 念のため、一定時間後には必ず閉じる
        handler.postDelayed(this::finish, FIRST_DELAY_MS + delay + 6000);
    }

    private void launchSecond() {
        if (isFinishing()) return;
        secondLaunched = true;
        String err = launchWorkGame();
        if (err != null) {
            toast(err);
            finish();
        }
    }

    /** 仕事用プロファイルのゲームを起動。失敗時はエラーメッセージを返す */
    private String launchWorkGame() {
        UserHandle work = Prefs.workProfile(this);
        if (work == null) return "仕事用プロファイルが見つかりません";

        UserManager um = getSystemService(UserManager.class);
        if (um.isQuietModeEnabled(work)) {
            return "仕事用アプリがオフになっています。オンにしてからもう一度押してください";
        }

        // ルート1：個人側から直接、仕事用プロファイルのゲームを起動
        ComponentName workGame = Prefs.workGame(this);
        if (workGame != null) {
            try {
                getSystemService(LauncherApps.class).startMainActivity(workGame, work, null, null);
                return null;
            } catch (Exception e) {
                Log.w(TAG, "LauncherApps launch failed, trying cross-profile helper", e);
            }
        }

        // ルート2（予備）：仕事用プロファイルにもこのアプリが入っていれば、そちら経由で起動
        CrossProfileApps cpa = getSystemService(CrossProfileApps.class);
        List<UserHandle> targets = cpa.getTargetUserProfiles();
        if (!targets.isEmpty()) {
            try {
                cpa.startMainActivity(new ComponentName(this, WorkSideActivity.class), targets.get(0));
                return null;
            } catch (Exception e) {
                Log.w(TAG, "cross-profile launch failed", e);
            }
        }
        return "仕事用のゲームを起動できませんでした（設定画面で仕事用ゲームを確認してください）";
    }

    @Override
    protected void onStop() {
        super.onStop();
        // 仕事用ゲームに置き換わって見えなくなったら閉じる
        if (secondLaunched) finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void toast(String s) {
        Toast.makeText(getApplicationContext(), s, Toast.LENGTH_LONG).show();
    }
}
