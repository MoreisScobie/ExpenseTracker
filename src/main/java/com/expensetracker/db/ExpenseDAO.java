package com.expensetracker.db;

import com.expensetracker.model.CategorySummary;
import com.expensetracker.model.Expense;
import com.expensetracker.validation.ExpenseValidation;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

public class ExpenseDAO {
    private static final String EXPENSE_SELECT = """
            SELECT e.id, e.amount, e.date, e.description, e.category_id, c.name AS category_name
            FROM expenses e
            JOIN categories c ON e.category_id = c.id
            """;

    private final String databaseUrl;

    public ExpenseDAO() {
        this(DatabaseManager.DB_URL);
    }

    /** Allows integration tests to use their own temporary SQLite file. */
    public ExpenseDAO(String databaseUrl) {
        this.databaseUrl = databaseUrl;
    }

    public void addExpense(double amount, String date, String description, int categoryId) throws SQLException {
        ExpenseValidation.validateAmount(amount);
        String validDate = ExpenseValidation.normalizeDate(date);
        String validDescription = ExpenseValidation.normalizeDescription(description);
        String sql = "INSERT INTO expenses (amount, date, description, category_id) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getConnection(databaseUrl)) {
            requireCategory(conn, categoryId);
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setDouble(1, amount);
                pstmt.setString(2, validDate);
                pstmt.setString(3, validDescription);
                pstmt.setInt(4, categoryId);
                pstmt.executeUpdate();
            }
        }
    }

    public void updateExpense(Expense expense) throws SQLException {
        if (expense == null || expense.getId() <= 0) {
            throw new IllegalArgumentException("Select an expense to edit.");
        }
        ExpenseValidation.validateAmount(expense.getAmount());
        String validDate = ExpenseValidation.normalizeDate(expense.getDate());
        String validDescription = ExpenseValidation.normalizeDescription(expense.getDescription());
        String sql = "UPDATE expenses SET amount = ?, date = ?, description = ?, category_id = ? WHERE id = ?";
        try (Connection conn = DatabaseManager.getConnection(databaseUrl)) {
            requireCategory(conn, expense.getCategoryId());
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setDouble(1, expense.getAmount());
                pstmt.setString(2, validDate);
                pstmt.setString(3, validDescription);
                pstmt.setInt(4, expense.getCategoryId());
                pstmt.setInt(5, expense.getId());
                if (pstmt.executeUpdate() == 0) {
                    throw new IllegalArgumentException("This expense no longer exists. Refresh the expense list.");
                }
            }
        }
    }

    public void deleteExpense(int id) throws SQLException {
        if (id <= 0) {
            throw new IllegalArgumentException("Select an expense to delete.");
        }
        String sql = "DELETE FROM expenses WHERE id = ?";
        try (Connection conn = DatabaseManager.getConnection(databaseUrl);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, id);
            if (pstmt.executeUpdate() == 0) {
                throw new IllegalArgumentException("This expense no longer exists. Refresh the expense list.");
            }
        }
    }

    /** Returns all expenses, or only one category, with newest dates first. */
    public List<Expense> getExpenses(Integer categoryId) throws SQLException {
        String sql = EXPENSE_SELECT
                + (categoryId == null ? "" : "WHERE e.category_id = ? ")
                + "ORDER BY e.date DESC, e.id DESC";
        try (Connection conn = DatabaseManager.getConnection(databaseUrl);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            if (categoryId != null) {
                pstmt.setInt(1, categoryId);
            }
            return readExpenses(pstmt);
        }
    }

    /** Fetches a YYYY-MM month, optionally filtered to a single category. */
    public List<Expense> getExpensesByMonth(String yearMonth, Integer categoryId) throws SQLException {
        String month = validateMonth(yearMonth);
        String sql = EXPENSE_SELECT + "WHERE e.date LIKE ? "
                + (categoryId == null ? "" : "AND e.category_id = ? ")
                + "ORDER BY e.date DESC, e.id DESC";
        try (Connection conn = DatabaseManager.getConnection(databaseUrl);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, month + "-%");
            if (categoryId != null) {
                pstmt.setInt(2, categoryId);
            }
            return readExpenses(pstmt);
        }
    }

    private List<Expense> readExpenses(PreparedStatement pstmt) throws SQLException {
        List<Expense> expenses = new ArrayList<>();
        try (ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                expenses.add(new Expense(
                        rs.getInt("id"), rs.getDouble("amount"), rs.getString("date"),
                        rs.getString("description"), rs.getInt("category_id"), rs.getString("category_name")));
            }
        }
        return expenses;
    }

    /** Computes category totals in SQL, including categories with no expenses that month. */
    public List<CategorySummary> getMonthlySummary(String yearMonth) throws SQLException {
        String month = validateMonth(yearMonth);
        List<CategorySummary> summaries = new ArrayList<>();
        String sql = """
            SELECT c.name, c.monthly_limit, COALESCE(SUM(e.amount), 0) AS total_spent
            FROM categories c
            LEFT JOIN expenses e ON c.id = e.category_id AND e.date LIKE ?
            GROUP BY c.id, c.name, c.monthly_limit
            ORDER BY c.name ASC
            """;

        try (Connection conn = DatabaseManager.getConnection(databaseUrl);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, month + "-%");
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    double limitValue = rs.getDouble("monthly_limit");
                    Double limit = rs.wasNull() ? null : limitValue;
                    summaries.add(new CategorySummary(rs.getString("name"), rs.getDouble("total_spent"), limit));
                }
            }
        }
        return summaries;
    }

    public double getAllTimeTotal() throws SQLException {
        return getTotal(null);
    }

    /** Returns the total for one YYYY-MM month across all categories. */
    public double getMonthlyTotal(String yearMonth) throws SQLException {
        String month = validateMonth(yearMonth);
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE date LIKE ?";
        try (Connection conn = DatabaseManager.getConnection(databaseUrl);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, month + "-%");
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next() ? rs.getDouble(1) : 0.0;
            }
        }
    }

    /** Returns the total over all dates; null means every category. */
    public double getTotal(Integer categoryId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM expenses"
                + (categoryId == null ? "" : " WHERE category_id = ?");
        try (Connection conn = DatabaseManager.getConnection(databaseUrl);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            if (categoryId != null) {
                pstmt.setInt(1, categoryId);
            }
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next() ? rs.getDouble(1) : 0.0;
            }
        }
    }

    private void requireCategory(Connection conn, int categoryId) throws SQLException {
        if (categoryId > 0) {
            try (PreparedStatement pstmt = conn.prepareStatement("SELECT 1 FROM categories WHERE id = ?")) {
                pstmt.setInt(1, categoryId);
                try (ResultSet rs = pstmt.executeQuery()) {
                    if (rs.next()) {
                        return;
                    }
                }
            }
        }
        throw new IllegalArgumentException("Choose an existing category. Create one in the Categories screen if needed.");
    }

    private static String validateMonth(String yearMonth) {
        if (yearMonth == null || !yearMonth.matches("\\d{4}-\\d{2}")) {
            throw new IllegalArgumentException("Choose a valid month in YYYY-MM format.");
        }
        try {
            return YearMonth.parse(yearMonth).toString();
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Choose a valid month in YYYY-MM format.", e);
        }
    }
}
