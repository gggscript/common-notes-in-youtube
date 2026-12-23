package io.github.gggscript.commonnotes;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Blocking requests with a text body. Never called on the main thread. */
final class Http {
    static final String USER_AGENT =
            "common-notes-in-youtube/" + BuildConfig.VERSION + " (+https://github.com/gggscript/common-notes-in-youtube)";

    private static final int TIMEOUT_MS = 15_000;
    private static final int RETRIES = 2;
    /** Limits for an answer that never ends. */
    private static final long MAX_READ_MS = 60_000;
    private static final int MAX_BYTES = 8_000_000;

    static final class StatusException extends IOException {
        final int status;

        StatusException(int status, String body) {
            super("HTTP " + status + ": " + body);
            this.status = status;
        }
    }

    private Http() {
    }

    /**
     * Requests that only read are tried again after a network or server error. A request that writes is
     * sent once, since its answer may be what got lost.
     *
     * @param headers Names and values in turn.
     */
    static String send(String method, String url, String body, String... headers) throws IOException {
        for (int retry = 0; ; retry++) {
            boolean lastTry = retry == RETRIES || !method.equals("GET");
            try {
                return sendOnce(method, url, body, headers);
            } catch (StatusException ex) {
                boolean transientError = ex.status >= 500 || ex.status == 429 || ex.status == 408;
                if (lastTry || !transientError) throw ex;
            } catch (IOException ex) {
                if (lastTry) throw ex;
            }
            try {
                Thread.sleep(1000L << retry);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IOException(ex);
            }
        }
    }

    private static String sendOnce(String method, String url, String body, String... headers) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setRequestMethod(method);
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestProperty("User-Agent", USER_AGENT);
            for (int i = 0; i < headers.length; i += 2) {
                connection.setRequestProperty(headers[i], headers[i + 1]);
            }
            if (body != null) {
                connection.setRequestProperty("Content-Type", "application/json");
                connection.setDoOutput(true);
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int status = connection.getResponseCode();
            if (status >= 400) {
                throw new StatusException(status, read(connection.getErrorStream()));
            }
            return read(connection.getInputStream());
        } finally {
            connection.disconnect();
        }
    }

    private static String read(InputStream stream) throws IOException {
        if (stream == null) return "";
        try (InputStream in = stream) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[16_384];
            long start = System.nanoTime();
            for (int n; (n = in.read(buffer)) != -1; ) {
                out.write(buffer, 0, n);
                if (out.size() > MAX_BYTES || System.nanoTime() - start > MAX_READ_MS * 1_000_000) {
                    throw new IOException("the answer is too long");
                }
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
