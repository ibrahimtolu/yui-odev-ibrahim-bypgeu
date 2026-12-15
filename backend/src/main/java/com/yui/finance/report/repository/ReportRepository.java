package com.yui.finance.report.repository;

import com.yui.finance.report.dto.PeriodicReportItemResponse;
import com.yui.finance.report.dto.ReportPeriod;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

/**
 * Executes optimized PostgreSQL aggregation queries for inflow/outflow totals,
 * periodic breakdowns ({@code DATE_TRUNC}), and success/failure transaction statistics.
 */
@Repository
public class ReportRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public FlowTotals fetchFlowTotals(Long accountId, Long customerIdScope, Instant from, Instant to) {
        StringBuilder sql = new StringBuilder("""
                SELECT
                    COALESCE(SUM(CASE WHEN ae.entry_type = 'CREDIT' THEN ae.amount ELSE 0 END), 0) AS total_inflow,
                    COALESCE(SUM(CASE WHEN ae.entry_type = 'DEBIT' THEN ae.amount ELSE 0 END), 0) AS total_outflow
                FROM account_entries ae
                JOIN accounts a ON a.id = ae.account_id
                WHERE 1 = 1
                """);

        Map<String, Object> params = new HashMap<>();
        appendScopeFilters(sql, params, "ae.account_id", "a.customer_id", "ae.created_at", accountId, customerIdScope, from, to);

