package budget.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

public final class Rules {
    private Rules() {}

    public static BigDecimal allocation(BigDecimal income, int percent) {
        return income.multiply(BigDecimal.valueOf(percent)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    public static double usage(BigDecimal spent, BigDecimal limit) {
        if (limit.signum() == 0) return spent.signum() > 0 ? 1.0 : 0;
        return spent.doubleValue() / limit.doubleValue();
    }

    public static String status(double usage) {
        return usage >= 1.0 ? "Exceeded" : usage >= 0.8 ? "Warning" : "Safe";
    }

    public static LocalDate nextDue(LocalDate due, String frequency) {
        return frequency.equals("weekly") ? due.plusWeeks(1) : due.plusMonths(1);
    }

    public static BigDecimal money(String text) {
        try {
            BigDecimal v = new BigDecimal(text.trim()).setScale(2, RoundingMode.HALF_UP);
            if (v.signum() < 0) throw new IllegalArgumentException("Amount cannot be negative.");
            return v;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Enter a valid amount.");
        }
    }

    public static BigDecimal positive(String text) {
        BigDecimal v = money(text);
        if (v.signum() == 0) throw new IllegalArgumentException("Amount must be more than zero.");
        return v;
    }

    public static String required(String text, String field) {
        if (text == null || text.isBlank()) throw new IllegalArgumentException(field + " is required.");
        return text.trim();
    }
}
