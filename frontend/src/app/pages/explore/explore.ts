import { Component, computed, effect, inject, input } from '@angular/core';
import { Router } from '@angular/router';
import { Explore as ExploreService } from '../../services/explore/explore';

interface FilterChanges {
  client?: string;
  from?: string | null;
  to?: string | null;
  channel?: string[];
}

@Component({
  imports: [],
  selector: 'app-explore',
  styleUrl: './explore.css',
  templateUrl: './explore.html',
})
export class Explore {

  private readonly router = inject(Router);

  readonly options = inject(ExploreService).getOptions();
  readonly client = input<string>();
  readonly channel = input<string | string[]>();
  readonly from = input<string>();
  readonly to = input<string>();
  readonly month = input<string>();
  readonly page = input<string>();

  readonly channels = computed(() => [this.channel() ?? []].flat());
  readonly pageNumber = computed(() => /^\d+$/.test(this.page() ?? '') ? 
    Number(this.page() ?? '') : 0
  );
  readonly areDatesValid = computed(() => {
    const from = this.from();
    const to = this.to();
    return !from || !to || from <= to;
  });

  constructor() {
    effect(() => {
      if (this.client() || !this.options.hasValue())
        return;

      const [firstClient] = this.options.value().clients;

      if (firstClient)
        this.updateFilters({ client: firstClient }, true);
    });
  }

  onClientChange(client: string): void {
    this.updateFilters({ client });
  }

  toggleChannel(channel: string): void {
    const channels = this.channels();

    this.updateFilters({
      channel: channels.includes(channel)
        ? channels.filter(c => c !== channel)
        : [...channels, channel]
    });
  }

  onDateChange(name: 'from' | 'to', dateInput: HTMLInputElement): void {
    if (!this.isUnfinished(dateInput))
      this.updateFilters({ [name]: dateInput.value || null });
  }

  onDateBlur(name: 'from' | 'to', dateInput: HTMLInputElement): void {
    const currentDate = this[name]() ?? '';

    if (this.isUnfinished(dateInput))
      dateInput.value = currentDate;
    else if (dateInput.value !== currentDate)
      this.onDateChange(name, dateInput);
  }

  private isUnfinished(dateInput: HTMLInputElement): boolean {
    return dateInput.validity.badInput || dateInput.value.startsWith('0');
  }

  private updateFilters(changes: FilterChanges, replaceUrl = false): void {
    this.router.navigate([], {
      queryParams: { ...changes, month: null, page: null },
      queryParamsHandling: 'merge',
      replaceUrl
    });
  }
}
