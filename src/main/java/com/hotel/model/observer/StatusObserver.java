package com.hotel.model.observer;

public interface StatusObserver {

    void onStatusChanged(
            StatusPublisher.Kind kind,
            long id,
            long userId,
            String from,
            String to
    );
}