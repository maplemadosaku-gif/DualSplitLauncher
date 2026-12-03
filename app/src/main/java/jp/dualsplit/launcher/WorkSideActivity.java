package jp.dualsplit.launcher;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

/**
 * 予備ルート用。仕事用プロファイル側にこのアプリを入れた場合に、
 * 個人側から呼び出されて「このプロファイルのゲーム」を起動するだけの画面。
 */
public class WorkSideActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ComponentName game = Prefs.myGame(this);
        if (game == null) {
            Toast.makeText(this, "このプロファイルのゲームが未設定です", Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(game)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Toast.makeText(this, "ゲームを起動できませんでした", Toast.LENGTH_LONG).show();
        }
        finish();
    }
}
