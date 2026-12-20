package com.objectiveplatform.services.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.objectiveplatform.services.model.SpendRow;

@Component
public class SpendRowParser {

  public Optional<SpendRow> parseRow(List<String> recordFields) {
    if (recordFields.size() != 6)
      return Optional.empty();

    String client = recordFields.get(0).trim();
    String date = recordFields.get(1);
    String channel = recordFields.get(2).trim();
    String campaign = recordFields.get(3).trim();
    String spend = recordFields.get(4);
    String impressions = recordFields.get(5);

    if (client.isBlank() || date.isBlank() || channel.isBlank() || campaign.isBlank() || spend.isBlank() || impressions.isBlank())
      return Optional.empty();

    try {
      LocalDate parsedDate = LocalDate.parse(date);
      BigDecimal parsedSpend = new BigDecimal(spend);
      long parsedImpressions = Long.parseLong(impressions);

      if (parsedSpend.signum() < 0 || parsedImpressions < 0) {
        return Optional.empty();
      }

      return Optional.of(new SpendRow(client, parsedDate, channel, campaign, parsedSpend, parsedImpressions));
    } catch (DateTimeParseException | NumberFormatException e) {
      return Optional.empty();
    }
  }
}
