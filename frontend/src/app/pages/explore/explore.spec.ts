import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { Explore } from './explore';

const options = { clients: ['Aster Foods', 'Cobalt Bank'], from: '2023-01-01', to: '2023-12-31', channels: ['TV'] };

const summary = {
  spendTotals: { spend: 500, impressions: 0, cpm: null },
  spendMonths: [{ month: '2023-02', spend: 500, impressions: 0, cpm: null }],
  spendMonthChannels: [{ month: '2023-02', channel: 'TV', spend: 500, impressions: 0, cpm: null }]
};

const details = { rows: [], page: 0, size: 50, totalPages: 0, totalSize: 0 };

describe('Explore', () => {
  let http: HttpTestingController;
  let harness: RouterTestingHarness;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClientTesting(),
        provideRouter([{ path: 'explore', component: Explore }], withComponentInputBinding())
      ]
    });

    http = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();

    await harness.navigateByUrl('/explore?client=Aster Foods');
    http.expectOne('/api/options').flush(options);
  });

  function expectRequest(url: string) {
    return http.expectOne(request => request.url === url);
  }

  it('should cancel the old request when changing the client quickly', async () => {
    const first = expectRequest('/api/spend/summary');

    // Aster Foods has no answer yet, and the user already chooses Cobalt Bank
    await harness.navigateByUrl('/explore?client=Cobalt Bank');
    const second = expectRequest('/api/spend/summary');

    expect(first.cancelled).toBe(true);
    expect(second.request.params.get('client')).toBe('Cobalt Bank');
  });

  it('should only load the rows when clicking a month', async () => {
    expectRequest('/api/spend/summary').flush(summary);
    expectRequest('/api/spend').flush(details);
    await harness.fixture.whenStable();

    harness.routeNativeElement?.querySelector<HTMLButtonElement>('.chart-bars button')?.click();
    const rows = await vi.waitFor(() => expectRequest('/api/spend'));

    expect(rows.request.params.get('from')).toBe('2023-02-01');
    expect(rows.request.params.get('to')).toBe('2023-02-28');
    http.expectNone(request => request.url === '/api/spend/summary');
  });

  it('should show nothing when there is no CPM', async () => {
    expectRequest('/api/spend/summary').flush(summary);
    expectRequest('/api/spend').flush(details);
    await harness.fixture.whenStable();

    const cpm = harness.routeNativeElement?.querySelector('.total-container > div:last-child > p:last-child');

    expect(cpm?.textContent).toBe('');
  });
});
