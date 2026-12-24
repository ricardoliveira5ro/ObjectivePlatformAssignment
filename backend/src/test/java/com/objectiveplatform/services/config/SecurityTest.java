package com.objectiveplatform.services.config;

import static com.objectiveplatform.services.TestUsers.ADMIN;
import static com.objectiveplatform.services.TestUsers.ANNA;
import static com.objectiveplatform.services.TestUsers.BEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.objectiveplatform.services.TestcontainersConfiguration;
import com.objectiveplatform.services.model.SpendRow;
import com.objectiveplatform.services.repository.ImportRepository;
import com.objectiveplatform.services.repository.SpendRepository;

/**
 * Who may see and do what:
 *
 *   Anna   Aster Foods, Cobalt Bank
 *   Ben    Bluebird Telecom
 *   admin  every client, and the only one who may upload
 *
 * Data set: one row per client, each with its own date and channel, so any row of
 * another client would show up in the options. Nobody but admin may see Dune Travel.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SecurityTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private SpendRepository spendRepository;

  @Autowired
  private ImportRepository importRepository;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @BeforeEach
  void insertDataSet() {
    jdbcTemplate.execute("TRUNCATE t_spend, t_spend_import");
    spendRepository.insertSpendRecords(List.of(
        row("Aster Foods", "2024-01-01", "TV"),
        row("Cobalt Bank", "2024-02-01", "Radio"),
        row("Bluebird Telecom", "2023-05-05", "Cinema"),
        row("Dune Travel", "2025-09-09", "Email")));
  }

  // --- Login ---

  @ParameterizedTest
  @ValueSource(strings = { "/api/options", "/api/spend?client=Aster Foods", "/api/spend/summary?client=Aster Foods",
      "/api/imports", "/api/imports/1", "/api/auth/me" })
  void withoutALoginEveryEndpointIsUnauthorized(String url) throws Exception {
    mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
  }

  @Test
  void uploadWithoutALoginIsUnauthorized() throws Exception {
    mockMvc.perform(multipart("/api/imports").file(csvFile())).andExpect(status().isUnauthorized());
  }

  @Test
  void wrongPasswordIsUnauthorized() throws Exception {
    mockMvc.perform(get("/api/options").with(httpBasic("Anna", "wrong"))).andExpect(status().isUnauthorized());
  }

  /** With a WWW-Authenticate header, the browser would open its own login window over our login page. */
  @Test
  void unauthorizedAnswersDoNotOpenTheBrowsersLoginWindow() throws Exception {
    mockMvc.perform(get("/api/auth/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().doesNotExist("WWW-Authenticate"));

    mockMvc.perform(get("/api/auth/me").with(httpBasic("Anna", "wrong")))
        .andExpect(status().isUnauthorized())
        .andExpect(header().doesNotExist("WWW-Authenticate"));
  }

  @Test
  void healthNeedsNoLogin() throws Exception {
    mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
  }

  // --- Who am I ---

  @Test
  void annaIsNotAnAdmin() throws Exception {
    mockMvc.perform(get("/api/auth/me").with(ANNA))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.username").value("Anna"))
        .andExpect(jsonPath("$.isAdmin").value(false));
  }

  @Test
  void adminIsAnAdmin() throws Exception {
    mockMvc.perform(get("/api/auth/me").with(ADMIN))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.username").value("admin"))
        .andExpect(jsonPath("$.isAdmin").value(true));
  }

  // --- Rows and summary: only your own clients ---

  @ParameterizedTest
  @ValueSource(strings = { "/api/spend", "/api/spend/summary" })
  void annaSeesOnlyHerTwoClients(String url) throws Exception {
    expectStatus(url, "Aster Foods", ANNA, 200);
    expectStatus(url, "Cobalt Bank", ANNA, 200);
    expectStatus(url, "Bluebird Telecom", ANNA, 403);
    expectStatus(url, "Dune Travel", ANNA, 403);
  }

  @ParameterizedTest
  @ValueSource(strings = { "/api/spend", "/api/spend/summary" })
  void benSeesOnlyBluebirdTelecom(String url) throws Exception {
    expectStatus(url, "Bluebird Telecom", BEN, 200);
    expectStatus(url, "Aster Foods", BEN, 403);
    expectStatus(url, "Cobalt Bank", BEN, 403);
    expectStatus(url, "Dune Travel", BEN, 403);
  }

  @ParameterizedTest
  @ValueSource(strings = { "/api/spend", "/api/spend/summary" })
  void adminSeesEveryClient(String url) throws Exception {
    expectStatus(url, "Aster Foods", ADMIN, 200);
    expectStatus(url, "Cobalt Bank", ADMIN, 200);
    expectStatus(url, "Bluebird Telecom", ADMIN, 200);
    expectStatus(url, "Dune Travel", ADMIN, 200);
  }

  // from after to is a 400 in the controller, so a 403 means the check ran before our code
  @ParameterizedTest
  @ValueSource(strings = { "/api/spend", "/api/spend/summary" })
  void accessIsCheckedBeforeTheRequestIsHandled(String url) throws Exception {
    mockMvc.perform(get(url).with(ANNA)
            .param("client", "Bluebird Telecom")
            .param("from", "2024-03-02")
            .param("to", "2024-03-01"))
        .andExpect(status().isForbidden());
  }

  // --- Options: only what belongs to your own clients ---

  @Test
  void annaGetsTheOptionsOfHerTwoClients() throws Exception {
    mockMvc.perform(get("/api/options").with(ANNA))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clients").value(contains("Aster Foods", "Cobalt Bank")))
        .andExpect(jsonPath("$.channels").value(contains("Radio", "TV")))
        .andExpect(jsonPath("$.from").value("2024-01-01"))
        .andExpect(jsonPath("$.to").value("2024-02-01"));
  }

  @Test
  void benGetsTheOptionsOfBluebirdTelecom() throws Exception {
    mockMvc.perform(get("/api/options").with(BEN))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clients").value(contains("Bluebird Telecom")))
        .andExpect(jsonPath("$.channels").value(contains("Cinema")))
        .andExpect(jsonPath("$.from").value("2023-05-05"))
        .andExpect(jsonPath("$.to").value("2023-05-05"));
  }

  @Test
  void adminGetsTheOptionsOfEveryClient() throws Exception {
    mockMvc.perform(get("/api/options").with(ADMIN))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clients").value(contains("Aster Foods", "Bluebird Telecom", "Cobalt Bank", "Dune Travel")))
        .andExpect(jsonPath("$.channels").value(contains("Cinema", "Email", "Radio", "TV")))
        .andExpect(jsonPath("$.from").value("2023-05-05"))
        .andExpect(jsonPath("$.to").value("2025-09-09"));
  }

  // Someone added to SecurityConfig but forgotten in ClientAccess must see nothing, not everything
  @Test
  void aUserWithoutClientsSeesNothing() throws Exception {
    mockMvc.perform(get("/api/options").with(user("Carol")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clients").value(empty()))
        .andExpect(jsonPath("$.channels").value(empty()));

    expectStatus("/api/spend", "Aster Foods", user("Carol"), 403);
  }

  // --- Imports: everyone may follow them, only admin may upload (admin's upload: ImportControllerTest) ---

  @Test
  void onlyAdminMayUpload() throws Exception {
    mockMvc.perform(multipart("/api/imports").file(csvFile()).with(ANNA)).andExpect(status().isForbidden());
    mockMvc.perform(multipart("/api/imports").file(csvFile()).with(BEN)).andExpect(status().isForbidden());

    assertThat(importRepository.findLastNImports(10)).isEmpty();
  }

  @Test
  void everyoneLoggedInMayFollowImports() throws Exception {
    long id = importRepository.createImport("spend.csv");

    for (RequestPostProcessor login : List.of(ANNA, BEN, ADMIN)) {
      mockMvc.perform(get("/api/imports").with(login)).andExpect(status().isOk());
      mockMvc.perform(get("/api/imports/{id}", id).with(login)).andExpect(status().isOk());
    }
  }

  private void expectStatus(String url, String client, RequestPostProcessor login, int expected) throws Exception {
    mockMvc.perform(get(url).param("client", client).with(login)).andExpect(status().is(expected));
  }

  private static MockMultipartFile csvFile() {
    String csv = "client,date,channel,campaign,spend,impressions\nAster Foods,2020-01-01,TV,A,100.00,1000\n";
    return new MockMultipartFile("file", "spend.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
  }

  private static SpendRow row(String client, String date, String channel) {
    return new SpendRow(client, LocalDate.parse(date), channel, "A", new BigDecimal("10.00"), 1000);
  }
}
