package com.hotel.controller;

import com.hotel.model.Notification;

import java.util.Map;

public final class NotificationController {

    private NotificationController() {
    }

    public static void routes(Router r) {
        r.get("/api/my/notifications", ctx -> ctx.ok(Notification.findByUser(ctx.requireUser().getId())));
        r.get("/api/my/notifications/unread",
                ctx -> ctx.ok(Map.of("count", Notification.countUnread(ctx.requireUser().getId()))));
        r.post("/api/my/notifications/read", ctx -> {
            Notification.markAllRead(ctx.requireUser().getId());
            ctx.ok(Map.of("ok", true));
        });
    }
}
