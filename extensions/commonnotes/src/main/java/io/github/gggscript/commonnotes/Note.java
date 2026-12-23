package io.github.gggscript.commonnotes;

import java.util.List;

/** A note on one stretch of a video. Immutable, apart from the reader's own vote. */
final class Note {
    /** The database uses the same bars to call a note rated. */
    private static final double RATED_HELPFUL_AT = 0.78;
    private static final double RATED_NOT_HELPFUL_AT = 0.2;
    /** For the claims without an end, as the browser extension does it. */
    private static final long DEFAULT_CLAIM_MS = 30_000;

    private static final long VOTES_HIDDEN_FOR_MS = 7 * 24 * 3_600_000L;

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
    /** How many readers voted {@link #HELPFUL}, {@link #SOMEWHAT} and {@link #NOT_HELPFUL}, when the note was loaded. */
    private final int[] votes;
    private final long createdMs;

    /** The reader's own vote, or null. Only used on the main thread once the note is shown. */
    Integer vote;
    /** The reader's vote that {@link #votes} already includes, or null. */
    Integer countedVote;

    Note(String id, String text, String quote, List<String> sources, double probabilityHelpful,
         long startSeconds, long endSeconds, int[] votes, long createdMs) {
        this.id = id;
        this.text = text;
        this.quote = quote;
        this.sources = sources;
        this.rating = probabilityHelpful >= RATED_HELPFUL_AT ? Rating.HELPFUL
                : probabilityHelpful <= RATED_NOT_HELPFUL_AT ? Rating.NOT_HELPFUL
                : Rating.NEEDS_RATINGS;
        this.startMs = startSeconds < 0 ? -1 : startSeconds * 1000;
        this.endMs = endSeconds < 0 ? startMs + DEFAULT_CLAIM_MS : endSeconds * 1000;
        this.votes = votes;
        this.createdMs = createdMs;
    }

    /** As the browser extension does it, the votes of others are hidden while they could still sway the reader. */
    boolean showsVotes() {
        return rating != Rating.NEEDS_RATINGS || vote != null
                || System.currentTimeMillis() - createdMs > VOTES_HIDDEN_FOR_MS;
    }

    /** @return How many readers voted like this, with the reader's own vote as it is now. */
    int votes(int kind) {
        int count = votes[HELPFUL - kind];
        if (countedVote != null && countedVote == kind) count--;
        if (vote != null && vote == kind) count++;
        return Math.max(0, count);
    }

    boolean hasTime() {
        return startMs >= 0;
    }
}
