package com.expensetracker.db;

import com.expensetracker.model.CategorySummary;
import com.expensetracker.model.Expense;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExpenseDAOTest {
    @TempDir
    Path directory;

    private String databaseUrl;
    private CategoryDAO categories;
    private ExpenseDAO expenses;
    private int foodId;
    private int booksId;

    @BeforeEach
    void createIsolatedDatabase() throws SQLException {
        databaseUrl = "jdbc:sqlite:" + directory.resolve("expenses-test.db");
        DatabaseManager.initializeDatabase(databaseUrl);
        categories = new CategoryDAO(databaseUrl);
        categories.addCategory("Food", 20.0);
        categories.addCategory("Books", null);
        foodId = categoryId("Food");
        booksId = categoryId("Books");
        expenses = new ExpenseDAO(databaseUrl);
    }

    @Test
    void everyExpenseFieldCanBeEditedAndChangesPersistAcrossConnections() throws SQLException {
        expenses.addExpense(12.50, "2026-11-20", "  Lunch  ", foodId);
        Expense saved = new ExpenseDAO(databaseUrl).getExpenses(null).get(0);
        assertEquals("Lunch", saved.getDescription());
        assertEquals("Food", saved.getCategoryName());
        assertEquals(12.50, saved.getAmount(), 0.000001);

        expenses.updateExpense(new Expense(saved.getId(), 21.75, "2026-12-05", "  Textbook  ", booksId, "ignored"));
        Expense edited = new ExpenseDAO(databaseUrl).getExpenses(null).get(0);
        assertEquals(saved.getId(), edited.getId());
        assertEquals("2026-12-05", edited.getDate());
        assertEquals("Textbook", edited.getDescription());
        assertEquals(21.75, edited.getAmount(), 0.000001);
        assertEquals(booksId, edited.getCategoryId());
        assertEquals("Books", edited.getCategoryName());
        assertEquals(0.0, expenses.getTotal(foodId), 0.000001);
        assertEquals(21.75, expenses.getTotal(booksId), 0.000001);

        expenses.deleteExpense(edited.getId());
        assertTrue(new ExpenseDAO(databaseUrl).getExpenses(null).isEmpty());
        assertEquals(0.0, expenses.getAllTimeTotal(), 0.000001);
        assertFalse(categories.hasExpenses(booksId));
    }

    @Test
    void listsAreNewestFirstAndCategoryFilteringKeepsThatOrder() throws SQLException {
        expenses.addExpense(1, "2026-11-01", "Old food", foodId);
        expenses.addExpense(2, "2026-12-05", "First on same date", foodId);
        expenses.addExpense(3, "2026-12-05", "Last on same date", foodId);
        expenses.addExpense(4, "2026-12-06", "Newest book", booksId);

        assertEquals(List.of("Newest book", "Last on same date", "First on same date", "Old food"),
                descriptions(expenses.getExpenses(null)));
        assertEquals(List.of("Last on same date", "First on same date", "Old food"),
                descriptions(expenses.getExpenses(foodId)));
        assertEquals(List.of("Newest book"), descriptions(expenses.getExpenses(booksId)));
        assertTrue(expenses.getExpenses(Integer.MAX_VALUE).isEmpty());
    }

    @Test
    void categoryRenamesAreReflectedInJoinedExpenseRows() throws SQLException {
        expenses.addExpense(12.50, "2026-12-05", "Lunch", foodId);
        categories.updateCategory(foodId, "Groceries", 25.0);
        assertEquals("Groceries", expenses.getExpenses(foodId).get(0).getCategoryName());
        assertEquals("Groceries", expenses.getExpensesByMonth("2026-12", null).get(0).getCategoryName());
    }

    @Test
    void totalsCoverAllDatesAndRespectOnlyTheRequestedCategory() throws SQLException {
        assertEquals(0.0, expenses.getTotal(null));
        expenses.addExpense(12.50, "2026-11-01", "Lunch", foodId);
        expenses.addExpense(7.25, "2026-12-05", "Dinner", foodId);
        expenses.addExpense(30.0, "2026-12-06", "Book", booksId);
        assertEquals(49.75, expenses.getAllTimeTotal(), 0.000001);
        assertEquals(49.75, expenses.getTotal(null), 0.000001);
        assertEquals(19.75, expenses.getTotal(foodId), 0.000001);
        assertEquals(30.0, expenses.getTotal(booksId), 0.000001);
        assertEquals(0.0, expenses.getTotal(Integer.MAX_VALUE), 0.000001);
    }

    @Test
    void monthlyQueriesKeepTheirDateAndCategoryBoundaries() throws SQLException {
        categories.addCategory("Gas", 100.0);
        expenses.addExpense(100, "2026-11-30", "Previous month", foodId);
        expenses.addExpense(12.50, "2026-12-01", "Lunch", foodId);
        expenses.addExpense(10, "2026-12-31", "Dinner", foodId);
        expenses.addExpense(5, "2026-12-20", "Book", booksId);
        expenses.addExpense(200, "2027-01-01", "Next month", foodId);

        assertEquals(List.of("Dinner", "Book", "Lunch"), descriptions(expenses.getExpensesByMonth("2026-12", null)));
        assertEquals(List.of("Dinner", "Lunch"), descriptions(expenses.getExpensesByMonth("2026-12", foodId)));
        List<CategorySummary> summary = expenses.getMonthlySummary("2026-12");
        assertEquals(3, summary.size());
        CategorySummary food = summary.stream().filter(row -> row.getCategoryName().equals("Food")).findFirst().orElseThrow();
        assertEquals(22.50, food.getTotalSpent(), 0.000001);
        assertTrue(food.isOverLimit());
        assertEquals(2.50, food.getAmountOverLimit(), 0.000001);
        CategorySummary gas = summary.stream().filter(row -> row.getCategoryName().equals("Gas")).findFirst().orElseThrow();
        assertEquals(0.0, gas.getTotalSpent());
        assertFalse(gas.isOverLimit());
        assertTrue(expenses.getExpensesByMonth("2025-12", null).isEmpty());
    }

    @Test
    void omittedDatesDefaultToTodayOnCreateAndEdit() throws SQLException {
        LocalDate before = LocalDate.now();
        expenses.addExpense(12.50, null, "Lunch", foodId);
        Expense saved = expenses.getExpenses(null).get(0);
        assertTrue(List.of(before.toString(), LocalDate.now().toString()).contains(saved.getDate()));
        before = LocalDate.now();
        expenses.updateExpense(new Expense(saved.getId(), 12.50, "  ", "Dinner", foodId, null));
        assertTrue(List.of(before.toString(), LocalDate.now().toString())
                .contains(expenses.getExpenses(null).get(0).getDate()));
    }

    @Test
    void invalidAmountsAreRejectedBeforeCreatingOrChangingRows() throws SQLException {
        expenses.addExpense(12.50, "2026-12-05", "Lunch", foodId);
        int id = expenses.getExpenses(null).get(0).getId();
        for (double amount : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class,
                    () -> expenses.addExpense(amount, "2026-12-05", "Other", foodId));
            assertThrows(IllegalArgumentException.class,
                    () -> expenses.updateExpense(new Expense(id, amount, "2026-12-05", "Other", foodId, null)));
        }
        assertOriginalExpenseUnchanged();
    }

    @Test
    void blankDescriptionsAndInvalidDatesDoNotChangeStoredData() throws SQLException {
        expenses.addExpense(12.50, "2026-12-05", "Lunch", foodId);
        int id = expenses.getExpenses(null).get(0).getId();
        for (String description : new String[]{null, "", "  ", "\u2003"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> expenses.addExpense(15, "2026-12-05", description, foodId));
            assertThrows(IllegalArgumentException.class,
                    () -> expenses.updateExpense(new Expense(id, 15, "2026-12-05", description, foodId, null)));
        }
        for (String date : new String[]{"not a date", "2026-02-30", "2026-2-01", "12/05/2026"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> expenses.addExpense(15, date, "Other", foodId));
            assertThrows(IllegalArgumentException.class,
                    () -> expenses.updateExpense(new Expense(id, 15, date, "Other", foodId, null)));
        }
        assertThrows(IllegalArgumentException.class, () -> expenses.updateExpense(null));
        assertOriginalExpenseUnchanged();
    }

    @Test
    void missingOrDeletedCategoriesAreRejectedWithoutChangingStoredData() throws SQLException {
        expenses.addExpense(12.50, "2026-12-05", "Lunch", foodId);
        int id = expenses.getExpenses(null).get(0).getId();
        categories.deleteCategory(booksId);
        for (int categoryId : new int[]{0, -1, booksId, Integer.MAX_VALUE}) {
            assertThrows(IllegalArgumentException.class,
                    () -> expenses.addExpense(15, "2026-12-05", "Other", categoryId));
            assertThrows(IllegalArgumentException.class,
                    () -> expenses.updateExpense(new Expense(id, 15, "2026-12-05", "Other", categoryId, null)));
        }
        assertOriginalExpenseUnchanged();
    }

    @Test
    void descriptionsWithSqlSyntaxAreStoredAsData() throws SQLException {
        String description = "Lunch'); DROP TABLE expenses; --";
        expenses.addExpense(12.50, "2026-12-05", description, foodId);
        assertEquals(description, expenses.getExpenses(null).get(0).getDescription());
        expenses.addExpense(5, "2026-12-06", "Book", booksId);
        assertEquals(2, expenses.getExpenses(null).size());
    }

    private int categoryId(String name) throws SQLException {
        return categories.getAllCategories().stream().filter(category -> category.getName().equals(name))
                .findFirst().orElseThrow().getId();
    }

    private List<String> descriptions(List<Expense> rows) {
        return rows.stream().map(Expense::getDescription).toList();
    }

    private void assertOriginalExpenseUnchanged() throws SQLException {
        List<Expense> saved = new ExpenseDAO(databaseUrl).getExpenses(null);
        assertEquals(1, saved.size());
        assertEquals("Lunch", saved.get(0).getDescription());
        assertEquals("2026-12-05", saved.get(0).getDate());
        assertEquals(foodId, saved.get(0).getCategoryId());
        assertEquals(12.50, saved.get(0).getAmount(), 0.000001);
    }
}
