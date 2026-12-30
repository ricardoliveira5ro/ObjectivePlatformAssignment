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

/**
 * Data set (Aster Foods), inserted out of order. Sorted by spend_date, channel, campaign it becomes:
 *
 *   #0  2024-01-01 Radio A  10.00 / 1000  → 10.00
 *   #1  2024-01-01 TV    A 100.00 / 20000 → 5.00
 *   #2  2024-01-01 TV    B 300.00 / 30000 → 10.00
 *   #3  2024-01-02 TV    A 200.00 / 40000 → 5.00
 *   #4  2024-01-03 Print A  50.00 / 0     → null
 *
 * With size=2: page 0 = #0 #1, page 1 = #2 #3, page 2 = #4 (shorter), page 3 = empty.
 * 5 rows → 3 pages. Plus one Bolt Motors row that would sort first if it leaked in.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SpendDetailsControllerTest {

  private static final String CLIENT = "Aster Foods";

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private SpendRepository spendRepository;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @BeforeEach
  void insertDataSet() {
    jdbcTemplate.execute("TRUNCATE t_spend, t_spend_import");
    spendRepository.insertSpendRecords(List.of(
        row(CLIENT, "2024-01-03", "Print", "A", "50.00", 0),
        row(CLIENT, "2024-01-02", "TV", "A", "200.00", 40000),
        row(CLIENT, "2024-01-01", "TV", "B", "300.00", 30000),
        row(CLIENT, "2024-01-01", "TV", "A", "100.00", 20000),
        row(CLIENT, "2024-01-01", "Radio", "A", "10.00", 1000),
        row("Bolt Motors", "2023-12-31", "Cinema", "A", "5000.00", 1000)));
  }

  @Test
  void firstPageHasTheFirstRowsInOrderAndTheTotals() throws Exception {
    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", CLIENT).param("size", "2"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(2))
        .andExpect(jsonPath("$.totalSize").value(5))
        .andExpect(jsonPath("$.totalPages").value(3))
        .andExpect(jsonPath("$.rows.length()").value(2))
        // same date: Radio before TV (channel decides)
        .andExpect(jsonPath("$.rows[0].spendDate").value("2024-01-01"))
        .andExpect(jsonPath("$.rows[0].channel").value("Radio"))
        .andExpect(jsonPath("$.rows[0].campaign").value("A"))
        .andExpect(jsonPath("$.rows[0].spend").value(10.00))
        .andExpect(jsonPath("$.rows[0].impressions").value(1000))
        .andExpect(jsonPath("$.rows[0].cpm").value(10.00))
        .andExpect(jsonPath("$.rows[1].channel").value("TV"))
        .andExpect(jsonPath("$.rows[1].campaign").value("A"))
        .andExpect(jsonPath("$.rows[1].cpm").value(5.00));
  }

  @Test
  void nextPagesFollowOnWithoutGapsOrOverlap() throws Exception {
    // same date and channel: campaign B after A
    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", CLIENT).param("size", "2").param("page", "1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(1))
        .andExpect(jsonPath("$.rows.length()").value(2))
        .andExpect(jsonPath("$.rows[0].spendDate").value("2024-01-01"))
        .andExpect(jsonPath("$.rows[0].campaign").value("B"))
        .andExpect(jsonPath("$.rows[1].spendDate").value("2024-01-02"));

    // the last page is shorter
    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", CLIENT).param("size", "2").param("page", "2"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.rows.length()").value(1))
        .andExpect(jsonPath("$.rows[0].spendDate").value("2024-01-03"))
        .andExpect(jsonPath("$.rows[0].channel").value("Print"));
  }

  @Test
  void sameRequestGivesTheSameOrder() throws Exception {
    for (int i = 0; i < 3; i++) {
      mockMvc.perform(get("/api/spend").with(ADMIN).param("client", CLIENT).param("size", "5"))
          .andExpect(jsonPath("$.rows[0].channel").value("Radio"))
          .andExpect(jsonPath("$.rows[1].campaign").value("A"))
          .andExpect(jsonPath("$.rows[2].campaign").value("B"))
          .andExpect(jsonPath("$.rows[3].spendDate").value("2024-01-02"))
          .andExpect(jsonPath("$.rows[4].channel").value("Print"));
    }
  }

  @Test
  void pageAfterTheLastIsEmptyButKeepsTheTotals() throws Exception {
    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", CLIENT).param("size", "2").param("page", "3"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.rows.length()").value(0))
        .andExpect(jsonPath("$.totalSize").value(5))
        .andExpect(jsonPath("$.totalPages").value(3));
  }

  @Test
  void exactlyFullPagesAreNotRoundedUp() throws Exception {
    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", CLIENT).param("size", "5"))
        .andExpect(jsonPath("$.rows.length()").value(5))
        .andExpect(jsonPath("$.totalPages").value(1));
  }

  @Test
  void defaultPageAndSizeAreUsed() throws Exception {
    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", CLIENT))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(50))
        .andExpect(jsonPath("$.rows.length()").value(5))
        .andExpect(jsonPath("$.totalPages").value(1));
  }

  @Test
  void filtersApplyToTheRowsAndTheCount() throws Exception {
    mockMvc.perform(get("/api/spend").with(ADMIN)
            .param("client", CLIENT)
            .param("from", "2024-01-01")
            .param("to", "2024-01-01")
            .param("channel", "TV"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.rows.length()").value(2))
        .andExpect(jsonPath("$.rows[0].campaign").value("A"))
        .andExpect(jsonPath("$.rows[1].campaign").value("B"))
        .andExpect(jsonPath("$.totalSize").value(2))
        .andExpect(jsonPath("$.totalPages").value(1));
  }

  @Test
  void zeroImpressionsGiveNoCpm() throws Exception {
    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", CLIENT).param("channel", "Print"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.rows[0].impressions").value(0))
        .andExpect(jsonPath("$.rows[0].cpm").isEmpty());
  }

  @Test
  void unknownClientHasNoRowsAndNoPages() throws Exception {
    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", "Nobody Ltd"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.rows.length()").value(0))
        .andExpect(jsonPath("$.totalSize").value(0))
        .andExpect(jsonPath("$.totalPages").value(0));
  }

  @Test
  void negativePageIsRejected() throws Exception {
    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", CLIENT).param("page", "-1"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void zeroSizeIsRejected() throws Exception {
    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", CLIENT).param("size", "0"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void sizeAboveTheMaximumIsRejected() throws Exception {
    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", CLIENT).param("size", "500"))
        .andExpect(status().isOk());

    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", CLIENT).param("size", "501"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void veryLargePageIsEmpty() throws Exception {
    // 50,000,000 * 50 doesn't fit in an int
    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", CLIENT).param("page", "50000000"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.rows.length()").value(0))
        .andExpect(jsonPath("$.totalSize").value(5));
  }

  private static SpendRow row(String client, String date, String channel, String campaign, String spend, long impressions) {
    return new SpendRow(client, LocalDate.parse(date), channel, campaign, new BigDecimal(spend), impressions);
  }
}
