package com.expensetracker.db;



import com.expensetracker.model.CategorySummary;
import com.expensetracker.model.Expense;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ExpenseDAO {

    public void addExpense(double amount, String date, String description, int categoryId) throws SQLException {
        String sql = "INSERT INTO expenses (amount, date, description, category_id) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setDouble(1, amount);
            pstmt.setString(2, date);
            pstmt.setString(3, description.trim());
            pstmt.setInt(4, categoryId);
            pstmt.executeUpdate();
        }
    }

    public void updateExpense(Expense expense) throws SQLException {
        String sql = "UPDATE expenses SET amount = ?, date = ?, description = ?, category_id = ? WHERE id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setDouble(1, expense.getAmount());
            pstmt.setString(2, expense.getDate());
            pstmt.setString(3, expense.getDescription().trim());
            pstmt.setInt(4, expense.getCategoryId());
            pstmt.setInt(5, expense.getId());
            pstmt.executeUpdate();
        }
    }

    public void deleteExpense(int id) throws SQLException {
        String sql = "DELETE FROM expenses WHERE id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, id);
            pstmt.executeUpdate();
        }
    }

    /**
     * Fetches expenses for a specific month (YYYY-MM), optionally filtered by categoryId.
     * Pass null for categoryId to get all categories.
     */
    public List<Expense> getExpensesByMonth(String yearMonth, Integer categoryId) throws SQLException {
        List<Expense> list = new ArrayList<>();
        String sql = """
                
            SELECT e.id, e.amount, e.date, e.description, e.category_id, c.name AS category_name
            FROM expenses e
            JOIN categories c ON e.category_id = c.id
            WHERE e.date LIKE ?
                """ + (categoryId != null ? " AND e.category_id = ?" : "") +
                "ORDER BY e.date DESC, e.id DESC "
                ;

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, yearMonth + "%");
            if (categoryId != null) {
                pstmt.setInt(2, categoryId);
            }
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new Expense(
                            rs.getInt("id"),
                            rs.getDouble("amount"),
                            rs.getString("date"),
                            rs.getString("description"),
                            rs.getInt("category_id"),
                            rs.getString("category_name")
                    ));
                }
            }
        }
        return list;
    }

    /**
     * Computes monthly totals per category directly in SQL for the Monthly Summary view.
     */
    public List<CategorySummary> getMonthlySummary(String yearMonth) throws SQLException {
        List<CategorySummary> summaries = new ArrayList<>();
        String sql = """
            SELECT c.name, c.monthly_limit, COALESCE(SUM(e.amount), 0) AS total_spent
            FROM categories c
            LEFT JOIN expenses e ON c.id = e.category_id AND e.date LIKE ?
            GROUP BY c.id, c.name, c.monthly_limit
            ORDER BY c.name ASC
            """;

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, yearMonth + "%");
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    double limitVal = rs.getDouble("monthly_limit");
                    Double limit = rs.wasNull() ? null : limitVal;
                    summaries.add(new CategorySummary(
                            rs.getString("name"),
                            rs.getDouble("total_spent"),
                            limit
                    ));
                }
            }
        }
        return summaries;
    }

    public double getAllTimeTotal() throws SQLException {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM expenses";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
            return rs.next() ? rs.getDouble(1) : 0.0;
        }
    }
}
