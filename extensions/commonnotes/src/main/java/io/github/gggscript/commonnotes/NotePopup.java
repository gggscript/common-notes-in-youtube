package io.github.gggscript.commonnotes;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ScrollView;

import app.morphe.extension.shared.Utils;
import app.morphe.extension.youtube.shared.PlayerType;

/**
 * The card of the note at the playhead. It is right below the player, or over the lower left corner of a
 * fullscreen video, so it hides nothing of the video in portrait and leaves the controls free in fullscreen.
 * It is an overlay on the activity, so nothing moves when it comes and goes.
 */
@SuppressLint("ViewConstructor")
final class NotePopup extends FrameLayout implements ViewTreeObserver.OnPreDrawListener {
    private static NotePopup current;

    private final Note note;
    private final boolean fullscreen;
    private final View player;
    private final float dp;
    private final int touchSlop;
    private float downX;
    private float downY;
    private final int[] playerPosition = new int[2];
    private final int[] parentPosition = new int[2];

    /** @param note The note to show, or null for none. */
    static void show(Note note) {
        if (note == null) {
            hide();
            return;
        }
        boolean fullscreen = PlayerType.getCurrent() == PlayerType.WATCH_WHILE_FULLSCREEN;
        if (current != null && current.note == note && current.fullscreen == fullscreen
                && current.isAttachedToWindow()) return;

        hide();
        Activity activity = Utils.getActivity();
        if (activity == null) return;
        View player = activity.findViewById(identifier(activity, "player_view", "id"));
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (player == null || content == null) return;
        current = new NotePopup(activity, note, fullscreen, player);
        content.addView(current, current.layout(content));
    }

    static void hide() {
        if (current == null) return;
        NotePopup popup = current;
        current = null;
        if (popup.getParent() instanceof ViewGroup) ((ViewGroup) popup.getParent()).removeView(popup);
    }

    private NotePopup(Context context, Note note, boolean fullscreen, View player) {
        super(context);
        this.note = note;
        this.fullscreen = fullscreen;
        this.player = player;
        dp = getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();

        Colors colors = fullscreen ? Colors.overVideo() : Colors.overPage();
        GradientDrawable background = new GradientDrawable();
        background.setColor(colors.background);
        background.setCornerRadius(12 * dp);
        background.setStroke(Math.max(1, Math.round(dp)), colors.faint);
        setBackground(background);
        setElevation(6 * dp);
        // A touch between the texts must not reach the page below.
        setClickable(true);

        NoteView view = new NoteView(context, note, colors, null);
        int padding = Math.round(12 * dp);
        view.setPadding(padding, padding, padding, padding);
        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.addView(view);
        addView(scroll);

        // Leaves room for the button beside the first line, which is the quote.
        if (view.getChildCount() > 0) view.getChildAt(0).setPadding(0, view.getChildAt(0).getPaddingTop(), Math.round(28 * dp), 0);
        ImageView close = new ImageView(context);
        close.setImageResource(identifier(context, "common_notes_close", "drawable"));
        close.setColorFilter(colors.secondaryText);
        int inset = Math.round(12 * dp);
        close.setPadding(inset, inset, inset, inset);
        close.setContentDescription("Dismiss this note");
        close.setOnClickListener(v -> CommonNotes.dismissPopup());
        addView(close, new LayoutParams(Math.round(44 * dp), Math.round(44 * dp), Gravity.TOP | Gravity.END));
    }

    private static int identifier(Context context, String name, String type) {
        return context.getResources().getIdentifier(name, type, context.getPackageName());
    }

    private LayoutParams layout(ViewGroup parent) {
        int margin = Math.round(8 * dp);
        int width = Math.min(parent.getWidth() - 2 * margin, Math.round((fullscreen ? 380 : 600) * dp));
        LayoutParams params = new LayoutParams(width, LayoutParams.WRAP_CONTENT);
        if (fullscreen) {
            params.gravity = Gravity.BOTTOM | Gravity.START;
            params.setMarginStart(Math.round(32 * dp));
            // Just above the time and the chapter, which show with the controls.
            params.bottomMargin = Math.round(120 * dp);
            params.topMargin = margin;
        } else {
            params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            params.topMargin = margin;
            params.bottomMargin = margin;
        }
        return params;
    }

    /** Ends at the edge of the screen, and scrolls if the note is longer. */
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int available = MeasureSpec.getSize(heightMeasureSpec) - (fullscreen ? 0 : player.getHeight());
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(Math.max(0, available), MeasureSpec.AT_MOST));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnPreDrawListener(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(this);
        super.onDetachedFromWindow();
    }

    /** Follows the player in the same frame, and leaves with it when it is minimized. */
    @Override
    public boolean onPreDraw() {
        if (!CommonNotes.isPlayerOpen()
                || fullscreen != (PlayerType.getCurrent() == PlayerType.WATCH_WHILE_FULLSCREEN)) {
            setVisibility(INVISIBLE);
            post(NotePopup::hide);
            return true;
        }
        if (!fullscreen && getParent() instanceof View) {
            player.getLocationInWindow(playerPosition);
            ((View) getParent()).getLocationInWindow(parentPosition);
            float y = playerPosition[1] + player.getHeight() - parentPosition[1];
            if (getTranslationY() != y) setTranslationY(y);
        }
        return true;
    }

    // A sideways swipe dismisses the card, and any other touch keeps it on screen.

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            CommonNotes.holdPopup();
            downX = event.getRawX();
            downY = event.getRawY();
        }
        float x = Math.abs(event.getRawX() - downX);
        return event.getActionMasked() == MotionEvent.ACTION_MOVE
                && x > touchSlop && x > Math.abs(event.getRawY() - downY);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getRawX() - downX;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                setTranslationX(x);
                setAlpha(1 - Math.min(1, Math.abs(x) / getWidth()));
                break;
            case MotionEvent.ACTION_UP:
                if (Math.abs(x) > getWidth() / 4f) {
                    CommonNotes.dismissPopup();
                    break;
                }
                // Fall through.
            case MotionEvent.ACTION_CANCEL:
                setTranslationX(0);
                setAlpha(1);
                break;
            default:
        }
        return true;
    }
}
