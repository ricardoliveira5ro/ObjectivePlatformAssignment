import { httpResource, HttpResourceRef } from '@angular/common/http';
import { Service } from '@angular/core';
import { SpendOptions } from '../../models/spend';

@Service()
export class Explore {

  getOptions(): HttpResourceRef<SpendOptions | undefined> {
    return httpResource<SpendOptions>(() => '/api/options');
  }
}
