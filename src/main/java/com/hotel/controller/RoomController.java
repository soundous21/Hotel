package com.hotel.controller;

import com.hotel.AppException;
import com.hotel.model.Room;
import com.hotel.model.User;
import com.hotel.model.observer.GuestNotifier;

import java.time.LocalDate;
import java.util.Map;

/** Browsing rooms (public) and managing them (admin). */
public final class RoomController {

    private RoomController() {
    }

    public static void routes(Router r) {
        r.get("/api/rooms", ctx -> {
            if (ctx.param("checkIn") != null && ctx.param("checkOut") != null) {
                ctx.ok(Room.findAvailable(ctx.dateParam("checkIn"), ctx.dateParam("checkOut")));
            } else {
                ctx.ok(Room.findActive());
            }
        });

        r.get("/api/rooms/{id}", ctx -> ctx.ok(Room.find(ctx.pathLong("id"))));

        // Observer: a guest asks to be told when an occupied room becomes free
        r.post("/api/rooms/{id}/watch", ctx -> {
            User user = ctx.requireUser();
            Room room = Room.find(ctx.pathLong("id"));
            LocalDate today = LocalDate.now();
            if (room.isAvailable(today, today.plusDays(1))) {
                throw new AppException(400, "This room is free right now, you can book it.");
            }
            room.events.subscribe(room.getNumber(), new GuestNotifier(user.getId()));
            ctx.ok(Map.of("ok", true));
        });

        r.post("/api/rooms/{id}/unwatch", ctx -> {
            User user = ctx.requireUser();
            Room room = Room.find(ctx.pathLong("id"));
            room.events.unsubscribe(room.getNumber(), new GuestNotifier(user.getId()));
            ctx.ok(Map.of("ok", true));
        });

        r.get("/api/admin/rooms", ctx -> {
            ctx.requireAdmin();
            ctx.ok(Room.findAll());
        });

        r.post("/api/admin/rooms", ctx -> {
            ctx.requireAdmin();
            ctx.ok(Room.create(ctx.require("number"), ctx.require("type"),
                    ctx.decimalParam("pricePerNight"), ctx.intParam("capacity"), ctx.param("description")));
        });

        r.post("/api/admin/rooms/{id}/toggle", ctx -> {
            ctx.requireAdmin();
            Room.toggleActive(ctx.pathLong("id"));
            ctx.ok(Room.find(ctx.pathLong("id")));
        });
    }
}
