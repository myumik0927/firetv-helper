package local.tvdashboard.phone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.net.ConnectException;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.List;
import java.util.Set;

import local.tvdashboard.AdbClient;
import local.tvdashboard.AdbKeys;
import local.tvdashboard.Registrar;
import local.tvdashboard.Updater;

/** ボタンを押すと、同じWi-FiのFire TVを探してスクリーンセーバーに登録する。 */
public class MainActivity extends Activity {
    private static final int REGISTER = 0, SLEEP = 1, RESTORE = 2, PORT = 5555;
    private LinearLayout box, buttons;
    private TextView message;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(40), dp(24), dp(40));
        text(box, "Fire TV かんたん登録", 24, Color.WHITE);
        text(box, "「ニュースと天気」をFire TVのスクリーンセーバーにします。", 16, Color.LTGRAY);
        text(box, "押す前に\n1. テレビに「ニュースと天気」を入れておく\n2. Fire TVの「設定 → My Fire TV → 開発者オプション」で「ADBデバッグ」をオンにする\n"
                + "3. スマホをFire TVと同じWi-Fiにつなぐ", 16, Color.WHITE);
        buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.VERTICAL);
        box.addView(buttons);
        message = text(box, "", 18, Color.rgb(255, 200, 97));
        message.setPadding(0, dp(12), 0, dp(24));
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(8, 12, 18));
        scroll.addView(box);
        setContentView(scroll);
        menu();
        if (state == null) checkUpdate();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(LinearLayout to, String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setLineSpacing(dp(3), 1);
        t.setPadding(0, 0, 0, dp(16));
        to.addView(t);
        return t;
    }

    private void button(String label, boolean main, final Runnable action) {
        Button b = new Button(this);
        b.setText(label); b.setTextSize(main ? 20 : 16); b.setTextColor(Color.WHITE); b.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(main ? Color.rgb(28, 98, 178) : Color.rgb(30, 42, 58));
        bg.setCornerRadius(dp(10));
        b.setBackground(bg);
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { action.run(); } });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(main ? 68 : 50));
        p.bottomMargin = dp(10);
        buttons.addView(b, p);
    }

    private Runnable searching(final int job) { return new Runnable() { @Override public void run() { search(job); } }; }

    private void menu() {
        buttons.removeAllViews();
        button("スクリーンセーバーに登録する", true, searching(REGISTER));
        button("勝手にスリープしないようにする", false, searching(SLEEP));
        button("元に戻す", false, searching(RESTORE));
        button("このアプリをアップデート（今は" + Updater.installed(this).versionName + "）", false, new Runnable() { @Override public void run() { update(); } });
    }

    private void busy(String s) { buttons.removeAllViews(); message.setText(s); }

    private void done(final String s) {
        runOnUiThread(new Runnable() { @Override public void run() {
            if (isDestroyed()) return;
            menu();
            message.setText(s);
        } });
    }

    /** 新しい版があれば知らせる。確認できないときは何もしない。 */
    private void checkUpdate() {
        new Thread() { @Override public void run() {
            try {
                final Updater.Release r = Updater.latest(MainActivity.this);
                if (r.code <= Updater.installed(MainActivity.this).versionCode) return;
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (!isDestroyed() && message.length() == 0) message.setText("新しい版 " + r.name + " があります。「このアプリをアップデート」で更新できます。");
                } });
            } catch (IOException | RuntimeException e) { Log.w("TvSetup", "update check", e); }
        } }.start();
    }

    private void update() {
        busy("新しい版を確認しています…");
        new Thread() { @Override public void run() {
            try {
                Updater.Release r = Updater.latest(MainActivity.this);
                if (r.code <= Updater.installed(MainActivity.this).versionCode) { done("最新の版です。"); return; }
                if (!Updater.allowed(MainActivity.this)) {
                    done("新しい版 " + r.name + " があります。\n開いた設定画面で、このアプリからのインストールを許可して、もう一度「このアプリをアップデート」を押してください。");
                    open(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())),
                            "スマホの設定で、このアプリの「不明なアプリのインストール」を許可して、もう一度押してください。");
                    return;
                }
                Intent install = Updater.download(MainActivity.this, r);
                done("インストールの画面で「更新」を押してください。\n" + r.name + "：" + r.notes);
                open(install, "インストール画面を開けません。手順ページからダウンロードし直してください。");
            } catch (IOException | RuntimeException e) {
                Log.w("TvSetup", "update", e);
                done("更新できませんでした：" + e.getMessage());
            }
        } }.start();
    }

    private void open(final Intent i, final String failed) {
        runOnUiThread(new Runnable() { @Override public void run() {
            try { startActivity(i); } catch (RuntimeException e) { message.setText(failed); }
        } });
    }

    private void search(final int job) {
        busy("Fire TVを探しています…");
        new Thread() { @Override public void run() {
            try {
                Set<String> nets = Finder.prefixes();
                if (nets.isEmpty()) { done("Wi-Fiにつながっていません。Fire TVと同じWi-Fiにつないでください。"); return; }
                final List<String> found = Finder.find(nets, PORT);
                runOnUiThread(new Runnable() { @Override public void run() { if (!isDestroyed()) choose(job, found); } });
            } catch (IOException | InterruptedException | RuntimeException e) {
                Log.w("TvSetup", "search", e);
                done("探せませんでした：" + e.getMessage());
            }
        } }.start();
    }

    private void choose(final int job, List<String> found) {
        if (found.size() == 1) { run(job, found.get(0)); return; }
        menu();
        if (found.isEmpty()) {
            message.setText("Fire TVが見つかりません。\n\n・「ADBデバッグ」がオンか\n・スマホが同じWi-Fiか（ゲスト用Wi-Fiやモバイル通信ではないか）\n・スマホのVPNがオフか\n\nを確認して、もう一度押してください。");
            button("IPアドレスを入力してつなぐ", false, new Runnable() { @Override public void run() { ask(job); } });
            return;
        }
        buttons.removeAllViews();
        message.setText("複数見つかりました。1つ選ぶと、そのテレビに許可画面が出ます。違うテレビに出たら「キャンセル」を選び、別の番号を試してください。");
        for (final String ip : found) button(ip, true, new Runnable() { @Override public void run() { MainActivity.this.run(job, ip); } });
        button("やめる", false, new Runnable() { @Override public void run() { menu(); message.setText(""); } });
    }

    private void ask(final int job) {
        final EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_PHONE);
        e.setHint("192.168.1.23");
        new AlertDialog.Builder(this).setTitle("Fire TVのIPアドレス")
                .setMessage("Fire TVの「設定 → My Fire TV → バージョン情報 → ネットワーク」に出ています。").setView(e)
                .setNegativeButton("やめる", null)
                .setPositiveButton("つなぐ", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) {
                    String ip = e.getText().toString().trim();
                    if (ip.matches("\\d{1,3}(\\.\\d{1,3}){3}")) run(job, ip); else message.setText("IPアドレスの形が違います。例：192.168.1.23");
                } }).show();
    }

    private void run(final int job, final String ip) {
        busy("つないでいます…\n\n【テレビを見てください】\n許可を求める画面が出たら、リモコンで「OK」を選んでください。");
        final Context app = getApplicationContext();
        new Thread() { @Override public void run() {
            AdbClient adb = null;
            String result;
            try {
                KeyPair k = AdbKeys.load(app);
                adb = new AdbClient(ip, PORT, (RSAPrivateKey) k.getPrivate(), (RSAPublicKey) k.getPublic(), 90000);
                TvSetup tv = new TvSetup(adb, new TvSetup.Stores() {
                    @Override public Registrar.Store of(String serial) { return new Prefs(app, serial); }
                });
                result = job == REGISTER ? tv.register() : job == SLEEP ? tv.neverSleep() : tv.restore();
            } catch (ConnectException e) {
                result = "Fire TVにつながりません。「ADBデバッグ」がオンか確認してください。";
            } catch (IOException | GeneralSecurityException | RuntimeException e) {
                Log.w("TvSetup", "run", e);
                result = "うまくいきませんでした：" + (e.getMessage() == null ? e.toString() : e.getMessage())
                        + "\n\nもう一度押してみてください。続くときは、この画面のスクリーンショットを送ってください。";
            } finally { if (adb != null) adb.close(); }
            done(result);
        } }.start();
    }

    private static final class Prefs implements Registrar.Store {
        private final SharedPreferences p;
        Prefs(Context c, String serial) { p = c.getSharedPreferences("original_" + serial, MODE_PRIVATE); }
        @Override public String get(String key) { return p.getString(key, null); }
        @Override public void put(String key, String value) throws IOException {
            if (!p.edit().putString(key, value).commit()) throw new IOException("元の設定を保存できません");
        }
        @Override public void remove(String key) { p.edit().remove(key).commit(); }
    }
}
