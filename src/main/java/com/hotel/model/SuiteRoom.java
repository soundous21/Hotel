package com.hotel.model;

/** A suite with a lounge, up to six guests. */
public class SuiteRoom extends Room {

    public static final String TYPE = "SUITE";

    SuiteRoom() {
    }

    @Override public String getType() { return TYPE; }

    @Override public int maxCapacity() { return 6; }
}
