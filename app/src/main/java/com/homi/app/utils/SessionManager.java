package com.homi.app.utils;

import android.content.Context;
import android.content.SharedPreferences;

public final class SessionManager {
    private static final String PREFERENCES_NAME = "homi_session";
    private static final String KEY_ACTIVE_GROUP_ID = "active_group_id";
    private static final String KEY_ACTIVE_GROUP_NAME = "active_group_name";

    private final SharedPreferences preferences;

    public SessionManager(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    public void saveActiveGroup(String groupId, String groupName) {
        preferences.edit()
                .putString(KEY_ACTIVE_GROUP_ID, groupId)
                .putString(KEY_ACTIVE_GROUP_NAME, groupName)
                .apply();
    }

    public String getActiveGroupId() {
        return preferences.getString(KEY_ACTIVE_GROUP_ID, null);
    }

    public String getActiveGroupName() {
        return preferences.getString(KEY_ACTIVE_GROUP_NAME, null);
    }

    public void clearActiveGroup() {
        preferences.edit()
                .remove(KEY_ACTIVE_GROUP_ID)
                .remove(KEY_ACTIVE_GROUP_NAME)
                .apply();
    }
}
