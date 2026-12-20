package com.hotel.model;

import com.hotel.AppException;
import com.hotel.model.state.order.DeliveredState;
import com.hotel.model.state.order.OrderCancelledState;
import com.hotel.model.state.order.OrderState;
import com.hotel.model.state.order.PlacedState;
import com.hotel.model.state.order.PreparingState;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A room-service order linked to a reservation. Contains the ordering rules. */
public class FoodOrder extends Entity implements Billable {

    public enum Status {
        PLACED, PREPARING, DELIVERED, CANCELLED;

        public String label() {
            return name().toLowerCase();
        }
    }

    /** One line of an order. The unit price is a snapshot, so later menu changes never alter old orders. */
    public static class Item {
        private final long menuItemId;
        private final String name;
        private final int quantity;
        private final BigDecimal unitPrice;

        Item(long menuItemId, String name, int quantity, BigDecimal unitPrice) {
            this.menuItemId = menuItemId;
            this.name = name;
            this.quantity = quantity;
            this.unitPrice = unitPrice;
        }

        public long getMenuItemId() { return menuItemId; }
        public String getName() { return name; }
        public int getQuantity() { return quantity; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public BigDecimal getLineTotal() { return unitPrice.multiply(BigDecimal.valueOf(quantity)); }
    }

    private long reservationId;
    private long userId;
    private String roomNumber;
    private String guestName;
    private List<Item> items = new ArrayList<>();
    private BigDecimal totalPrice;
    private OrderState state;   // the object that knows the rules of the current status
    private String notes;
    private LocalDateTime createdAt;

    private static final String SELECT =
            "SELECT o.*, r.user_id AS user_id, m.number AS room_number, u.full_name AS guest_name "
                    + "FROM food_orders o JOIN reservations r ON r.id = o.reservation_id "
                    + "JOIN rooms m ON m.id = r.room_id JOIN users u ON u.id = r.user_id ";

    private static final Db.RowMapper<FoodOrder> MAPPER = rs -> {
        FoodOrder o = new FoodOrder();
        o.id = rs.getLong("id");
        o.reservationId = rs.getLong("reservation_id");
        o.userId = rs.getLong("user_id");
        o.roomNumber = rs.getString("room_number");
        o.guestName = rs.getString("guest_name");
        o.totalPrice = rs.getBigDecimal("total_price");
        o.state = stateOf(Status.valueOf(rs.getString("status")));
        o.notes = rs.getString("notes");
        o.createdAt = rs.getTimestamp("created_at").toLocalDateTime();
        return o;
    };

    public long getReservationId() { return reservationId; }
    public String getRoomNumber() { return roomNumber; }
    public String getGuestName() { return guestName; }
    public List<Item> getItems() { return items; }
    @Override public BigDecimal getTotalPrice() { return totalPrice; }
    @Override public String describe() {
        return "Room service #" + id + " (" + items.size() + " item(s))";
    }

