package io.github.gggscript.commonnotes;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.List;

import app.morphe.extension.shared.Utils;
import app.morphe.extension.shared.ui.SheetBottomDialog;
import app.morphe.extension.youtube.patches.VideoInformation;

/** All notes of the video, opened at the note playback reached last. */
final class NotesSheet {
    private static WeakReference<Dialog> open = new WeakReference<>(null);

    private NotesSheet() {
    }

    static boolean isOpen() {
        Dialog dialog = open.get();
        return dialog != null && dialog.isShowing();
    }

    static void show(List<Note> notes, Progress progress) {
        Activity activity = Utils.getActivity();
        if (activity == null) return;
        Colors colors = Colors.ofTheme();
        float dp = activity.getResources().getDisplayMetrics().density;

        LinearLayout sheet = SheetBottomDialog.createMainLayout(activity, CommonNotes.countOf(notes.size()));
        Dialog dialog = SheetBottomDialog.createSlideDialog(activity, sheet);

        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        list.setDividerDrawable(divider(colors, Math.max(1, Math.round(dp))));
        if (progress.kind != Progress.Kind.DONE) list.addView(status(activity, progress, colors, dialog));

        long videoMs = VideoInformation.getVideoTime();
        View current = null;
        for (Note note : notes) {
            NoteView view = new NoteView(activity, note, colors, () -> {
                dialog.dismiss();
                VideoInformation.seekTo(note.startMs);
            });
            // The time brings space of its own, so the text is as far from the divider above as the buttons from the one below.
            view.setPadding(0, Math.round((note.hasTime() ? 5 : 18) * dp), 0, Math.round(18 * dp));
            list.addView(view);
            if (note.startMs <= videoMs) current = view;
        }

        ScrollView scroll = SheetBottomDialog.addScrollableContent(sheet, list);
        if (current != null) {
            View target = current;
            scroll.post(() -> scroll.scrollTo(0, target.getTop()));
        }
        open = new WeakReference<>(dialog);
        dialog.show();
    }

    private static Drawable divider(Colors colors, int height) {
        GradientDrawable line = new GradientDrawable();
        line.setColor(colors.divider);
        line.setSize(0, height);
        return line;
    }

    /** Notes can exist before the whole video was checked. */
    private static View status(Activity activity, Progress progress, Colors colors, Dialog dialog) {
        boolean canRequest = progress.kind == Progress.Kind.UNCHECKED || progress.kind == Progress.Kind.FAILED;
        TextView view = new TextView(activity);
        view.setText(canRequest ? "Check the whole video" : progress.line);
        view.setTextSize(14);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(canRequest ? colors.link : colors.secondaryText);
        view.setMinHeight(Math.round(44 * activity.getResources().getDisplayMetrics().density));
        if (canRequest) {
            view.setOnClickListener(v -> {
                dialog.dismiss();
                CommonNotes.requestNotes();
            });
        }
        return view;
    }
}
