package io.github.gggscript.commonnotes;

import android.content.Context;
import android.content.SharedPreferences;

import app.morphe.extension.shared.Utils;

/** Where this add-on keeps its data, and the switches the patch adds to the Morphe settings. */
final class Store {
    private Store() {
    }

    static SharedPreferences preferences() {
        return Utils.getContext().getSharedPreferences("common_notes", Context.MODE_PRIVATE);
    }

    static boolean popupEnabled() {
        return isOn("common_notes_popup");
    }

    static boolean pinsEnabled() {
        return isOn("common_notes_pins");
    }

    /** The keys are declared in CommonNotesPatch.kt. Android itself saves them, to the file of the Morphe settings. */
    private static boolean isOn(String key) {
        return Utils.getContext().getSharedPreferences("morphe_prefs", Context.MODE_PRIVATE).getBoolean(key, true);
    }
}
