package local.tvdashboard;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 単純なHTTP GET。例外は投げず、失敗は502で返す。 */
final class Fetcher {
    static final int MAX_BYTES = 4 * 1024 * 1024;
    private static final Pattern CHARSET = Pattern.compile("charset=\"?([\\w-]+)", Pattern.CASE_INSENSITIVE);

    static final class Result {
        int status = 502;
        String mime = "text/plain", charset = "utf-8", error;
        byte[] body = new byte[0];
    }

    private Fetcher() {}

    static Result get(String url) {
        Result r = new Result();
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            c.setUseCaches(false);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 9) FireTvHelper");
            c.setRequestProperty("Accept", "application/rss+xml, application/xml, application/json, text/xml, */*");
            int status = c.getResponseCode();
            if (status != 200) { r.error = "HTTP " + status; return r; }
            byte[] body = read(c.getInputStream());
            String type = c.getContentType();
            if (type != null) {
                String m = type.split(";")[0].trim();
                if (!m.isEmpty()) r.mime = m;
                Matcher k = CHARSET.matcher(type);
                if (k.find()) r.charset = k.group(1);
            }
            r.body = body;
            r.status = 200;
        } catch (IOException | RuntimeException e) {
            r.error = e.toString();
        } finally {
            if (c != null) c.disconnect();
        }
        return r;
    }

    static byte[] read(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                if (out.size() > MAX_BYTES) throw new IOException("too large");
            }
            return out.toByteArray();
        } finally { in.close(); }
    }
}
