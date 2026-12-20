package com.hotel.model.state.order;

import com.hotel.model.FoodOrder.Status;

public class PreparingState implements OrderState {

    @Override public Status status() { return Status.PREPARING; }

    @Override public boolean canMoveTo(Status next) {
        return next == Status.DELIVERED || next == Status.CANCELLED;
    }

    @Override public boolean isCancellableByGuest() { return false; }
}