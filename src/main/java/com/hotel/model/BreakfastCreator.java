package com.hotel.model;

/** Factory Method pattern: a ConcreteCreator. It builds a BreakfastItem. */
class BreakfastCreator extends MenuItemCreator {

    @Override
    MenuItem createMenuItem() {
        return new BreakfastItem();
    }
}
