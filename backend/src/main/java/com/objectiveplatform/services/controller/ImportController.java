package com.objectiveplatform.services.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.objectiveplatform.services.service.ImportService;

@RestController
@RequestMapping("/api/imports")
public class ImportController {

  private final ImportService importService;

  public ImportController(ImportService importService) {
    this.importService = importService;
  }
  
  @PostMapping
  public ResponseEntity<Long> importFile(@RequestParam MultipartFile file) throws IOException {
    if (file.isEmpty())
      return ResponseEntity.badRequest().build();
    
    Path tmpPath = Files.createTempFile("spend-", ".csv");

    try {
      file.transferTo(tmpPath);
      
      String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "spend";
      long importId = importService.startImporting(filename, tmpPath);
  
      return ResponseEntity.status(202).body(importId);
      
    } catch (Exception e) {
      Files.deleteIfExists(tmpPath);
      
      return ResponseEntity.internalServerError().build();
    }
  }
}
