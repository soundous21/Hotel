package com.hotel.facade;

import com.hotel.model.FoodOrder;
import com.hotel.model.Reservation;
import com.hotel.model.Room;
import com.hotel.model.User;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;


public final class DashboardFacade {

    private DashboardFacade() {
    }

    public static Map<String, Object> stats() {
        long rooms = Room.countActive();
        long inHouse = Reservation.countByStatus(Reservation.Status.CHECKED_IN);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("rooms", rooms);
        stats.put("guests", User.countGuests());
        stats.put("inHouse", inHouse);
        stats.put("occupancy", rooms == 0 ? 0 : Math.round(inHouse * 100.0 / rooms));
        stats.put("pending", Reservation.countByStatus(Reservation.Status.PENDING));
        stats.put("checkInsToday", Reservation.countCheckInsOn(LocalDate.now()));
        stats.put("revenue", Reservation.revenue());
        stats.put("activeOrders", FoodOrder.countActive());
        stats.put("recent", Reservation.findRecent(5));
        return stats;
    }
}