        Query query = entityManager.createNativeQuery(sql.toString());
        params.forEach(query::setParameter);
        Object[] row = (Object[]) query.getSingleResult();
        return new FlowTotals(toBigDecimal(row[0]), toBigDecimal(row[1]));
    }

    public StatusCounts fetchStatusCounts(Long accountId, Long customerIdScope, Instant from, Instant to) {
        StringBuilder sql = new StringBuilder("""
                SELECT
                    COUNT(t.id) AS total_count,
                    COUNT(t.id) FILTER (WHERE t.status = 'SUCCESS') AS success_count,
                    COUNT(t.id) FILTER (WHERE t.status = 'FAILED') AS failed_count,
                    COUNT(t.id) FILTER (WHERE t.status = 'PENDING') AS pending_count
                FROM transactions t
                LEFT JOIN accounts sa ON sa.id = t.source_account_id
                LEFT JOIN accounts ta ON ta.id = t.target_account_id
                WHERE 1 = 1
                """);

        Map<String, Object> params = new HashMap<>();
        if (accountId != null) {
            sql.append(" AND (t.source_account_id = :accountId OR t.target_account_id = :accountId) ");
            params.put("accountId", accountId);
        }
        if (customerIdScope != null) {
            sql.append(" AND (sa.customer_id = :customerId OR ta.customer_id = :customerId) ");
            params.put("customerId", customerIdScope);
        }
        if (from != null) {
            sql.append(" AND t.created_at >= :fromTs ");
            params.put("fromTs", Timestamp.from(from));
        }
        if (to != null) {
            sql.append(" AND t.created_at <= :toTs ");
            params.put("toTs", Timestamp.from(to));
        }

        Query query = entityManager.createNativeQuery(sql.toString());
        params.forEach(query::setParameter);
        Object[] row = (Object[]) query.getSingleResult();
        return new StatusCounts(
                toLong(row[0]),
                toLong(row[1]),
                toLong(row[2]),
                toLong(row[3])
        );
    }

    @SuppressWarnings("unchecked")
    public List<PeriodicReportItemResponse> fetchPeriodicReport(
            ReportPeriod period,
            Long accountId,
            Long customerIdScope,
            Instant from,
            Instant to
    ) {
        String truncUnit = switch (period) {
            case DAILY -> "day";
            case WEEKLY -> "week";
            case MONTHLY -> "month";
        };

        StringBuilder entrySql = new StringBuilder("""
                SELECT
                    DATE_TRUNC('%s', ae.created_at) AS period_start,
                    COALESCE(SUM(CASE WHEN ae.entry_type = 'CREDIT' THEN ae.amount ELSE 0 END), 0) AS inflow,
                    COALESCE(SUM(CASE WHEN ae.entry_type = 'DEBIT' THEN ae.amount ELSE 0 END), 0) AS outflow
                FROM account_entries ae
                JOIN accounts a ON a.id = ae.account_id
                WHERE 1 = 1
                """.formatted(truncUnit));

        Map<String, Object> entryParams = new HashMap<>();
        appendScopeFilters(entrySql, entryParams, "ae.account_id", "a.customer_id", "ae.created_at", accountId, customerIdScope, from, to);
        entrySql.append(" GROUP BY period_start ORDER BY period_start DESC ");

        Query entryQuery = entityManager.createNativeQuery(entrySql.toString());
        entryParams.forEach(entryQuery::setParameter);
        List<Object[]> entryRows = entryQuery.getResultList();

        StringBuilder txSql = new StringBuilder("""
                SELECT
                    DATE_TRUNC('%s', t.created_at) AS period_start,
                    COUNT(t.id) AS total_count,
                    COUNT(t.id) FILTER (WHERE t.status = 'SUCCESS') AS success_count,
                    COUNT(t.id) FILTER (WHERE t.status = 'FAILED') AS failed_count
                FROM transactions t
                LEFT JOIN accounts sa ON sa.id = t.source_account_id
                LEFT JOIN accounts ta ON ta.id = t.target_account_id
                WHERE 1 = 1
                """.formatted(truncUnit));

        Map<String, Object> txParams = new HashMap<>();
        if (accountId != null) {
            txSql.append(" AND (t.source_account_id = :accountId OR t.target_account_id = :accountId) ");
            txParams.put("accountId", accountId);
        }
        if (customerIdScope != null) {
            txSql.append(" AND (sa.customer_id = :customerId OR ta.customer_id = :customerId) ");
            txParams.put("customerId", customerIdScope);
        }
        if (from != null) {
            txSql.append(" AND t.created_at >= :fromTs ");
            txParams.put("fromTs", Timestamp.from(from));
        }
        if (to != null) {
            txSql.append(" AND t.created_at <= :toTs ");
            txParams.put("toTs", Timestamp.from(to));
        }
        txSql.append(" GROUP BY period_start ORDER BY period_start DESC ");

        Query txQuery = entityManager.createNativeQuery(txSql.toString());
        txParams.forEach(txQuery::setParameter);
        List<Object[]> txRows = txQuery.getResultList();

        Map<Instant, FlowTotals> flowsByPeriod = new HashMap<>();
        for (Object[] r : entryRows) {
            Instant periodStart = toInstant(r[0]);
            flowsByPeriod.put(periodStart, new FlowTotals(toBigDecimal(r[1]), toBigDecimal(r[2])));
        }

        return txRows.stream().map(r -> {
            Instant periodStart = toInstant(r[0]);
            FlowTotals flow = flowsByPeriod.getOrDefault(periodStart, new FlowTotals(BigDecimal.ZERO, BigDecimal.ZERO));
            return new PeriodicReportItemResponse(
                    periodStart,
                    flow.inflow(),
                    flow.outflow(),
                    flow.inflow().subtract(flow.outflow()),
                    toLong(r[1]),
                    toLong(r[2]),
                    toLong(r[3])
            );
        }).toList();
    }

    private void appendScopeFilters(
            StringBuilder sql,
            Map<String, Object> params,
            String accountCol,
            String customerCol,
            String createdCol,
            Long accountId,
            Long customerIdScope,
            Instant from,
            Instant to
    ) {
        if (accountId != null) {
            sql.append(" AND ").append(accountCol).append(" = :accountId ");
            params.put("accountId", accountId);
        }
        if (customerIdScope != null) {
            sql.append(" AND ").append(customerCol).append(" = :customerId ");
            params.put("customerId", customerIdScope);
        }
        if (from != null) {
            sql.append(" AND ").append(createdCol).append(" >= :fromTs ");
            params.put("fromTs", Timestamp.from(from));
        }
        if (to != null) {
            sql.append(" AND ").append(createdCol).append(" <= :toTs ");
            params.put("toTs", Timestamp.from(to));
        }
    }

    private BigDecimal toBigDecimal(Object val) {
        if (val == null) {
            return BigDecimal.ZERO;
        }
        return val instanceof BigDecimal bd ? bd : new BigDecimal(val.toString());
    }

    private long toLong(Object val) {
        return val == null ? 0L : ((Number) val).longValue();
    }

    private Instant toInstant(Object val) {
        if (val instanceof Instant i) {
            return i;
        }
        if (val instanceof OffsetDateTime odt) {
            return odt.toInstant();
        }
        if (val instanceof Timestamp ts) {
            return ts.toInstant();
        }
        return Instant.parse(val.toString());
    }

    public record FlowTotals(BigDecimal inflow, BigDecimal outflow) {
    }

    public record StatusCounts(long total, long success, long failed, long pending) {
    }
}
