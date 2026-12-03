package org.birdbro.lumen.core;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Once-per-JVM startup bootstrap against the team test server (lumen-core-registration-
 * kernel task 2.1 - mirrors lumen-patient's PatientTestServerBootstrap; the server is
 * externally provisioned, no Testcontainers). Plain JDBC via {@link DriverManager}:
 *
 * <ol>
 *   <li>connect to the {@code postgres} MAINTENANCE database;</li>
 *   <li>{@code CREATE DATABASE} the test database only when a {@code pg_database}
 *       existence check finds it missing (idempotent);</li>
 *   <li>connect to the test database and {@code CREATE SCHEMA IF NOT EXISTS core}
 *       (idempotent).</li>
 * </ol>
 *
 * <p>The {@code core} schema is KERNEL-TESTS-ONLY (design D9): production kernel tables
 * live in each consuming service's own schema via that service's Flyway ledger (design
 * D2 vendored adoption). Every step is safe to repeat and runs at most once per JVM,
 * so cached Spring test contexts never re-run the DDL. {@code CREATE DATABASE} cannot
 * run inside a transaction - JDBC's default autocommit satisfies it.</p>
 *
 * @author birdbro
 */
public final class KernelTestServerBootstrap {

    /** The kernel-tests-only schema (design D9; not env-configurable). */
    public static final String CORE_SCHEMA = "core";

    private static final Object BOOTSTRAP_LOCK = new Object();
    private static volatile boolean bootstrapped;

    private KernelTestServerBootstrap() {
    }

    /**
     * Idempotently ensures the test database and the {@code core} schema exist on the
     * team test server (at most once per JVM).
     *
     * @throws IllegalStateException when the server is unreachable or rejects the DDL -
     *     the explicit-failure path, never a silent skip
     */
    static void ensureDatabaseAndSchema(String host, int port, String user,
                                        String password, String database) {
        if (bootstrapped) {
            return;
        }
        synchronized (BOOTSTRAP_LOCK) {
            if (bootstrapped) {
                return;
            }
            try {
                doBootstrap(host, port, user, password, database);
            } catch (SQLException e) {
                throw new IllegalStateException(
                        "lumen-core test-server bootstrap failed against " + host + ":"
                        + port + " (as user '" + user + "'): " + e.getMessage(), e);
            }
            bootstrapped = true;
        }
    }

    private static void doBootstrap(String host, int port, String user,
                                    String password, String database) throws SQLException {
        if (!database.matches("[A-Za-z0-9_]+")) {
            throw new IllegalStateException(
                    "AUTH_TEST_DB must be a plain identifier ([A-Za-z0-9_]+), but was: '"
                    + database + "'");
        }

        String maintenanceUrl = "jdbc:postgresql://" + host + ":" + port
                + "/postgres?connectTimeout=10";
        try (Connection maintenance = DriverManager.getConnection(maintenanceUrl, user, password)) {
            if (databaseExists(maintenance, database)) {
                System.out.println("[kernel-test-bootstrap] database '" + database
                        + "' already exists on " + host + ":" + port);
            } else {
                try (Statement statement = maintenance.createStatement()) {
                    statement.execute("CREATE DATABASE \"" + database + "\"");
                }
                System.out.println("[kernel-test-bootstrap] created database '" + database
                        + "' on " + host + ":" + port);
            }
        }

        String databaseUrl = "jdbc:postgresql://" + host + ":" + port
                + "/" + database + "?connectTimeout=10";
        try (Connection connection = DriverManager.getConnection(databaseUrl, user, password);
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA IF NOT EXISTS " + CORE_SCHEMA);
        }
        System.out.println("[kernel-test-bootstrap] schema '" + CORE_SCHEMA
                + "' ensured in database '" + database + "'");
    }

    private static boolean databaseExists(Connection maintenance, String database)
            throws SQLException {
        try (PreparedStatement query =
                     maintenance.prepareStatement("SELECT 1 FROM pg_database WHERE datname = ?")) {
            query.setString(1, database);
            try (ResultSet found = query.executeQuery()) {
                return found.next();
            }
        }
    }
}
