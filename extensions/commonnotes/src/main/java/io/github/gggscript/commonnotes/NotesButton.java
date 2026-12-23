package io.github.gggscript.commonnotes;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;
import android.widget.ImageView;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

import app.morphe.extension.youtube.videoplayer.PlayerOverlayButton;

/**
 * The button in the player. Its badge says what a tap does: a plus requests notes, a number opens that many
 * notes. A turning arc means a check is running, and a check mark that the video needs no notes.
 */
final class NotesButton extends ImageView {
    private static final float BADGE_RADIUS_DP = 7;
    private static final float BADGE_OFFSET_DP = 9;
    private static final int SPINNER_TURN_MS = 1_000;

    /** The app has more than one player layout, each with its own button. */
    private static final List<WeakReference<NotesButton>> buttons = new ArrayList<>();

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;

    private NotesButton(Context context) {
        super(context);
        dp = getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeWidth(1.6f * dp);
        text.setColor(Color.WHITE);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.DEFAULT_BOLD);
    }

    static void attach(View fullscreenButton) {
        NotesButton button = PlayerOverlayButton.addButton(fullscreenButton, null,
                new NotesButton(fullscreenButton.getContext()), "common_notes_button", null,
                view -> Threads.guard(CommonNotes::onButtonClick), null);
        if (button == null) return;
        buttons.removeIf(other -> other.get() == null);
        buttons.add(new WeakReference<>(button));
        update();
    }

    static void update() {
        String description = description();
        for (WeakReference<NotesButton> reference : buttons) {
            NotesButton button = reference.get();
            if (button == null) continue;
            button.setContentDescription(description);
            button.invalidate();
        }
    }

    private static String description() {
        if (!CommonNotes.notes().isEmpty()) return "Common Notes: " + CommonNotes.countOf(CommonNotes.notes().size());
        Progress progress = CommonNotes.progress();
        return progress.kind == Progress.Kind.UNCHECKED ? "Request Common Notes" : "Common Notes: " + progress.line;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float x = getPaddingLeft() + (getWidth() - getPaddingLeft() - getPaddingRight()) / 2f + BADGE_OFFSET_DP * dp;
        float y = getPaddingTop() + (getHeight() - getPaddingTop() - getPaddingBottom()) / 2f - BADGE_OFFSET_DP * dp;
        float radius = BADGE_RADIUS_DP * dp;
        int count = CommonNotes.notes().size();
        Progress.Kind kind = CommonNotes.progress().kind;

        boolean canRequest = count == 0 && kind == Progress.Kind.UNCHECKED;
        fill.setColor(count > 0 ? Colors.NEEDS_RATINGS : canRequest ? Color.WHITE : 0xE6303030);
        stroke.setColor(canRequest ? 0xFF181818 : Color.WHITE);
        canvas.drawCircle(x, y, radius, fill);

        float arm = 3 * dp;
        if (count > 0) {
            text.setTextSize((count < 10 ? 10 : 8.5f) * dp);
            canvas.drawText(count < 100 ? Integer.toString(count) : "99", x, y - (text.ascent() + text.descent()) / 2, text);
        } else if (canRequest) {
            canvas.drawLine(x - arm, y, x + arm, y, stroke);
            canvas.drawLine(x, y - arm, x, y + arm, stroke);
        } else if (kind == Progress.Kind.DONE) {
            canvas.drawLine(x - arm, y + 0.2f * dp, x - 0.8f * dp, y + 2.4f * dp, stroke);
            canvas.drawLine(x - 0.8f * dp, y + 2.4f * dp, x + arm, y - 2.2f * dp, stroke);
        } else if (kind != Progress.Kind.WAITING) {
            canvas.drawLine(x, y - arm, x, y + 0.5f * dp, stroke);
            canvas.drawPoint(x, y + arm, stroke);
        }

        if (kind == Progress.Kind.WAITING) {
            float start = (SystemClock.uptimeMillis() % SPINNER_TURN_MS) * 360f / SPINNER_TURN_MS;
            float r = count > 0 ? radius + 1.5f * dp : 3.5f * dp;
            canvas.drawArc(x - r, y - r, x + r, y + r, start, 270, false, stroke);
            postInvalidateOnAnimation();
        }
    }
}
