package com.homi.app.data.models;

import com.google.firebase.Timestamp;

public class ShoppingItem {
    public static final String UNIT_PIECE = "PIECE";
    public static final String UNIT_KILOGRAM = "KILOGRAM";
    public static final String UNIT_GRAM = "GRAM";
    public static final String UNIT_LITER = "LITER";
    public static final String UNIT_MILLILITER = "MILLILITER";
    public static final String UNIT_PACKAGE = "PACKAGE";
    public static final String UNIT_OTHER = "OTHER";

    private static final String[] UNIT_VALUES = {
            UNIT_PIECE, UNIT_KILOGRAM, UNIT_GRAM, UNIT_LITER,
            UNIT_MILLILITER, UNIT_PACKAGE, UNIT_OTHER
    };

    private String id;
    private String name;
    private double quantity;
    private String unit;
    private String addedBy;
    private String addedByName;
    private boolean purchased;
    private String purchasedBy;
    private String purchasedByName;
    private Timestamp createdAt;
    private Timestamp updatedAt;

    public ShoppingItem() {
    }

    public static boolean isValidUnit(String unit) {
        for (String allowedUnit : UNIT_VALUES) {
            if (allowedUnit.equals(unit)) {
                return true;
            }
        }
        return false;
    }

    public static String unitForPosition(int position) {
        return position >= 0 && position < UNIT_VALUES.length ? UNIT_VALUES[position] : null;
    }

    public static int positionForUnit(String unit) {
        for (int i = 0; i < UNIT_VALUES.length; i++) {
            if (UNIT_VALUES[i].equals(unit)) {
                return i;
            }
        }
        return 0;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public double getQuantity() {
        return quantity;
    }

    public void setQuantity(double quantity) {
        this.quantity = quantity;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public String getAddedBy() {
        return addedBy;
    }

    public void setAddedBy(String addedBy) {
        this.addedBy = addedBy;
    }

    public String getAddedByName() {
        return addedByName;
    }

    public void setAddedByName(String addedByName) {
        this.addedByName = addedByName;
    }

    public boolean isPurchased() {
        return purchased;
    }

    public void setPurchased(boolean purchased) {
        this.purchased = purchased;
    }

    public String getPurchasedBy() {
        return purchasedBy;
    }

    public void setPurchasedBy(String purchasedBy) {
        this.purchasedBy = purchasedBy;
    }

    public String getPurchasedByName() {
        return purchasedByName;
    }

    public void setPurchasedByName(String purchasedByName) {
        this.purchasedByName = purchasedByName;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Timestamp updatedAt) {
        this.updatedAt = updatedAt;
    }
}
