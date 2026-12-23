package app.morphe.extension.youtube.videoplayer;

import android.view.View;
import android.widget.ImageView;

import java.util.function.BooleanSupplier;

public class PlayerOverlayButton {
    public static <T extends ImageView> T addButton(View sourceButton, PlayerButton id, T button, String drawableName,
                                                    BooleanSupplier isEnabled, View.OnClickListener onClick,
                                                    View.OnLongClickListener onLongClick) {
        throw new UnsupportedOperationException();
    }
}
