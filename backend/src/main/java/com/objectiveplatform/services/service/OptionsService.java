package com.objectiveplatform.services.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.objectiveplatform.services.model.DateRange;
import com.objectiveplatform.services.model.SpendFilter;
import com.objectiveplatform.services.repository.SpendRepository;

@Service
public class OptionsService {
  
  private final SpendRepository spendRepository;

  public OptionsService(SpendRepository spendRepository) {
    this.spendRepository = spendRepository;
  }

  public SpendFilter getOptions() {
    List<String> clients = spendRepository.getClients();
    List<String> channels = spendRepository.getChannels();

    DateRange dateRange = spendRepository.getDateRange();

    return new SpendFilter(clients, dateRange.fromDate(), dateRange.toDate(), channels);
  }
}
