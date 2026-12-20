package com.hotel.model;

/** A room with a double bed, up to three guests. */
public class DoubleRoom extends Room {

    public static final String TYPE = "DOUBLE";

    DoubleRoom() {
    }

    @Override public String getType() { return TYPE; }

    @Override public int maxCapacity() { return 3; }
}
