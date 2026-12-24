package com.objectiveplatform.services;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;

import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Logins for MockMvc requests: mockMvc.perform(get("/api/options").with(ADMIN)).
 * They send a real HTTP Basic header, so they go through the same users and BCrypt check as the app.
 */
public final class TestUsers {

  public static final RequestPostProcessor ADMIN = httpBasic("admin", "adminpassword");
  public static final RequestPostProcessor ANNA = httpBasic("Anna", "annapassword");
  public static final RequestPostProcessor BEN = httpBasic("Ben", "benpassword");

  private TestUsers() {
  }
}
