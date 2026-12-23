package com.objectiveplatform.services.controller;

import static org.awaitility.Awaitility.await;
import static com.objectiveplatform.services.TestUsers.ADMIN;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import com.objectiveplatform.services.TestcontainersConfiguration;
import com.objectiveplatform.services.model.SpendImportStatus;
import com.objectiveplatform.services.repository.ImportRepository;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ImportControllerTest {

  private static final String CSV = """
      client,date,channel,campaign,spend,impressions
      Aster Foods,2020-01-01,TV,Spring Launch,100.00,1000
      Aster Foods,2020-01-02,TV,Spring Launch,n/a,1000
      """;

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ImportRepository importRepository;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @BeforeEach
  void emptyTables() {
    jdbcTemplate.execute("TRUNCATE t_spend, t_spend_import");
  }

  @Test
  void uploadStartsAnImportThatCanBeFollowed() throws Exception {
    MockMultipartFile file = new MockMultipartFile("file", "spend.csv", "text/csv", CSV.getBytes(StandardCharsets.UTF_8));

    String body = mockMvc.perform(multipart("/api/imports").with(ADMIN).file(file))
        .andExpect(status().isAccepted())
        .andReturn().getResponse().getContentAsString();
    long id = Long.parseLong(body);

    await().atMost(Duration.ofSeconds(30))
        .until(() -> importRepository.findImportById(id).orElseThrow().status() != SpendImportStatus.RUNNING);

    mockMvc.perform(get("/api/imports/{id}", id).with(ADMIN))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.spendImportId").value(id))
        .andExpect(jsonPath("$.fileName").value("spend.csv"))
        .andExpect(jsonPath("$.status").value("DONE"))
        .andExpect(jsonPath("$.progress").value(100))
        .andExpect(jsonPath("$.rowsRead").value(2))
        .andExpect(jsonPath("$.rowsValid").value(1))
        .andExpect(jsonPath("$.rowsInvalid").value(1));
  }

  @Test
  void emptyFileIsRejected() throws Exception {
    MockMultipartFile empty = new MockMultipartFile("file", "empty.csv", "text/csv", new byte[0]);

    mockMvc.perform(multipart("/api/imports").with(ADMIN).file(empty))
        .andExpect(status().isBadRequest());
  }

  @Test
  void missingFileIsRejected() throws Exception {
    mockMvc.perform(multipart("/api/imports").with(ADMIN))
        .andExpect(status().isBadRequest());
  }

  @Test
  void unknownImportIsNotFound() throws Exception {
    mockMvc.perform(get("/api/imports/{id}", 999_999).with(ADMIN))
        .andExpect(status().isNotFound());
  }

  @Test
  void listShowsTheLastTenNewestFirst() throws Exception {
    long newest = 0;
    for (int i = 1; i <= 11; i++) {
      newest = importRepository.createImport("spend-" + i + ".csv");
    }

    mockMvc.perform(get("/api/imports").with(ADMIN))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(10))
        .andExpect(jsonPath("$[0].spendImportId").value(newest))
        .andExpect(jsonPath("$[0].fileName").value("spend-11.csv"))
        .andExpect(jsonPath("$[9].fileName").value("spend-2.csv"));
  }
}
