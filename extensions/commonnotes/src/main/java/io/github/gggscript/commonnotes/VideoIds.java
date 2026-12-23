package io.github.gggscript.commonnotes;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class VideoIds {
    private static final Pattern VIDEO_URL = Pattern.compile(
            "^https?://(?:[\\w-]+\\.)*(?:youtu\\.be/|youtube\\.com/(?:(?:shorts|live|embed)/|\\w+\\?(?:.*&)?v=))([\\w-]{11})(?![\\w-])");
    private static final Pattern CHANNEL_URL = Pattern.compile(
            "^https?://(?:[\\w-]+\\.)*youtube\\.com/(@[\\w.-]+|channel/[\\w-]+)");

    private VideoIds() {
    }

    static String fromUrl(String url) {
        Matcher matcher = VIDEO_URL.matcher(url);
        return matcher.find() ? matcher.group(1) : null;
    }

    /** The one form of the address commonnotes.net stores new videos under. */
    static String watchUrl(String videoId) {
        return "https://www.youtube.com/watch?v=" + videoId;
    }

    static String channelUrl(String url) {
        Matcher matcher = CHANNEL_URL.matcher(url);
        return matcher.find() ? "https://www.youtube.com/" + matcher.group(1) : null;
    }
}
