package com.objectiveplatform.services.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.apache.commons.io.FilenameUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.objectiveplatform.services.model.SpendImport;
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
    if (file.isEmpty() || !"csv".equalsIgnoreCase(FilenameUtils.getExtension(file.getOriginalFilename())))
      return ResponseEntity.badRequest().build();
    
    Path tmpPath = Files.createTempFile("spend-", ".csv");

    try {
      file.transferTo(tmpPath);
      
      String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "spend";
      long importId = importService.startImporting(filename, tmpPath);
  
      return ResponseEntity.accepted().body(importId);
      
    } catch (Exception e) {
      Files.deleteIfExists(tmpPath);
      throw e;
    }
  }

  @GetMapping("/{id}")
  public ResponseEntity<SpendImport> getImport(@PathVariable long id) {
    Optional<SpendImport> spendImport = importService.getImportById(id);
    
    if (spendImport.isPresent())
      return ResponseEntity.ok(spendImport.get());
    else
      return ResponseEntity.notFound().build();
  }

  @GetMapping
  public ResponseEntity<List<SpendImport>> getLastImports() {
    return ResponseEntity.ok(importService.getLastImports());
  }
}
