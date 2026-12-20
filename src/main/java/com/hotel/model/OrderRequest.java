package com.hotel.model;

import java.util.Map;

/** Everything needed to place a room-service order. quantities: menu item id -> how many. */
public record OrderRequest(User user, long reservationId, Map<Long, Integer> quantities, String notes) {
}
