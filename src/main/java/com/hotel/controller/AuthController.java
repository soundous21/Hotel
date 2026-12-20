package com.hotel.controller;

import com.hotel.model.Guest;
import com.hotel.model.User;

import java.util.HashMap;
import java.util.Map;

/** Sign up, log in, log out, who am I. */
public final class AuthController {

    private AuthController() {
    }

    public static void routes(Router r) {
        r.post("/api/register", ctx -> {
            User u = Guest.register(ctx.require("fullName"), ctx.require("email"), ctx.param("phone"),
                    ctx.require("password"));
            ctx.login(u);
            ctx.ok(u);
        });

        r.post("/api/login", ctx -> {
            User u = User.login(ctx.require("email"), ctx.require("password"));
            ctx.login(u);
            ctx.ok(u);
        });

        r.post("/api/logout", ctx -> {
            ctx.logout();
            ctx.ok(Map.of("ok", true));
        });

        r.get("/api/me", ctx -> {
            Map<String, Object> body = new HashMap<>();
            body.put("user", ctx.user()); // null when nobody is logged in
            ctx.ok(body);
        });
    }
}
