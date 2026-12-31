package budget;

import budget.util.Passwords;
import budget.util.Rules;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class RulesTest {
    @Test void splitsIncome() {
        assertEquals(new BigDecimal("15000.00"), Rules.allocation(new BigDecimal("30000"), 50));
    }
    @Test void alertLevels() {
        assertEquals("Safe", Rules.status(0.79));
        assertEquals("Warning", Rules.status(0.8));
        assertEquals("Exceeded", Rules.status(1.0));
    }
    @Test void nextDueDate() {
        assertEquals(LocalDate.of(2027, 1, 8), Rules.nextDue(LocalDate.of(2027, 1, 1), "weekly"));
        assertEquals(LocalDate.of(2027, 2, 1), Rules.nextDue(LocalDate.of(2027, 1, 1), "monthly"));
    }
    @Test void passwords() {
        String stored = Passwords.hash("secret123");
        assertTrue(Passwords.matches("secret123", stored));
        assertFalse(Passwords.matches("wrong", stored));
    }
}
