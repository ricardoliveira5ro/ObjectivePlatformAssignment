import { Component, DestroyRef, inject, signal } from '@angular/core';
import { Import } from '../../services/import/import';
import { DatePipe } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Auth } from '../../services/auth/auth';

@Component({
  imports: [DatePipe],
  selector: 'app-imports',
  styleUrl: './imports.css',
  templateUrl: './imports.html',
})
export class Imports {

  private readonly importService = inject(Import);
  private readonly authService = inject(Auth);
  private http = inject(HttpClient);

  readonly imports = this.importService.getLastImports();
  readonly user = this.authService.user();

  readonly isImporting = signal(false);
  readonly message = signal('');

  file: File | null = null;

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

  onChange(event: any): void {
    this.file = event.target.files[0];
  }

  async startImport(fileInput: HTMLInputElement): Promise<void> {
    if (this.isImporting() || !this.file)
      return;

    const formData = new FormData();
    formData.append('file', this.file, this.file.name);

    this.isImporting.set(true);
    this.message.set('');

    try {
      await firstValueFrom(this.http.post('/api/imports', formData));

      this.imports.reload();
      this.file = null;
      fileInput.value = '';

    } catch (error) {
      const errorMessage = error instanceof HttpErrorResponse 
              && error.status.toString().startsWith('4') ?
              'Invalid File' : 'Internal Server Error';

      this.message.set(errorMessage);
    } finally {
      this.isImporting.set(false);
    }
  }

}
