package com.hotel.model.observer;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class StatusPublisher {

    private static final List<StatusObserver> OBSERVERS = new CopyOnWriteArrayList<>();

    private StatusPublisher() {
    }

    public static void subscribe(StatusObserver observer) {
        OBSERVERS.add(observer);
    }

    public static void unsubscribe(StatusObserver observer) {
        OBSERVERS.remove(observer);
    }

    public static void publish(Kind kind, long id, long userId, String from, String to) {
        for (StatusObserver observer : OBSERVERS) {
            try {
                observer.onStatusChanged(kind, id, userId, from, to);
            } catch (RuntimeException e) {
                System.err.println("[observer] " + observer.getClass().getSimpleName()
                        + " failed: " + e.getMessage());
            }
        }
    }

    public enum Kind {
        RESERVATION("Reservation"), ORDER("Order");

        private final String label;

        Kind(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }
}