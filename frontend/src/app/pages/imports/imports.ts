import { Component, inject } from '@angular/core';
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
}
