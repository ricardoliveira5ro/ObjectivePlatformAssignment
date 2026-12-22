package com.objectiveplatform.services.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.objectiveplatform.services.model.SpendImport;
import com.objectiveplatform.services.model.SpendImportStatus;
import com.objectiveplatform.services.model.SpendRowsCounters;

@Repository
public class ImportRepository {
  
  private final JdbcTemplate jdbcTemplate;

  public ImportRepository(JdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  public Optional<SpendImport> findImportById(long importId) {
    String sql = "SELECT spend_import_id, file_name, spend_import_status, progress, rows_read, rows_valid, rows_invalid, error, started_at, finished_at " +
      "FROM t_spend_import WHERE spend_import_id = ?";
    
    return jdbcTemplate.query(sql, new SpendImportMapper(), importId)
      .stream()
      .findFirst();
  }

  public List<SpendImport> findLastNImports(int limit) {
    String sql = "SELECT spend_import_id, file_name, spend_import_status, progress, rows_read, rows_valid, rows_invalid, error, started_at, finished_at " +
      "FROM t_spend_import " + 
      "ORDER BY spend_import_id DESC " +
      "LIMIT ?";

    return jdbcTemplate.query(sql, new SpendImportMapper(), limit);
  }

  public long createImport(String filename) {
    String sql = "INSERT INTO t_spend_import (file_name, spend_import_status) " + 
      "VALUES (?, ?) RETURNING spend_import_id";

    return jdbcTemplate.queryForObject(sql, Long.class, filename, SpendImportStatus.RUNNING.name());
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void updateProgress(long importId, int progress) {
    String sql = "UPDATE t_spend_import SET progress = ? WHERE spend_import_id = ?";

    jdbcTemplate.update(sql, progress, importId);
  }

  public void finishImport(long importId, SpendRowsCounters counters) {
    String sql = "UPDATE t_spend_import " + 
      "SET spend_import_status = ?, progress = ?, rows_read = ?, rows_valid = ?, rows_invalid = ?, finished_at = now() " + 
      "WHERE spend_import_id = ?";

    jdbcTemplate.update(sql, SpendImportStatus.DONE.name(), 100, counters.rowsRead(), counters.validRows(), counters.invalidRows(), importId);
  }

  public void failedImport(long importId, String message) {
    String sql = "UPDATE t_spend_import " + 
      "SET spend_import_status = ?, error = ?, finished_at = now() " +
      "WHERE spend_import_id = ?";

    jdbcTemplate.update(sql, SpendImportStatus.FAILED.name(), message, importId);
  }

  public int failRunningImports(String message) {
    String sql = "UPDATE t_spend_import " +
      "SET spend_import_status = ?, error = ?, finished_at = now() " +
      "WHERE spend_import_status = ?";

    return jdbcTemplate.update(sql, SpendImportStatus.FAILED.name(), message, SpendImportStatus.RUNNING.name());
  }

  private static final class SpendImportMapper implements RowMapper<SpendImport> {
    public SpendImport mapRow(ResultSet rs, int rowNum) throws SQLException {
      Timestamp finishedAt = rs.getTimestamp("finished_at");

      return new SpendImport(
        rs.getLong("spend_import_id"),
        rs.getString("file_name"),
        SpendImportStatus.valueOf(rs.getString("spend_import_status")),
        rs.getInt("progress"),
        rs.getObject("rows_read", Long.class),
        rs.getObject("rows_valid", Long.class),
        rs.getObject("rows_invalid", Long.class),
        rs.getString("error"),
        rs.getTimestamp("started_at").toInstant(),
        finishedAt == null ? null : finishedAt.toInstant()
      );
    }
  }
}
