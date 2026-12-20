package com.hotel.model;

import java.math.BigDecimal;

/** Anything that has a price and can appear on a bill: a reservation, a room-service order... */
public interface Billable {

    /** A short line of text for the bill, such as "Room 101 (single), 2 night(s)". */
    String describe();

    BigDecimal getTotalPrice();
}
