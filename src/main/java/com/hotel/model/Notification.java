package com.hotel.model;

import java.time.LocalDateTime;
import java.util.List;

public class Notification extends Entity {

    private long userId;
    private String message;
    private boolean read;
    private LocalDateTime createdAt;

    private Notification() {
    }

    private static final Db.RowMapper<Notification> MAPPER = rs -> {
        Notification n = new Notification();
        n.id = rs.getLong("id");
        n.userId = rs.getLong("user_id");
        n.message = rs.getString("message");
        n.read = rs.getBoolean("is_read");
        n.createdAt = rs.getTimestamp("created_at").toLocalDateTime();
        return n;
    };

    public long getUserId() { return userId; }
    public String getMessage() { return message; }
    public boolean isRead() { return read; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public static void create(long userId, String message) {
        Db.insert("INSERT INTO notifications (user_id, message, is_read, created_at) VALUES (?,?,FALSE,?) RETURNING id",
                userId, message, LocalDateTime.now());
    }

    public static List<Notification> findByUser(long userId) {
        return Db.query("SELECT * FROM notifications WHERE user_id = ? ORDER BY created_at DESC, id DESC LIMIT 50",
                MAPPER, userId);
    }

    public static long countUnread(long userId) {
        return Db.count("SELECT COUNT(*) FROM notifications WHERE user_id = ? AND is_read = FALSE", userId);
    }

    public static void markAllRead(long userId) {
        Db.update("UPDATE notifications SET is_read = TRUE WHERE user_id = ? AND is_read = FALSE", userId);
    }
}
