package com.expensetracker.db;


import com.expensetracker.model.Category;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class CategoryDAO {

    public List<Category> getAllCategories() throws SQLException {
        List<Category> list = new ArrayList<>();
        String sql = "SELECT id, name, monthly_limit FROM categories ORDER BY name ASC";

        try (Connection conn = DatabaseManager.getConnection();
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
        String sql = "INSERT INTO categories (name, monthly_limit) VALUES (?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, name.trim());
            if (monthlyLimit == null) {
                pstmt.setNull(2, Types.REAL);
            } else {
                pstmt.setDouble(2, monthlyLimit);
            }
            pstmt.executeUpdate();
        }
    }

    public void updateCategory(int id, String newName, Double newLimit) throws SQLException {
        String sql = "UPDATE categories SET name = ?, monthly_limit = ? WHERE id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, newName.trim());
            if (newLimit == null) {
                pstmt.setNull(2, Types.REAL);
            } else {
                pstmt.setDouble(2, newLimit);
            }
            pstmt.setInt(3, id);
            pstmt.executeUpdate();
        }
    }

    /**
     * Throws SQLException (foreign key constraint) if the category still has expenses.
     */
    public void deleteCategory(int id) throws SQLException {
        String sql = "DELETE FROM categories WHERE id = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, id);
            pstmt.executeUpdate();
        }
    }
}
