package local.tvdashboard;

import java.io.IOException;

/** スクリーンセーバー設定の登録・復元。変更前の値は必ず先に保存する。 */
public final class Registrar {
    public interface Shell { String run(String command) throws IOException; }
    public interface Store { String get(String key); void put(String key, String value) throws IOException; void remove(String key); }

    static final String DREAM = "local.tvdashboard/local.tvdashboard.DashboardDream";
    static final String COMPONENTS = "screensaver_components", ENABLED = "screensaver_enabled", SLEEP = "sleep_timeout";
    private static final String[] KEYS = {COMPONENTS, ENABLED, SLEEP};

    private final Shell shell;
    private final Store store;

    public Registrar(Shell shell, Store store) { this.shell = shell; this.store = store; }

    public void register() throws IOException {
        change(COMPONENTS, DREAM);
        change(ENABLED, "1");
    }

    public void neverSleep() throws IOException { change(SLEEP, "-1"); }

    /** 戻した項目数を返す。 */
    public int restore() throws IOException {
        int count = 0;
        for (String key : KEYS) {
            String old = store.get(key);
            if (old == null) continue;
            write(key, old);
            store.remove(key);
            count++;
        }
        return count;
    }

    private String read(String key) throws IOException {
        String v = shell.run("settings get secure " + key);
        // 想定外の出力（エラーメッセージ等）を「元の値」として保存しない
        if (v.isEmpty() ? false : !v.matches("[\\w.$/:,\\-]+")) throw new IOException("設定を読めません: " + v);
        return v;
    }

    private void change(String key, String value) throws IOException {
        String now = read(key);
        if (now.equals(value)) return;
        if (store.get(key) == null) store.put(key, now);
        write(key, value);
    }

    private void write(String key, String value) throws IOException {
        boolean delete = value.isEmpty() || value.equals("null");
        String out = shell.run(delete ? "settings delete secure " + key : "settings put secure " + key + " '" + value + "'");
        String now = read(key);
        if (!(delete ? now.isEmpty() || now.equals("null") : now.equals(value)))
            throw new IOException(key + " を変更できませんでした" + (out.isEmpty() ? "" : ": " + out));
    }
}
