package com.homi.app.data.models;

import com.google.firebase.Timestamp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Expense {
    public static final String CATEGORY_GROCERIES = "GROCERIES";
    public static final String CATEGORY_BILLS = "BILLS";
    public static final String CATEGORY_TRANSPORT = "TRANSPORT";
    public static final String CATEGORY_RENT = "RENT";
    public static final String CATEGORY_HOUSEHOLD = "HOUSEHOLD";
    public static final String CATEGORY_ENTERTAINMENT = "ENTERTAINMENT";
    public static final String CATEGORY_OTHER = "OTHER";

    private String id;
    private String title;
    private long amountInMillimes;
    private String category;
    private String paidBy;
    private String paidByName;
    private List<String> participants = new ArrayList<>();
    private Map<String, Long> shares = new HashMap<>();
    private Timestamp date;
    private Timestamp createdAt;
    private String createdBy;

    public Expense() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public long getAmountInMillimes() {
        return amountInMillimes;
    }

    public void setAmountInMillimes(long amountInMillimes) {
        this.amountInMillimes = amountInMillimes;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getPaidBy() {
        return paidBy;
    }

    public void setPaidBy(String paidBy) {
        this.paidBy = paidBy;
    }

    public String getPaidByName() {
        return paidByName;
    }

    public void setPaidByName(String paidByName) {
        this.paidByName = paidByName;
    }

    public List<String> getParticipants() {
        return participants;
    }

    public void setParticipants(List<String> participants) {
        this.participants = participants == null ? new ArrayList<>() : new ArrayList<>(participants);
    }

    public Map<String, Long> getShares() {
        return shares;
    }

    public void setShares(Map<String, Long> shares) {
        this.shares = shares == null ? new HashMap<>() : new HashMap<>(shares);
    }

    public Timestamp getDate() {
        return date;
    }

    public void setDate(Timestamp date) {
        this.date = date;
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
