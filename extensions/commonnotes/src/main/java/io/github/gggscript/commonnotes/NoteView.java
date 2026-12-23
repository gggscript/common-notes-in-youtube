package io.github.gggscript.commonnotes;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

import app.morphe.extension.shared.Utils;

/** One note: the words it is about, its text, its sources and the buttons to rate it. */
final class NoteView extends LinearLayout {
    private static final int[] VOTES = {Note.HELPFUL, Note.SOMEWHAT, Note.NOT_HELPFUL};
    private static final String[] VOTE_LABELS = {"Yes", "Somewhat", "No"};
    private static final int[] VOTE_COLORS = {Colors.HELPFUL, 0xFFF59E0B, Colors.NOT_HELPFUL};

    private final Note note;
    private final Colors colors;
    private final TextView[] voteButtons = new TextView[VOTES.length];

    /** @param onSeek Called after a tap on the time of the note, or null to leave the time out. */
    NoteView(Context context, Note note, Colors colors, Runnable onSeek) {
        super(context);
        this.note = note;
        this.colors = colors;
        setOrientation(VERTICAL);

        if (onSeek != null && note.hasTime()) addView(time(onSeek));
        if (!note.quote.isEmpty()) {
            TextView quote = text("“" + note.quote + "”", 13, colors.secondaryText);
            quote.setMaxLines(2);
            quote.setEllipsize(TextUtils.TruncateAt.END);
            addView(quote);
        }
        TextView body = text(note.text, 15, colors.text);
        body.setPadding(0, dp(4), 0, dp(4));
        body.setLineSpacing(0, 1.1f);
        addView(body);
        if (!note.sources.isEmpty()) addView(sources());
        addView(rating());
    }

    private TextView time(Runnable onSeek) {
        TextView time = text(formatTime(note.startMs), 14, colors.link);
        time.setTypeface(Typeface.DEFAULT_BOLD);
        time.setGravity(Gravity.CENTER_VERTICAL);
        time.setMinHeight(dp(36));
        time.setMinWidth(dp(56));
        time.setLayoutParams(new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        time.setContentDescription("Play from " + formatTime(note.startMs));
        time.setBackground(ripple(0));
        time.setOnClickListener(view -> onSeek.run());
        return time;
    }

    private TextView sources() {
        SpannableStringBuilder links = new SpannableStringBuilder();
        for (String url : note.sources) {
            if (links.length() > 0) links.append(", ");
            int start = links.length();
            links.append(siteOf(url));
            links.setSpan(new ClickableSpan() {
                @Override
                public void onClick(View view) {
                    Utils.openLink(url);
                }

                @Override
                public void updateDrawState(TextPaint paint) {
                    paint.setColor(colors.link);
                }
            }, start, links.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        TextView view = text(links, 13, colors.secondaryText);
        view.setLineSpacing(dp(4), 1);
        view.setMovementMethod(LinkMovementMethod.getInstance());
        return view;
    }

    private View rating() {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, 0);

        TextView question = text(note.rating == Note.Rating.HELPFUL ? "Rated helpful"
                : note.rating == Note.Rating.NOT_HELPFUL ? "Rated not helpful" : "Helpful?", 13, colors.secondaryText);
        row.addView(question, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));

        for (int i = 0; i < VOTES.length; i++) {
            Integer vote = VOTES[i];
            TextView button = text(VOTE_LABELS[i], 13, colors.text);
            button.setGravity(Gravity.CENTER);
            // Leaves room for a count of one digit, so that the buttons don't move when it appears.
            button.setPadding(dp(6), 0, dp(6), 0);
            button.setMinWidth((int) Math.ceil(button.getPaint().measureText(VOTE_LABELS[i])) + dp(28));
            button.setOnClickListener(view ->
                    CommonNotes.vote(note, vote.equals(note.vote) ? null : vote, this::showVote));
            LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT, dp(36));
            params.setMarginStart(dp(6));
            row.addView(button, params);
            voteButtons[i] = button;
        }
        showVote();
        return row;
    }

    private void showVote() {
        for (int i = 0; i < VOTES.length; i++) {
            boolean selected = note.vote != null && note.vote == VOTES[i];
            int count = note.showsVotes() ? note.votes(VOTES[i]) : 0;
            voteButtons[i].setText(count == 0 ? VOTE_LABELS[i] : VOTE_LABELS[i] + " " + count);
            voteButtons[i].setSelected(selected);
            voteButtons[i].setBackground(ripple(selected ? Colors.withAlpha(VOTE_COLORS[i], 0x66) : colors.faint));
        }
    }

    private RippleDrawable ripple(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(18));
        shape.setColor(color);
        GradientDrawable mask = new GradientDrawable();
        mask.setCornerRadius(dp(18));
        mask.setColor(0xFFFFFFFF);
        return new RippleDrawable(ColorStateList.valueOf(Colors.withAlpha(colors.text, 0x33)), shape, mask);
    }

    private TextView text(CharSequence text, float sizeSp, int color) {
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        return view;
    }

    private int dp(float dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    static String formatTime(long ms) {
        long seconds = ms / 1000;
        return seconds < 3600
                ? String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
                : String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }

    /** The site of a source. Many sources are copies on the Wayback Machine, which say nothing about the source. */
    static String siteOf(String url) {
        String original = url.replaceFirst("^https?://web\\.archive\\.org/web/[^/]+/(?=https?://)", "");
        String host = Uri.parse(original).getHost();
        return host == null ? original : host.replaceFirst("^www\\.", "");
    }
}
