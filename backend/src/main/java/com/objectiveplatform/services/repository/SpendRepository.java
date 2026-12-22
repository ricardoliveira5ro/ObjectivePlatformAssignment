package com.objectiveplatform.services.repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.objectiveplatform.services.model.DateRange;
import com.objectiveplatform.services.model.SpendRow;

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
}
