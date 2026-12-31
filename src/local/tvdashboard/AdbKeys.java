package local.tvdashboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;

public final class AdbKeys {
    private AdbKeys() {}

    /** ADB用の鍵。アプリ専用領域に保存し、2回目以降は許可画面が出ないようにする。 */
    public static KeyPair load(Context c) throws GeneralSecurityException, IOException {
        SharedPreferences p = c.getSharedPreferences("adbkey", Context.MODE_PRIVATE);
        String priv = p.getString("private", null), pub = p.getString("public", null);
        if (priv != null && pub != null) {
            KeyFactory f = KeyFactory.getInstance("RSA");
            return new KeyPair(f.generatePublic(new X509EncodedKeySpec(Base64.decode(pub, Base64.NO_WRAP))),
                    f.generatePrivate(new PKCS8EncodedKeySpec(Base64.decode(priv, Base64.NO_WRAP))));
        }
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        KeyPair k = g.generateKeyPair();
        if (!p.edit().putString("private", Base64.encodeToString(k.getPrivate().getEncoded(), Base64.NO_WRAP))
                .putString("public", Base64.encodeToString(k.getPublic().getEncoded(), Base64.NO_WRAP)).commit())
            throw new IOException("鍵を保存できません");
        return k;
    }
}
