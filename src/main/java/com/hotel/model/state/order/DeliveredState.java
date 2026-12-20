package com.hotel.model.state.order;

import com.hotel.model.FoodOrder.Status;

public class DeliveredState implements OrderState {

    @Override public Status status() { return Status.DELIVERED; }

    @Override public boolean canMoveTo(Status next) { return false; }

    @Override public boolean isCancellableByGuest() { return false; }
}