package com.hotel.model;

import com.hotel.AppException;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

/** Creates the tables, adds demo data on the very first run, and makes sure the extra rooms and dishes exist. */
public final class Seed {

    private Seed() {
    }

    public static void run() throws IOException {
        try (InputStream in = Seed.class.getResourceAsStream("/schema.sql")) {
            Db.script(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        if (User.count() == 0) {
            Db.inTransaction(Seed::demoData); // all or nothing: never a half-filled database
        }
        addMoreRooms();   // runs on every start, only adds what is missing
        addMoreMenu();
    }

    /** Extra rooms. A room number that already exists is skipped. */
    private static void addMoreRooms() {
        Object[][] rooms = {
            // number, type, price per night, capacity, description
            {"103", SingleRoom.TYPE, "5600", 1, "Compact single room with a reading corner and a courtyard view."},
            {"104", SingleRoom.TYPE, "6000", 1, "Single room on a quiet floor, with a walk-in rain shower."},
            {"203", DoubleRoom.TYPE, "9200", 2, "Double room with a king bed, a sofa and a city view."},
            {"204", DoubleRoom.TYPE, "9500", 2, "Spacious double with a private balcony facing the garden."},
            {"205", DoubleRoom.TYPE, "9800", 2, "Corner double with large windows and a sea view."},
            {"302", FamilyRoom.TYPE, "13500", 5, "Two bedrooms, a living area and a kitchenette for up to five guests."},
            {"303", FamilyRoom.TYPE, "14500", 6, "Three-bed family apartment with two bathrooms."},
            {"402", SuiteRoom.TYPE, "24000", 3, "Junior suite with a lounge, a bathtub and a terrace."},
            {"403", SuiteRoom.TYPE, "28000", 4, "Executive suite with a dining area and a panoramic terrace."},
            {"501", SuiteRoom.TYPE, "45000", 4, "Presidential suite on the top floor: two bedrooms, a private lounge and a 360-degree view."},
        };
        for (Object[] r : rooms) {
            try {
                Room.create((String) r[0], (String) r[1], new BigDecimal((String) r[2]), (Integer) r[3], (String) r[4]);
            } catch (AppException alreadyThere) {
                // this room number exists already, nothing to do
            }
        }
    }

    /** Extra dishes. A dish whose name already exists is skipped. */
    private static void addMoreMenu() {
        Object[][] dishes = {
            // name, description, price, category
            {"Shakshuka", "Eggs poached in spiced tomato and pepper sauce, with bread.", "1100", BreakfastItem.CATEGORY},
            {"Msemen with honey", "Three warm layered flatbreads, honey and butter.", "600", BreakfastItem.CATEGORY},
            {"Pancake stack", "Fluffy pancakes with maple syrup and fresh berries.", "1000", BreakfastItem.CATEGORY},
            {"Lamb couscous", "Steamed semolina, tender lamb, seven vegetables and chickpeas.", "2900", MainDish.CATEGORY},
            {"Beef burger", "Grilled beef patty, cheddar, caramelised onions and fries.", "1800", MainDish.CATEGORY},
            {"Margherita pizza", "Tomato, mozzarella and fresh basil on a thin crust.", "1600", MainDish.CATEGORY},
            {"Caesar salad", "Romaine, grilled chicken, parmesan and croutons.", "1400", MainDish.CATEGORY},
            {"Lamb shank", "Slow-braised with rosemary, served with mashed potatoes.", "3400", MainDish.CATEGORY},
            {"Turkish coffee", "Strong, served in a small copper pot.", "350", DrinkItem.CATEGORY},
            {"Cappuccino", "Double espresso with steamed milk foam.", "450", DrinkItem.CATEGORY},
            {"Mint lemonade", "Freshly squeezed lemon, mint and a little sugar.", "500", DrinkItem.CATEGORY},
            {"Sparkling water", "75 cl bottle, served cold.", "300", DrinkItem.CATEGORY},
            {"Baklawa", "Six pieces of almond pastry with orange blossom honey.", "800", DessertItem.CATEGORY},
            {"Cheesecake", "Creamy baked cheesecake with red berry sauce.", "950", DessertItem.CATEGORY},
            {"Makroud", "Semolina and date pastries, lightly fried and glazed with honey.", "700", DessertItem.CATEGORY},
        };
        for (Object[] d : dishes) {
            if (Db.count("SELECT COUNT(*) FROM menu_items WHERE name = ?", d[0]) == 0) {
                MenuItem.create((String) d[0], (String) d[1], new BigDecimal((String) d[2]), (String) d[3]);
            }
        }
    }

    private static void demoData() {
        Admin.register("Hotel Admin", "admin@hotel.com", "0555 00 00 00", "admin123");
        User guest = Guest.register("Sara Benali", "guest@hotel.com", "0555 11 22 33", "guest123");

        Room r101 = Room.create("101", SingleRoom.TYPE, new BigDecimal("5500"), 1, "Quiet single room with a work desk and city view.");
        Room.create("102", SingleRoom.TYPE, new BigDecimal("5800"), 1, "Bright single room, ideal for business trips.");
        Room r201 = Room.create("201", DoubleRoom.TYPE, new BigDecimal("8500"), 2, "Double bed, balcony and a large bathroom.");
        Room.create("202", DoubleRoom.TYPE, new BigDecimal("9000"), 2, "Two single beds or one double, garden view.");
        Room r301 = Room.create("301", FamilyRoom.TYPE, new BigDecimal("13000"), 4, "Two bedrooms and a living area for the whole family.");
        Room.create("401", SuiteRoom.TYPE, new BigDecimal("22000"), 3, "Top-floor suite with lounge, terrace and panoramic view.");

        MenuItem omelette = MenuItem.create("Cheese omelette", "Three eggs, fresh herbs, toast.", new BigDecimal("900"), BreakfastItem.CATEGORY);
        MenuItem.create("Croissant basket", "Four warm croissants with jam.", new BigDecimal("700"), BreakfastItem.CATEGORY);
        MenuItem.create("Chicken tajine", "Slow-cooked with olives and preserved lemon.", new BigDecimal("2200"), MainDish.CATEGORY);
        MenuItem.create("Grilled sea bream", "With roasted vegetables.", new BigDecimal("2800"), MainDish.CATEGORY);
        MenuItem.create("Club sandwich", "Chicken, egg, tomato, fries.", new BigDecimal("1500"), MainDish.CATEGORY);
        MenuItem tea = MenuItem.create("Mint tea", "Traditional pot for two.", new BigDecimal("400"), DrinkItem.CATEGORY);
        MenuItem.create("Fresh orange juice", "Pressed to order.", new BigDecimal("500"), DrinkItem.CATEGORY);
        MenuItem.create("Chocolate fondant", "Warm, with vanilla ice cream.", new BigDecimal("900"), DessertItem.CATEGORY);

        LocalDate today = LocalDate.now();

        // a guest already in the hotel, with a room-service order
        Reservation inHouse = Reservation.book(new BookingRequest(guest, r201.getId(), today, today.plusDays(2), 2, "Quiet room please"));
        Reservation.updateStatus(inHouse.getId(), Reservation.Status.CONFIRMED);
        Reservation.updateStatus(inHouse.getId(), Reservation.Status.CHECKED_IN);
        FoodOrder.place(new OrderRequest(guest, inHouse.getId(), Map.of(omelette.getId(), 2, tea.getId(), 1), "No sugar in the tea"));

        // a confirmed future stay (no room service before check-in) and a pending one
        Reservation upcoming = Reservation.book(new BookingRequest(guest, r301.getId(), today.plusDays(10), today.plusDays(13), 4, null));
        Reservation.updateStatus(upcoming.getId(), Reservation.Status.CONFIRMED);
        Reservation.book(new BookingRequest(guest, r101.getId(), today.plusDays(20), today.plusDays(22), 1, null));
    }
}