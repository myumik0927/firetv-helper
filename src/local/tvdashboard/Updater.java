package local.tvdashboard;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** GitHubに置いた最新版を確認し、ダウンロードしてインストール画面を開く。 */
public final class Updater {
    private static final String BASE = "https://raw.githubusercontent.com/myumik0927/firetv-helper/main/";

    public static final class Release {
        public final int code;
        public final String name, notes;
        Release(int code, String name, String notes) { this.code = code; this.name = name; this.notes = notes; }
    }

    private Updater() {}

    /** 通信するのでメインスレッドでは呼ばない。 */
    public static Release latest(Context c) throws IOException {
        Fetcher.Result r = Fetcher.get(BASE + "version.json");
        if (r.status != 200) throw new IOException("更新情報を取得できません（" + r.error + "）");
        try {
            JSONObject j = new JSONObject(new String(r.body, "UTF-8"));
            return new Release(j.getInt("versionCode"), j.getString("versionName"), j.optString("notes"));
        } catch (JSONException e) { throw new IOException("更新情報を読めません"); }
    }

    public static PackageInfo installed(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0); }
        catch (PackageManager.NameNotFoundException e) { throw new IllegalStateException(e); }
    }

    /** このアプリに「不明なアプリのインストール」が許可されているか（Fire OS 7以降）。 */
    public static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT < 26 || c.getPackageManager().canRequestPackageInstalls();
    }

    static File file(Context c) {      // Android 6以前のインストーラーはアプリ内領域を読めない
        return new File(Build.VERSION.SDK_INT < 24 ? c.getExternalCacheDir() : c.getCacheDir(), "update.apk");
    }

    /** ダウンロードして中身を確かめ、インストール画面を開くIntentを返す。署名の一致はシステムが確認する。 */
    public static Intent download(Context c, Release want) throws IOException {
        Fetcher.Result r = Fetcher.get(BASE + "helper.apk");
        if (r.status != 200) throw new IOException("ダウンロードできません（" + r.error + "）");
        File f = file(c);
        FileOutputStream out = new FileOutputStream(f);
        try { out.write(r.body); } finally { out.close(); }
        PackageInfo p = c.getPackageManager().getPackageArchiveInfo(f.getPath(), 0);
        if (p == null || !c.getPackageName().equals(p.packageName)) throw new IOException("ダウンロードしたファイルが正しくありません");
        if (p.versionCode < want.code) throw new IOException("新しい版の配信を準備中です。10分ほど待ってからお試しください");
        Uri uri = Build.VERSION.SDK_INT < 24 ? Uri.fromFile(f) : Uri.parse("content://" + c.getPackageName() + ".update/update.apk");
        return new Intent(Intent.ACTION_VIEW).setDataAndType(uri, UpdateProvider.TYPE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
    }
}
