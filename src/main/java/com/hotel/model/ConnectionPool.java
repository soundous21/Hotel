package com.hotel.model;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;


public final class ConnectionPool {

    private static final long STALE_AFTER_MS = 30_000; // test a connection that rested longer than this

    private record Idle(Connection connection, long since) {
    }

    private final String url;
    private final String user;
    private final String password;
    private final Semaphore permits;
    private final Deque<Idle> idle = new ArrayDeque<>();
    private volatile boolean closed;

    public ConnectionPool(String url, String user, String password, int size) {
        this.url = url;
        this.user = user;
        this.password = password;
        this.permits = new Semaphore(size, true);
    }

    /** Lends a connection. Waits up to 10 seconds when all of them are in use. */
    public Connection borrow() throws SQLException {
        try {
            if (!permits.tryAcquire(10, TimeUnit.SECONDS)) {
                throw new SQLException("No free database connection (pool is exhausted).");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("Interrupted while waiting for a database connection.", e);
        }
        try {
            Idle ready;
            synchronized (idle) {
                ready = idle.pollFirst();
            }
            if (ready != null) {
                Connection c = ready.connection();
                boolean stale = System.currentTimeMillis() - ready.since() > STALE_AFTER_MS;
                if (!c.isClosed() && (!stale || c.isValid(2))) {
                    return c;
                }
                closeQuietly(c);
            }
            return DriverManager.getConnection(url, user, password);
        } catch (SQLException | RuntimeException e) {
            permits.release();
            throw e;
        }
    }

    public void release(Connection c, boolean broken) {
        try {
            if (broken || closed || c.isClosed()) {
                closeQuietly(c);
            } else {
                if (!c.getAutoCommit()) {
                    c.rollback();            
                    c.setAutoCommit(true);
                }
                synchronized (idle) {
                    idle.addFirst(new Idle(c, System.currentTimeMillis()));
                }
            }
        } catch (SQLException e) {
            closeQuietly(c);
        } finally {
            permits.release();
        }
    }

    public void close() {
        closed = true;
        synchronized (idle) {
            for (Idle i : idle) {
                closeQuietly(i.connection());
            }
            idle.clear();
        }
    }

    private static void closeQuietly(Connection c) {
        try {
            c.close();
        } catch (SQLException ignored) {
            // nothing useful to do
        }
    }
}
