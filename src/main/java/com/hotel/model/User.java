package com.hotel.model;

import com.hotel.AppException;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;

/**
 * A person who can log in. This is the parent class: Guest and Admin extend it.
 * Each child says which role it is and whether it may manage the hotel.
 */
public abstract class User extends Entity {

    private String fullName;
    private String email;
    private String phone;
    private String passwordHash;
    private LocalDateTime createdAt;

    private static final SecureRandom RANDOM = new SecureRandom();

    /** The role as text ("GUEST" or "ADMIN"). The database stores it and the browser receives it. */
    public abstract String getRole();

    /** Can this person use the admin pages? */
    public abstract boolean isAdmin();

    private static final Db.RowMapper<User> MAPPER = rs -> {
        User u = UserCreator.forRole(rs.getString("role")).someOperation();   // a Guest or an Admin
        u.id = rs.getLong("id");
        u.fullName = rs.getString("full_name");
        u.email = rs.getString("email");
        u.phone = rs.getString("phone");
        u.passwordHash = rs.getString("password_hash");
        u.createdAt = rs.getTimestamp("created_at").toLocalDateTime();
        return u;
    };

    // ---- getters (the password hash is deliberately NOT a getter, so it never reaches the JSON) ----
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    /** A small user used inside other objects (a reservation shows the guest's name and email). */
    static User brief(long id, String fullName, String email, String role) {
        User u = UserCreator.forRole(role).someOperation();
        u.id = id;
        u.fullName = fullName;
        u.email = email;
        return u;
    }

    // ---- database ----
    public static Optional<User> findById(long id) {
        return Db.one("SELECT * FROM users WHERE id = ?", MAPPER, id);
    }

    public static Optional<User> findByEmail(String email) {
        return Db.one("SELECT * FROM users WHERE email = ?", MAPPER, email.trim().toLowerCase());
    }

    /** The user that owns a still-valid session (see Session). */
    static Optional<User> findBySessionHash(String tokenHash, LocalDateTime now) {
        return Db.one("SELECT u.* FROM sessions s JOIN users u ON u.id = s.user_id "
                + "WHERE s.token_hash = ? AND s.expires_at > ?", MAPPER, tokenHash, now);
    }

    public static long count() {
        return Db.count("SELECT COUNT(*) FROM users");
    }

    public static long countGuests() {
        return Db.count("SELECT COUNT(*) FROM users WHERE role = ?", Guest.ROLE);
    }

    // ---- rules ----
    /** Shared by Guest.register and Admin.register: checks the data and saves the person with the given role. */
    static User insert(String role, String fullName, String email, String phone, String password) {
        if (fullName == null || fullName.isBlank()) {
            throw new AppException(400, "Full name is required.");
        }
        if (email == null || !email.contains("@")) {
            throw new AppException(400, "Enter a valid email address.");
        }
        if (password == null || password.length() < 6) {
            throw new AppException(400, "The password needs at least 6 characters.");
        }
        if (findByEmail(email).isPresent()) {
            throw new AppException(409, "This email is already registered.");
        }
        long id = Db.insert(
                "INSERT INTO users (full_name, email, phone, password_hash, role, created_at) "
                        + "VALUES (?,?,?,?,?,?) RETURNING id",
                fullName.trim(), email.trim().toLowerCase(), phone, hash(password), role, LocalDateTime.now());
        return findById(id).orElseThrow();
    }

    public static User login(String email, String password) {
        User u = findByEmail(email).orElseThrow(() -> new AppException(401, "Wrong email or password."));
        if (!u.passwordMatches(password)) {
            throw new AppException(401, "Wrong email or password.");
        }
        return u;
    }

    // ---- passwords: salted PBKDF2 from the JDK, we never store the real password ----
    private static String hash(String password) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        Base64.Encoder b64 = Base64.getEncoder();
        return b64.encodeToString(salt) + ":" + b64.encodeToString(pbkdf2(password, salt));
    }

    private boolean passwordMatches(String password) {
        String[] parts = passwordHash.split(":");
        byte[] salt = Base64.getDecoder().decode(parts[0]);
        byte[] expected = Base64.getDecoder().decode(parts[1]);
        return MessageDigest.isEqual(expected, pbkdf2(password, salt));
    }

    private static byte[] pbkdf2(String password, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 65536, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
