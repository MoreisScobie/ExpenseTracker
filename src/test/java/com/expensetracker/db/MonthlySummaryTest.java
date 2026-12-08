package com.expensetracker.db;

import com.expensetracker.model.CategorySummary;
import com.expensetracker.model.Expense;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MonthlySummaryTest {
    @TempDir
    Path directory;

    private CategoryDAO categories;
    private ExpenseDAO expenses;
    private int foodId;
    private int booksId;

    @BeforeEach
    void createIsolatedDatabase() throws SQLException {
        String url = "jdbc:sqlite:" + directory.resolve("monthly-summary.db");
        DatabaseManager.initializeDatabase(url);
        categories = new CategoryDAO(url);
        expenses = new ExpenseDAO(url);
        categories.addCategory("Food", 20.0);
        categories.addCategory("Books", null);
        categories.addCategory("Gas", 100.0);
        foodId = categoryId("Food");
        booksId = categoryId("Books");
    }

    @Test
    void overflowedSumsCanBeReportedAndRecoveredByDeletingExpenses() throws SQLException {
        expenses.addExpense(1e308, "2026-12-01", "Large amount", foodId);
        expenses.addExpense(1e308, "2026-12-02", "Another large amount", foodId);
        assertEquals(Double.POSITIVE_INFINITY, expenses.getMonthlyTotal("2026-12"));
        assertTrue(summary("2026-12", "Food").isOverLimit());
        assertEquals(Double.POSITIVE_INFINITY, summary("2026-12", "Food").getAmountOverLimit());
        for (Expense expense : expenses.getExpensesByMonth("2026-12", null)) {
            expenses.deleteExpense(expense.getId());
        }
        assertEquals(0.0, expenses.getMonthlyTotal("2026-12"));
    }

    @Test
    void currentMonthTotalIncludesEveryCategoryButExcludesOtherMonths() throws SQLException {
        YearMonth current = YearMonth.now();
        expenses.addExpense(12.50, current.atDay(1).toString(), "Lunch", foodId);
        expenses.addExpense(7.25, current.atEndOfMonth().toString(), "Book", booksId);
        expenses.addExpense(50, current.minusMonths(1).atEndOfMonth().toString(), "Earlier", foodId);
        expenses.addExpense(80, current.plusMonths(1).atDay(1).toString(), "Later", booksId);

        assertEquals(19.75, expenses.getMonthlyTotal(current.toString()), 0.000001);
        assertEquals(149.75, expenses.getAllTimeTotal(), 0.000001);
        assertEquals(List.of("Book", "Lunch"), expenses.getExpensesByMonth(current.toString(), null)
                .stream().map(Expense::getDescription).toList());
        assertEquals(12.50, summary(current.toString(), "Food").getTotalSpent(), 0.000001);
        assertEquals(7.25, summary(current.toString(), "Books").getTotalSpent(), 0.000001);
    }

    @Test
    void decemberAndJanuaryRemainSeparatedAcrossYears() throws SQLException {
        expenses.addExpense(10, "2025-12-31", "Last year's December", foodId);
        expenses.addExpense(20, "2026-12-31", "December", foodId);
        expenses.addExpense(30, "2027-01-01", "January", booksId);

        assertEquals(10, expenses.getMonthlyTotal("2025-12"), 0.000001);
        assertEquals(20, expenses.getMonthlyTotal("2026-12"), 0.000001);
        assertEquals(30, expenses.getMonthlyTotal("2027-01"), 0.000001);
        assertEquals("January", expenses.getExpensesByMonth("2027-01", null).get(0).getDescription());
        assertEquals(0, summary("2027-01", "Food").getTotalSpent(), 0.000001);
    }

    @Test
    void leapFebruaryIncludesLeapDayAndExcludesAdjacentMonths() throws SQLException {
        expenses.addExpense(100, "2024-01-31", "January", foodId);
        expenses.addExpense(4.25, "2024-02-01", "First February day", foodId);
        expenses.addExpense(8.50, "2024-02-29", "Leap day", booksId);
        expenses.addExpense(200, "2024-03-01", "March", foodId);

        assertEquals(12.75, expenses.getMonthlyTotal("2024-02"), 0.000001);
        assertEquals(List.of("2024-02-29", "2024-02-01"), expenses.getExpensesByMonth("2024-02", null)
                .stream().map(Expense::getDate).toList());
        assertEquals(8.50, summary("2024-02", "Books").getTotalSpent(), 0.000001);
    }

    @Test
    void emptyMonthHasZeroTotalAndRetainsEveryCategoryAndLimit() throws SQLException {
        expenses.addExpense(25, "2026-12-05", "Another month's expense", foodId);

        assertEquals(0, expenses.getMonthlyTotal("2026-11"), 0.000001);
        assertTrue(expenses.getExpensesByMonth("2026-11", null).isEmpty());
        List<CategorySummary> rows = expenses.getMonthlySummary("2026-11");
        assertEquals(List.of("Books", "Food", "Gas"), rows.stream().map(CategorySummary::getCategoryName).toList());
        assertTrue(rows.stream().allMatch(row -> row.getTotalSpent() == 0 && !row.isOverLimit()));
        assertNull(summary("2026-11", "Books").getMonthlyLimit());
        assertEquals(20.0, summary("2026-11", "Food").getMonthlyLimit());
        assertEquals(100.0, summary("2026-11", "Gas").getMonthlyLimit());
    }

    @Test
    void overspendingIsSavedAndReportedForOnlyItsMonth() throws SQLException {
        expenses.addExpense(32.50, "2026-12-05", "Over the limit", foodId);

        CategorySummary december = summary("2026-12", "Food");
        assertTrue(december.isOverLimit());
        assertEquals(12.50, december.getAmountOverLimit(), 0.000001);
        assertEquals(32.50, expenses.getMonthlyTotal("2026-12"), 0.000001);
        assertEquals(1, expenses.getExpensesByMonth("2026-12", null).size());
        assertFalse(summary("2027-01", "Food").isOverLimit());
    }

    @Test
    void editingDateCategoryAndAmountThenDeletingRefreshesAllMonthlyCalculations() throws SQLException {
        expenses.addExpense(32.50, "2026-12-05", "Lunch", foodId);
        int id = expenses.getExpenses(null).get(0).getId();
        expenses.updateExpense(new Expense(id, 15.25, "2027-01-02", "Book instead", booksId, null));

        assertEquals(0, expenses.getMonthlyTotal("2026-12"), 0.000001);
        assertFalse(summary("2026-12", "Food").isOverLimit());
        assertTrue(expenses.getExpensesByMonth("2026-12", null).isEmpty());
        assertEquals(15.25, expenses.getMonthlyTotal("2027-01"), 0.000001);
        assertEquals(15.25, summary("2027-01", "Books").getTotalSpent(), 0.000001);
        assertEquals(0, summary("2027-01", "Food").getTotalSpent(), 0.000001);

        expenses.deleteExpense(id);
        assertEquals(0, expenses.getMonthlyTotal("2027-01"), 0.000001);
        assertEquals(0, summary("2027-01", "Books").getTotalSpent(), 0.000001);
        assertTrue(expenses.getExpensesByMonth("2027-01", null).isEmpty());
    }

    @Test
    void categoryRenamingAndLimitChangesAreReflectedWithoutChangingExpenses() throws SQLException {
        expenses.addExpense(25, "2026-12-05", "Book", booksId);
        assertNull(summary("2026-12", "Books").getMonthlyLimit());
        categories.updateCategory(booksId, "School books", 20.0);
        assertTrue(summary("2026-12", "School books").isOverLimit());
        assertEquals(5, summary("2026-12", "School books").getAmountOverLimit(), 0.000001);
        assertEquals("School books", expenses.getExpensesByMonth("2026-12", null).get(0).getCategoryName());

        categories.updateCategory(booksId, "School books", 30.0);
        assertFalse(summary("2026-12", "School books").isOverLimit());
        categories.updateCategory(booksId, "School books", null);
        assertNull(summary("2026-12", "School books").getMonthlyLimit());
        assertEquals(0, summary("2026-12", "School books").getAmountOverLimit(), 0.000001);
        assertEquals(25, expenses.getMonthlyTotal("2026-12"), 0.000001);
    }

    @Test
    void allMonthlyQueriesRejectMalformedMonths() {
        for (String month : new String[]{null, "", "2026-1", "2026-00", "2026-13", "26-12", "2026-12%", "2026-12' OR 1=1 --"}) {
            assertThrows(IllegalArgumentException.class, () -> expenses.getMonthlyTotal(month));
            assertThrows(IllegalArgumentException.class, () -> expenses.getMonthlySummary(month));
            assertThrows(IllegalArgumentException.class, () -> expenses.getExpensesByMonth(month, null));
        }
    }

    private int categoryId(String name) throws SQLException {
        return categories.getAllCategories().stream().filter(category -> category.getName().equals(name))
                .findFirst().orElseThrow().getId();
    }

    private CategorySummary summary(String month, String name) throws SQLException {
        return expenses.getMonthlySummary(month).stream().filter(row -> row.getCategoryName().equals(name))
                .findFirst().orElseThrow();
    }
}
