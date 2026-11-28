package com.expensetracker.model;



public class Category {
    private int id;
    private String name;
    private Double monthlyLimit; // Nullable: null means no limit set

    public Category(int id, String name, Double monthlyLimit) {
        this.id = id;
        this.name = name;
        this.monthlyLimit = monthlyLimit;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Double getMonthlyLimit() { return monthlyLimit; }
    public void setMonthlyLimit(Double monthlyLimit) { this.monthlyLimit = monthlyLimit; }

    // Helpful for displaying category names directly in a JavaFX ComboBox
    @Override
    public String toString() {
        return name;
    }
}
