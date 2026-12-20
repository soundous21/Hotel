package com.hotel.model;

import com.hotel.AppException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.function.Supplier;

/**
 * The one place that talks to PostgreSQL through JDBC.
 *
 * - Connections come from the ConnectionPool they are not opened per query anymore.
 * - Db.inTransaction(...) runs several statements as ONE unit: all succeed (COMMIT) or none (ROLLBACK).
 *   Inside the block every Db call automatically uses the same connection (kept in a ThreadLocal).
 */
public final class Db {

    /** The connection of the transaction running on this thread, or null when there is none. */
    private static ConnectionPool pool;

    private static final ThreadLocal<Connection> TX = new ThreadLocal<>();

    private Db() {
    }

    /** Turns one database row into one Java object. */
    public interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    private interface SqlWork<T> {
        T run(Connection c) throws SQLException;
    }

    public static void init(Properties props) {
        pool = new ConnectionPool(props.getProperty("db.url"), props.getProperty("db.user"),
                props.getProperty("db.password"), Integer.parseInt(props.getProperty("db.pool.size", "10")));
    }

    public static void shutdown() {
        pool.close();
    }

    // ---------------------------------------------------------------- transactions
    /**
     * Runs the block in a transaction. If the block throws, everything it wrote is cancelled.
     * Called inside another transaction it simply joins it (one transaction per request).
     */
    public static <T> T inTransaction(Supplier<T> block) {
        if (TX.get() != null) {
            return block.get();
        }
        Connection c = null;
        boolean broken = false;
        try {
            c = pool.borrow();
            c.setAutoCommit(false);
            TX.set(c);
            T result = block.get();
            c.commit();
            return result;
        } catch (SQLException e) {
            broken = true;
            throw translate(e);
        } catch (RuntimeException | Error e) {
            if (c != null) {
                try {
                    c.rollback();
                } catch (SQLException rollbackFailed) {
                    broken = true;
                }
            }
            throw e;
        } finally {
            TX.remove();
            if (c != null) {
                pool.release(c, broken);
            }
        }
    }

    public static void inTransaction(Runnable block) {
        inTransaction(() -> {
            block.run();
            return null;
        });
    }

    // ---------------------------------------------------------------- queries
    public static <T> List<T> query(String sql, RowMapper<T> mapper, Object... params) {
        return withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                bind(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    List<T> rows = new ArrayList<>();
                    while (rs.next()) {
                        rows.add(mapper.map(rs));
                    }
                    return rows;
                }
            }
        });
    }

    public static <T> Optional<T> one(String sql, RowMapper<T> mapper, Object... params) {
        return query(sql, mapper, params).stream().findFirst();
    }

    public static long count(String sql, Object... params) {
        return query(sql, rs -> rs.getLong(1), params).get(0);
    }

    /** The SQL must end with RETURNING id. Gives back the new id. */
    public static long insert(String sql, Object... params) {
        return query(sql, rs -> rs.getLong(1), params).get(0);
    }

    public static int update(String sql, Object... params) {
        return withConnection(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                bind(ps, params);
                return ps.executeUpdate();
            }
        });
    }

    /** Runs several statements separated by semicolons (used for schema.sql). */
    public static void script(String sql) {
        for (String statement : sql.split(";")) {
            if (!statement.isBlank()) {
                update(statement);
            }
        }
    }

    // ---------------------------------------------------------------- internals
    private static <T> T withConnection(SqlWork<T> work) {
        Connection tx = TX.get();
        if (tx != null) {                       // inside a transaction: reuse its connection
            try {
                return work.run(tx);
            } catch (SQLException e) {
                throw translate(e);
            }
        }
        Connection c = null;
        boolean broken = false;
        try {
            c = pool.borrow();
            return work.run(c);
        } catch (SQLException e) {
            broken = isConnectionProblem(e);
            throw translate(e);
        } finally {
            if (c != null) {
                pool.release(c, broken);
            }
        }
    }

    private static RuntimeException translate(SQLException e) {
        if ("23505".equals(e.getSQLState())) {  // unique violation: two people did the same thing at once
            return new AppException(409, "This already exists.");
        }
        return new IllegalStateException("Database error: " + e.getMessage(), e);
    }

    private static boolean isConnectionProblem(SQLException e) {
        String state = e.getSQLState();
        return state == null || state.startsWith("08") || state.startsWith("57");
    }

    private static void bind(PreparedStatement ps, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object p = params[i];
            if (p instanceof Enum<?> e) {
                p = e.name(); // enums are stored as text
            }
            ps.setObject(i + 1, p);
        }
    }
}
