package io.github.gggscript.commonnotes;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Decides which note is on screen during playback. A claim often lasts only a few seconds, which is less
 * than it takes to read its note, so a note stays until it could be read.
 */
final class PopupSchedule {
    private static final long READING_BASE_MS = 4_000;
    private static final long READING_MS_PER_CHARACTER = 60;
    /** A note that had to wait for another one is dropped once its claim is this long ago. */
    private static final long MAX_DELAY_MS = 15_000;
    /** Playback time is reported about once per second, and stops while paused. */
    private static final long MAX_TICK_MS = 1_500;
    private static final int MAX_PLAYBACK_SPEED = 8;
    private static final long JUMP_TOLERANCE_MS = 2_000;

    private List<Note> notes = Collections.emptyList();
    private final Set<Note> atPlayhead = new HashSet<>();
    private final Set<String> dismissed = new HashSet<>();
    private final Deque<Note> waiting = new ArrayDeque<>();
    private Note shown;
    private long shownForMs;
    private boolean held;
    private long lastVideoMs = -1;
    private long lastClockMs;

    /** Starts over for another video. */
    void reset() {
        setNotes(Collections.emptyList());
        dismissed.clear();
        shown = null;
        lastVideoMs = -1;
    }

    void setNotes(List<Note> notes) {
        this.notes = notes;
        atPlayhead.clear();
        waiting.clear();
    }

    Note shown() {
        return shown;
    }

    /** Keeps the shown note until it is dismissed, because the reader is busy with it. */
    void hold() {
        held = true;
    }

    /** Hides the shown note for the rest of the video. */
    void dismiss() {
        if (shown != null) dismissed.add(shown.id);
        shown = null;
    }

    /** @return The note to show now, or null for none. */
    Note tick(long videoMs, long clockMs) {
        long elapsed = lastVideoMs < 0 ? 0 : Math.max(0, Math.min(clockMs - lastClockMs, MAX_TICK_MS));
        long moved = videoMs - lastVideoMs;
        boolean jumped = lastVideoMs >= 0
                && (moved < -500 || moved > (clockMs - lastClockMs) * MAX_PLAYBACK_SPEED + JUMP_TOLERANCE_MS);
        lastVideoMs = videoMs;
        lastClockMs = clockMs;

        if (jumped) {
            waiting.clear();
            if (shown != null && !held && !isAtPlayhead(shown, videoMs)) shown = null;
        }

        for (Note note : notes) {
            if (!isAtPlayhead(note, videoMs)) {
                atPlayhead.remove(note);
            } else if (atPlayhead.add(note) && note != shown && !dismissed.contains(note.id)
                    && note.rating != Note.Rating.NOT_HELPFUL) {
                waiting.add(note);
            }
        }

        if (shown != null) {
            shownForMs += elapsed;
            boolean couldBeRead = shownForMs >= READING_BASE_MS + READING_MS_PER_CHARACTER * shown.text.length();
            if (!held && couldBeRead && (!waiting.isEmpty() || !isAtPlayhead(shown, videoMs))) shown = null;
        }
        while (shown == null && !waiting.isEmpty()) {
            Note next = waiting.remove();
            if (videoMs <= next.endMs + MAX_DELAY_MS) {
                shown = next;
                shownForMs = 0;
                held = false;
            }
        }
        return shown;
    }

    private static boolean isAtPlayhead(Note note, long videoMs) {
        return note.hasTime() && videoMs >= note.startMs && videoMs <= note.endMs;
    }
}
