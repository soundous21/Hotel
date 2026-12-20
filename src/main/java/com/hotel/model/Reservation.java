package com.hotel.model;

import com.hotel.AppException;
import com.hotel.model.state.CancelledState;
import com.hotel.model.state.CheckedInState;
import com.hotel.model.state.CheckedOutState;
import com.hotel.model.state.ConfirmedState;
import com.hotel.model.state.PendingState;
import com.hotel.model.state.ReservationState;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** A guest's booking of one room for some nights. Contains the booking rules. */
public class Reservation extends Entity implements Billable {

    public enum Status {
        PENDING, CONFIRMED, CHECKED_IN, CHECKED_OUT, CANCELLED;

        public String label() {
            return name().toLowerCase().replace('_', ' ');
        }
    }

    private User user;
    private Room room;
    private LocalDate checkIn;
    private LocalDate checkOut;
    private int guests;
    private BigDecimal totalPrice;
    private ReservationState state;   // the object that knows the rules of the current status
    private String specialRequests;
    private LocalDateTime createdAt;

    private static final String SELECT =
            "SELECT r.*, u.full_name AS u_name, u.email AS u_email, u.role AS u_role, m.number AS m_number, m.type AS m_type "
                    + "FROM reservations r JOIN users u ON u.id = r.user_id JOIN rooms m ON m.id = r.room_id ";

    private static final Db.RowMapper<Reservation> MAPPER = rs -> {
        Reservation r = new Reservation();
        r.id = rs.getLong("id");
        r.user = User.brief(rs.getLong("user_id"), rs.getString("u_name"), rs.getString("u_email"), rs.getString("u_role"));
        r.room = Room.brief(rs.getLong("room_id"), rs.getString("m_number"), rs.getString("m_type"));
        r.checkIn = rs.getDate("check_in").toLocalDate();
        r.checkOut = rs.getDate("check_out").toLocalDate();
        r.guests = rs.getInt("guests");
        r.totalPrice = rs.getBigDecimal("total_price");
        r.state = stateOf(Status.valueOf(rs.getString("status")));
        r.specialRequests = rs.getString("special_requests");
        r.createdAt = rs.getTimestamp("created_at").toLocalDateTime();
        return r;
    };

    public User getUser() { return user; }
    public Room getRoom() { return room; }
    public LocalDate getCheckIn() { return checkIn; }
    public LocalDate getCheckOut() { return checkOut; }
    public int getGuests() { return guests; }
    @Override public BigDecimal getTotalPrice() { return totalPrice; }
    public Status getStatus() { return state.status(); }
    public String getSpecialRequests() { return specialRequests; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    @Override public String describe() {
        return "Room " + room.getNumber() + " (" + room.getType().toLowerCase() + "), " + getNights() + " night(s)";
    }

    public long getNights() { return ChronoUnit.DAYS.between(checkIn, checkOut); }
    public boolean isCancellableByGuest() { return state.isCancellableByGuest(); }
    public boolean isOrderable() { return state.isOrderable(); }

    // ---- the states: one object per status, created once ----
    private static final Map<Status, ReservationState> STATES = Map.of(
            Status.PENDING, new PendingState(),
            Status.CONFIRMED, new ConfirmedState(),
            Status.CHECKED_IN, new CheckedInState(),
            Status.CHECKED_OUT, new CheckedOutState(),
            Status.CANCELLED, new CancelledState());

    private static ReservationState stateOf(Status status) {
        return STATES.get(status);
    }

    /** 'PENDING','CONFIRMED','CHECKED_IN' ready to drop into an SQL IN (...) list. */
    static String blockingSql() {
        return Arrays.stream(Status.values())
                .filter(s -> stateOf(s).blocksRoom())
                .map(s -> "'" + s.name() + "'")
                .collect(Collectors.joining(","));
    }

    // ---- database reads ----
    public static Reservation find(long id) {
        return find(id, "");
    }

    /** lock is "", "FOR UPDATE OF r" (nobody else may change the row) or "FOR SHARE OF r" (others may read, not change). */
    private static Reservation find(long id, String lock) {
        return Db.one(SELECT + "WHERE r.id = ? " + lock, MAPPER, id)
                .orElseThrow(() -> new AppException(404, "Reservation " + id + " was not found."));
    }

    /** Used by FoodOrder: while an order is being placed, the reservation cannot be checked out or cancelled. */
    static Reservation findShared(long id) {
        return find(id, "FOR SHARE OF r");
    }

    public static List<Reservation> findByUser(long userId) {
        return Db.query(SELECT + "WHERE r.user_id = ? ORDER BY r.created_at DESC, r.id DESC", MAPPER, userId);
    }

    /** Admin list: optional status filter and a word found in the guest name, email or room number. */
    public static List<Reservation> search(Status status, String keyword) {
        return search(status, keyword, 0);
    }

    public static List<Reservation> findRecent(int limit) {
        return search(null, null, limit);
    }

    /** The filtering is done by PostgreSQL (not in Java). limit 0 = no limit. */
    private static List<Reservation> search(Status status, String keyword, int limit) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (status != null) {
            sql.append("AND r.status = ? ");
            params.add(status);
        }
        String needle = keyword == null ? "" : keyword.trim().toLowerCase();
        if (!needle.isEmpty()) {
            String like = "%" + needle.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            sql.append("AND (LOWER(u.full_name) LIKE ? OR LOWER(u.email) LIKE ? OR LOWER(m.number) LIKE ?) ");
            params.add(like);
            params.add(like);
            params.add(like);
        }
        sql.append("ORDER BY r.created_at DESC, r.id DESC ");
        if (limit > 0) {
            sql.append("LIMIT ?");
            params.add(limit);
        }
        return Db.query(sql.toString(), MAPPER, params.toArray());
    }

