package io.github.gggscript.commonnotes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class PopupScheduleTest {
    private final PopupSchedule schedule = new PopupSchedule();
    private long clock = 1_000_000;

    private static Note note(String id, long start, long end, double probabilityHelpful) {
        return new Note(id, String.join("", Collections.nCopies(100, "x")), "", Collections.emptyList(),
                probabilityHelpful, start, end, new int[3], 0);
    }

    private static Note note(String id, long start, long end) {
        return note(id, start, end, 0.35);
    }

    /** Plays at normal speed, and returns the note shown at the end. */
    private Note play(int fromSecond, int toSecond) {
        Note shown = null;
        for (int second = fromSecond; second <= toSecond; second++) {
            clock += 1_000;
            shown = schedule.tick(second * 1_000L, clock);
        }
        return shown;
    }

    @Test
    public void staysLongEnoughToRead() {
        Note note = note("a", 10, 13);
        schedule.setNotes(Collections.singletonList(note));
        assertNull(play(0, 9));
        assertSame(note, play(10, 10));
        assertSame(note, play(11, 19));
        assertNull(play(20, 20));
    }

    @Test
    public void staysForTheWholeClaim() {
        Note note = note("a", 10, 60);
        schedule.setNotes(Collections.singletonList(note));
        assertSame(note, play(0, 60));
        assertNull(play(61, 61));
    }

    @Test
    public void nextNoteWaitsUntilTheFirstCouldBeRead() {
        Note first = note("a", 10, 14);
        Note second = note("b", 12, 16);
        schedule.setNotes(Arrays.asList(first, second));
        assertSame(first, play(0, 19));
        assertSame(second, play(20, 29));
        assertNull(play(30, 30));
    }

    @Test
    public void dropsANoteThatWaitedTooLong() {
        Note first = note("a", 10, 14);
        schedule.setNotes(Arrays.asList(first, note("b", 11, 12)));
        play(0, 12);
        schedule.hold();
        assertSame(first, play(13, 60));
        schedule.dismiss();
        assertNull(play(61, 61));
    }

    @Test
    public void pausingDoesNotCountAsReading() {
        Note note = note("a", 10, 11);
        schedule.setNotes(Collections.singletonList(note));
        play(0, 12);
        clock += 600_000;
        assertSame(note, play(13, 13));
    }

    @Test
    public void jumpingAwayHidesTheNote() {
        schedule.setNotes(Collections.singletonList(note("a", 10, 14)));
        play(0, 11);
        assertNull(play(100, 100));
    }

    @Test
    public void showsTheNoteAgainAfterJumpingBack() {
        Note note = note("a", 10, 14);
        schedule.setNotes(Collections.singletonList(note));
        assertNull(play(0, 40));
        assertSame(note, play(9, 10));
    }

    @Test
    public void dismissedNotesStayAway() {
        schedule.setNotes(Collections.singletonList(note("a", 10, 14)));
        play(0, 11);
        schedule.dismiss();
        assertNull(play(12, 30));
        assertNull(play(9, 12));
    }

    @Test
    public void doesNotPopUpUnhelpfulNotesOrNotesWithoutATime() {
        schedule.setNotes(Arrays.asList(note("a", 10, 14, 0.1), note("b", -1, -1)));
        for (int second = 0; second < 40; second++) assertNull(play(second, second));
    }

    @Test
    public void keepsUpWithFastPlayback() {
        Note note = note("a", 10, 14);
        schedule.setNotes(Collections.singletonList(note));
        for (int second = 0; second <= 12; second += 3) {
            clock += 1_000;
            schedule.tick(second * 1_000L, clock);
        }
        assertEquals(note, schedule.shown());
    }
}
