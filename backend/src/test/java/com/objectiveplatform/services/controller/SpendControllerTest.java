package com.objectiveplatform.services.controller;

import static com.objectiveplatform.services.TestUsers.ADMIN;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import com.objectiveplatform.services.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SpendControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @Test
  void missingClientIsRejected() throws Exception {
    mockMvc.perform(get("/api/spend").with(ADMIN))
        .andExpect(status().isBadRequest());
  }

  @Test
  void blankClientIsRejected() throws Exception {
    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", " "))
        .andExpect(status().isBadRequest());
  }

  @Test
  void badDateIsRejected() throws Exception {
    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", "Aster Foods").param("from", "2024-13-01"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void fromAfterToIsRejected() throws Exception {
    mockMvc.perform(get("/api/spend").with(ADMIN)
            .param("client", "Aster Foods")
            .param("from", "2024-03-02")
            .param("to", "2024-03-01"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void onlyOneDateIsAccepted() throws Exception {
    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", "Aster Foods").param("from", "2024-03-01"))
        .andExpect(status().isOk());

    mockMvc.perform(get("/api/spend").with(ADMIN).param("client", "Aster Foods").param("to", "2024-03-01"))
        .andExpect(status().isOk());
  }
}
