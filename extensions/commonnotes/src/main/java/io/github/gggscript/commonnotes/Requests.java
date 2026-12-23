package io.github.gggscript.commonnotes;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** The requests this phone made that are not finished, kept across restarts. */
final class Requests {
    private static final String KEY = "requests";
    /** An older request fell through the cracks. */
    private static final long MAX_AGE_MS = 24 * 3_600_000L;

    static final class Request {
        final String videoId;
        final String title;
        final String token;

        Request(String videoId, String title, String token) {
            this.videoId = videoId;
            this.title = title;
            this.token = token;
        }
    }

    private Requests() {
    }

    static synchronized void add(Request request) throws JSONException {
        JSONObject requests = new JSONObject();
        JSONObject stored = stored();
        // Leaves the ones that are too old behind.
        for (Request other : all()) requests.put(other.videoId, stored.get(other.videoId));
        save(requests.put(request.videoId, new JSONObject()
                .put("title", request.title)
                .put("token", request.token)
                .put("at", System.currentTimeMillis())));
    }

    static synchronized void remove(String videoId) throws JSONException {
        JSONObject stored = stored();
        stored.remove(videoId);
        save(stored);
    }

    static synchronized Request get(String videoId) throws JSONException {
        for (Request request : all()) {
            if (request.videoId.equals(videoId)) return request;
        }
        return null;
    }

    static synchronized List<Request> all() throws JSONException {
        List<Request> requests = new ArrayList<>();
        JSONObject stored = stored();
        for (Iterator<String> ids = stored.keys(); ids.hasNext(); ) {
            String id = ids.next();
            JSONObject entry = stored.getJSONObject(id);
            if (System.currentTimeMillis() - entry.getLong("at") > MAX_AGE_MS) continue;
            requests.add(new Request(id, entry.getString("title"), entry.getString("token")));
        }
        return requests;
    }

    /** Asks the backend how far a request is. */
    static Progress progress(Request request) throws IOException, JSONException {
        Api.RequestStatus status = Api.requestStatus(request.token);
        if (status == null || status.itemId == null) return Progress.ofRequest(status, null, 0, 0);

        Api.Item item = Api.itemById(status.itemId);
        int[] claims = item != null && item.status.equals("processing")
                ? Api.claimCounts(status.itemId) : new int[2];
        return Progress.ofRequest(status, item, claims[0], claims[1]);
    }

    private static JSONObject stored() {
        try {
            return new JSONObject(Store.preferences().getString(KEY, "{}"));
        } catch (JSONException ex) {
            Log.error("could not read the requests", ex);
            return new JSONObject();
        }
    }

    private static void save(JSONObject requests) {
        Store.preferences().edit().putString(KEY, requests.toString()).apply();
    }
}
