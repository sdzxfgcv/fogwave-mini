package cc.fogmini;

import java.io.BufferedInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

import org.json.JSONObject;

/**
 * 本地代理：MediaPlayer 从 127.0.0.1 拉取音频，代理同时把音频字节写入缓存文件。
 * - 多个直链逐个回退，最后用 Radio Browser API 按 stationuuid 动态解析
 * - 普通流剥离 ICY metadata；HLS 拉取分片（含 EXT-X-MAP 初始化段）拼接
 * - 支持播放器探活用的 HEAD 请求和断开后重连
 */
final class StreamProxy extends Thread {
    static final long MAX_CACHE_PER_STATION = 100L * 1024 * 1024;

    private final Stations.Station station;
    private final File cache;
    private final ServerSocket server;
    final int port;
    private volatile HttpURLConnection currentConn;
    private volatile boolean running = true;
    private volatile String activeUrl;
    private long sentBytes;

    StreamProxy(Stations.Station station, File cache) throws IOException {
        this.station = station;
        this.cache = cache;
        this.activeUrl = station.urls[0];
        this.server = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        this.port = server.getLocalPort();
        File parent = cache.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
    }

    int getPort() { return port; }

    void stopProxy() {
        running = false;
        try { server.close(); } catch (Throwable ignored) {}
        HttpURLConnection c = currentConn;
        if (c != null) c.disconnect();
        interrupt();
    }

