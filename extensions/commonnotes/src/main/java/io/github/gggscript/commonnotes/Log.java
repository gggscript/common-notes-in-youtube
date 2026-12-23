package io.github.gggscript.commonnotes;

final class Log {
    private static final String TAG = "CommonNotes";

    private Log() {
    }

    static void error(String message, Throwable ex) {
        android.util.Log.e(TAG, message, ex);
    }
}
