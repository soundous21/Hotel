package com.hotel.controller;

import com.hotel.AppException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Router implements HttpHandler {

    public interface Handler {
        void handle(Ctx ctx) throws Exception;
    }

    private record Route(String method, String[] parts, Handler handler) {
    }

    private final List<Route> routes = new ArrayList<>();

    public void get(String pattern, Handler handler) {
        routes.add(new Route("GET", split(pattern), handler));
    }

    public void post(String pattern, Handler handler) {
        routes.add(new Route("POST", split(pattern), handler));
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        try {
            if (!path.startsWith("/api/")) {
                StaticFiles.serve(exchange, path); // the View: HTML, CSS, JS
                return;
            }
            String[] parts = split(path);
            for (Route route : routes) {
                if (!route.method().equals(exchange.getRequestMethod())) continue;
                Map<String, String> vars = match(route.parts(), parts);
                if (vars != null) {
                    route.handler().handle(new Ctx(exchange, vars));
                    return;
                }
            }
            throw new AppException(404, "Not found.");
        } catch (AppException e) {
            Ctx.sendJson(exchange, e.getStatus(), Map.of("error", e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            Ctx.sendJson(exchange, 500, Map.of("error", "Something went wrong on the server."));
        } finally {
            exchange.close();
        }
    }

    private static String[] split(String path) {
        return path.replaceAll("^/+|/+$", "").split("/");
    }

    /** Compares /api/rooms/{id} with /api/rooms/5 and returns {id=5}, or null if they do not match. */
    private static Map<String, String> match(String[] pattern, String[] actual) {
        if (pattern.length != actual.length) return null;
        Map<String, String> vars = new HashMap<>();
        for (int i = 0; i < pattern.length; i++) {
            if (pattern[i].startsWith("{")) {
                vars.put(pattern[i].substring(1, pattern[i].length() - 1), actual[i]);
            } else if (!pattern[i].equals(actual[i])) {
                return null;
            }
        }
        return vars;
    }
}
