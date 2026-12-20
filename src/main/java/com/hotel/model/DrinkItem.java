package com.hotel.model;

/** A drink. */
public class DrinkItem extends MenuItem {

    public static final String CATEGORY = "DRINK";

    DrinkItem() {
    }

    @Override public String getCategory() { return CATEGORY; }
}
