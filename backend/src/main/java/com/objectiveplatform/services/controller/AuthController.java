package com.objectiveplatform.services.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.objectiveplatform.services.config.ClientAccess;
import com.objectiveplatform.services.model.CurrentUser;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  
  private final ClientAccess clientAccess;

  public AuthController(ClientAccess clientAccess) {
    this.clientAccess = clientAccess;
  }

  @GetMapping("/me")
  public ResponseEntity<CurrentUser> me(Authentication authentication) {
    return ResponseEntity.ok(new CurrentUser(
      authentication.getName(),
      clientAccess.isAdmin(authentication)
    ));
  }
}
