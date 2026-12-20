package com.hotel.model.state.order;

import com.hotel.model.FoodOrder.Status;

public class OrderCancelledState implements OrderState {

    @Override public Status status() { return Status.CANCELLED; }

    @Override public boolean canMoveTo(Status next) { return false; }

    @Override public boolean isCancellableByGuest() { return false; }
}