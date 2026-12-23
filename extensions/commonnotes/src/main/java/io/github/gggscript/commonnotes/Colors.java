package io.github.gggscript.commonnotes;

import android.graphics.Color;

import app.morphe.extension.shared.theme.ThemeUtils;

/** The colors of a surface notes are drawn on. The colors of the ratings are those of the browser extension. */
final class Colors {
    static final int HELPFUL = 0xFF22C55E;
    static final int NEEDS_RATINGS = 0xFF3B82F6;
    static final int NOT_HELPFUL = 0xFFEF4444;

    final int background;
    final int text;
    final int secondaryText;
    final int faint;
    final int divider;
    final int link;

    private Colors(int background, int text) {
        this.background = background;
        this.text = text;
        secondaryText = withAlpha(text, 0xB3);
        faint = withAlpha(text, 0x1F);
        divider = withAlpha(text, 0x33);
        link = Color.luminance(background) < 0.5f ? 0xFF7CB4FF : 0xFF065FD4;
    }

    static Colors ofTheme() {
        return new Colors(ThemeUtils.getDialogBackgroundColor(), ThemeUtils.getDialogTextColor());
    }

    /** Set apart from the page, which has the same background as the dialogs in the black theme. */
    static Colors overPage() {
        Colors theme = ofTheme();
        return new Colors(blend(theme.background, theme.text, 0.09f), theme.text);
    }

    static Colors overVideo() {
        return new Colors(0xF2181818, Color.WHITE);
    }

    static int of(Note.Rating rating) {
        return rating == Note.Rating.HELPFUL ? HELPFUL
                : rating == Note.Rating.NOT_HELPFUL ? NOT_HELPFUL
                : NEEDS_RATINGS;
    }

    private static int blend(int color, int other, float share) {
        return Color.rgb(
                Math.round(Color.red(color) + (Color.red(other) - Color.red(color)) * share),
                Math.round(Color.green(color) + (Color.green(other) - Color.green(color)) * share),
                Math.round(Color.blue(color) + (Color.blue(other) - Color.blue(color)) * share));
    }

    static int withAlpha(int color, int alpha) {
        return (color & 0xFFFFFF) | (alpha << 24);
    }
}