    public Status getStatus() { return state.status(); }
    public String getNotes() { return notes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public boolean isCancellableByGuest() { return state.isCancellableByGuest(); }

    // ---- the states: one object per status, created once ----
    private static final Map<Status, OrderState> STATES = Map.of(
            Status.PLACED, new PlacedState(),
            Status.PREPARING, new PreparingState(),
            Status.DELIVERED, new DeliveredState(),
            Status.CANCELLED, new OrderCancelledState());

    private static OrderState stateOf(Status status) {
        return STATES.get(status);
    }

    private static List<FoodOrder> withItems(List<FoodOrder> orders) {
        if (orders.isEmpty()) {
            return orders;
        }
        Map<Long, FoodOrder> byId = new LinkedHashMap<>();
        for (FoodOrder o : orders) {
            o.items = new ArrayList<>();
            byId.put(o.id, o);
        }
        String marks = String.join(",", java.util.Collections.nCopies(byId.size(), "?"));
        Db.query("SELECT i.*, mi.name FROM order_items i JOIN menu_items mi ON mi.id = i.menu_item_id "
                        + "WHERE i.order_id IN (" + marks + ") ORDER BY i.id",
                rs -> {
                    byId.get(rs.getLong("order_id")).items.add(new Item(rs.getLong("menu_item_id"),
                            rs.getString("name"), rs.getInt("quantity"), rs.getBigDecimal("unit_price")));
                    return null;
                }, byId.keySet().toArray());
        return orders;
    }

    public static FoodOrder find(long id) {
        return find(id, "");
    }

    /** lock "FOR UPDATE OF o" stops anybody else from changing this order until the transaction ends. */
    private static FoodOrder find(long id, String lock) {
        List<FoodOrder> found = Db.query(SELECT + "WHERE o.id = ? " + lock, MAPPER, id);
        if (found.isEmpty()) {
            throw new AppException(404, "Order " + id + " was not found.");
        }
        return withItems(found).get(0);
    }

    public static List<FoodOrder> findByUser(long userId) {
        return withItems(Db.query(SELECT + "WHERE r.user_id = ? ORDER BY o.created_at DESC", MAPPER, userId));
    }

    /** All the orders of one stay (a bill needs them). */
    public static List<FoodOrder> findByReservation(long reservationId) {
        return withItems(Db.query(SELECT + "WHERE o.reservation_id = ? ORDER BY o.created_at", MAPPER, reservationId));
    }

    public static List<FoodOrder> findAll() {
        return withItems(Db.query(SELECT + "ORDER BY o.created_at DESC", MAPPER));
    }

    public static long countActive() {
        return Db.count("SELECT COUNT(*) FROM food_orders WHERE status IN ('PLACED','PREPARING')");
    }

    // ---- rules ----
    /**
     * quantities: menu item id -> how many.
     * The order and ALL its lines are saved in ONE transaction: if one line fails, nothing is saved
     * (before, a crash in the middle could leave an order with missing lines).
     */
    public static FoodOrder place(OrderRequest request) {
        User user = request.user();
        long reservationId = request.reservationId();
        Map<Long, Integer> quantities = request.quantities();
        String notes = request.notes();
        if (quantities.isEmpty()) {
            throw new AppException(400, "Choose at least one item.");
        }
        return Db.inTransaction(() -> {
            // shared lock: while we place the order, the reservation cannot be checked out or cancelled
            Reservation reservation = Reservation.findShared(reservationId);
            if (reservation.getUser().getId() != user.getId()) {
                throw new AppException(403, "This reservation does not belong to you.");
            }
            if (!reservation.isOrderable()) {
                throw new AppException(400, "Room service is available after check-in.");
            }

            List<Item> items = new ArrayList<>();
            BigDecimal total = BigDecimal.ZERO;
            for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
                MenuItem menuItem = MenuItem.find(entry.getKey());
                int quantity = entry.getValue();
                if (!menuItem.isAvailable()) {
                    throw new AppException(400, menuItem.getName() + " is not available right now.");
                }
                if (quantity < 1 || quantity > 20) {
                    throw new AppException(400, "Quantity must be between 1 and 20.");
                }
                Item item = new Item(menuItem.getId(), menuItem.getName(), quantity, menuItem.getPrice());
                items.add(item);
                total = total.add(item.getLineTotal());
            }

            long orderId = Db.insert("INSERT INTO food_orders (reservation_id, total_price, status, notes, created_at) "
                            + "VALUES (?,?,?,?,?) RETURNING id", reservationId, total, Status.PLACED,
                    notes == null || notes.isBlank() ? null : notes.trim(), LocalDateTime.now());
            for (Item item : items) {
                Db.update("INSERT INTO order_items (order_id, menu_item_id, quantity, unit_price) VALUES (?,?,?,?)",
                        orderId, item.menuItemId, item.quantity, item.unitPrice);
            }
            return find(orderId);
        });
    }

    public static void cancelByGuest(long id, User user) {
        Db.inTransaction(() -> {
            FoodOrder order = find(id, "FOR UPDATE OF o");
            if (order.userId != user.getId()) {
                throw new AppException(403, "This order does not belong to you.");
            }
            if (!order.isCancellableByGuest()) {
                throw new AppException(400, "The kitchen already started this order, it can no longer be cancelled.");
            }
            Db.update("UPDATE food_orders SET status = ? WHERE id = ?", Status.CANCELLED, id);
        });
    }

    public static void updateStatus(long id, Status next) {
        Db.inTransaction(() -> {
            FoodOrder order = find(id, "FOR UPDATE OF o");
            if (order.getStatus() == next) {
                return;   // nothing changed
            }
            if (!order.state.canMoveTo(next)) {   // the current state decides, there is no switch any more
                throw new AppException(400, "A " + order.getStatus().label() + " order cannot become " + next.label() + ".");
            }
            Db.update("UPDATE food_orders SET status = ? WHERE id = ?", next, id);
        });
    }

    /** For every status, the statuses it may move to (the admin dropdown uses this). */
    public static Map<Status, List<Status>> transitions() {
        Map<Status, List<Status>> map = new EnumMap<>(Status.class);
        for (Status from : Status.values()) {
            map.put(from, java.util.Arrays.stream(Status.values())
                    .filter(to -> to != from && stateOf(from).canMoveTo(to))
                    .toList());
        }
        return map;
    }
}