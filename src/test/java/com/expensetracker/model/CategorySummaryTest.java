package com.expensetracker.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CategorySummaryTest {
    @Test
    void overflowedTotalsRemainUsableForWarnings() {
        CategorySummary limited = new CategorySummary("Food", Double.POSITIVE_INFINITY, 200.0);
        assertTrue(limited.isOverLimit());
        assertEquals(Double.POSITIVE_INFINITY, limited.getAmountOverLimit());
        CategorySummary unlimited = new CategorySummary("Books", Double.POSITIVE_INFINITY, null);
        assertFalse(unlimited.isOverLimit());
        assertEquals(0.0, unlimited.getAmountOverLimit());
    }

    @Test
    void unlimitedCategoriesNeverReportAnExcess() {
        CategorySummary row = new CategorySummary("Books", 250.0, null);
        assertFalse(row.isOverLimit());
        assertEquals(0.0, row.getAmountOverLimit());
    }

    @Test
    void belowAndExactlyAtTheLimitHaveNoExcess() {
        for (double spent : new double[]{0.0, 182.40, 200.0}) {
            CategorySummary row = new CategorySummary("Food", spent, 200.0);
            assertFalse(row.isOverLimit());
            assertEquals(0.0, row.getAmountOverLimit());
        }
    }

    @Test
    void overspendingReportsTheDifferenceInCents() {
        CategorySummary row = new CategorySummary("Food", 212.50, 200.0);
        assertTrue(row.isOverLimit());
        assertEquals(12.50, row.getAmountOverLimit(), 0.000001);
    }

    @Test
    void floatingPointResidueDoesNotCreateAnOverLimitWarning() {
        CategorySummary row = new CategorySummary("Food", 0.1 + 0.2, 0.3);
        assertFalse(row.isOverLimit());
        assertEquals(0.0, row.getAmountOverLimit());
        // Getters still expose the stored values; only monetary comparisons are rounded.
        assertEquals(0.1 + 0.2, row.getTotalSpent());
        assertEquals(0.3, row.getMonthlyLimit());
    }

    @Test
    void comparisonMatchesHalfUpCurrencyRounding() {
        CategorySummary equalWhenDisplayed = new CategorySummary("Food", 10.004, 10.001);
        assertFalse(equalWhenDisplayed.isOverLimit());
        assertEquals(0.0, equalWhenDisplayed.getAmountOverLimit());

        CategorySummary oneCentOver = new CategorySummary("Food", 10.005, 10.004);
        assertTrue(oneCentOver.isOverLimit());
        assertEquals(0.01, oneCentOver.getAmountOverLimit(), 0.000001);
    }
}
