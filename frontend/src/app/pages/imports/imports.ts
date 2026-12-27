import { Component, inject } from '@angular/core';
import { Import } from '../../services/import/import';

@Component({
  imports: [],
  selector: 'app-imports',
  styleUrl: './imports.css',
  templateUrl: './imports.html',
})
export class Imports {

  private readonly importService = inject(Import);
  readonly imports = this.importService.getLastImports();
}
