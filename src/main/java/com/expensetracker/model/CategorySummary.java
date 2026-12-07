package com.expensetracker.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class CategorySummary {
    private String categoryName;
    private double totalSpent;
    private Double monthlyLimit; // Nullable

    public CategorySummary(String categoryName, double totalSpent, Double monthlyLimit) {
        this.categoryName = categoryName;
        this.totalSpent = totalSpent;
        this.monthlyLimit = monthlyLimit;
    }

    public String getCategoryName() { return categoryName; }
    public double getTotalSpent() { return totalSpent; }
    public Double getMonthlyLimit() { return monthlyLimit; }

    public boolean isOverLimit() {
        if (monthlyLimit == null) {
            return false;
        }
        // SQLite SUM can overflow even when each saved amount is finite.
        if (!Double.isFinite(totalSpent) || !Double.isFinite(monthlyLimit)) {
            return totalSpent > monthlyLimit;
        }
        return money(totalSpent).compareTo(money(monthlyLimit)) > 0;
    }

    public double getAmountOverLimit() {
        if (!isOverLimit()) {
            return 0.0;
        }
        if (!Double.isFinite(totalSpent)) {
            return Double.POSITIVE_INFINITY;
        }
        return money(totalSpent).subtract(money(monthlyLimit)).doubleValue();
    }

    private static BigDecimal money(double value) {
        // Compare the cents shown in the summary, not binary floating-point residue.
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}
