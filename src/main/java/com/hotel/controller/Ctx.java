package com.hotel.controller;

import com.hotel.AppException;
import com.hotel.model.Session;
import com.hotel.model.User;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Everything a controller needs about one request: inputs, the logged-in user, and how to answer. */
public class Ctx {

    private final HttpExchange exchange;
    private final Map<String, String> pathVars;
    private Map<String, String> params;
    private User user;
    private boolean userLoaded;

    Ctx(HttpExchange exchange, Map<String, String> pathVars) {
        this.exchange = exchange;
        this.pathVars = pathVars;
    }

    // ---- reading input ----
    public long pathLong(String name) {
        return parseLong(pathVars.get(name), name);
    }

    /** Value from the query string (?a=1) or the submitted form. */
    public String param(String name) {
        if (params == null) {
            params = new HashMap<>();
            parse(exchange.getRequestURI().getRawQuery(), params);
            if ("POST".equals(exchange.getRequestMethod())) {
                try {
                    parse(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8), params);
                } catch (IOException e) {
                    throw new AppException(400, "Could not read the request.");
                }
            }
        }
        return params.get(name);
    }

    public String require(String name) {
        String value = param(name);
        if (value == null || value.isBlank()) {
            throw new AppException(400, "Missing field: " + name + ".");
        }
        return value.trim();
    }

    public long longParam(String name) {
        return parseLong(require(name), name);
    }

    public int intParam(String name) {
        return (int) parseLong(require(name), name);
    }

    public java.math.BigDecimal decimalParam(String name) {
        try {
            return new java.math.BigDecimal(require(name));
        } catch (NumberFormatException e) {
            throw new AppException(400, name + " must be a number.");
        }
    }

    public LocalDate dateParam(String name) {
        try {
            return LocalDate.parse(require(name));
        } catch (DateTimeParseException e) {
            throw new AppException(400, name + " must be a date (yyyy-mm-dd).");
        }
    }

    public <E extends Enum<E>> E enumParam(String name, Class<E> type) {
        try {
            return Enum.valueOf(type, require(name));
        } catch (IllegalArgumentException e) {
            throw new AppException(400, "Unknown value for " + name + ".");
        }
    }

    private static long parseLong(String text, String name) {
        try {
            return Long.parseLong(text.trim());
        } catch (RuntimeException e) {
            throw new AppException(400, name + " must be a whole number.");
        }
    }

    private static void parse(String text, Map<String, String> into) {
        if (text == null || text.isEmpty()) return;
        for (String pair : text.split("&")) {
            int eq = pair.indexOf('=');
            String key = eq < 0 ? pair : pair.substring(0, eq);
            String value = eq < 0 ? "" : pair.substring(eq + 1);
            into.put(URLDecoder.decode(key, StandardCharsets.UTF_8), URLDecoder.decode(value, StandardCharsets.UTF_8));
        }
    }

    // ---- who is logged in ----
    public User user() {
        if (!userLoaded) {
            userLoaded = true;
            user = Session.userFor(cookie("SID")).orElse(null);   // sessions live in PostgreSQL
        }
        return user;
    }

    public User requireUser() {
        User u = user();
        if (u == null) {
            throw new AppException(401, "Please log in first.");
        }
        return u;
    }

    public User requireAdmin() {
        User u = requireUser();
        if (!u.isAdmin()) {
            throw new AppException(403, "Admins only.");
        }
        return u;
    }

    public void login(User u) {
        String token = Session.create(u.getId());
        // HttpOnly: JavaScript cannot read it. SameSite=Lax: other websites cannot make your browser send it on a POST.
        exchange.getResponseHeaders().add("Set-Cookie",
                "SID=" + token + "; Path=/; HttpOnly; SameSite=Lax; Max-Age=" + Session.MAX_AGE_SECONDS);
    }

    public void logout() {
        Session.delete(cookie("SID"));
        exchange.getResponseHeaders().add("Set-Cookie", "SID=; Path=/; Max-Age=0");
    }

    private String cookie(String name) {
        List<String> headers = exchange.getRequestHeaders().get("Cookie");
        if (headers == null) return null;
        for (String header : headers) {
            for (String part : header.split(";")) {
                String p = part.trim();
                if (p.startsWith(name + "=")) {
                    return p.substring(name.length() + 1);
                }
            }
        }
        return null;
    }

    // ---- answering ----
    public void ok(Object body) throws IOException {
        sendJson(exchange, 200, body);
    }

    static void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] bytes = Json.write(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
