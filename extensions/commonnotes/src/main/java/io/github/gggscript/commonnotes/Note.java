package io.github.gggscript.commonnotes;

import java.util.List;

/** A note on one stretch of a video. Immutable, apart from the reader's own vote. */
final class Note {
    /** The database uses the same bars to call a note rated. */
    private static final double RATED_HELPFUL_AT = 0.78;
    private static final double RATED_NOT_HELPFUL_AT = 0.2;
    /** For the claims without an end, as the browser extension does it. */
    private static final long DEFAULT_CLAIM_MS = 30_000;

    static final int HELPFUL = 1;
    static final int SOMEWHAT = 0;
    static final int NOT_HELPFUL = -1;

    enum Rating {HELPFUL, NEEDS_RATINGS, NOT_HELPFUL}

    final String id;
    final String text;
    final String quote;
    final List<String> sources;
    final Rating rating;
    /** Negative if the note is on the video as a whole. */
    final long startMs;
    final long endMs;

    /** The reader's own vote, or null. Only used on the main thread once the note is shown. */
    Integer vote;

    Note(String id, String text, String quote, List<String> sources, double probabilityHelpful,
         long startSeconds, long endSeconds) {
        this.id = id;
        this.text = text;
        this.quote = quote;
        this.sources = sources;
        this.rating = probabilityHelpful >= RATED_HELPFUL_AT ? Rating.HELPFUL
                : probabilityHelpful <= RATED_NOT_HELPFUL_AT ? Rating.NOT_HELPFUL
                : Rating.NEEDS_RATINGS;
        this.startMs = startSeconds < 0 ? -1 : startSeconds * 1000;
        this.endMs = endSeconds < 0 ? startMs + DEFAULT_CLAIM_MS : endSeconds * 1000;
    }

    boolean hasTime() {
        return startMs >= 0;
    }
}
