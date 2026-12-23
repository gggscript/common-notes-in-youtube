package io.github.gggscript.commonnotes;

import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

/**
 * An anonymous account, which the first vote creates, as in the browser extension. Reading notes and
 * requesting them needs none.
 */
final class Account {
    static final class Session {
        final String userId;
        final String accessToken;

        Session(String userId, String accessToken) {
            this.userId = userId;
            this.accessToken = accessToken;
        }
    }

    private static final String AUTH = Api.ORIGIN + "/auth/v1/";
    private static final String USER_ID = "user_id";
    private static final String ACCESS_TOKEN = "access_token";
    private static final String REFRESH_TOKEN = "refresh_token";
    private static final String EXPIRES_AT = "expires_at";
    private static final long REFRESH_EARLY_MS = 90_000;

    private Account() {
    }

    /** @return The session, refreshed if needed, or null if there is no account yet. */
    static synchronized Session current() throws IOException, JSONException {
        SharedPreferences store = Store.preferences();
        String userId = store.getString(USER_ID, null);
        if (userId == null) return null;

        if (store.getLong(EXPIRES_AT, 0) - REFRESH_EARLY_MS > System.currentTimeMillis()) {
            return new Session(userId, store.getString(ACCESS_TOKEN, ""));
        }
        try {
            return save(auth("token?grant_type=refresh_token",
                    new JSONObject().put("refresh_token", store.getString(REFRESH_TOKEN, ""))));
        } catch (Http.StatusException ex) {
            if (ex.status != 400 && ex.status != 401 && ex.status != 403) throw ex;
            // The account can't be recovered, since nobody can sign in to an anonymous one.
            Log.error("the anonymous account expired", ex);
            store.edit().remove(USER_ID).apply();
            return null;
        }
    }

    static synchronized Session currentOrNew() throws IOException, JSONException {
        Session session = current();
        return session != null ? session : save(auth("signup", new JSONObject().put("data", new JSONObject())));
    }

    private static JSONObject auth(String path, JSONObject body) throws IOException, JSONException {
        return new JSONObject(Http.send("POST", AUTH + path, body.toString(), "apikey", Api.PUBLIC_KEY));
    }

    private static Session save(JSONObject answer) throws JSONException {
        Session session = new Session(answer.getJSONObject("user").getString("id"), answer.getString("access_token"));
        Store.preferences().edit()
                .putString(USER_ID, session.userId)
                .putString(ACCESS_TOKEN, session.accessToken)
                .putString(REFRESH_TOKEN, answer.getString("refresh_token"))
                .putLong(EXPIRES_AT, System.currentTimeMillis() + answer.getLong("expires_in") * 1000)
                .apply();
        return session;
    }
}
