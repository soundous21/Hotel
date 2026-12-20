package com.hotel.controller;

import com.hotel.AppException;
import com.hotel.model.FoodOrder;
import com.hotel.model.MenuItem;
import com.hotel.model.OrderRequest;

import java.util.LinkedHashMap;
import java.util.Map;

/** The room-service menu and orders. */
public final class OrderController {

    private OrderController() {
    }

    public static void routes(Router r) {
        r.get("/api/menu", ctx -> ctx.ok(MenuItem.findAll()));

        // items arrive as "3:2,5:1" = two of menu item 3, one of menu item 5
        r.post("/api/orders", ctx -> ctx.ok(FoodOrder.place(new OrderRequest(
                ctx.requireUser(), ctx.longParam("reservationId"), parseItems(ctx.require("items")), ctx.param("notes")))));

        r.get("/api/my/orders", ctx -> ctx.ok(FoodOrder.findByUser(ctx.requireUser().getId())));

        r.post("/api/my/orders/{id}/cancel", ctx -> {
            FoodOrder.cancelByGuest(ctx.pathLong("id"), ctx.requireUser());
            ctx.ok(Map.of("ok", true));
        });

        // ---- admin ----
        r.get("/api/admin/orders", ctx -> {
            ctx.requireAdmin();
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("orders", FoodOrder.findAll());
            body.put("transitions", FoodOrder.transitions());
            ctx.ok(body);
        });

        r.post("/api/admin/orders/{id}/status", ctx -> {
            ctx.requireAdmin();
            FoodOrder.updateStatus(ctx.pathLong("id"), ctx.enumParam("status", FoodOrder.Status.class));
            ctx.ok(Map.of("ok", true));
        });

        r.post("/api/admin/menu/{id}/toggle", ctx -> {
            ctx.requireAdmin();
            MenuItem.toggleAvailable(ctx.pathLong("id"));
            ctx.ok(Map.of("ok", true));
        });
    }

    private static Map<Long, Integer> parseItems(String text) {
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        try {
            for (String pair : text.split(",")) {
                String[] p = pair.split(":");
                quantities.merge(Long.parseLong(p[0].trim()), Integer.parseInt(p[1].trim()), Integer::sum);
            }
        } catch (RuntimeException e) {
            throw new AppException(400, "The items list is not valid.");
        }
        return quantities;
    }
}
