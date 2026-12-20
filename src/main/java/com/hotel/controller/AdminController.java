package com.hotel.controller;

import com.hotel.facade.DashboardFacade;

public final class AdminController {

    private AdminController() {
    }

    public static void routes(Router r) {
        r.get("/api/admin/dashboard", ctx -> {
            ctx.requireAdmin();
            ctx.ok(DashboardFacade.stats());
        });
    }
}
