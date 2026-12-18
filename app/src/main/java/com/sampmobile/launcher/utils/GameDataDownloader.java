package com.sampmobile.launcher.utils;

import android.content.Context;

import com.joom.paranoid.Obfuscate;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Downloads the ShY game data pack (files.zip, hosted on MediaFire) and
 * extracts it into the app's external files/ directory via
 * {@link GameDataImporter}. The MediaFire page is scraped for the current
 * direct-download link on every run, so no expiring token is hardcoded.
 * A partial download is resumed with an HTTP Range request when possible.
 */
@Obfuscate
public final class GameDataDownloader {

    public static final String PAGE_URL =
            "https://www.mediafire.com/file/rhkel93l3frrgtn/files.zip/file";
    public static final String FILE_NAME = "files.zip";

    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/120.0 Safari/537.36";
    private static final Pattern DOWNLOAD_HREF =
            Pattern.compile("aria-label=\"Download file\" href=\"([^\"]+)\"");

    public interface Listener {
        /** Phase label for the splash status line, e.g. "DOWNLOAD files.zip". */
        void onPhase(String phase);

        /** percent 0..100 (or -1 when unknown) plus a detail line under it. */
        void onProgress(int percent, String detail);
    }

    private GameDataDownloader() {}

    public static File zipFile(Context context) {
        File dir = new File(context.getCacheDir(), "gamedata");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return new File(dir, FILE_NAME);
    }

    /**
     * Blocking: resolve link, download (with resume), extract, verify core
     * files. Returns the import result; throws IOException on network or
     * extraction failure. Call from a background thread.
     */
    public static GameDataImporter.ImportResult downloadAndExtract(
            Context context, Listener listener, AtomicBoolean cancelled) throws IOException {
        File filesDir = context.getExternalFilesDir(null);
        if (filesDir == null) {
            throw new IOException("External files directory unavailable");
        }
        File zip = zipFile(context);

        OkHttpClient client = new OkHttpClient.Builder()
                .cookieJar(new MemoryCookieJar())
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build();

        if (listener != null) listener.onPhase("DOWNLOAD " + FILE_NAME);
        String directUrl = resolveDirectUrl(client);
        download(client, directUrl, zip, listener, cancelled);
        if (cancelled != null && cancelled.get()) {
            throw new IOException("Download cancelled");
        }

        if (listener != null) {
            listener.onPhase("EXTRACTING " + FILE_NAME);
            listener.onProgress(0, "");
        }
        GameDataImporter.ImportResult result;
        try (InputStream in = new FileInputStream(zip)) {
            result = GameDataImporter.importFromStream(
                    in, zip.length(), filesDir,
                    (pct, count, relPath) -> {
                        if (listener != null) {
                            listener.onProgress(pct, count + " files extracted");
                        }
                    },
                    cancelled);
        }
        if (result.ready) {
            //noinspection ResultOfMethodCallIgnored
            zip.delete();
            try {
                Utils.saveSettings(context);
            } catch (Exception ignored) {
            }
        }
        return result;
    }

    private static String resolveDirectUrl(OkHttpClient client) throws IOException {
        Request pageReq = new Request.Builder()
                .url(PAGE_URL)
                .header("User-Agent", USER_AGENT)
                .build();
        String html;
        try (Response resp = client.newCall(pageReq).execute()) {
            ResponseBody body = resp.body();
            if (!resp.isSuccessful() || body == null) {
                throw new IOException("MediaFire page HTTP " + resp.code());
            }
            html = body.string();
        }
        Matcher m = DOWNLOAD_HREF.matcher(html);
        if (!m.find()) {
            throw new IOException("Download link not found on MediaFire page");
        }
        String href = m.group(1).replace("&amp;", "&");
        if (href.startsWith("//")) {
            href = "https:" + href;
        }
        return href;
    }

    private static void download(OkHttpClient client, String url, File zip,
                                 Listener listener, AtomicBoolean cancelled) throws IOException {
        long existing = zip.isFile() ? zip.length() : 0L;
        Request.Builder req = new Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Referer", PAGE_URL);
        if (existing > 0) {
            req.header("Range", "bytes=" + existing + "-");
        }

        try (Response resp = client.newCall(req.build()).execute()) {
            ResponseBody body = resp.body();
            if (body == null || (!resp.isSuccessful() && resp.code() != 206)) {
                throw new IOException("Download HTTP " + resp.code());
            }
            boolean append = existing > 0 && resp.code() == 206;
            long downloaded = append ? existing : 0L;
            long total = body.contentLength() > 0
                    ? downloaded + body.contentLength() : -1L;

            byte[] buf = new byte[64 * 1024];
            long lastNotifyMs = 0L;
            int lastPct = -1;
            try (InputStream in = body.byteStream();
                 FileOutputStream out = new FileOutputStream(zip, append)) {
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (cancelled != null && cancelled.get()) {
                        throw new IOException("Download cancelled");
                    }
                    out.write(buf, 0, n);
                    downloaded += n;
                    if (listener != null) {
                        int pct = total > 0
                                ? (int) Math.min(100L, downloaded * 100L / total) : -1;
                        long now = System.currentTimeMillis();
                        if (pct != lastPct || now - lastNotifyMs >= 250L) {
                            lastPct = pct;
                            lastNotifyMs = now;
                            listener.onProgress(pct, formatMb(downloaded)
                                    + (total > 0 ? " / " + formatMb(total) : "")
                                    + (pct >= 0 ? "  (" + pct + "%)" : ""));
                        }
                    }
                }
            }
            if (total > 0 && downloaded < total) {
                throw new IOException("Download incomplete: "
                        + formatMb(downloaded) + " / " + formatMb(total));
            }
        }
    }

    static String formatMb(long bytes) {
        return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private static final class MemoryCookieJar implements CookieJar {
        private final Map<String, List<Cookie>> store = new HashMap<>();

        @Override
        public void saveFromResponse(HttpUrl url, List<Cookie> cookies) {
            store.put(url.host(), new ArrayList<>(cookies));
        }

        @Override
        public List<Cookie> loadForRequest(HttpUrl url) {
            List<Cookie> cookies = store.get(url.host());
            return cookies != null ? cookies : new ArrayList<>();
        }
    }
}
