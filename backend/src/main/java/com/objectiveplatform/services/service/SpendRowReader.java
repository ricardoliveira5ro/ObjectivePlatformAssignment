package com.objectiveplatform.services.service;

import java.io.IOException;
import java.io.Reader;
import java.util.Optional;
import java.util.function.Consumer;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import com.objectiveplatform.services.model.SpendRow;
import com.objectiveplatform.services.model.SpendRowsCounters;

@Component
public class SpendRowReader {
  
  private final SpendRowParser spendRowParser;
  
  private static final String[] HEADERS = {"client", "date", "channel", "campaign", "spend", "impressions"};
  private static final CSVFormat CSV_FORMAT = CSVFormat.DEFAULT.builder()
    .setHeader(HEADERS)
    .setSkipHeaderRecord(true)
    .get();
  
  public SpendRowReader(SpendRowParser spendRowParser) {
    this.spendRowParser = spendRowParser;
  }

  public SpendRowsCounters read(Reader reader, Consumer<SpendRow> consumerRow) throws IOException {
    long readRecordsCount = 0, validRecordsCount = 0, invalidRecordsCount = 0;
    
    try (CSVParser parser = CSV_FORMAT.parse(reader)) {
      for (CSVRecord record : parser) {
        Optional<SpendRow> validRow = spendRowParser.parseRow(record.toList());

        if (validRow.isPresent()) {
          consumerRow.accept(validRow.get());
          validRecordsCount++;
        } else {
          invalidRecordsCount++;
        }

        readRecordsCount++;
      }
    }
    
    return new SpendRowsCounters(readRecordsCount, validRecordsCount, invalidRecordsCount);
  }
}
