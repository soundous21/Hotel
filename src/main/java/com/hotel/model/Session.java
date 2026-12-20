package com.hotel.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Login sessions stored in PostgreSQL (table "sessions"), so a server restart no longer logs everybody out.
 * The browser keeps the random token in a cookie. The database only keeps its SHA-256 hash:
 * if someone reads the table, they still cannot use the tokens.
 */
public final class Session {

    public static final int DAYS = 7;
    public static final int MAX_AGE_SECONDS = DAYS * 24 * 3600;

    private static final SecureRandom RANDOM = new SecureRandom();

    private Session() {
    }

    /** Creates a session for the user and returns the token to put in the cookie. */
    public static String create(long userId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        LocalDateTime now = LocalDateTime.now();
        Db.update("INSERT INTO sessions (token_hash, user_id, created_at, expires_at) VALUES (?,?,?,?)",
                hash(token), userId, now, now.plusDays(DAYS));
        return token;
    }

    public static Optional<User> userFor(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return User.findBySessionHash(hash(token), LocalDateTime.now());
    }

    public static void delete(String token) {
        if (token != null) {
            Db.update("DELETE FROM sessions WHERE token_hash = ?", hash(token));
        }
    }

    /** Removes the expired sessions (Main runs this once an hour). */
    public static int purgeExpired() {
        return Db.update("DELETE FROM sessions WHERE expires_at < ?", LocalDateTime.now());
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
