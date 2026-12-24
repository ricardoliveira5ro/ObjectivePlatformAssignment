package com.objectiveplatform.services.config;

import java.util.List;
import java.util.Map;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class ClientAccess {
  
  private static final Map<String, List<String>> userClientsMap = Map.of(
    "Anna", List.of("Aster Foods","Cobalt Bank"),
    "Ben", List.of("Bluebird Telecom")
  );

  public List<String> getAllowedClients(Authentication authentication) {
    if (isAdmin(authentication))
      return null;

    return userClientsMap.getOrDefault(authentication.getName(), List.of());
  }

  public boolean hasAccessToClient(Authentication authentication, String client) {
    if (isAdmin(authentication))
      return true;

    return getAllowedClients(authentication).contains(client);
  }

  private boolean isAdmin(Authentication authentication) {
    return authentication.getAuthorities()
      .stream().anyMatch(a -> "ADMIN".equals(a.getAuthority()));
  }
}
