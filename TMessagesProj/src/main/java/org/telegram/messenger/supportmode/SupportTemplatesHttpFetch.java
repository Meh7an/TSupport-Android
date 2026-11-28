package org.telegram.messenger.supportmode;

import android.os.SystemClock;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class SupportTemplatesHttpFetch implements SupportTemplatesFetch {

    private static final int TIMEOUT_MS = 30_000;
    private static final int THREADS = 4;
    private static final int BUFFER_SIZE = 64 * 1024;
    private static final int STATUS_OK_FIRST = 200;
    private static final int STATUS_OK_LAST = 299;
    private static final String TIMEOUT_REASON = "The request timed out.";

    private final ExecutorService executor = Executors.newFixedThreadPool(THREADS);

    @Override
    public void fetch(String url, Callback callback) {
        executor.execute(() -> callback.done(load(url)));
    }

    private static Result load(String url) {
        final long deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS;
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setUseCaches(false);
            connection.setInstanceFollowRedirects(true);
            final int status = connection.getResponseCode();
            if (status < STATUS_OK_FIRST || status > STATUS_OK_LAST) {
                return Result.http(status);
            }
            if (connection.getContentLengthLong() > SupportTemplatesLoad.MAX_FILE_SIZE) {
                return Result.tooLarge();
            }
            try (InputStream input = connection.getInputStream()) {
                if (input == null) {
                    return Result.noData();
                }
                return body(input, deadline);
            }
        } catch (IOException | RuntimeException e) {
            return Result.network(reason(e));
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static Result body(InputStream input, long deadline) throws IOException {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final byte[] buffer = new byte[BUFFER_SIZE];
        int read;
        while ((read = input.read(buffer)) != -1) {
            output.write(buffer, 0, read);
            if (output.size() > SupportTemplatesLoad.MAX_FILE_SIZE) {
                return Result.tooLarge();
            }
            if (SystemClock.elapsedRealtime() > deadline) {
                throw new SocketTimeoutException(TIMEOUT_REASON);
            }
        }
        return Result.success(output.toByteArray());
    }

    private static String reason(Exception e) {
        final String message = e.getLocalizedMessage();
        return message == null || message.isEmpty() ? e.getClass().getSimpleName() : message;
    }
}
