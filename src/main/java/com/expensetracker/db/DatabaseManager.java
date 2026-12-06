package com.expensetracker.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseManager {
    // Launch from the project folder so the database stays inside the project.
    static final String DB_URL = "jdbc:sqlite:expenses.db";

    public static Connection getConnection() throws SQLException {
        return getConnection(DB_URL);
    }

    /** Opens another database file when an isolated database is needed, such as in tests. */
    public static Connection getConnection(String databaseUrl) throws SQLException {
        Connection conn = DriverManager.getConnection(databaseUrl);
        // SQLite requires enabling foreign key enforcement per connection
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
        } catch (SQLException error) {
            try {
                conn.close();
            } catch (SQLException closeError) {
                error.addSuppressed(closeError);
            }
            throw error;
        }
        return conn;
    }

    /**
     * Call this once in Main.start() before loading the UI.
     */
    public static void initializeDatabase() throws SQLException {
        initializeDatabase(DB_URL);
    }

    public static void initializeDatabase(String databaseUrl) throws SQLException {
        String createCategoriesTable = """
            CREATE TABLE IF NOT EXISTS categories (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL UNIQUE COLLATE NOCASE,
                monthly_limit REAL CHECK (monthly_limit IS NULL OR monthly_limit > 0)
            );
            """;

        String createExpensesTable = """
                
            CREATE TABLE IF NOT EXISTS expenses (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                amount REAL NOT NULL CHECK (amount > 0),
                date TEXT NOT NULL,
                description TEXT NOT NULL,
                category_id INTEGER NOT NULL,
                FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT
            );
        
                """;

        try (Connection conn = getConnection(databaseUrl);
             Statement stmt = conn.createStatement()) {
            stmt.execute(createCategoriesTable);
            stmt.execute(createExpensesTable);
        }
    }
}
