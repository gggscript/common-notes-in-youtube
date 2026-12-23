package app.morphe.extension.shared.ui;

import android.app.Dialog;
import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

public class SheetBottomDialog {
    public static class SlideDialog extends Dialog {
        public SlideDialog(Context context) { super(context); }
    }

    public static SlideDialog createSlideDialog(Context context, View content) { throw new UnsupportedOperationException(); }
    public static LinearLayout createMainLayout(Context context, CharSequence title) { throw new UnsupportedOperationException(); }
    public static ScrollView addScrollableContent(LinearLayout mainLayout, View content) { throw new UnsupportedOperationException(); }
}
