package io.github.gggscript.commonnotes;

import android.os.SystemClock;

import org.json.JSONException;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

import app.morphe.extension.shared.Utils;
import app.morphe.extension.youtube.addon.AddOnApi;
import app.morphe.extension.youtube.patches.VideoInformation;
import app.morphe.extension.youtube.shared.PlayerType;

/**
 * The state of the video in the player, and what happens to it. Everything here runs on the main thread,
 * apart from the tasks given to {@link Threads#background}.
 */
public final class CommonNotes {
    /** While the claims of the open video are checked, which takes minutes. */
    private static final long POLL_CHECKING_MS = 5_000;
    /** While the open video waits in line, which can take hours. */
    private static final long POLL_QUEUED_MS = 30_000;
    private static final long POLL_OTHER_VIDEOS_MS = 60_000;

    private static volatile String videoId = "";
    private static List<Note> notes = Collections.emptyList();
    private static Progress progress = Progress.UNCHECKED;
    private static final PopupSchedule popups = new PopupSchedule();

    private CommonNotes() {
    }

    /** Called by the add-on manager of Morphe Patches, through the call the patch adds. */
    public static void register() {
        AddOnApi.addPlayerOverlayButtonsListener(NotesButton::attach);
        // The other listeners of the video id run after this one, and VideoInformation is one of them.
        AddOnApi.addVideoIdListener(id -> Threads.main(CommonNotes::followPlayer));
        AddOnApi.addVideoTimeListener(CommonNotes::onVideoTime);
        schedulePoll();
    }

    static String videoId() {
        return videoId;
    }

    static List<Note> notes() {
        return notes;
    }

    static Progress progress() {
        return progress;
    }

    // Playback.

    private static void onVideoTime(long videoMs) {
        if (VideoInformation.isShortsPlayerInFront()) return;
        followPlayer();
        if (notes.isEmpty() || !Store.popupEnabled() || !isPlayerOpen() || NotesSheet.isOpen()) {
            NotePopup.hide();
            return;
        }
        NotePopup.show(popups.tick(videoMs, SystemClock.elapsedRealtime()));
    }

    static boolean isPlayerOpen() {
        PlayerType type = PlayerType.getCurrent();
        return type == PlayerType.WATCH_WHILE_MAXIMIZED || type == PlayerType.WATCH_WHILE_FULLSCREEN;
    }

    static void holdPopup() {
        popups.hold();
    }

    static void dismissPopup() {
        popups.dismiss();
        NotePopup.hide();
    }

    /** A Short never replaces the video, because the player goes back to it without telling. */
    private static void followPlayer() {
        if (VideoInformation.isShortsPlayerInFront()) return;
        String current = VideoInformation.getVideoId();
        if (current.isEmpty() || current.equals(videoId)) return;

        videoId = current;
        popups.reset();
        NotePopup.hide();
        apply(current, Collections.emptyList(), Progress.UNCHECKED);
        Threads.background(() -> load(current));
    }

    // Loading and requesting. These methods run in the background.

    private static void load(String id) {
        // While the backend is slow, the reader can be videos ahead.
        if (!id.equals(videoId)) return;
        try {
            Requests.Request request = Requests.get(id);
            if (request == null && !CoveredVideos.contains(id)) return;

            Api.Item item = Api.item(id);
            List<Note> loaded = item == null ? Collections.emptyList() : Api.notes(item.id);
            Progress loadedProgress = request == null ? Progress.ofItem(item) : Requests.progress(request);
            Threads.main(() -> {
                apply(id, loaded, loadedProgress);
                if (request != null) schedulePoll();
            });
        } catch (IOException | JSONException | RuntimeException ex) {
            Log.error("could not load the notes of " + id, ex);
        }
    }

