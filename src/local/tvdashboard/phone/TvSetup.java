package local.tvdashboard.phone;

import java.io.IOException;

import local.tvdashboard.Registrar;

/** Fire TVにつながったあとの処理。結果は画面に出す文章で返す。 */
final class TvSetup {
    interface Stores { Registrar.Store of(String serial); }

    private final Registrar.Shell shell;
    private final Registrar registrar;
    final String model;
    private final int sdk;

    TvSetup(Registrar.Shell shell, Stores stores) throws IOException {
        this.shell = shell;
        String serial = shell.run("getprop ro.serialno").replaceAll("[^A-Za-z0-9]", "");
        if (serial.isEmpty()) throw new IOException("テレビの情報を読めません");
        String m = shell.run("getprop ro.product.model");
        model = m.isEmpty() ? "Fire TV" : m;
        int v = 0;
        try { v = Integer.parseInt(shell.run("getprop ro.build.version.sdk")); } catch (NumberFormatException ignored) {}
        sdk = v;
        registrar = new Registrar(shell, stores.of(serial));     // 元の設定はテレビごとに控える
    }

    String register() throws IOException {
        if (!shell.run("getprop ro.product.manufacturer").equalsIgnoreCase("Amazon"))
            return "見つかった機器（" + model + "）はFire TVではないようです。何も変更していません。";
        if (sdk >= 30) return "このFire TV（" + model + "）はFire OS 8以降のため、スクリーンセーバーにはできません。\n"
                + "「ニュースと天気」を開いたままにして使ってください。";
        if (!shell.run("pm path local.tvdashboard").contains("package:"))
            return "このFire TVに「ニュースと天気」が入っていません。先にテレビへ入れてから、もう一度押してください。";
        registrar.register();
        shell.run("am start -n com.android.systemui/.Somnambulator");      // その場で開始（使えない機種では何も起きない）
        return "登録できました！\n\nテレビに天気とニュースが出れば完成です。出ないときは、リモコンに触らず少し待ってください。\n\n"
                + "最後に、Fire TVの「ADBデバッグ」をオフに戻してください。登録は残ります。";
    }

    String neverSleep() throws IOException {
        registrar.neverSleep();
        return "テレビ側（" + model + "）が自動でスリープしないようにしました。";
    }

    String restore() throws IOException {
        return registrar.restore() > 0 ? "元の設定に戻しました（" + model + "）。" : "このスマホから変更した設定はありません（" + model + "）。";
    }
}
