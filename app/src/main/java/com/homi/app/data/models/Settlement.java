package com.homi.app.data.models;

import com.google.firebase.Timestamp;

public class Settlement {
    private String id;
    private String fromUser;
    private String toUser;
    private long amountInMillimes;
    private Timestamp createdAt;
    private String createdBy;

    public Settlement() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getFromUser() {
        return fromUser;
    }

    public void setFromUser(String fromUser) {
        this.fromUser = fromUser;
    }

    public String getToUser() {
        return toUser;
    }

    public void setToUser(String toUser) {
        this.toUser = toUser;
    }

    public long getAmountInMillimes() {
        return amountInMillimes;
    }

    public void setAmountInMillimes(long amountInMillimes) {
        this.amountInMillimes = amountInMillimes;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }
}
