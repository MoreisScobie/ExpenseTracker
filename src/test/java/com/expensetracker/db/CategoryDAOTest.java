package com.expensetracker.db;

import com.expensetracker.model.Category;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CategoryDAOTest {
    @TempDir
    Path directory;

    private String databaseUrl;
    private CategoryDAO categories;

    @BeforeEach
    void createIsolatedDatabase() throws SQLException {
        // Never use the application's expenses.db for tests.
        databaseUrl = "jdbc:sqlite:" + directory.resolve("categories.db");
        DatabaseManager.initializeDatabase(databaseUrl);
        categories = new CategoryDAO(databaseUrl);
    }

    @Test
    void categoryAndLimitChangesPersistAcrossConnections() throws SQLException {
        categories.addCategory("  Food  ", 200.0);
        Category created = new CategoryDAO(databaseUrl).getAllCategories().get(0);
        assertEquals("Food", created.getName());
        assertEquals(200.0, created.getMonthlyLimit());

        categories.updateCategory(created.getId(), "  Groceries  ", 250.0);
        Category renamed = new CategoryDAO(databaseUrl).getAllCategories().get(0);
        assertEquals(created.getId(), renamed.getId());
        assertEquals("Groceries", renamed.getName());
        assertEquals(250.0, renamed.getMonthlyLimit());

        categories.updateCategory(created.getId(), "Groceries", null);
        assertNull(new CategoryDAO(databaseUrl).getAllCategories().get(0).getMonthlyLimit());

        categories.deleteCategory(created.getId());
        assertTrue(new CategoryDAO(databaseUrl).getAllCategories().isEmpty());
    }

    @Test
    void limitsAreOptionalAndCanBeAddedLater() throws SQLException {
        categories.addCategory("Books", null);
        Category category = categories.getAllCategories().get(0);
        assertNull(category.getMonthlyLimit());
        categories.updateCategory(category.getId(), category.getName(), 75.0);
        assertEquals(75.0, categories.getAllCategories().get(0).getMonthlyLimit());
    }

    @Test
    void duplicateNamesAreRejectedOnCreateAndRenameIgnoringCase() throws SQLException {
        categories.addCategory("Food", null);
        assertThrows(SQLException.class, () -> categories.addCategory(" food ", 20.0));
        categories.addCategory("Gas", null);
        Category gas = categories.getAllCategories().stream()
                .filter(category -> category.getName().equals("Gas")).findFirst().orElseThrow();
        assertThrows(SQLException.class, () -> categories.updateCategory(gas.getId(), "FOOD", null));
        assertEquals(List.of("Food", "Gas"), categories.getAllCategories().stream()
                .map(Category::getName).toList());

        Category food = categories.getAllCategories().get(0);
        categories.updateCategory(food.getId(), "food", null);
        assertTrue(categories.getAllCategories().stream().anyMatch(category -> category.getName().equals("food")));
    }

    @Test
    void blankNamesAreRejectedWithoutChangingStoredData() throws SQLException {
        categories.addCategory("Books", null);
        int id = categories.getAllCategories().get(0).getId();
        for (String name : new String[]{null, "", "   ", "\t\n", "\u2003"}) {
            assertThrows(IllegalArgumentException.class, () -> categories.addCategory(name, null));
            assertThrows(IllegalArgumentException.class, () -> categories.updateCategory(id, name, null));
        }
        assertEquals(1, categories.getAllCategories().size());
        assertEquals("Books", categories.getAllCategories().get(0).getName());
    }

    @Test
    void invalidLimitsAreRejectedForCreatesAndUpdates() throws SQLException {
        categories.addCategory("Books", 50.0);
        int id = categories.getAllCategories().get(0).getId();
        for (double limit : new double[]{0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> categories.addCategory("Food", limit));
            assertThrows(IllegalArgumentException.class, () -> categories.updateCategory(id, "Books", limit));
        }
        assertEquals(1, categories.getAllCategories().size());
        assertEquals(50.0, categories.getAllCategories().get(0).getMonthlyLimit());
    }

    @Test
    void categoryWithExpensesCannotBeDeletedAndRenamingPreservesItsExpenses() throws SQLException {
        categories.addCategory("Food", 200.0);
        int id = categories.getAllCategories().get(0).getId();
        assertFalse(categories.hasExpenses(id));
        try (Connection conn = DatabaseManager.getConnection(databaseUrl);
             PreparedStatement stmt = conn.prepareStatement(
                     "INSERT INTO expenses (amount, date, description, category_id) VALUES (?, ?, ?, ?)")) {
            stmt.setDouble(1, 12.50);
            stmt.setString(2, "2026-12-05");
            stmt.setString(3, "Lunch");
            stmt.setInt(4, id);
            stmt.executeUpdate();
        }
        assertTrue(new CategoryDAO(databaseUrl).hasExpenses(id));
        assertThrows(SQLException.class, () -> categories.deleteCategory(id));
        categories.updateCategory(id, "Groceries", null);
        assertTrue(categories.hasExpenses(id));
        assertEquals("Groceries", categories.getAllCategories().get(0).getName());
    }

    @Test
    void userTextIsStoredAsData() throws SQLException {
        String name = "Books'); DROP TABLE categories; --";
        categories.addCategory(name, null);
        assertEquals(name, categories.getAllCategories().get(0).getName());
        categories.addCategory("Food", null);
        assertEquals(2, categories.getAllCategories().size());
    }

    @Test
    void initializingAgainPreservesExistingData() throws SQLException {
        categories.addCategory("Books", 75.0);
        DatabaseManager.initializeDatabase(databaseUrl);
        assertEquals("Books", categories.getAllCategories().get(0).getName());
        assertEquals(75.0, categories.getAllCategories().get(0).getMonthlyLimit());
    }

    @Test
    void databaseStartupErrorsAreReportedToTheCaller() {
        String invalidUrl = "jdbc:sqlite:" + directory.resolve("missing").resolve("expenses.db");
        assertThrows(SQLException.class, () -> DatabaseManager.initializeDatabase(invalidUrl));
    }
}
