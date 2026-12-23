package io.github.gggscript.commonnotes;

import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;

import app.morphe.extension.youtube.patches.VideoInformation;

/** Marks the notes on the seekbar. The patch adds the calls to the SponsorBlock drawing of Morphe Patches. */
public final class SeekbarPins {
    private static final float DP = Resources.getSystem().getDisplayMetrics().density;
    private static final Paint FILL = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint OUTLINE = new Paint(Paint.ANTI_ALIAS_FLAG);

    private static int left;
    private static int right;
    private static int thickness;

    static {
        OUTLINE.setColor(0xFFFFFFFF);
    }

    private SeekbarPins() {
    }

    /** Called before each time the seekbar is drawn. */
    public static void setSeekbar(Rect seekbar) {
        if (seekbar == null) return;
        left = seekbar.left;
        right = seekbar.right;
    }

    /** Called before each time the seekbar is drawn. It is 0 while a fullscreen video hides the seekbar. */
    public static void setThickness(int seekbarThickness) {
        thickness = seekbarThickness;
    }

    /** Called when the bar is drawn but the handle is not. */
    public static void draw(Canvas canvas, float centerY) {
        try {
            if (CommonNotes.notes().isEmpty() || right <= left || thickness <= 0 || !Store.pinsEnabled()) return;
            long length = VideoInformation.getVideoLength();
            if (length <= 0) return;
            for (Note note : CommonNotes.notes()) {
                if (!note.hasTime() || note.startMs > length) continue;
                float x = left + (float) note.startMs / length * (right - left);
                FILL.setColor(Colors.of(note.rating));
                canvas.drawCircle(x, centerY, 4 * DP, OUTLINE);
                canvas.drawCircle(x, centerY, 3 * DP, FILL);
            }
        } catch (RuntimeException ex) {
            Log.error("could not draw the pins", ex);
        }
    }
}
