package budget.ui;

import javafx.scene.chart.*;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

final class Charts {
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yy");

    private Charts() {}

    static XYChart.Series<String, Number> series(String name, Map<String, BigDecimal> data) {
        XYChart.Series<String, Number> s = new XYChart.Series<>();
        s.setName(name);
        data.forEach((k, v) -> s.getData().add(new XYChart.Data<>(k, v)));
        return s;
    }

    @SafeVarargs
    static <C extends XYChart<String, Number>> C fill(C chart, String title, XYChart.Series<String, Number>... data) {
        chart.setTitle(title);
        chart.setAnimated(false);
        chart.getData().addAll(data);
        chart.setPrefHeight(280);
        return chart;
    }

    /** Income, expense and savings for the months ending at the given month. */
    static LineChart<String, Number> trend(budget.dao.PlanDao dao, YearMonth end, int months, String title) {
        Map<String, BigDecimal> in = new LinkedHashMap<>(), out = new LinkedHashMap<>(), save = new LinkedHashMap<>();
        for (int i = months - 1; i >= 0; i--) {
            YearMonth m = end.minusMonths(i);
            BigDecimal[] t = dao.totals(m.atDay(1), m.atEndOfMonth());
            String key = m.format(MONTH);
            in.put(key, t[0]);
            out.put(key, t[1]);
            save.put(key, t[2]);
        }
        return fill(new LineChart<>(new CategoryAxis(), new NumberAxis()), title,
                series("Income", in), series("Expense", out), series("Savings", save));
    }
}
