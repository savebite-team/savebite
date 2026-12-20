package kg.savebite.api.analytics;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import kg.savebite.api.organization.AccessGuard;
import kg.savebite.api.shared.ApiException;
import kg.savebite.api.shared.CurrentUser;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Сводка по метрикам из docs/analytics/METRIC_CATALOG.md.
 * Выручка считается только по фактическим продажам (таблица sales), брони продажей не считаются.
 * Границы дат — по бизнес-календарю Asia/Bishkek, включительно.
 */
@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/analytics")
public class AnalyticsController {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Bishkek");
    private static final long MAX_RANGE_DAYS = 366;

    private final AccessGuard guard;
    private final JdbcTemplate jdbc;

    public AnalyticsController(AccessGuard guard, JdbcTemplate jdbc) {
        this.guard = guard;
        this.jdbc = jdbc;
    }

    public record Summary(LocalDate from, LocalDate to, long grossSalesMinor, long costOfGoodsMinor,
                          int ordersFulfilled, int unitsSold, int ordersCancelled, int ordersExpired) {}

    @GetMapping("/summary")
    @Transactional(readOnly = true)
    public Summary summary(@PathVariable UUID organizationId,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        guard.requireOrg(organizationId, CurrentUser.get().id(), AccessGuard.MANAGE);
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) {
            throw ApiException.unprocessable("INVALID_RANGE", "Range must be 0..366 days");
        }
        Timestamp start = Timestamp.from(from.atStartOfDay(BUSINESS_ZONE).toInstant());
        Timestamp end = Timestamp.from(to.plusDays(1).atStartOfDay(BUSINESS_ZONE).toInstant());

        return jdbc.queryForObject("""
                SELECT
                  COALESCE((SELECT SUM(revenue_minor) FROM sales WHERE organization_id = ? AND sold_at >= ? AND sold_at < ?), 0) AS gross,
                  COALESCE((SELECT SUM(cost_minor)    FROM sales WHERE organization_id = ? AND sold_at >= ? AND sold_at < ?), 0) AS cogs,
                  (SELECT COUNT(*) FROM sales WHERE organization_id = ? AND order_id IS NOT NULL AND sold_at >= ? AND sold_at < ?) AS fulfilled,
                  COALESCE((SELECT SUM(quantity) FROM sales WHERE organization_id = ? AND sold_at >= ? AND sold_at < ?), 0) AS units,
                  (SELECT COUNT(*) FROM orders o JOIN locations l ON l.id = o.location_id
                    WHERE l.organization_id = ? AND o.status = 'CANCELLED' AND o.created_at >= ? AND o.created_at < ?) AS cancelled,
                  (SELECT COUNT(*) FROM orders o JOIN locations l ON l.id = o.location_id
                    WHERE l.organization_id = ? AND o.status IN ('EXPIRED','NO_SHOW') AND o.created_at >= ? AND o.created_at < ?) AS expired
                """,
                (rs, i) -> new Summary(from, to, rs.getLong("gross"), rs.getLong("cogs"), rs.getInt("fulfilled"),
                        rs.getInt("units"), rs.getInt("cancelled"), rs.getInt("expired")),
                organizationId, start, end, organizationId, start, end, organizationId, start, end,
                organizationId, start, end, organizationId, start, end, organizationId, start, end);
    }
}
