package com.hotel.model;

/** A room for one guest, two at the most. */
public class SingleRoom extends Room {

    public static final String TYPE = "SINGLE";

    SingleRoom() {
    }

    @Override public String getType() { return TYPE; }

    @Override public int maxCapacity() { return 2; }
}
