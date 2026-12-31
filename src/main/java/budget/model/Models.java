package budget.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class Models {
    private Models() {}

    public record User(int id, String name, String email) {}

    public record Wallet(int id, String name, String type, BigDecimal balance) {
        @Override public String toString() { return name + " (৳" + balance + ")"; }
    }

    public record Category(int id, Integer userId, String name, String type, String group, String icon) {
        @Override public String toString() { return (icon == null ? "" : icon + " ") + name; }
    }

    public record Budget(int id, String timeframe, LocalDate start, LocalDate end, BigDecimal income,
                         int needs, int wants, int savings, String status) {
        public int percent(String group) {
            return switch (group) { case "Needs" -> needs; case "Wants" -> wants; default -> savings; };
        }
    }

    public record Txn(int id, LocalDate date, String type, String wallet, String category,
                      BigDecimal amount, String note) {}

    public record Goal(int id, String name, BigDecimal target, BigDecimal current,
                       LocalDate deadline, String status) {}

    public record Recurring(int id, int walletId, Integer categoryId, String title, BigDecimal amount,
                            String frequency, LocalDate due, String wallet) {}
}
