package io.github.gggscript.commonnotes;

import org.json.JSONException;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import app.morphe.extension.shared.Utils;

/**
 * The videos commonnotes.net knows, kept on the phone. Only a video on this list is ever looked up,
 * so commonnotes.net does not learn which other videos are watched.
 */
final class CoveredVideos {
    private static final String LAST_SYNC = "covered_last_sync";
    private static final String LAST_FULL_SYNC = "covered_last_full_sync";
    private static final long SYNC_EVERY_MS = 5 * 60_000;
    /** Removes videos the backend dropped. New ones arrive with every sync. */
    private static final long FULL_SYNC_EVERY_MS = 7 * 24 * 3_600_000L;
    /** For a phone clock that is off, and rows the backend committed late. */
    private static final long OVERLAP_MS = 15 * 60_000;

    private static final long RETRY_AFTER_NS = 60_000_000_000L;

    private static Set<String> ids;
    private static long failedAt = System.nanoTime() - RETRY_AFTER_NS;

    private CoveredVideos() {
    }

    static synchronized boolean contains(String videoId) {
        if (ids == null) ids = load();
        if (ids.contains(videoId) || System.nanoTime() - failedAt < RETRY_AFTER_NS) return ids.contains(videoId);
        try {
            sync();
        } catch (IOException | JSONException ex) {
            failedAt = System.nanoTime();
            Log.error("could not sync the covered videos", ex);
        }
        return ids.contains(videoId);
    }

    private static void sync() throws IOException, JSONException {
        long now = System.currentTimeMillis();
        long lastSync = Store.preferences().getLong(LAST_SYNC, 0);
        long lastFullSync = Store.preferences().getLong(LAST_FULL_SYNC, 0);
        boolean full = ids.isEmpty() || lastSync > now || now - lastFullSync > FULL_SYNC_EVERY_MS;
        if (!full && now - lastSync < SYNC_EVERY_MS) return;

        Set<String> synced = full ? new HashSet<>() : new HashSet<>(ids);
        Api.addCoveredVideos(full ? null : Instant.ofEpochMilli(lastSync - OVERLAP_MS).toString(), synced);
        if (!synced.equals(ids)) {
            save(synced);
            ids = synced;
        }
        Store.preferences().edit()
                .putLong(LAST_SYNC, now)
                .putLong(LAST_FULL_SYNC, full ? now : lastFullSync)
                .apply();
    }

    private static File file() {
        return new File(Utils.getContext().getFilesDir(), "common_notes_videos.txt");
    }

    private static Set<String> load() {
        File file = file();
        try {
            if (file.exists()) return new HashSet<>(Files.readAllLines(file.toPath()));
        } catch (IOException ex) {
            Log.error("could not read the covered videos", ex);
        }
        return new HashSet<>();
    }

    private static void save(Set<String> ids) throws IOException {
        File temporary = new File(file().getPath() + ".tmp");
        Files.write(temporary.toPath(), String.join("\n", ids).getBytes(StandardCharsets.UTF_8));
        Files.move(temporary.toPath(), file().toPath(), StandardCopyOption.REPLACE_EXISTING);
    }
}
