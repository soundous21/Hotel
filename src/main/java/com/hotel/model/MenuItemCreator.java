package com.hotel.model;

import com.hotel.AppException;

/**
 * Factory Method pattern: the Creator. It never writes "new" for a concrete MenuItem itself.
 * Each concrete creator overrides createMenuItem() and decides which MenuItem child class is built.
 */
abstract class MenuItemCreator {

    /** The factory method: every concrete creator returns its own kind of MenuItem. */
    abstract MenuItem createMenuItem();

    /** The creator's own operation: it works with the product without knowing its concrete class. */
    MenuItem someOperation() {
        MenuItem product = createMenuItem();
        return product;
    }

    /** Picks the concrete creator that matches the text stored in the database. */
    static MenuItemCreator forCategory(String category) {
        if (category == null || category.isBlank()) {
            throw new AppException(400, "Category is required.");
        }
        return switch (category.trim().toUpperCase()) {
            case BreakfastItem.CATEGORY -> new BreakfastCreator();
            case MainDish.CATEGORY -> new MainCreator();
            case DrinkItem.CATEGORY -> new DrinkCreator();
            case DessertItem.CATEGORY -> new DessertCreator();
            default -> throw new AppException(400, "Unknown menu category: " + category + ".");
        };
    }
}
