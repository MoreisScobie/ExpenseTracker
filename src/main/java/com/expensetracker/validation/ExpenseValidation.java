package com.expensetracker.validation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** Shared rules for the expense form and database writes. */
public final class ExpenseValidation {
    private ExpenseValidation() {
    }

    public static double parseAmount(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Enter an expense amount.");
        }
        final double amount;
        try {
            amount = new BigDecimal(text.strip()).doubleValue();
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Enter a numeric amount, such as 12.50.", e);
        }
        validateAmount(amount);
        return amount;
    }

    public static void validateAmount(double amount) {
        if (!Double.isFinite(amount) || amount <= 0) {
            throw new IllegalArgumentException("The expense amount must be greater than $0 and be a finite number.");
        }
    }

    /** An omitted date means today; typed dates must be valid ISO dates. */
    public static String normalizeDate(String text) {
        if (text == null || text.isBlank()) {
            return LocalDate.now().toString();
        }
        String date = text.strip();
        if (!date.matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw new IllegalArgumentException("Enter a valid date in YYYY-MM-DD format, such as 2026-12-05.");
        }
        try {
            return LocalDate.parse(date).toString();
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Enter a valid calendar date in YYYY-MM-DD format.", e);
        }
    }

    public static String normalizeDescription(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Enter a short description for the expense.");
        }
        return text.strip();
    }
}
