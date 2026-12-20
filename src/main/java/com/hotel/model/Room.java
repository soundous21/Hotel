package com.hotel.model;

import com.hotel.AppException;
import com.hotel.model.observer.EventManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A hotel room that guests can book. This is the parent class: SingleRoom, DoubleRoom, FamilyRoom and SuiteRoom
 * extend it. Each child says which kind of room it is and how many guests that kind can hold at most.
 */
public abstract class Room extends Entity {

    private String number;
    private BigDecimal pricePerNight;
    private int capacity;
    private String description;
    private boolean active;

    /**
     * Observer pattern: the publisher. Rooms are loaded from the database again on every request, so all Room
     * objects share ONE EventManager, otherwise the waiting guests would be forgotten between two requests.
     */
    private static final EventManager SHARED_EVENTS = new EventManager();
    public final EventManager events = SHARED_EVENTS;

    /** The kind of room as text ("SINGLE", "DOUBLE"...). The database stores it and the browser receives it. */
    public abstract String getType();

    /** The most guests this kind of room can be set up for. */
    public abstract int maxCapacity();

    private static final Db.RowMapper<Room> MAPPER = rs -> {
        Room r = RoomCreator.forType(rs.getString("type")).someOperation();   // a SingleRoom, a DoubleRoom...
        r.id = rs.getLong("id");
        r.number = rs.getString("number");
        r.pricePerNight = rs.getBigDecimal("price_per_night");
        r.capacity = rs.getInt("capacity");
        r.description = rs.getString("description");
        r.active = rs.getBoolean("active");
        return r;
    };

    public String getNumber() { return number; }
    public BigDecimal getPricePerNight() { return pricePerNight; }
    public int getCapacity() { return capacity; }
    public String getDescription() { return description; }
    public boolean isActive() { return active; }

    /** A small room used inside a reservation. */
    static Room brief(long id, String number, String type) {
        Room r = RoomCreator.forType(type).someOperation();
        r.id = id;
        r.number = number;
        return r;
    }

    // ---- database ----
    public static List<Room> findAll() {
        return Db.query("SELECT * FROM rooms ORDER BY number", MAPPER);
    }

    public static List<Room> findActive() {
        return Db.query("SELECT * FROM rooms WHERE active = TRUE ORDER BY price_per_night", MAPPER);
    }

    public static Room find(long id) {
        return Db.one("SELECT * FROM rooms WHERE id = ?", MAPPER, id)
                .orElseThrow(() -> new AppException(404, "Room " + id + " was not found."));
    }

    static Room findForUpdate(long id) {
        return Db.one("SELECT * FROM rooms WHERE id = ? FOR UPDATE", MAPPER, id)
                .orElseThrow(() -> new AppException(404, "Room " + id + " was not found."));
    }

    public static long countActive() {
        return Db.count("SELECT COUNT(*) FROM rooms WHERE active = TRUE");
    }

    public static Room create(String number, String type, BigDecimal price, int capacity, String description) {
        Room kind = RoomCreator.forType(type).someOperation();   // also checks that the type exists
        if (number == null || number.isBlank()) {
            throw new AppException(400, "Room number is required.");
        }
        if (price.signum() <= 0 || capacity < 1) {
            throw new AppException(400, "Price and capacity must be positive.");
        }
        if (capacity > kind.maxCapacity()) {   // each child class knows its own limit
            throw new AppException(400, "A " + kind.getType().toLowerCase() + " room holds at most "
                    + kind.maxCapacity() + " guest(s).");
        }
        if (Db.count("SELECT COUNT(*) FROM rooms WHERE number = ?", number.trim()) > 0) {
            throw new AppException(409, "Room " + number + " already exists.");
        }
        long id = Db.insert("INSERT INTO rooms (number, type, price_per_night, capacity, description, active) "
                + "VALUES (?,?,?,?,?,TRUE) RETURNING id", number.trim(), kind.getType(), price, capacity, description);
        return find(id);
    }

    public static void toggleActive(long id) {
        if (Db.update("UPDATE rooms SET active = NOT active WHERE id = ?", id) == 0) {
            throw new AppException(404, "Room " + id + " was not found.");
        }
    }

    
    public boolean isAvailable(LocalDate checkIn, LocalDate checkOut) {
        long clashes = Db.count("SELECT COUNT(*) FROM reservations WHERE room_id = ? AND status IN ("
                + Reservation.blockingSql() + ") AND check_in < ? AND check_out > ?", id, checkOut, checkIn);
        return clashes == 0;
    }

    /**
     * Called when a reservation lets go of this room (cancelled or checked out). If nobody else holds the room
     * tonight, it is free: every guest who asked to be told gets a notification.
     */
    public void free() {
        LocalDate today = LocalDate.now();
        if (isAvailable(today, today.plusDays(1))) {
            events.notify(number, number);
        }
    }

    public static List<Room> findAvailable(LocalDate checkIn, LocalDate checkOut) {
        if (!checkOut.isAfter(checkIn)) {
            throw new AppException(400, "Check-out must be after the check-in date.");
        }
        // one single query: active rooms that have NO blocking reservation overlapping the dates
        return Db.query("SELECT * FROM rooms r WHERE r.active = TRUE AND NOT EXISTS (SELECT 1 FROM reservations x "
                + "WHERE x.room_id = r.id AND x.status IN (" + Reservation.blockingSql() + ") "
                + "AND x.check_in < ? AND x.check_out > ?) ORDER BY r.price_per_night", MAPPER, checkOut, checkIn);
    }
}
