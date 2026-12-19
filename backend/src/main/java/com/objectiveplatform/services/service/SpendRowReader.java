package com.objectiveplatform.services.service;

import java.io.IOException;
import java.io.Reader;
import java.util.List;
import java.util.function.Consumer;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

public class SpendRowReader {
  
  private static final String[] HEADERS = {"client", "date", "channel", "campaign", "spend", "impressions"};
  private static final CSVFormat CSV_FORMAT = CSVFormat.DEFAULT.builder()
    .setHeader(HEADERS)
    .setSkipHeaderRecord(true)
    .get();
    
  public void read(Reader reader, Consumer<List<String>> onRecord) throws IOException {
    try (CSVParser parser = CSV_FORMAT.parse(reader)) {
      for (CSVRecord record : parser) {
        onRecord.accept(record.toList());
      }
    }
  }
}
