import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { authInterceptor } from './auth-interceptor';

describe('authInterceptor', () => {
  let httpClient: HttpClient;
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.setItem('authHeader', 'Basic test');

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting()
      ]
    });

    httpClient = TestBed.inject(HttpClient);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => sessionStorage.clear());

  it('should add the login to the request', () => {
    httpClient.get('/api/options').subscribe();

    const options = http.expectOne('/api/options');

    expect(options.request.headers.get('Authorization')).toBe('Basic test');
  });

  it('should log out and go to the login page on a 401', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    httpClient.get('/api/options').subscribe({ error: () => {} });
    http.expectOne('/api/options').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(sessionStorage.getItem('authHeader')).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });
});
