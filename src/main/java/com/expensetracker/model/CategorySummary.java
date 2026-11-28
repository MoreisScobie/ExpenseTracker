package com.expensetracker.model;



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
        return monthlyLimit != null && totalSpent > monthlyLimit;
    }

    public double getAmountOverLimit() {
        return isOverLimit() ? (totalSpent - monthlyLimit) : 0.0;
    }
}
