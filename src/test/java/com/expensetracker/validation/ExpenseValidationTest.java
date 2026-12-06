package com.expensetracker.validation;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExpenseValidationTest {
    @Test
    void parsesPositiveDecimalAmounts() {
        assertEquals(12.50, ExpenseValidation.parseAmount(" 12.50 "), 0.000001);
        assertEquals(0.01, ExpenseValidation.parseAmount("0.01"), 0.000001);
        assertEquals(25.0, ExpenseValidation.parseAmount("25"), 0.000001);
    }

    @Test
    void rejectsMissingNonnumericAndNonpositiveAmounts() {
        for (String text : new String[]{null, "", "  ", "abc", "$12.50", "0", "-5", "NaN", "Infinity", "1e9999"}) {
            assertThrows(IllegalArgumentException.class, () -> ExpenseValidation.parseAmount(text));
        }
        for (double amount : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> ExpenseValidation.validateAmount(amount));
        }
    }

    @Test
    void descriptionsMustContainTextAndAreStripped() {
        assertEquals("Lunch with friends", ExpenseValidation.normalizeDescription(" \tLunch with friends\n "));
        for (String text : new String[]{null, "", "  ", "\t\n", "\u2003"}) {
            assertThrows(IllegalArgumentException.class, () -> ExpenseValidation.normalizeDescription(text));
        }
    }

    @Test
    void onlyMissingDatesDefaultToToday() {
        LocalDate before = LocalDate.now();
        for (String text : new String[]{null, "", "  "}) {
            String normalized = ExpenseValidation.normalizeDate(text);
            assertTrue(List.of(before.toString(), LocalDate.now().toString()).contains(normalized));
        }
        assertEquals("2024-02-29", ExpenseValidation.normalizeDate("2024-02-29"));
        assertEquals("2026-12-05", ExpenseValidation.normalizeDate("2026-12-05"));
    }

    @Test
    void rejectsMalformedAndImpossibleDatesRatherThanReplacingThemWithToday() {
        for (String text : new String[]{"not a date", "2025-02-29", "2026-02-30", "2026-13-01", "2026-00-10",
                "2026-2-01", "26-12-05", "12/05/2026", "2026-12-05T12:00:00"}) {
            assertThrows(IllegalArgumentException.class, () -> ExpenseValidation.normalizeDate(text));
        }
    }
}
