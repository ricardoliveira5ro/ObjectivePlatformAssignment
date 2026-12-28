import { Component, DestroyRef, inject } from '@angular/core';
import { Import } from '../../services/import/import';
import { DatePipe } from '@angular/common';

@Component({
  imports: [DatePipe],
  selector: 'app-imports',
  styleUrl: './imports.css',
  templateUrl: './imports.html',
})
export class Imports {

  private readonly importService = inject(Import);
  readonly imports = this.importService.getLastImports();

  constructor() {
    const interval = setInterval(() => {
      if (this.autoReload())
        this.imports.reload()
    }, 1000);

    inject(DestroyRef).onDestroy(() => clearInterval(interval));
  }

  private autoReload(): boolean {
    if(!this.imports.hasValue())
      return true;

    return this.imports.value().some(imp => imp.status === 'RUNNING');
  }
}
