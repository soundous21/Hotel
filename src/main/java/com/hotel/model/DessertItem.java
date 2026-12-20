package com.hotel.model;

/** A dessert. */
public class DessertItem extends MenuItem {

    public static final String CATEGORY = "DESSERT";

    DessertItem() {
    }

    @Override public String getCategory() { return CATEGORY; }
}
