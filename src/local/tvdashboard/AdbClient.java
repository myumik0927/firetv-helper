package local.tvdashboard;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.GeneralSecurityException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import javax.crypto.Cipher;

/** この端末自身のadbdに接続し、シェルコマンドを実行するだけの最小ADBクライアント。 */
public final class AdbClient implements Registrar.Shell, Closeable {
    private static final int CNXN = 0x4e584e43, AUTH = 0x48545541, OPEN = 0x4e45504f, OKAY = 0x59414b4f,
            CLSE = 0x45534c43, WRTE = 0x45545257;
    private static final int MAX_DATA = 4096, IO_TIMEOUT = 10000;
    // SHA-1のDigestInfo（ADBは20バイトのトークンをSHA-1ダイジェストとみなして署名する）
    private static final byte[] SHA1_PREFIX = {0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14};

    private static final class Message { int command, arg0, arg1; byte[] data; }

    private final Socket socket = new Socket();
    private DataInputStream in;
    private OutputStream out;
    private int nextId = 1;

    /** approvalMs: テレビに出る許可画面で「OK」が押されるのを待つ時間 */
    public AdbClient(String host, int port, RSAPrivateKey key, RSAPublicKey pub, int approvalMs) throws IOException {
        boolean ok = false;
        try {
            socket.connect(new InetSocketAddress(host, port), 3000);
            socket.setSoTimeout(IO_TIMEOUT);
            socket.setTcpNoDelay(true);
            in = new DataInputStream(socket.getInputStream());
            out = socket.getOutputStream();
            send(CNXN, 0x01000000, MAX_DATA, "host::\0".getBytes("UTF-8"));
            boolean signed = false, offered = false;
            for (;;) {
                Message m;
                try { m = read(); } catch (SocketTimeoutException e) {
                    throw new IOException(offered ? "テレビに出る許可画面で「OK」が選ばれませんでした" : "ADBが応答しません");
                }
                if (m.command == CNXN) break;
                if (m.command != AUTH || m.arg0 != 1) continue;
                if (!signed) {
                    signed = true;
                    send(AUTH, 2, 0, sign(key, m.data));
                } else if (!offered) {
                    offered = true;
                    send(AUTH, 3, 0, (publicKey(pub) + " tvdashboard\0").getBytes("UTF-8"));
                    socket.setSoTimeout(approvalMs);
                }
            }
            socket.setSoTimeout(IO_TIMEOUT);
            ok = true;
        } catch (GeneralSecurityException e) {
            throw new IOException("鍵の処理に失敗しました: " + e);
        } finally { if (!ok) close(); }
    }

    @Override public String run(String command) throws IOException {
        int id = nextId++;
        send(OPEN, id, 0, ("shell:" + command + "\0").getBytes("UTF-8"));
        ByteArrayOutputStream text = new ByteArrayOutputStream();
        for (;;) {
            Message m = read();
            if (m.arg1 != id) continue;            // 終了済みの別コマンド宛て
            if (m.command == WRTE) {
                text.write(m.data);
                send(OKAY, id, m.arg0, new byte[0]);
            } else if (m.command == CLSE) {
                if (m.arg0 != 0) send(CLSE, id, m.arg0, new byte[0]);
                return text.toString("UTF-8").replace("\r", "").trim();
            }
        }
    }

    @Override public void close() { try { socket.close(); } catch (IOException ignored) {} }

    private void send(int command, int arg0, int arg1, byte[] data) throws IOException {
        int sum = 0;
        for (byte b : data) sum += b & 0xff;
        ByteBuffer b = ByteBuffer.allocate(24 + data.length).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(command).putInt(arg0).putInt(arg1).putInt(data.length).putInt(sum).putInt(~command).put(data);
        out.write(b.array());
        out.flush();
    }

    private Message read() throws IOException {
        byte[] head = new byte[24];
        try { in.readFully(head); } catch (EOFException e) { throw new IOException("ADB接続が切断されました"); }
        ByteBuffer b = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN);
        Message m = new Message();
        m.command = b.getInt(); m.arg0 = b.getInt(); m.arg1 = b.getInt();
        int length = b.getInt(); b.getInt();
        if (b.getInt() != ~m.command || length < 0 || length > 1024 * 1024) throw new IOException("ADBの応答が不正です");
        m.data = new byte[length];
        in.readFully(m.data);
        return m;
    }

    static byte[] sign(RSAPrivateKey key, byte[] token) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        c.init(Cipher.ENCRYPT_MODE, key);
        c.update(SHA1_PREFIX);
        return c.doFinal(token);
    }

    /** Android独自の公開鍵形式（2048bit、リトルエンディアン、モンゴメリ定数付き）をBase64にしたもの */
    static String publicKey(RSAPublicKey key) {
        BigInteger n = key.getModulus(), r32 = BigInteger.ONE.shiftLeft(32);
        ByteBuffer b = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(64).putInt(r32.subtract(n.modInverse(r32)).intValue());
        putLittle(b, n);
        putLittle(b, BigInteger.ONE.shiftLeft(4096).mod(n));
        b.putInt(key.getPublicExponent().intValue());
        return base64(b.array());
    }

    private static void putLittle(ByteBuffer b, BigInteger v) {
        for (int i = 0; i < 64; i++) b.putInt(v.shiftRight(32 * i).intValue());
    }

    static String base64(byte[] d) {     // java.util.Base64はAPI 26以降のため自前
        String abc = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < d.length; i += 3) {
            int left = d.length - i;
            int v = (d[i] & 0xff) << 16 | (left > 1 ? (d[i + 1] & 0xff) << 8 : 0) | (left > 2 ? d[i + 2] & 0xff : 0);
            s.append(abc.charAt(v >> 18)).append(abc.charAt(v >> 12 & 63))
                    .append(left > 1 ? abc.charAt(v >> 6 & 63) : '=').append(left > 2 ? abc.charAt(v & 63) : '=');
        }
        return s.toString();
    }
}
