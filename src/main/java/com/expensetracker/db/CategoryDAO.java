package com.expensetracker.db;


import com.expensetracker.model.Category;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class CategoryDAO {
    private final String databaseUrl;

    public CategoryDAO() {
        this(DatabaseManager.DB_URL);
    }

    /** Uses the same operations with a separate database file for integration tests. */
    public CategoryDAO(String databaseUrl) {
        this.databaseUrl = databaseUrl;
    }

    public List<Category> getAllCategories() throws SQLException {
        List<Category> list = new ArrayList<>();
        String sql = "SELECT id, name, monthly_limit FROM categories ORDER BY name ASC";

        try (Connection conn = DatabaseManager.getConnection(databaseUrl);
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                double limitVal = rs.getDouble("monthly_limit");
                Double limit = rs.wasNull() ? null : limitVal;
                list.add(new Category(rs.getInt("id"), rs.getString("name"), limit));
            }
        }
        return list;
    }

    public void addCategory(String name, Double monthlyLimit) throws SQLException {
        String validName = validateCategory(name, monthlyLimit);
        String sql = "INSERT INTO categories (name, monthly_limit) VALUES (?, ?)";
        try (Connection conn = DatabaseManager.getConnection(databaseUrl);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, validName);
            if (monthlyLimit == null) {
                pstmt.setNull(2, Types.REAL);
            } else {
                pstmt.setDouble(2, monthlyLimit);
            }
            pstmt.executeUpdate();
        }
    }

    public void updateCategory(int id, String newName, Double newLimit) throws SQLException {
        String validName = validateCategory(newName, newLimit);
        String sql = "UPDATE categories SET name = ?, monthly_limit = ? WHERE id = ?";
        try (Connection conn = DatabaseManager.getConnection(databaseUrl);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, validName);
            if (newLimit == null) {
                pstmt.setNull(2, Types.REAL);
            } else {
                pstmt.setDouble(2, newLimit);
            }
            pstmt.setInt(3, id);
            pstmt.executeUpdate();
        }
    }

    public boolean hasExpenses(int categoryId) throws SQLException {
        String sql = "SELECT EXISTS (SELECT 1 FROM expenses WHERE category_id = ?)";
        try (Connection conn = DatabaseManager.getConnection(databaseUrl);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, categoryId);
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        }
    }

    /**
     * Throws SQLException (foreign key constraint) if the category still has expenses.
     */
    public void deleteCategory(int id) throws SQLException {
        String sql = "DELETE FROM categories WHERE id = ?";
        try (Connection conn = DatabaseManager.getConnection(databaseUrl);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, id);
            pstmt.executeUpdate();
        }
    }

    private static String validateCategory(String name, Double monthlyLimit) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Enter a category name.");
        }
        if (monthlyLimit != null && (!Double.isFinite(monthlyLimit) || monthlyLimit <= 0)) {
            throw new IllegalArgumentException("The monthly limit must be greater than $0, or left blank for no limit.");
        }
        return name.strip();
    }
}
