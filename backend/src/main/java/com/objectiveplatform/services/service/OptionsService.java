package com.objectiveplatform.services.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.objectiveplatform.services.model.DateRange;
import com.objectiveplatform.services.model.SpendOptions;
import com.objectiveplatform.services.repository.SpendRepository;

@Service
public class OptionsService {
  
  private final SpendRepository spendRepository;

  public OptionsService(SpendRepository spendRepository) {
    this.spendRepository = spendRepository;
  }

  public SpendOptions getOptions(List<String> allowedClients) {
    List<String> clients = spendRepository.findClients(allowedClients);
    List<String> channels = spendRepository.findChannels(allowedClients);

    DateRange dateRange = spendRepository.findDateRange(allowedClients);

    return new SpendOptions(clients, dateRange.fromDate(), dateRange.toDate(), channels);
  }
}
