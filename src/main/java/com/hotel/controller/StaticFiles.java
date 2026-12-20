package com.hotel.controller;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

/** Sends the View files (everything in src/main/resources/public) to the browser. */
final class StaticFiles {

    private static final Map<String, String> TYPES = Map.of(
            ".html", "text/html; charset=utf-8",
            ".css", "text/css; charset=utf-8",
            ".js", "application/javascript; charset=utf-8",
            ".svg", "image/svg+xml",
            ".png", "image/png",
            ".jpg", "image/jpeg",
            ".ico", "image/x-icon",
            ".woff2", "font/woff2");

    private StaticFiles() {
    }

    static void serve(HttpExchange exchange, String path) throws IOException {
        if (path.equals("/")) {
            path = "/index.html";
        }
        byte[] data = null;
        if (!path.contains("..")) {
            try (InputStream in = StaticFiles.class.getResourceAsStream("/public" + path)) {
                if (in != null) {
                    data = in.readAllBytes();
                }
            }
        }
        if (data == null) {
            byte[] msg = "Page not found".getBytes();
            exchange.sendResponseHeaders(404, msg.length);
            exchange.getResponseBody().write(msg);
            return;
        }
        String type = "application/octet-stream";
        for (Map.Entry<String, String> e : TYPES.entrySet()) {
            if (path.endsWith(e.getKey())) {
                type = e.getValue();
            }
        }
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(200, data.length);
        exchange.getResponseBody().write(data);
    }
}