    @Override public void run() {
        while (running) {
            Socket client = null;
            try {
                client = server.accept();
                client.setSoTimeout(15000);
                String requestLine = readRequest(client.getInputStream());
                boolean head = requestLine != null && requestLine.toUpperCase(Locale.US).startsWith("HEAD");
                OutputStream out = client.getOutputStream();
                String ct = "application/octet-stream";
                out.write(("HTTP/1.0 200 OK\r\nContent-Type: " + ct + "\r\n"
                        + "Cache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes("US-ASCII"));
                out.flush();
                if (!head) pump(out);
            } catch (Throwable ignored) {
                // 播放器断开属正常情况，继续接受下一次连接
            } finally {
                closeQuietly(client);
            }
        }
    }

    private String readRequest(InputStream in) throws IOException {
        byte[] tmp = new byte[1024];
        StringBuilder sb = new StringBuilder();
        int count = 0;
        while (count < 8192) {
            int n = in.read(tmp);
            if (n < 0) break;
            sb.append(new String(tmp, 0, n, "ISO-8859-1"));
            count += n;
            if (sb.indexOf("\r\n\r\n") >= 0) break;
        }
        String first = sb.toString();
        int end = first.indexOf("\r\n");
        return end > 0 ? first.substring(0, end) : first;
    }

    private void pump(OutputStream out) throws Exception {
        RandomAccessFile raf = new RandomAccessFile(cache, "rw");
        raf.seek(raf.length());
        long[] budget = new long[] { Math.max(0L, MAX_CACHE_PER_STATION - raf.length()) };
        List<String> candidates = new ArrayList<String>();
        for (String u : station.urls) candidates.add(u);
        String dynamic = resolveByUuid();
        if (dynamic != null && !candidates.contains(dynamic)) candidates.add(dynamic);
        try {
            for (String u : candidates) {
                if (!running) break;
                activeUrl = u;
                sentBytes = 0;
                long t0 = System.currentTimeMillis();
                try {
                    if (u.toLowerCase(Locale.US).endsWith(".m3u8")) hls(u, out, raf, budget);
                    else direct(u, out, raf, budget);
                } catch (Throwable ignored) {
                    // 换下一个直链
                }
                if (sentBytes > 4096 || System.currentTimeMillis() - t0 > 15000) break;
            }
        } finally {
            raf.close();
        }
    }

    /** Radio Browser 动态解析：硬编码直链全失败时按 stationuuid 取最新 url_resolved */
    private String resolveByUuid() {
        if (station.uuid == null || station.uuid.length() == 0) return null;
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(
                    "https://de1.api.radio-browser.info/json/stations/byuuid/" + station.uuid).openConnection();
            currentConn = c;
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", "FogwaveMini/1.0");
            c.connect();
            InputStream in = new BufferedInputStream(c.getInputStream(), 8192);
            byte[] buf = new byte[4096];
            StringBuilder sb = new StringBuilder();
            try {
                while (sb.length() < 200000) {
                    int n = in.read(buf);
                    if (n < 0) break;
                    sb.append(new String(buf, 0, n, Charset.forName("UTF-8")));
                }
            } finally {
                closeQuietly(in);
            }
            JSONObject obj = new JSONObject(sb.toString());
            String url = obj.optString("url_resolved", "");
            if (url.length() == 0 || !url.startsWith("http")) url = obj.optString("url", "");
            return url.startsWith("http") ? url : null;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** 普通 MP3/AAC 流，剥离 ICY 元数据，音频边播放边写缓存 */
    private void direct(String u, OutputStream out, RandomAccessFile raf, long[] budget) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        currentConn = c;
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setDoInput(true);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10; FogwaveMini)");
        c.setRequestProperty("Icy-MetaData", "1");
        c.connect();

        int metaInt = 0;
        String mv = c.getHeaderField("icy-metaint");
        if (mv != null) {
            try { metaInt = Integer.parseInt(mv.trim()); } catch (Throwable ignored) {}
        }

        InputStream in = new BufferedInputStream(c.getInputStream(), 16384);
        byte[] buf = new byte[8192];
        try {
            if (metaInt > 0) {
                while (running) {
                    int left = metaInt;
                    while (left > 0 && running) {
                        int n = in.read(buf, 0, Math.min(buf.length, left));
                        if (n < 0) throw new EOFException("stream ended");
                        write(out, raf, budget, buf, n);
                        left -= n;
                    }
                    int lenByte = in.read();
                    if (lenByte < 0) break;
                    skipFully(in, lenByte * 16);
                }
            } else {
                while (running) {
                    int n = in.read(buf);
                    if (n < 0) break;
                    write(out, raf, budget, buf, n);
                }
            }
        } finally {
            closeQuietly(in);
        }
    }

    /** HLS：master -> media playlist -> 分片（含 EXT-X-MAP 初始化段）拼接缓存 */
    private void hls(String u, OutputStream out, RandomAccessFile raf, long[] budget) throws Exception {
        String mediaUrl = u;
        String master = fetchText(u);
        if (master.contains("#EXT-X-STREAM-INF")) {
            String[] lines = master.split("\\r?\\n");
            for (int i = 0; i < lines.length - 1; i++) {
                if (lines[i].startsWith("#EXT-X-STREAM-INF")) {
                    String ref = lines[i + 1].trim();
                    if (!ref.isEmpty() && !ref.startsWith("#")) {
                        mediaUrl = resolve(mediaUrl, ref);
                        master = fetchText(mediaUrl);
                    }
                    break;
                }
            }
        }
        LinkedHashSet<String> seen = new LinkedHashSet<String>();
        boolean first = true;
        while (running) {
            if (!first) Thread.sleep(2000);
            if (!running) break;
            String list = fetchText(mediaUrl);
            List<String> segs = segments(list, mediaUrl);
            for (String seg : segs) {
                if (!running) break;
                if (seen.contains(seg)) continue;
                seen.add(seg);
                downloadSegment(seg, out, raf, budget);
                if (seen.size() > 300) {
                    Iterator<String> it = seen.iterator();
                    for (int i = 0; i < 100 && it.hasNext(); i++) it.remove();
                }
            }
            first = false;
        }
    }

    private String fetchText(String u) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        currentConn = c;
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10; FogwaveMini)");
        c.connect();
        InputStream in = new BufferedInputStream(c.getInputStream(), 8192);
        byte[] buf = new byte[4096];
        StringBuilder sb = new StringBuilder();
        try {
            while (sb.length() < 1024 * 1024) {
                int n = in.read(buf);
                if (n < 0) break;
                sb.append(new String(buf, 0, n, Charset.forName("UTF-8")));
            }
        } finally {
            closeQuietly(in);
        }
        return sb.toString();
    }

    private List<String> segments(String playlist, String base) throws IOException {
        List<String> result = new ArrayList<String>();
        String[] lines = playlist.split("\\r?\\n");
        for (String line : lines) {
            String s = line.trim();
            if (s.startsWith("#EXT-X-MAP:")) {
                int a = s.indexOf("URI=\"");
                if (a >= 0) {
                    int b = s.indexOf('"', a + 5);
                    if (b > a + 5) result.add(resolve(base, s.substring(a + 5, b)));
                }
                continue;
            }
            if (s.isEmpty() || s.startsWith("#")) continue;
            result.add(resolve(base, s));
        }
        return result;
    }

    private void downloadSegment(String seg, OutputStream out, RandomAccessFile raf, long[] budget) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(seg).openConnection();
        currentConn = c;
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10; FogwaveMini)");
        c.connect();
        InputStream in = new BufferedInputStream(c.getInputStream(), 16384);
        byte[] buf = new byte[8192];
        try {
            while (running) {
                int n = in.read(buf);
                if (n < 0) break;
                write(out, raf, budget, buf, n);
            }
        } finally {
            closeQuietly(in);
        }
    }

    private static String resolve(String base, String ref) throws IOException {
        return new URL(new URL(base), ref).toExternalForm();
    }

    private void write(OutputStream out, RandomAccessFile raf, long[] budget, byte[] b, int n) throws IOException {
        out.write(b, 0, n);
        sentBytes += n;
        long w = Math.min(n, budget[0]);
        if (w > 0) {
            raf.write(b, 0, (int) w);
            budget[0] -= w;
        }
    }

    private static void skipFully(InputStream in, long n) throws IOException {
        long left = n;
        byte[] buf = new byte[4096];
        while (left > 0) {
            int want = (int) Math.min(buf.length, left);
            int got = in.read(buf, 0, want);
            if (got < 0) throw new EOFException("metadata ended");
            left -= got;
        }
    }

    private static void closeQuietly(java.io.Closeable c) {
        if (c != null) try { c.close(); } catch (Throwable ignored) {}
    }
}
