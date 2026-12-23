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

import com.objectiveplatform.services.model.SpendDetail;
import com.objectiveplatform.services.model.SpendSummary;
import com.objectiveplatform.services.service.SpendService;

@RestController
@RequestMapping("/api/spend")
public class SpendController {

  private final SpendService spendService;

  public SpendController(SpendService spendService) {
    this.spendService = spendService;
  }
  
  @GetMapping
  public ResponseEntity<List<SpendDetail>> getSpendDetails(
    @RequestParam String client,
    @RequestParam(name = "from", required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate fromDate,
    @RequestParam(name = "to", required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate toDate,
    @RequestParam(name = "channel", required = false) List<String> channels,
    @RequestParam(defaultValue = "0") int page,
    @RequestParam(defaultValue = "50") int size
  ) {
    if (isInvalidFilter(client, fromDate, toDate))
      return ResponseEntity.badRequest().build();

    return ResponseEntity.ok(spendService.spendDetails(client, fromDate, toDate, channels, page, size));
  }

  @GetMapping("/summary")
  public ResponseEntity<SpendSummary> getSpendSummary(
    @RequestParam String client,
    @RequestParam(name = "from", required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate fromDate,
    @RequestParam(name = "to", required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate toDate,
    @RequestParam(name = "channel", required = false) List<String> channels
  ) {
    if (isInvalidFilter(client, fromDate, toDate))
      return ResponseEntity.badRequest().build();

    return ResponseEntity.ok(spendService.spendSummary(client, fromDate, toDate, channels));
  }

  private static boolean isInvalidFilter(String client, LocalDate fromDate, LocalDate toDate) {
    return client.isBlank() || (fromDate != null && toDate != null && fromDate.isAfter(toDate));
  }
}
