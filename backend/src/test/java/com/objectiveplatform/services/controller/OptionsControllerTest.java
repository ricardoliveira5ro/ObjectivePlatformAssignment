package com.objectiveplatform.services.controller;

import static com.objectiveplatform.services.TestUsers.ADMIN;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.objectiveplatform.services.TestcontainersConfiguration;
import com.objectiveplatform.services.model.SpendRow;
import com.objectiveplatform.services.repository.SpendRepository;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class OptionsControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private SpendRepository spendRepository;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @BeforeEach
  void emptyTables() {
    jdbcTemplate.execute("TRUNCATE t_spend, t_spend_import");
  }

  @Test
  void optionsListDistinctSortedValuesAndTheDateRange() throws Exception {
    spendRepository.insertSpendRecords(List.of(
        row("Bolt Motors", LocalDate.of(2024, 3, 16), "TV"),
        row("Aster Foods", LocalDate.of(2023, 1, 1), "Search"),
        row("Aster Foods", LocalDate.of(2025, 12, 28), "TV"),
        row("Bolt Motors", LocalDate.of(2024, 5, 2), "Print")));

    mockMvc.perform(get("/api/options").with(ADMIN))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clients.length()").value(2))
        .andExpect(jsonPath("$.clients[0]").value("Aster Foods"))
        .andExpect(jsonPath("$.clients[1]").value("Bolt Motors"))
        .andExpect(jsonPath("$.channels.length()").value(3))
        .andExpect(jsonPath("$.channels[0]").value("Print"))
        .andExpect(jsonPath("$.channels[1]").value("Search"))
        .andExpect(jsonPath("$.channels[2]").value("TV"))
        .andExpect(jsonPath("$.from").value("2023-01-01"))
        .andExpect(jsonPath("$.to").value("2025-12-28"));
  }

  @Test
  void optionsOnAnEmptyTableAreEmpty() throws Exception {
    mockMvc.perform(get("/api/options").with(ADMIN))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clients.length()").value(0))
        .andExpect(jsonPath("$.channels.length()").value(0))
        .andExpect(jsonPath("$.from").isEmpty())
        .andExpect(jsonPath("$.to").isEmpty());
  }

  private static SpendRow row(String client, LocalDate date, String channel) {
    return new SpendRow(client, date, channel, "Spring Launch", new BigDecimal("100.00"), 1000);
  }
}
