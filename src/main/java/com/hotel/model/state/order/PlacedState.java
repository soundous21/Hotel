package com.hotel.model.state.order;

import com.hotel.model.FoodOrder.Status;

public class PlacedState implements OrderState {

    @Override public Status status() { return Status.PLACED; }

    @Override public boolean canMoveTo(Status next) {
        return next == Status.PREPARING || next == Status.CANCELLED;
    }

    @Override public boolean isCancellableByGuest() { return true; }
}