package com.expensetracker.db;

import com.expensetracker.model.Category;
import com.expensetracker.model.CategorySummary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SampleDataTest {
    @TempDir
    Path directory;

    @Test
    void standaloneSchemaCreatesTablesSamplesAndConstraintsFromScratch() throws Exception {
        String url = databaseUrl();
        try (var input = SampleData.class.getResourceAsStream("/schema.sql")) {
            assertNotNull(input);
            String sql = new String(input.readAllBytes(), StandardCharsets.UTF_8)
                    .replaceAll("(?m)^\\s*--[^\\r\\n]*", "");
            // Run the actual submission script, including its transaction, without
            // DatabaseManager.initializeDatabase or the sample importer creating tables.
            try (Connection connection = DatabaseManager.getConnection(url);
                 Statement statement = connection.createStatement()) {
                for (String part : sql.split(";")) {
                    if (!part.isBlank()) {
                        statement.execute(part.trim());
                    }
                }
                assertThrows(SQLException.class, () -> statement.executeUpdate(
                        "INSERT INTO categories(name) VALUES ('fOoD')"));
                assertThrows(SQLException.class, () -> statement.executeUpdate(
                        "DELETE FROM categories WHERE name = 'Food'"));
                try (ResultSet rows = statement.executeQuery("PRAGMA integrity_check")) {
                    assertTrue(rows.next());
                    assertEquals("ok", rows.getString(1));
                }
            }
        }
        assertEquals(3, new CategoryDAO(url).getAllCategories().size());
        assertEquals(12, new ExpenseDAO(url).getExpenses(null).size());
        assertEquals(680.0, new ExpenseDAO(url).getAllTimeTotal(), 0.000001);
    }

    @Test
    void samplesMeetSubmissionCountsTotalsAndLimitExamples() throws SQLException {
        String url = databaseUrl();
        assertTrue(SampleData.seedIfEmpty(url));
        List<Category> categories = new CategoryDAO(url).getAllCategories();
        ExpenseDAO expenses = new ExpenseDAO(url);

        assertEquals(3, categories.size());
        assertEquals(2, categories.stream().filter(category -> category.getMonthlyLimit() != null).count());
        assertEquals(12, expenses.getExpenses(null).size());
        assertEquals(6, expenses.getExpensesByMonth("2026-11", null).size());
        assertEquals(6, expenses.getExpensesByMonth("2026-12", null).size());
        assertEquals(300.0, expenses.getMonthlyTotal("2026-11"), 0.000001);
        assertEquals(380.0, expenses.getMonthlyTotal("2026-12"), 0.000001);
        assertEquals(680.0, expenses.getAllTimeTotal(), 0.000001);
        assertEquals("2026-12-06", expenses.getExpenses(null).get(0).getDate());

        CategorySummary novemberFood = summary(expenses, "2026-11", "Food");
        assertEquals(182.40, novemberFood.getTotalSpent(), 0.000001);
        assertFalse(novemberFood.isOverLimit());
        CategorySummary decemberFood = summary(expenses, "2026-12", "Food");
        assertEquals(237.50, decemberFood.getTotalSpent(), 0.000001);
        assertTrue(decemberFood.isOverLimit());
        assertEquals(37.50, decemberFood.getAmountOverLimit(), 0.000001);
        CategorySummary decemberGas = summary(expenses, "2026-12", "Gas");
        assertEquals(decemberGas.getMonthlyLimit(), decemberGas.getTotalSpent());
        assertFalse(decemberGas.isOverLimit());
        assertNull(summary(expenses, "2026-12", "Books").getMonthlyLimit());

        // A new connection sees the same committed data, as it would after reopening the app.
        try (Connection connection = DatabaseManager.getConnection(url);
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("PRAGMA foreign_key_check")) {
            assertFalse(result.next());
        }
    }

    @Test
    void repeatedSampleLaunchPreservesUserEditsAndDoesNotDuplicateRows() throws SQLException {
        String url = databaseUrl();
        assertTrue(SampleData.seedIfEmpty(url));
        CategoryDAO categories = new CategoryDAO(url);
        Category food = categories.getAllCategories().stream()
                .filter(category -> category.getName().equals("Food")).findFirst().orElseThrow();
        categories.updateCategory(food.getId(), "Groceries", 250.0);
        ExpenseDAO expenses = new ExpenseDAO(url);
        expenses.deleteExpense(expenses.getExpenses(null).get(0).getId());

        assertFalse(SampleData.seedIfEmpty(url));
        assertEquals(11, expenses.getExpenses(null).size());
        assertEquals(620.0, expenses.getAllTimeTotal(), 0.000001);
        Category renamed = categories.getAllCategories().stream()
                .filter(category -> category.getId() == food.getId()).findFirst().orElseThrow();
        assertEquals("Groceries", renamed.getName());
        assertEquals(250.0, renamed.getMonthlyLimit());
    }

    @Test
    void existingCategoryWithoutExpensesAlsoPreventsImport() throws SQLException {
        String url = databaseUrl();
        DatabaseManager.initializeDatabase(url);
        CategoryDAO categories = new CategoryDAO(url);
        categories.addCategory("Personal category", null);

        assertFalse(SampleData.seedIfEmpty(url));
        assertEquals(List.of("Personal category"), categories.getAllCategories().stream()
                .map(Category::getName).toList());
        assertTrue(new ExpenseDAO(url).getExpenses(null).isEmpty());
    }

    @Test
    void failedImportRollsBackEverySampleRow() throws SQLException {
        String url = databaseUrl();
        DatabaseManager.initializeDatabase(url);
        try (Connection connection = DatabaseManager.getConnection(url);
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TRIGGER reject_sample_expenses BEFORE INSERT ON expenses
                    BEGIN SELECT RAISE(ABORT, 'Simulated insert failure'); END
                    """);
        }

        assertThrows(SQLException.class, () -> SampleData.seedIfEmpty(url));
        assertTrue(new CategoryDAO(url).getAllCategories().isEmpty());
        assertTrue(new ExpenseDAO(url).getExpenses(null).isEmpty());
    }

    private String databaseUrl() {
        return "jdbc:sqlite:" + directory.resolve("submission.db");
    }

    private CategorySummary summary(ExpenseDAO expenses, String month, String name) throws SQLException {
        return expenses.getMonthlySummary(month).stream()
                .filter(row -> row.getCategoryName().equals(name)).findFirst().orElseThrow();
    }
}
