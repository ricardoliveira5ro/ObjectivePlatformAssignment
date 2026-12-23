package com.objectiveplatform.services.repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
import com.objectiveplatform.services.model.SpendRow;
import com.objectiveplatform.services.model.SpendSummary.SpendMonthChannel;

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

  public List<String> getClients() {
    String sql = "SELECT DISTINCT client FROM t_spend " + 
      "ORDER BY client";
    
    return jdbcTemplate.queryForList(sql, String.class);
  }

  public List<String> getChannels() {
    String sql = "SELECT DISTINCT(channel) FROM t_spend " + 
      "ORDER BY channel";
    
    return jdbcTemplate.queryForList(sql, String.class);
  }

  public DateRange getDateRange() {
    String sql = "SELECT MIN(spend_date) as fromDate, MAX(spend_date) as toDate FROM t_spend ";
    
    return jdbcTemplate.queryForObject(sql, (ResultSet rs, int rowNum) -> new DateRange(
      rs.getObject("fromDate", LocalDate.class),
      rs.getObject("toDate", LocalDate.class)
    ));
  }

  public List<SpendDetail> getSpendDetails(String client, LocalDate fromDate, LocalDate toDate, List<String> channels, int page, int size) {
    List<Object> params = new ArrayList<>();

    StringBuilder sql = new StringBuilder(
      "SELECT spend_date, channel, campaign, spend, impressions FROM t_spend ");

    appendFilters(sql, params, client, fromDate, toDate, channels);

    sql.append("ORDER BY spend_date, channel, campaign LIMIT ? OFFSET ?");

    params.add(size);
    params.add(page * size);

    return jdbcTemplate.query(sql.toString(), (ResultSet rs, int rowNum) -> new SpendDetail(
      rs.getObject("spend_date", LocalDate.class),
      rs.getString("channel"),
      rs.getString("campaign"),
      rs.getBigDecimal("spend"),
      rs.getLong("impressions"),
      calculateCPM(rs.getBigDecimal("spend"), rs.getLong("impressions"))
    ), params.toArray());
  }

  public List<SpendMonthChannel> getSpendByMonthAndChannels(String client, LocalDate fromDate, LocalDate toDate, List<String> channels) {
    List<Object> params = new ArrayList<>();

    StringBuilder sql = new StringBuilder(
      "SELECT to_char(spend_date, 'YYYY-MM') AS month, channel, " +
      "SUM(spend) AS spend, SUM(impressions) as impressions " +
      "FROM t_spend "
    );

    appendFilters(sql, params, client, fromDate, toDate, channels);

    sql.append("GROUP BY month, channel ORDER BY month, channel");

    return jdbcTemplate.query(sql.toString(), (ResultSet rs, int rowNum) -> new SpendMonthChannel(
      rs.getString("month"),
      rs.getString("channel"),
      rs.getBigDecimal("spend"),
      rs.getLong("impressions"),
      calculateCPM(rs.getBigDecimal("spend"), rs.getLong("impressions"))
    ), params.toArray());
  }

  // TODO: refactor
  private static BigDecimal calculateCPM(BigDecimal spend, long impressions) {
    if (impressions == 0)
      return null;

    return spend.multiply(BigDecimal.valueOf(1000))
      .divide(BigDecimal.valueOf(impressions), 2, RoundingMode.HALF_UP);
  }

  private void appendFilters(StringBuilder sql, List<Object> params, String client, LocalDate fromDate, LocalDate toDate, List<String> channels) {
    sql.append("WHERE client = ? ");
    params.add(client);

    if (fromDate != null) {
      sql.append("AND spend_date >= ? ");
      params.add(fromDate);
    }

    if (toDate != null) {
      sql.append("AND spend_date <= ? ");
      params.add(toDate);
    }

    if (channels != null && !channels.isEmpty()) {
      sql.append("AND channel = ANY(?) ");
      params.add(channels.toArray(String[]::new));
    }
  }
}
