package com.objectiveplatform.services.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.objectiveplatform.services.model.SpendOptions;
import com.objectiveplatform.services.service.OptionsService;

@RestController
@RequestMapping("/api/options")
public class OptionsController {

  private final OptionsService optionsService;

  public OptionsController(OptionsService optionsService) {
    this.optionsService = optionsService;
  }
  
  @GetMapping
  public ResponseEntity<SpendOptions> options() {
    return ResponseEntity.ok(optionsService.getOptions());
  }
}
