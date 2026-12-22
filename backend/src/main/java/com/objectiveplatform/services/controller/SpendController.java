package com.objectiveplatform.services.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/spend")
public class SpendController {
  
  @GetMapping
  public ResponseEntity<String> spendFilter(
    @RequestParam String client,
    @RequestParam(name = "from", required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate fromDate,
    @RequestParam(name = "to", required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate toDate,
    @RequestParam(name = "channel", required = false) List<String> channels,
    @RequestParam(defaultValue = "0") int page,
    @RequestParam(defaultValue = "50") int size
  ) {
    
    if (client.isBlank() || (fromDate != null && toDate != null && fromDate.isAfter(toDate)))
      return ResponseEntity.badRequest().build();

    

    return ResponseEntity.ok(null);
  }
}
