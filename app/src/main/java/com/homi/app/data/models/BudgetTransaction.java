package com.homi.app.data.models;

import com.google.firebase.Timestamp;

public class BudgetTransaction {
    public static final String TYPE_DEPOSIT = "DEPOSIT";
    public static final String TYPE_SPEND = "SPEND";

    public static final String CATEGORY_FUNDS = "FUNDS";
    public static final String CATEGORY_GROCERIES = "GROCERIES";
    public static final String CATEGORY_BILLS = "BILLS";
    public static final String CATEGORY_TRANSPORT = "TRANSPORT";
    public static final String CATEGORY_RENT = "RENT";
    public static final String CATEGORY_HOUSEHOLD = "HOUSEHOLD";
    public static final String CATEGORY_ENTERTAINMENT = "ENTERTAINMENT";
    public static final String CATEGORY_OTHER = "OTHER";

    private String id;
    private String type;
    private String title;
    private long amountInMillimes;
    private String category;
    private Timestamp date;
    private String createdBy;
    private String createdByName;
    private String taskId;
    private Timestamp createdAt;

    public BudgetTransaction() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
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

    public Timestamp getDate() {
        return date;
    }

    public void setDate(Timestamp date) {
        this.date = date;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public String getCreatedByName() {
        return createdByName;
    }

    public void setCreatedByName(String createdByName) {
        this.createdByName = createdByName;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public static boolean isSpendingCategory(String category) {
        return CATEGORY_GROCERIES.equals(category)
                || CATEGORY_BILLS.equals(category)
                || CATEGORY_TRANSPORT.equals(category)
                || CATEGORY_RENT.equals(category)
                || CATEGORY_HOUSEHOLD.equals(category)
                || CATEGORY_ENTERTAINMENT.equals(category)
                || CATEGORY_OTHER.equals(category);
    }
}