    public static long countByStatus(Status status) {
        return Db.count("SELECT COUNT(*) FROM reservations WHERE status = ?", status);
    }

    public static long countCheckInsOn(LocalDate day) {
        return Db.count("SELECT COUNT(*) FROM reservations WHERE check_in = ? AND status IN ("
                + blockingSql() + ")", day);
    }

    public static BigDecimal revenue() {
        return Db.query("SELECT COALESCE(SUM(total_price), 0) FROM reservations WHERE status <> 'CANCELLED'",
                rs -> rs.getBigDecimal(1)).get(0);
    }

    // ---- rules ----
    /** Longest stay we accept in one reservation. */
    public static final int MAX_NIGHTS = 30;

    /**
     * Books a room. Everything happens in ONE transaction:
     * 1. lock the room row (a second booking of the same room waits here until we commit),
     * 2. check that the dates are free (now nobody can sneak in between the check and the insert),
     * 3. insert the reservation.
     */
    public static Reservation book(BookingRequest request) {
        if (request.checkIn().isBefore(LocalDate.now())) {
            throw new AppException(400, "Check-in date cannot be in the past.");
        }
        if (!request.checkOut().isAfter(request.checkIn())) {
            throw new AppException(400, "Check-out must be after the check-in date.");
        }
        if (request.nights() > MAX_NIGHTS) {
            throw new AppException(400, "A stay cannot be longer than " + MAX_NIGHTS + " nights.");
        }
        String requests = request.specialRequests();
        if (requests != null && requests.length() > 500) {
            throw new AppException(400, "Special requests are too long (500 characters max).");
        }

        return Db.inTransaction(() -> {
            Room room = Room.findForUpdate(request.roomId());   // the lock
            if (!room.isActive()) {
                throw new AppException(400, "This room is not open for booking.");
            }
            if (request.guests() < 1 || request.guests() > room.getCapacity()) {
                throw new AppException(400, "This room holds between 1 and " + room.getCapacity() + " guest(s).");
            }
            if (!room.isAvailable(request.checkIn(), request.checkOut())) {
                throw new AppException(409, "Sorry, this room is already booked for these dates.");
            }

            BigDecimal total = totalFor(room, request);

            // the reservation starts as PENDING
            long id = Db.insert("INSERT INTO reservations (user_id, room_id, check_in, check_out, guests, "
                            + "total_price, status, special_requests, created_at) VALUES (?,?,?,?,?,?,?,?,?) RETURNING id",
                    request.user().getId(), room.getId(), request.checkIn(), request.checkOut(), request.guests(),
                    total, Status.PENDING, requests == null || requests.isBlank() ? null : requests.trim(),
                    LocalDateTime.now());
            return find(id);
        });
    }

    /** The price of a stay. Every pricing rule belongs here (today: price per night x number of nights). */
    private static BigDecimal totalFor(Room room, BookingRequest request) {
        return room.getPricePerNight().multiply(BigDecimal.valueOf(request.nights()));
    }

    public static void cancelByGuest(long id, User user) {
        move(id, Status.CANCELLED, user);
    }

    public static void updateStatus(long id, Status next) {
        move(id, next, null);
    }


    private static void move(long id, Status next, User guest) {
        Status previous = Db.inTransaction(() -> {
            Reservation r = find(id, "FOR UPDATE OF r");
            if (guest != null) {
                if (r.user.getId() != guest.getId()) {
                    throw new AppException(403, "This reservation does not belong to you.");
                }
                if (!r.isCancellableByGuest()) {
                    throw new AppException(400, "This reservation can no longer be cancelled online.");
                }
            }
            if (r.getStatus() == next) {
                return null;   // nothing changed
            }
            if (!r.state.canMoveTo(next)) {   // the current state decides, there is no switch any more
                throw new AppException(400, "A " + r.getStatus().label() + " reservation cannot become " + next.label() + ".");
            }
            Db.update("UPDATE reservations SET status = ? WHERE id = ?", next, id);
            return r.getStatus();   // the status it had before the change
        });
        if (previous != null) {
            statusChanged(id, previous, next);
        }
    }

    /** Called once a status change is saved (after the commit). When the reservation stops holding the room, the room is free again. */
    private static void statusChanged(long id, Status from, Status to) {
        if (stateOf(from).blocksRoom() && !stateOf(to).blocksRoom()) {
            find(id).getRoom().free();   // Observer: tells the guests waiting for this room
        }
    }

    /** For every status, the statuses it may move to (the admin dropdown uses this). */
    public static Map<Status, List<Status>> transitions() {
        Map<Status, List<Status>> map = new EnumMap<>(Status.class);
        for (Status from : Status.values()) {
            map.put(from, Arrays.stream(Status.values())
                    .filter(to -> to != from && stateOf(from).canMoveTo(to))
                    .toList());
        }
        return map;
    }
}