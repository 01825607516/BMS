package budget;

import budget.dao.MoneyDao;
import budget.dao.PlanDao;
import budget.dao.UserDao;
import budget.db.Db;
import budget.model.Models.Category;
import budget.model.Models.User;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Creates a small, repeatable demo account for trying the application. */
public final class DatabaseSeeder {
    private static final String EMAIL = "demo@budget.local";
    private static final String PASSWORD = "demo1234";

    private DatabaseSeeder() {}

    public static void main(String[] args) {
        UserDao users = new UserDao();
        try {
            users.login(EMAIL, PASSWORD);
            System.out.println("Demo account already exists; no data was added.");
            printLogin();
            return;
        } catch (IllegalArgumentException ignored) {
            if (!Db.query(r -> r.getInt(1), "SELECT user_id FROM users WHERE email=?", EMAIL).isEmpty()) {
                System.out.println("The demo email is already registered with another password; no data was changed.");
                return;
            }
        }

        User user = users.register("Demo User", EMAIL, PASSWORD);
        MoneyDao money = new MoneyDao(user.id());
        PlanDao plan = new PlanDao(user.id());

        money.addWallet("Cash", "Cash", bd("5000.00"));
        money.addWallet("Main Bank", "Bank", bd("25000.00"));
        int cashId = money.wallets().get(0).id();
        int bankId = money.wallets().get(1).id();

        List<Category> categories = plan.categories();
        int salary = categoryId(categories, "Salary", "income");
        int groceries = categoryId(categories, "Groceries", "expense");
        int utilities = categoryId(categories, "Utility Bills", "expense");
        int transport = categoryId(categories, "Transport", "expense");
        int dining = categoryId(categories, "Dining Out", "expense");

        LocalDate today = LocalDate.now();
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate monthEnd = today.withDayOfMonth(today.lengthOfMonth());
        plan.saveBudget("monthly", monthStart, monthEnd, bd("100000.00"), 50, 30, 20);

        money.addTransaction(bankId, salary, "income", bd("100000.00"), today.minusDays(2), "Monthly salary");
        money.addTransaction(bankId, groceries, "expense", bd("8500.00"), today.minusDays(1), "Weekly groceries");
        money.addTransaction(bankId, utilities, "expense", bd("3200.00"), today, "Electricity and internet");
        money.addTransaction(cashId, transport, "expense", bd("900.00"), today, "Bus and rideshare");
        money.addTransaction(cashId, dining, "expense", bd("1450.00"), today, "Lunch with friends");

        plan.addGoal("Emergency fund", bd("50000.00"), today.plusMonths(6));
        plan.addRecurring("Internet bill", bd("1500.00"), categoryId(categories, "Utility Bills", "expense"),
                bankId, "monthly", today.plusDays(8));

        System.out.println("Demo data added successfully.");
        printLogin();
    }

    private static int categoryId(List<Category> categories, String name, String type) {
        return categories.stream()
                .filter(c -> c.name().equals(name) && c.type().equals(type))
                .mapToInt(Category::id)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing built-in category: " + name));
    }

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private static void printLogin() {
        System.out.println("Email: " + EMAIL);
        System.out.println("Password: " + PASSWORD);
    }
}
