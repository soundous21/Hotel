package com.hotel.model;

/** A larger room or apartment for a family. */
public class FamilyRoom extends Room {

    public static final String TYPE = "FAMILY";

    FamilyRoom() {
    }

    @Override public String getType() { return TYPE; }

    @Override public int maxCapacity() { return 8; }
}
