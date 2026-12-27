import { httpResource, HttpResourceRef } from '@angular/common/http';
import { Service } from '@angular/core';
import { SpendImport } from '../../models/spend-import';

@Service()
export class Import {

  getLastImports(): HttpResourceRef<SpendImport[] | undefined> {
    return httpResource<SpendImport[]>(() => '/api/imports');
  }
}
