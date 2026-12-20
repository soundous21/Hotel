package com.hotel.model;

/** A breakfast dish. */
public class BreakfastItem extends MenuItem {

    public static final String CATEGORY = "BREAKFAST";

    BreakfastItem() {
    }

    @Override public String getCategory() { return CATEGORY; }
}
