package com.hotel.model;

import com.hotel.AppException;

import java.math.BigDecimal;
import java.util.List;

/**
 * One dish or drink on the room-service menu. This is the parent class: BreakfastItem, MainDish, DrinkItem
 * and DessertItem extend it. Each child says which category it belongs to.
 */
public abstract class MenuItem extends Entity {

    private String name;
    private String description;
    private BigDecimal price;
    private boolean available;

    /** The category as text ("BREAKFAST", "MAIN"...). The database stores it and the browser receives it. */
    public abstract String getCategory();

    private static final Db.RowMapper<MenuItem> MAPPER = rs -> {
        MenuItem m = MenuItemCreator.forCategory(rs.getString("category")).someOperation();   // a BreakfastItem, a MainDish...
        m.id = rs.getLong("id");
        m.name = rs.getString("name");
        m.description = rs.getString("description");
        m.price = rs.getBigDecimal("price");
        m.available = rs.getBoolean("available");
        return m;
    };

    public String getName() { return name; }
    public String getDescription() { return description; }
    public BigDecimal getPrice() { return price; }
    public boolean isAvailable() { return available; }

    public static List<MenuItem> findAll() {
        return Db.query("SELECT * FROM menu_items ORDER BY category, name", MAPPER);
    }

    public static MenuItem find(long id) {
        return Db.one("SELECT * FROM menu_items WHERE id = ?", MAPPER, id)
                .orElseThrow(() -> new AppException(404, "Menu item " + id + " was not found."));
    }

    public static MenuItem create(String name, String description, BigDecimal price, String category) {
        MenuItem kind = MenuItemCreator.forCategory(category).someOperation();   // also checks that the category exists
        long id = Db.insert("INSERT INTO menu_items (name, description, price, category, available) "
                + "VALUES (?,?,?,?,TRUE) RETURNING id", name, description, price, kind.getCategory());
        return find(id);
    }

    public static void toggleAvailable(long id) {
        if (Db.update("UPDATE menu_items SET available = NOT available WHERE id = ?", id) == 0) {
            throw new AppException(404, "Menu item " + id + " was not found.");
        }
    }
}