    private static void request(String id, String title) {
        try {
            // The list of covered videos can be minutes old, and a check costs commonnotes.net money.
            Api.Item item = Api.item(id);
            Progress known = Progress.ofItem(item);
            if (known.kind != Progress.Kind.UNCHECKED) {
                List<Note> loaded = Api.notes(item.id);
                Threads.main(() -> {
                    apply(id, loaded, known);
                    Utils.showToastShort(loaded.isEmpty() ? known.line : countOf(loaded.size()));
                });
                return;
            }

            Requests.add(new Requests.Request(id, title, Api.requestNotes(id, title)));
            Threads.main(() -> {
                apply(id, notes, Progress.QUEUED);
                schedulePoll();
            });
        } catch (IOException | JSONException | RuntimeException ex) {
            Log.error("could not request notes for " + id, ex);
            Threads.main(() -> {
                apply(id, notes, Progress.UNCHECKED);
                Utils.showToastShort("Could not request notes");
            });
        }
    }

    private static final Runnable POLL = () -> Threads.background(CommonNotes::poll);

    private static void schedulePoll() {
        Threads.reschedule(POLL, progress.kind != Progress.Kind.WAITING ? POLL_OTHER_VIDEOS_MS
                : progress == Progress.QUEUED ? POLL_QUEUED_MS : POLL_CHECKING_MS);
    }

    private static void poll() {
        boolean unfinished = false;
        boolean failed = false;
        try {
            for (Requests.Request request : Requests.all()) {
                Progress now = Requests.progress(request);
                if (!now.isFinal()) {
                    unfinished = true;
                    Threads.main(() -> apply(request.videoId, notes, now));
                    continue;
                }
                Api.Item item = Api.item(request.videoId);
                List<Note> loaded = item == null ? Collections.emptyList() : Api.notes(item.id);
                Requests.remove(request.videoId);
                Threads.main(() -> {
                    apply(request.videoId, loaded, now);
                    String result = loaded.isEmpty() ? now.line : countOf(loaded.size());
                    Utils.showToastShort(request.videoId.equals(videoId) ? result : result + "\n" + request.title);
                });
            }
        } catch (IOException | JSONException | RuntimeException ex) {
            failed = true;
            Log.error("could not ask for the progress of the requests", ex);
        }
        if (failed) Threads.reschedule(POLL, POLL_OTHER_VIDEOS_MS);
        else if (unfinished) Threads.main(CommonNotes::schedulePoll);
    }

    // Back on the main thread.

    /** Ignores an answer for a video that is no longer in the player. */
    private static void apply(String id, List<Note> newNotes, Progress newProgress) {
        if (!id.equals(videoId)) return;
        if (notes != newNotes) {
            notes = newNotes;
            popups.setNotes(newNotes);
        }
        progress = newProgress;
        NotesButton.update();
    }

    static void onButtonClick() {
        followPlayer();
        if (!notes.isEmpty()) {
            dismissPopup();
            NotesSheet.show(notes, progress);
        } else if (progress.kind == Progress.Kind.UNCHECKED || progress.kind == Progress.Kind.FAILED) {
            requestNotes();
        } else {
            Utils.showToastShort(progress.line);
        }
    }

    static void requestNotes() {
        String id = videoId;
        if (id.isEmpty()) return;
        String title = VideoInformation.getVideoTitle();
        apply(id, notes, new Progress(Progress.Kind.WAITING, "Sending the request"));
        Utils.showToastShort("Requesting notes");
        Threads.userAction(() -> request(id, title == null ? "" : title));
    }

    /** Shows the vote at once, and takes it back if it could not be saved. */
    static void vote(Note note, Integer vote, Runnable onChange) {
        Integer before = note.vote;
        note.vote = vote;
        onChange.run();
        Threads.userAction(() -> {
            try {
                Api.vote(note.id, vote);
            } catch (IOException | JSONException | RuntimeException ex) {
                Log.error("could not save the vote", ex);
                Threads.main(() -> {
                    note.vote = before;
                    onChange.run();
                    Utils.showToastShort("Could not save your rating");
                });
            }
        });
    }

    static String countOf(int notes) {
        return notes == 1 ? "1 note" : notes + " notes";
    }
}
