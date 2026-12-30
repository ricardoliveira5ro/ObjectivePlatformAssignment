package com.objectiveplatform.services.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.objectiveplatform.services.model.SpendDetailsResponse;
import com.objectiveplatform.services.model.SpendFilter;
import com.objectiveplatform.services.model.SpendSummary;
import com.objectiveplatform.services.service.SpendService;

@RestController
@RequestMapping("/api/spend")
public class SpendController {

  private static final int MAX_PAGE_SIZE = 500;

  private final SpendService spendService;

  public SpendController(SpendService spendService) {
    this.spendService = spendService;
  }
  
  @GetMapping
  @PreAuthorize("@clientAccess.hasAccessToClient(authentication, #client)")
  public ResponseEntity<SpendDetailsResponse> getSpendDetails(
    @RequestParam String client,
    @RequestParam(name = "from", required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate fromDate,
    @RequestParam(name = "to", required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate toDate,
    @RequestParam(name = "channel", required = false) List<String> channels,
    @RequestParam(defaultValue = "0") int page,
    @RequestParam(defaultValue = "50") int size
  ) {
    if (page < 0 || size < 1 || size > MAX_PAGE_SIZE)
      return ResponseEntity.badRequest().build();

    SpendFilter filter = new SpendFilter(client, fromDate, toDate, channels);

    if (!filter.isValid())
      return ResponseEntity.badRequest().build();

    return ResponseEntity.ok(spendService.spendDetails(filter, page, size));
  }

  @GetMapping("/summary")
  @PreAuthorize("@clientAccess.hasAccessToClient(authentication, #client)")
  public ResponseEntity<SpendSummary> getSpendSummary(
    @RequestParam String client,
    @RequestParam(name = "from", required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate fromDate,
    @RequestParam(name = "to", required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate toDate,
    @RequestParam(name = "channel", required = false) List<String> channels
  ) {
    SpendFilter filter = new SpendFilter(client, fromDate, toDate, channels);
    
    if (!filter.isValid())
      return ResponseEntity.badRequest().build();

    return ResponseEntity.ok(spendService.spendSummary(filter));
  }
}
