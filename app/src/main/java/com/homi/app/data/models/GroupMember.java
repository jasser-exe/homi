package com.homi.app.data.models;

import com.google.firebase.Timestamp;

public class GroupMember {
    private String uid;
    private String displayName;
    private String role;
    private Timestamp joinedAt;
    private boolean canSpend;

    public GroupMember() {
    }

    public String getUid() {
        return uid;
    }

    public void setUid(String uid) {
        this.uid = uid;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Timestamp getJoinedAt() {
        return joinedAt;
    }

    public void setJoinedAt(Timestamp joinedAt) {
        this.joinedAt = joinedAt;
    }

    public boolean isCanSpend() {
        return canSpend;
    }

    public void setCanSpend(boolean canSpend) {
        this.canSpend = canSpend;
    }
}
