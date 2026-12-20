package com.hotel.controller;

import com.hotel.model.BookingRequest;
import com.hotel.model.Reservation;

import java.util.LinkedHashMap;
import java.util.Map;

/** A guest's bookings, and the admin's reservation desk. */
public final class ReservationController {

    private ReservationController() {
    }

    public static void routes(Router r) {
        r.post("/api/reservations", ctx -> ctx.ok(Reservation.book(new BookingRequest(
                ctx.requireUser(), ctx.longParam("roomId"), ctx.dateParam("checkIn"), ctx.dateParam("checkOut"),
                ctx.intParam("guests"), ctx.param("specialRequests")))));

        r.get("/api/my/reservations", ctx -> ctx.ok(Reservation.findByUser(ctx.requireUser().getId())));

        r.post("/api/my/reservations/{id}/cancel", ctx -> {
            Reservation.cancelByGuest(ctx.pathLong("id"), ctx.requireUser());
            ctx.ok(Map.of("ok", true));
        });

        // ---- admin ----
        r.get("/api/admin/reservations", ctx -> {
            ctx.requireAdmin();
            String status = ctx.param("status");
            Reservation.Status filter = status == null || status.isBlank() ? null : ctx.enumParam("status", Reservation.Status.class);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("reservations", Reservation.search(filter, ctx.param("q")));
            body.put("transitions", Reservation.transitions());
            ctx.ok(body);
        });

        r.post("/api/admin/reservations/{id}/status", ctx -> {
            ctx.requireAdmin();
            Reservation.updateStatus(ctx.pathLong("id"), ctx.enumParam("status", Reservation.Status.class));
            ctx.ok(Map.of("ok", true));
        });
    }
}
