package local.tvdashboard.phone;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** スマホと同じWi-Fiの中から、ADBデバッグがオンの機器（ポート5555）を探す。 */
final class Finder {
    private Finder() {}

    /** スマホがつながっている家庭内ネットワークの先頭3桁（例 "192.168.1."）。モバイル回線とVPNは除く。 */
    static Set<String> prefixes() throws IOException {
        Set<String> out = new LinkedHashSet<String>();
        for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!n.isUp() || n.isLoopback() || n.isPointToPoint() || n.getName().matches("(rmnet|ccmni|tun|ppp|dummy).*")) continue;
            for (InterfaceAddress a : n.getInterfaceAddresses()) {
                InetAddress ip = a.getAddress();
                if (ip instanceof Inet4Address && ip.isSiteLocalAddress())
                    out.add(ip.getHostAddress().substring(0, ip.getHostAddress().lastIndexOf('.') + 1));
            }
        }
        return out;
    }

    static List<String> find(Set<String> prefixes, final int port) throws InterruptedException {
        final List<String> found = Collections.synchronizedList(new ArrayList<String>());
        ExecutorService pool = Executors.newFixedThreadPool(48);
        for (String prefix : prefixes) for (int i = 1; i < 255; i++) {
            final String ip = prefix + i;
            pool.execute(new Runnable() { @Override public void run() {
                Socket s = new Socket();
                try { s.connect(new InetSocketAddress(ip, port), 800); found.add(ip); }
                catch (IOException ignored) {}
                finally { try { s.close(); } catch (IOException ignored) {} }
            } });
        }
        pool.shutdown();
        pool.awaitTermination(30, TimeUnit.SECONDS);
        List<String> out = new ArrayList<String>(found);
        Collections.sort(out);
        return out;
    }
}
