package com.hotel.model.observer;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Observer pattern: keeps the list of listeners for each event type and tells them when the event happens.
 * Here the event type is the room number: the listeners of "101" are the guests waiting for room 101.
 * A guest is told once: after the notification the listener is removed.
 */
public class EventManager {

    private final Map<String, List<RoomListener>> listeners = new ConcurrentHashMap<>();

    public void subscribe(String eventType, RoomListener listener) {
        List<RoomListener> list = listeners.computeIfAbsent(eventType, k -> new CopyOnWriteArrayList<>());
        if (!list.contains(listener)) {   // asking twice for the same room must not notify twice
            list.add(listener);
        }
    }

    public void unsubscribe(String eventType, RoomListener listener) {
        List<RoomListener> list = listeners.get(eventType);
        if (list != null) {
            list.remove(listener);
        }
    }

    public void notify(String eventType, String data) {
        List<RoomListener> list = listeners.get(eventType);
        if (list == null) {
            return;
        }
        for (RoomListener listener : list) {
            list.remove(listener);   // told once, no longer waiting
            try {
                listener.update(data);
            } catch (RuntimeException e) {
                System.err.println("[observer] " + listener.getClass().getSimpleName() + " failed: " + e.getMessage());
            }
        }
    }
}
