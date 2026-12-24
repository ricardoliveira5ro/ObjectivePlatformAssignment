package com.objectiveplatform.services.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.objectiveplatform.services.config.ClientAccess;
import com.objectiveplatform.services.model.SpendOptions;
import com.objectiveplatform.services.service.OptionsService;

@RestController
@RequestMapping("/api/options")
public class OptionsController {

  private final OptionsService optionsService;
  private final ClientAccess clientAccess;

  public OptionsController(OptionsService optionsService, ClientAccess clientAccess) {
    this.optionsService = optionsService;
    this.clientAccess = clientAccess;
  }
  
  @GetMapping
  public ResponseEntity<SpendOptions> options(Authentication authentication) {
    List<String> allowedClients = clientAccess.getAllowedClients(authentication);
    
    return ResponseEntity.ok(optionsService.getOptions(allowedClients));
  }
}
