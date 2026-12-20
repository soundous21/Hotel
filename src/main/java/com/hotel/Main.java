package com.hotel;

import com.hotel.controller.AdminController;
import com.hotel.controller.AuthController;
import com.hotel.controller.NotificationController;
import com.hotel.controller.OrderController;
import com.hotel.controller.ReservationController;
import com.hotel.controller.RoomController;
import com.hotel.controller.Router;
import com.hotel.model.Db;
import com.hotel.model.Seed;
import com.hotel.model.Session;
import com.sun.net.httpserver.HttpServer;

import java.io.InputStream;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Starts everything: settings, database, routes, web server. Right-click this file > Run. */
public class Main {

    public static void main(String[] args) throws Exception {
        Properties props = new Properties();
        try (InputStream in = Main.class.getResourceAsStream("/app.properties")) {
            props.load(in);
        }

        Db.init(props);   // connection pool
        Seed.run();       // create tables, add demo data on first run

        // remove expired login sessions now, then every hour
        ScheduledExecutorService cleaner = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "session-cleaner");
            t.setDaemon(true);
            return t;
        });
        cleaner.scheduleWithFixedDelay(() -> {
            try {
                Session.purgeExpired();
            } catch (RuntimeException e) {
                System.err.println("[sessions] cleanup failed: " + e.getMessage());
            }
        }, 0, 1, TimeUnit.HOURS);

        Router router = new Router();
        router.get("/api/config", ctx -> ctx.ok(Map.of(
                "hotelName", props.getProperty("hotel.name"),
                "currency", props.getProperty("hotel.currency"))));
        AuthController.routes(router);
        RoomController.routes(router);
        ReservationController.routes(router);
        OrderController.routes(router);
        AdminController.routes(router);
        NotificationController.routes(router);

        int port = Integer.parseInt(props.getProperty("server.port", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", router);
        server.setExecutor(Executors.newFixedThreadPool(16));
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {   // Ctrl+C / stop: close cleanly
            server.stop(1);
            Db.shutdown();
        }));
        System.out.println("Hotel app running on http://localhost:" + port);
    }
}
