package io.github.gggscript.commonnotes;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Runs everything guarded, so no mistake here and no answer of the backend can crash YouTube. */
final class Threads {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService BACKGROUND = pool();
    /** Apart from the others, so a tap never waits for them while the backend is slow. */
    private static final ExecutorService USER_ACTIONS = pool();

    private Threads() {
    }

    private static ExecutorService pool() {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(2, 2, 30, TimeUnit.SECONDS, new LinkedBlockingQueue<>(),
                task -> new Thread(task, "common-notes"));
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }

    static void background(Runnable task) {
        BACKGROUND.execute(() -> guard(task));
    }

    static void userAction(Runnable task) {
        USER_ACTIONS.execute(() -> guard(task));
    }

    static void main(Runnable task) {
        MAIN.post(() -> guard(task));
    }

    /** Runs a task that is already guarded later, in place of the time it was scheduled for before. */
    static void reschedule(Runnable task, long delayMs) {
        MAIN.removeCallbacks(task);
        MAIN.postDelayed(task, delayMs);
    }

    static void guard(Runnable task) {
        try {
            task.run();
        } catch (Throwable ex) {
            Log.error("unexpected", ex);
        }
    }
}
