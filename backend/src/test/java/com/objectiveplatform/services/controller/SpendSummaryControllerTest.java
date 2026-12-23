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
 * Data set (Aster Foods), with the expected sums:
 *
 *   Jan  TV     2024-01-01 A 100.00 / 20000  ┐ Jan TV    400.00 / 50000 → 8.00
 *   Jan  TV     2024-01-31 B 300.00 / 30000  ┘
 *   Jan  Print  2024-01-15 A  50.00 / 0        Jan Print  50.00 / 0     → null
 *                                              Jan       450.00 / 50000 → 9.00
 *   Feb  TV     2024-02-01 A 200.00 / 40000    Feb TV    200.00 / 40000 → 5.00
 *   Feb  Radio  2024-02-29 A   1.00 / 8000     Feb Radio   1.00 / 8000  → 0.125 → 0.13 (half-up)
 *                                              Feb       201.00 / 48000 → 4.1875 → 4.19
 *   Mar  TV     2024-03-01 A 999.00 / 1000     Mar       999.00 / 1000  → 999.00
 *
 *   Totals 1650.00 / 99000 → 16.67
 *
 * Plus one Bolt Motors row that must never show up in Aster Foods' numbers.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SpendSummaryControllerTest {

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
        row(CLIENT, "2024-01-01", "TV", "A", "100.00", 20000),
        row(CLIENT, "2024-01-31", "TV", "B", "300.00", 30000),
        row(CLIENT, "2024-01-15", "Print", "A", "50.00", 0),
        row(CLIENT, "2024-02-01", "TV", "A", "200.00", 40000),
        row(CLIENT, "2024-02-29", "Radio", "A", "1.00", 8000),
        row(CLIENT, "2024-03-01", "TV", "A", "999.00", 1000),
        row("Bolt Motors", "2024-01-10", "TV", "A", "5000.00", 1000)));
  }

  @Test
  void summaryHasTotalsMonthsAndMonthChannels() throws Exception {
    mockMvc.perform(get("/api/spend/summary").with(ADMIN).param("client", CLIENT))
        .andExpect(status().isOk())
        // totals = sum of everything, CPM from the sums (not an average of CPMs)
        .andExpect(jsonPath("$.spendTotals.spend").value(1650.00))
        .andExpect(jsonPath("$.spendTotals.impressions").value(99000))
        .andExpect(jsonPath("$.spendTotals.cpm").value(16.67))
        // months, in time order, each the sum of its channels
        .andExpect(jsonPath("$.spendMonths.length()").value(3))
        .andExpect(jsonPath("$.spendMonths[0].month").value("2024-01"))
        .andExpect(jsonPath("$.spendMonths[0].spend").value(450.00))
        .andExpect(jsonPath("$.spendMonths[0].impressions").value(50000))
        .andExpect(jsonPath("$.spendMonths[0].cpm").value(9.00))
        .andExpect(jsonPath("$.spendMonths[1].month").value("2024-02"))
        .andExpect(jsonPath("$.spendMonths[1].spend").value(201.00))
        .andExpect(jsonPath("$.spendMonths[1].impressions").value(48000))
        .andExpect(jsonPath("$.spendMonths[1].cpm").value(4.19))
        .andExpect(jsonPath("$.spendMonths[2].month").value("2024-03"))
        .andExpect(jsonPath("$.spendMonths[2].cpm").value(999.00))
        // month x channel, sorted by month then channel; two Jan TV rows became one
        .andExpect(jsonPath("$.spendMonthChannels.length()").value(5))
        .andExpect(jsonPath("$.spendMonthChannels[0].month").value("2024-01"))
        .andExpect(jsonPath("$.spendMonthChannels[0].channel").value("Print"))
        .andExpect(jsonPath("$.spendMonthChannels[1].channel").value("TV"))
        .andExpect(jsonPath("$.spendMonthChannels[1].spend").value(400.00))
        .andExpect(jsonPath("$.spendMonthChannels[1].impressions").value(50000))
        .andExpect(jsonPath("$.spendMonthChannels[1].cpm").value(8.00))
        .andExpect(jsonPath("$.spendMonthChannels[2].month").value("2024-02"))
        .andExpect(jsonPath("$.spendMonthChannels[2].channel").value("Radio"))
        .andExpect(jsonPath("$.spendMonthChannels[3].channel").value("TV"))
        .andExpect(jsonPath("$.spendMonthChannels[4].month").value("2024-03"));
  }

  @Test
  void cpmRoundsHalfUpToTwoDecimals() throws Exception {
    // Radio: 1.00 x 1000 / 8000 = 0.125 -> 0.13 (half-even would give 0.12)
    mockMvc.perform(get("/api/spend/summary").with(ADMIN).param("client", CLIENT).param("channel", "Radio"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.spendTotals.cpm").value(0.13));

    // 10.00 x 1000 / 3 = 3333.333... -> 3333.33
    spendRepository.insertSpendRecords(List.of(row("Cobalt Bank", "2024-01-01", "TV", "A", "10.00", 3)));
    mockMvc.perform(get("/api/spend/summary").with(ADMIN).param("client", "Cobalt Bank"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.spendTotals.cpm").value(3333.33));
  }

  @Test
  void zeroImpressionsGiveANullCpm() throws Exception {
    mockMvc.perform(get("/api/spend/summary").with(ADMIN).param("client", CLIENT).param("channel", "Print"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.spendTotals.spend").value(50.00))
        .andExpect(jsonPath("$.spendTotals.impressions").value(0))
        .andExpect(jsonPath("$.spendTotals.cpm").isEmpty())
        .andExpect(jsonPath("$.spendMonths[0].cpm").isEmpty())
        .andExpect(jsonPath("$.spendMonthChannels[0].cpm").isEmpty());
  }

  @Test
  void datesAreInclusiveAtBothEnds() throws Exception {
    // keeps Jan 31 and Feb 29 (the edges), drops Jan 1, Jan 15 and Mar 1
    mockMvc.perform(get("/api/spend/summary").with(ADMIN)
            .param("client", CLIENT)
            .param("from", "2024-01-31")
            .param("to", "2024-02-29"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.spendTotals.spend").value(501.00))
        .andExpect(jsonPath("$.spendTotals.impressions").value(78000))
        .andExpect(jsonPath("$.spendTotals.cpm").value(6.42))
        .andExpect(jsonPath("$.spendMonths.length()").value(2))
        .andExpect(jsonPath("$.spendMonths[0].spend").value(300.00))
        .andExpect(jsonPath("$.spendMonths[1].spend").value(201.00));
  }

  @Test
  void oneChannelKeepsOnlyThatChannel() throws Exception {
    mockMvc.perform(get("/api/spend/summary").with(ADMIN).param("client", CLIENT).param("channel", "TV"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.spendTotals.spend").value(1599.00))
        .andExpect(jsonPath("$.spendTotals.impressions").value(91000))
        .andExpect(jsonPath("$.spendTotals.cpm").value(17.57))
        .andExpect(jsonPath("$.spendMonthChannels.length()").value(3))
        .andExpect(jsonPath("$.spendMonthChannels[0].channel").value("TV"))
        .andExpect(jsonPath("$.spendMonthChannels[1].channel").value("TV"))
        .andExpect(jsonPath("$.spendMonthChannels[2].channel").value("TV"));
  }

  @Test
  void twoChannelsKeepBoth() throws Exception {
    mockMvc.perform(get("/api/spend/summary").with(ADMIN)
            .param("client", CLIENT)
            .param("channel", "TV")
            .param("channel", "Print"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.spendTotals.spend").value(1649.00))
        .andExpect(jsonPath("$.spendTotals.impressions").value(91000))
        .andExpect(jsonPath("$.spendTotals.cpm").value(18.12))
        .andExpect(jsonPath("$.spendMonthChannels.length()").value(4));
  }

  @Test
  void unknownClientGivesAnEmptySummary() throws Exception {
    mockMvc.perform(get("/api/spend/summary").with(ADMIN).param("client", "Nobody"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.spendTotals.spend").value(0))
        .andExpect(jsonPath("$.spendTotals.impressions").value(0))
        .andExpect(jsonPath("$.spendTotals.cpm").isEmpty())
        .andExpect(jsonPath("$.spendMonths.length()").value(0))
        .andExpect(jsonPath("$.spendMonthChannels.length()").value(0));
  }

  @Test
  void missingClientIsRejected() throws Exception {
    mockMvc.perform(get("/api/spend/summary").with(ADMIN))
        .andExpect(status().isBadRequest());
  }

  @Test
  void fromAfterToIsRejected() throws Exception {
    mockMvc.perform(get("/api/spend/summary").with(ADMIN)
            .param("client", CLIENT)
            .param("from", "2024-03-02")
            .param("to", "2024-03-01"))
        .andExpect(status().isBadRequest());
  }

  private static SpendRow row(String client, String date, String channel, String campaign, String spend, long impressions) {
    return new SpendRow(client, LocalDate.parse(date), channel, campaign, new BigDecimal(spend), impressions);
  }
}
