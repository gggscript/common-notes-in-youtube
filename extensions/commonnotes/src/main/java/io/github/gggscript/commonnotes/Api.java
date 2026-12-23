package io.github.gggscript.commonnotes;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLEncoder;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The backend of commonnotes.net, as its browser extension 0.7.2 uses it. It is a Supabase project
 * without a stable API, so everything that depends on its tables is in this class and in {@link Account}.
 */
final class Api {
    static final String ORIGIN = "https://ugytvkevhsmcpunfvncw.supabase.co";
    /** The public key every client of the project sends. It is not a secret. */
    static final String PUBLIC_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InVneXR2a2V2aHNtY3B1bmZ2bmN3Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3Njc3NjQ0NjEsImV4cCI6MjA4MzM0MDQ2MX0.usre2NRqCKhQi80gtIq-8O7AZbzWvHv5V8ZFkZkeGus";

    private static final String REST = ORIGIN + "/rest/v1/";
    /** The most rows the backend returns at once. */
    private static final int PAGE_SIZE = 1000;
    /** Ends the paging if the backend ever ignores where a page starts. It has about 15 pages of videos now. */
    private static final int MAX_PAGES = 200;
    /** Far more than any note has, so only broken data is cut. */
    private static final int MAX_TEXT = 3_000;
    private static final int MAX_NOTES = 300;

    private static final String IS_YOUTUBE = "&or=" + encode("(url.ilike.*youtube.com*,url.ilike.*youtu.be*)");

    static final class Item {
        final String id;
        final String status;
        final String skipReason;
        final String stage;
        final int stageTotal;
        final boolean wholePageChecked;

        Item(JSONObject row) {
            id = row.optString("id");
            status = row.optString("status");
            skipReason = text(row, "skip_reason");
            JSONObject progress = row.optJSONObject("progress");
            stage = progress == null ? "" : progress.optString("stage");
            stageTotal = progress == null ? 0 : progress.optInt("total");
            wholePageChecked = text(row, "checked_scope").equals("page") && !row.isNull("first_checked_at");
        }
    }

    static final class RequestStatus {
        final String status;
        /** Null until the backend has linked the request to a video. */
        final String itemId;

        RequestStatus(JSONObject row) {
            status = text(row, "status");
            itemId = row.isNull("item_id") ? null : row.optString("item_id");
        }
    }

    private Api() {
    }

