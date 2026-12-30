import { Component, computed, effect, inject, input } from '@angular/core';
import { Router } from '@angular/router';
import { Spend } from '../../services/spend/spend';
import { HttpParams } from '@angular/common/http';
import { DatePipe, DecimalPipe } from '@angular/common';
import { monthToDates } from './month-to-dates';

interface FilterChanges {
  client?: string;
  from?: string | null;
  to?: string | null;
  channel?: string[];
}

@Component({
  imports: [DatePipe, DecimalPipe],
  selector: 'app-explore',
  styleUrl: './explore.css',
  templateUrl: './explore.html',
})
export class Explore {

  private readonly router = inject(Router);
  private readonly spend = inject(Spend);

  readonly options = this.spend.getOptions();

  readonly client = input<string>();
  readonly channel = input<string | string[]>();
  readonly from = input<string>();
  readonly to = input<string>();
  readonly month = input<string>();
  readonly page = input<string>();

  readonly channels = computed(() => [this.channel() ?? []].flat());
  readonly pageNumber = computed(() => /^[1-9]\d*$/.test(this.page() ?? '') ? 
    Number(this.page() ?? '') : 1
  );
  readonly areDatesValid = computed(() => {
    const from = this.from();
    const to = this.to();
    return !from || !to || from <= to;
  });

  private readonly filters = computed(() => {
    const client = this.client();

    if (!client || !this.areDatesValid())
      return undefined;

    return new HttpParams({
      fromObject: {
        client: client,
        from: this.from() ?? '',
        to: this.to() ?? '',
        channel: this.channels()
      }
    });
  }, { equal: (a, b) => a?.toString() === b?.toString() });

  readonly summary = this.spend.getSummary(this.filters);

  readonly maxSpend = computed(() => {
    return Math.max(...(this.summary.value()?.spendMonths ?? []).map(m => m.spend));
  });

  private readonly detailsFilters = computed(() => {
    const filters = this.filters();
    const month = this.month();

    if (!filters || !month)
      return filters;

    const dates = monthToDates(month, this.from(), this.to());

    return filters.set('from', dates.from).set('to', dates.to);
  });

  // Page start at 1 in frontend, but at 0 in the backend
  readonly details = this.spend.getDetails(() =>
    this.detailsFilters()?.set('page', this.pageNumber() - 1).set('size', 50)
  );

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
    if (dateInput.validity.valid)
      this.updateFilters({ [name]: dateInput.value || null });
  }

  onDateBlur(name: 'from' | 'to', dateInput: HTMLInputElement): void {
    if (!dateInput.validity.valid)
      dateInput.value = this[name]() ?? '';
  }

  selectMonth(month: string | null): void {
    this.router.navigate([], {
      queryParams: { month, page: null },
      queryParamsHandling: 'merge'
    });
  }

  onPageChange(pageInput: HTMLInputElement): void {
    if (pageInput.validity.valid)
      this.goToPage(Number(pageInput.value));
    else
      pageInput.value = String(this.pageNumber());
  }

  goToPage(page: number): void {
    this.router.navigate([], {
      queryParams: { page },
      queryParamsHandling: 'merge'
    });
  }

  private updateFilters(changes: FilterChanges, replaceUrl = false): void {
    this.router.navigate([], {
      queryParams: { ...changes, month: null, page: null },
      queryParamsHandling: 'merge',
      replaceUrl
    });
  }
}
