package app.morphe.extension.shared;

import android.app.Activity;
import android.content.Context;

/** Signatures of the official Morphe Patches this add-on calls. The real class is in the patched app. */
public class Utils {
    public static Activity getActivity() { throw new UnsupportedOperationException(); }
    public static Context getContext() { throw new UnsupportedOperationException(); }
    public static void showToastShort(String message) { throw new UnsupportedOperationException(); }
    public static void openLink(String url) { throw new UnsupportedOperationException(); }
}
