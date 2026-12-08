package com.expensetracker.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Imports the submission fixture only when explicitly requested for an empty database. */
public final class SampleData {
    private SampleData() {
    }

    /** Returns true when samples were added, or false when existing data was preserved. */
    public static boolean seedIfEmpty() throws SQLException {
        return seedIfEmpty(DatabaseManager.DB_URL);
    }

    /** The database URL overload supports isolated tests and submission packaging. */
    public static boolean seedIfEmpty(String databaseUrl) throws SQLException {
        DatabaseManager.initializeDatabase(databaseUrl);
        try (Connection connection = DatabaseManager.getConnection(databaseUrl)) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                try (ResultSet rows = statement.executeQuery("""
                        SELECT EXISTS(SELECT 1 FROM categories)
                            OR EXISTS(SELECT 1 FROM expenses)
                        """)) {
                    if (rows.next() && rows.getBoolean(1)) {
                        connection.rollback();
                        return false;
                    }
                }

                // This is bundled, trusted SQL, never SQL assembled from user input.
                // schema.sql deliberately has no semicolons in literals or triggers.
                String script = readSchema().replaceAll("(?m)^\\s*--[^\\r\\n]*", "");
                for (String part : script.split(";")) {
                    String sql = part.trim();
                    // JDBC owns the transaction; foreign keys are enabled by getConnection.
                    if (!sql.isEmpty() && !sql.equalsIgnoreCase("BEGIN TRANSACTION")
                            && !sql.equalsIgnoreCase("COMMIT")
                            && !sql.equalsIgnoreCase("PRAGMA foreign_keys = ON")) {
                        statement.execute(sql);
                    }
                }
                connection.commit();
                return true;
            } catch (SQLException error) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
                throw error;
            }
        }
    }

    private static String readSchema() throws SQLException {
        try (InputStream input = SampleData.class.getResourceAsStream("/schema.sql")) {
            if (input == null) {
                throw new SQLException("Sample data is unavailable: schema.sql was not included in the build.");
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new SQLException("The bundled sample data could not be read.", error);
        }
    }
}
