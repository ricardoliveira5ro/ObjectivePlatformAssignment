package com.objectiveplatform.services.repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.objectiveplatform.services.model.DateRange;
import com.objectiveplatform.services.model.SpendDetail;
import com.objectiveplatform.services.model.SpendFilter;
import com.objectiveplatform.services.model.SpendRow;
import com.objectiveplatform.services.model.SpendSummary.SpendMonthChannel;
import com.objectiveplatform.services.util.SpendUtils;

@Repository
public class SpendRepository {

  private final JdbcTemplate jdbcTemplate;
  public static final long IMPORT_LOCK_ID = 1;

  public SpendRepository(JdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  public boolean tryLockImport() {
    return jdbcTemplate.queryForObject("SELECT pg_try_advisory_xact_lock(?)", Boolean.class, IMPORT_LOCK_ID);
  }

  public void insertSpendRecords(List<SpendRow> spendRecords) {
    String sql = "INSERT INTO t_spend (client, spend_date, channel, campaign, spend, impressions) VALUES (?, ?, ?, ?, ?, ?) " +
      "ON CONFLICT (client, spend_date, channel, campaign) " +
      "DO UPDATE SET spend = EXCLUDED.spend, impressions = EXCLUDED.impressions";

    jdbcTemplate.batchUpdate(sql, spendRecords, spendRecords.size(),
      (PreparedStatement ps, SpendRow record) -> {
        ps.setString(1, record.client());
        ps.setDate(2, Date.valueOf(record.date()));
        ps.setString(3, record.channel());
        ps.setString(4, record.campaign());
        ps.setBigDecimal(5, record.spend());
        ps.setLong(6, record.impressions());
      }
    );
  }

  public List<String> findClients(List<String> allowedClients) {
    List<Object> params = new ArrayList<>();

    StringBuilder sql = new StringBuilder(
      "SELECT DISTINCT client FROM t_spend "
    );

    if (allowedClients != null) {
      sql.append("WHERE client = ANY(?) ");
      params.add(allowedClients.toArray(String[]::new));
    }

    sql.append("ORDER BY client");
    
    return jdbcTemplate.queryForList(sql.toString(), String.class, params.toArray());
  }

  public List<String> findChannels(List<String> allowedClients) {
    List<Object> params = new ArrayList<>();

    StringBuilder sql = new StringBuilder(
      "SELECT DISTINCT channel FROM t_spend "
    );

    if (allowedClients != null) {
      sql.append("WHERE client = ANY(?) ");
      params.add(allowedClients.toArray(String[]::new));
    }

    sql.append("ORDER BY channel");
    
    return jdbcTemplate.queryForList(sql.toString(), String.class, params.toArray());
  }

  public DateRange findDateRange(List<String> allowedClients) {
    List<Object> params = new ArrayList<>();

    StringBuilder sql = new StringBuilder(
      "SELECT MIN(spend_date) as fromDate, MAX(spend_date) as toDate FROM t_spend "
    );

    if (allowedClients != null) {
      sql.append("WHERE client = ANY(?) ");
      params.add(allowedClients.toArray(String[]::new));
    }

    return jdbcTemplate.queryForObject(sql.toString(), (ResultSet rs, int rowNum) -> new DateRange(
      rs.getObject("fromDate", LocalDate.class),
      rs.getObject("toDate", LocalDate.class)
    ), params.toArray());
  }

  public List<SpendDetail> findSpendDetails(SpendFilter spendFilter, int page, int size) {
    List<Object> params = new ArrayList<>();

    StringBuilder sql = new StringBuilder(
      "SELECT spend_date, channel, campaign, spend, impressions FROM t_spend ");

    appendFilters(sql, params, spendFilter);

    sql.append("ORDER BY spend_date, channel, campaign LIMIT ? OFFSET ?");

    params.add(size);
    params.add((long) page * size);

    return jdbcTemplate.query(sql.toString(), (ResultSet rs, int rowNum) -> new SpendDetail(
      rs.getObject("spend_date", LocalDate.class),
      rs.getString("channel"),
      rs.getString("campaign"),
      rs.getBigDecimal("spend"),
      rs.getLong("impressions"),
      SpendUtils.calculateCPM(rs.getBigDecimal("spend"), rs.getLong("impressions"))
    ), params.toArray());
  }

  public long countSpendDetails(SpendFilter spendFilter) {
    List<Object> params = new ArrayList<>();

    StringBuilder sql = new StringBuilder(
      "SELECT COUNT(*) FROM t_spend ");

    appendFilters(sql, params, spendFilter);

    return jdbcTemplate.queryForObject(sql.toString(), Long.class, params.toArray());
  }

  public List<SpendMonthChannel> findSpendByMonthAndChannels(SpendFilter spendFilter) {
    List<Object> params = new ArrayList<>();

    StringBuilder sql = new StringBuilder(
      "SELECT to_char(spend_date, 'YYYY-MM') AS month, channel, " +
      "SUM(spend) AS spend, SUM(impressions) as impressions " +
      "FROM t_spend "
    );

    appendFilters(sql, params, spendFilter);

    sql.append("GROUP BY month, channel ORDER BY month, channel");

    return jdbcTemplate.query(sql.toString(), (ResultSet rs, int rowNum) -> new SpendMonthChannel(
      rs.getString("month"),
      rs.getString("channel"),
      rs.getBigDecimal("spend"),
      rs.getLong("impressions"),
      SpendUtils.calculateCPM(rs.getBigDecimal("spend"), rs.getLong("impressions"))
    ), params.toArray());
  }

  private void appendFilters(StringBuilder sql, List<Object> params, SpendFilter spendFilter) {
    sql.append("WHERE client = ? ");
    params.add(spendFilter.client());

    if (spendFilter.from() != null) {
      sql.append("AND spend_date >= ? ");
      params.add(spendFilter.from());
    }

    if (spendFilter.to() != null) {
      sql.append("AND spend_date <= ? ");
      params.add(spendFilter.to());
    }

    if (spendFilter.channels() != null && !spendFilter.channels().isEmpty()) {
      sql.append("AND channel = ANY(?) ");
      params.add(spendFilter.channels().toArray(String[]::new));
    }
  }
}