    /** @return The video's item, or null if commonnotes.net has never seen the video. */
    static Item item(String videoId) throws IOException, JSONException {
        // Older items store other forms of the address, so the id is what identifies the video.
        JSONArray rows = select("everything_items?select=" + ITEM_COLUMNS + ",url&url=ilike."
                + encode("*" + videoId + "*"));
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            if (videoId.equals(VideoIds.fromUrl(row.optString("url")))) return new Item(row);
        }
        return null;
    }

    private static final String ITEM_COLUMNS = "id,status,skip_reason,progress,checked_scope,first_checked_at";

    static Item itemById(String itemId) throws IOException, JSONException {
        JSONArray rows = select("everything_items?select=" + ITEM_COLUMNS + "&id=eq." + itemId);
        return rows.length() == 0 ? null : new Item(rows.getJSONObject(0));
    }

    /** @return The visible notes of a video in timeline order, with the reader's votes. */
    static List<Note> notes(String itemId) throws IOException, JSONException {
        JSONArray rows = select("everything_notes?select=id,note,p_helpful,created_at,author_id,"
                + "helpful_count,somewhat_helpful_count,not_helpful_count,"
                + "claim:everything_claims!inner(item_id,claim,context_quote,updated_quote,start_seconds,end_seconds),"
                + "sources:everything_note_sources(url,sort_order)"
                + "&claim.item_id=eq." + itemId + "&status=neq.hidden&order=created_at,id&limit=" + PAGE_SIZE);
        List<Note> notes = parseNotes(rows);
        Map<String, Integer> votes = new HashMap<>();
        try {
            votes = myVotes(notes);
        } catch (IOException | JSONException ex) {
            Log.error("could not load the reader's votes", ex);
        }
        for (Note note : notes) note.vote = note.countedVote = votes.get(note.id);
        return notes;
    }

    static List<Note> parseNotes(JSONArray rows) throws JSONException {
        List<Note> notes = new ArrayList<>();
        for (int i = 0; i < Math.min(rows.length(), MAX_NOTES); i++) {
            JSONObject row = rows.getJSONObject(i);
            JSONObject claim = row.getJSONObject("claim");
            // The video no longer says what the note answers.
            if (!claim.isNull("updated_quote")) continue;

            List<String> sources = sources(row.optJSONArray("sources"));
            String note = withoutLinksAtEnd(row.getString("note").trim(), sources);
            String quote = text(claim, "context_quote");
            notes.add(new Note(
                    row.getString("id"),
                    cut(note),
                    cut(quote.isEmpty() ? text(claim, "claim") : quote).replaceAll("\\s+", " ").trim(),
                    sources,
                    row.optDouble("p_helpful", 0.35),
                    claim.optLong("start_seconds", -1),
                    claim.optLong("end_seconds", -1),
                    new int[]{
                            // The author's own vote is cast automatically.
                            row.optInt("helpful_count") - (row.isNull("author_id") ? 0 : 1),
                            row.optInt("somewhat_helpful_count"),
                            row.optInt("not_helpful_count")},
                    timeMs(text(row, "created_at"))));
        }
        notes.sort(Comparator.comparingLong(note -> note.startMs));
        return notes;
    }

    /** Some notes name their sources at the end of the text instead. Moves those to the sources. */
    private static String withoutLinksAtEnd(String text, List<String> sources) {
        while (true) {
            int start = text.length();
            while (start > 0 && !Character.isWhitespace(text.charAt(start - 1))) start--;
            String word = text.substring(start);
            // A note that is nothing but a link stays as it is.
            if (start == 0 || !word.matches("https?://.+")) return text;
            if (!sources.contains(word)) sources.add(0, word);
            text = text.substring(0, start).trim();
        }
    }

    /** @return Now if the time can't be read, so that the note counts as new. */
    private static long timeMs(String time) {
        try {
            return OffsetDateTime.parse(time).toInstant().toEpochMilli();
        } catch (DateTimeParseException ex) {
            return System.currentTimeMillis();
        }
    }

    private static String cut(String text) {
        return text.length() <= MAX_TEXT ? text : text.substring(0, MAX_TEXT);
    }

    /** A source has one row for each quote that supports the note, so an address can repeat. */
    private static List<String> sources(JSONArray rows) {
        List<JSONObject> sorted = new ArrayList<>();
        for (int i = 0; rows != null && i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            // Anything but a web address could open another app.
            if (row != null && row.optString("url").matches("https?://.*")) sorted.add(row);
        }
        sorted.sort(Comparator.comparingInt(row -> row.optInt("sort_order")));
        List<String> urls = new ArrayList<>();
        for (JSONObject row : sorted) {
            String url = row.optString("url");
            if (!urls.contains(url)) urls.add(url);
        }
        return urls;
    }

    /**
     * Adds the id of every YouTube video commonnotes.net knows.
     *
     * @param since Only videos added since this ISO time, or null for all.
     */
    static void addCoveredVideos(String since, java.util.Collection<String> ids) throws IOException, JSONException {
        String after = "";
        for (int page = 0; page < MAX_PAGES; page++) {
            JSONArray rows = select("everything_items?select=id,url" + IS_YOUTUBE + "&order=id&limit=" + PAGE_SIZE
                    + (since == null ? "" : "&created_at=gte." + encode(since))
                    + (after.isEmpty() ? "" : "&id=gt." + after));
            for (int i = 0; i < rows.length(); i++) {
                String id = VideoIds.fromUrl(rows.getJSONObject(i).optString("url"));
                if (id != null) ids.add(id);
            }
            if (rows.length() < PAGE_SIZE) return;
            after = rows.getJSONObject(rows.length() - 1).getString("id");
        }
    }

    /** @return The token that is the only way to ask what became of the request. */
    static String requestNotes(String videoId, String title) throws IOException, JSONException {
        String feedUrl = null;
        try {
            // The backend groups videos by this form of the channel address.
            JSONObject embed = new JSONObject(Http.send("GET", "https://www.youtube.com/oembed?format=json&url="
                    + encode(VideoIds.watchUrl(videoId)), null));
            feedUrl = VideoIds.channelUrl(embed.optString("author_url"));
            if (title.isEmpty()) title = embed.optString("title");
        } catch (IOException | JSONException ignored) {
            // Some videos can't be embedded. The backend then finds the channel itself.
        }

        String token = UUID.randomUUID().toString();
        Account.Session session = currentAccount();
        send("POST", "everything_note_requests", new JSONObject()
                .put("page_url", VideoIds.watchUrl(videoId))
                .put("page_title", title)
                .put("selection", JSONObject.NULL)
                .put("page_text", JSONObject.NULL)
                .put("feed_url", feedUrl == null ? JSONObject.NULL : feedUrl)
                .put("steer", JSONObject.NULL)
                .put("user_id", session == null ? JSONObject.NULL : session.userId)
                .put("client_token", token), session, "return=minimal");
        return token;
    }

    /** @return Null while the backend has not picked up the request. */
    static RequestStatus requestStatus(String token) throws IOException, JSONException {
        JSONArray rows = new JSONArray(send("POST", "rpc/everything_request_status",
                new JSONObject().put("token", token), null, null));
        return rows.length() == 0 ? null : new RequestStatus(rows.getJSONObject(0));
    }

    /** @return How many claims the check found, and how many of them are through. */
    static int[] claimCounts(String itemId) throws IOException, JSONException {
        JSONArray rows = select("everything_claims?select=status&status=neq.skipped&item_id=eq." + itemId
                + "&limit=" + PAGE_SIZE);
        int finished = 0;
        for (int i = 0; i < rows.length(); i++) {
            String status = rows.getJSONObject(i).optString("status");
            if (status.equals("note") || status.equals("no_note") || status.equals("error")) finished++;
        }
        return new int[]{rows.length(), finished};
    }

    /** Notes and requests work without an account, so a problem with it must not stop them. */
    private static Account.Session currentAccount() {
        try {
            return Account.current();
        } catch (IOException | JSONException ex) {
            Log.error("could not use the anonymous account", ex);
            return null;
        }
    }

    private static Map<String, Integer> myVotes(List<Note> notes) throws IOException, JSONException {
        Map<String, Integer> votes = new HashMap<>();
        Account.Session session = notes.isEmpty() ? null : currentAccount();
        if (session == null) return votes;

        StringBuilder ids = new StringBuilder();
        for (Note note : notes) ids.append(ids.length() == 0 ? "" : ",").append(note.id);
        JSONArray rows = new JSONArray(send("GET", "everything_votes?select=note_id,vote&voter_id=eq."
                + session.userId + "&note_id=in.(" + ids + ")", null, session, null));
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            votes.put(row.getString("note_id"), row.getInt("vote"));
        }
        return votes;
    }

    /** @param vote The new vote, or null to take the vote back. */
    static void vote(String noteId, Integer vote) throws IOException, JSONException {
        Account.Session session = Account.currentOrNew();
        if (vote == null) {
            send("DELETE", "everything_votes?note_id=eq." + noteId + "&voter_id=eq." + session.userId,
                    null, session, "return=minimal");
            return;
        }
        send("POST", "everything_votes?on_conflict=note_id,voter_id", new JSONObject()
                .put("note_id", noteId)
                .put("voter_id", session.userId)
                .put("vote", vote.intValue())
                .put("platform", "extension"), session, "resolution=merge-duplicates,return=minimal");
    }

    private static JSONArray select(String path) throws IOException, JSONException {
        return new JSONArray(send("GET", path, null, null, null));
    }

    private static String send(String method, String path, JSONObject body, Account.Session session, String prefer)
            throws IOException {
        return Http.send(method, REST + path, body == null ? null : body.toString(),
                "apikey", PUBLIC_KEY,
                "Authorization", "Bearer " + (session == null ? PUBLIC_KEY : session.accessToken),
                "Prefer", prefer == null ? "count=none" : prefer);
    }

    private static String text(JSONObject row, String name) {
        // optString() turns a JSON null into the text "null".
        return row.isNull(name) ? "" : row.optString(name);
    }

    static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (java.io.UnsupportedEncodingException ex) {
            throw new AssertionError(ex);
        }
    }
}
