package com.hotel.model.state.order;

import com.hotel.model.FoodOrder.Status;

public interface OrderState {

    Status status();

    boolean canMoveTo(Status next);

    boolean isCancellableByGuest();
}