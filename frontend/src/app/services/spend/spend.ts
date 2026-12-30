import { HttpParams, httpResource, HttpResourceRef } from '@angular/common/http';
import { Service } from '@angular/core';
import { SpendDetailsResponse, SpendOptions, SpendSummary } from '../../models/spend';

@Service()
export class Spend {

  getOptions(): HttpResourceRef<SpendOptions | undefined> {
    return httpResource<SpendOptions>(() => '/api/options');
  }

  getSummary(filters: () => HttpParams | undefined): HttpResourceRef<SpendSummary | undefined> {
    return httpResource<SpendSummary>(() => {
      const params = filters();

      return params ? { url: '/api/spend/summary', params: params } : undefined;
    });
  } 

  getDetails(filters: () => HttpParams | undefined): HttpResourceRef<SpendDetailsResponse | undefined> {
    return httpResource<SpendDetailsResponse>(() => {
      const params = filters();

      return params ? { url: '/api/spend', params: params } : undefined;
    });
  }
}
