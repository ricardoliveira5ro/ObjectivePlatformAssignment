import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Auth } from '../../services/auth/auth';
import { Imports } from './imports';

describe('Imports', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClientTesting()] });

    http = TestBed.inject(HttpTestingController);
  });

  function openPage(isAdmin: boolean) {
    TestBed.inject(Auth).user.set({ username: 'test', isAdmin });

    const fixture = TestBed.createComponent(Imports);
    fixture.detectChanges();

    return fixture;
  }

  it('should only show the upload to an admin', () => {
    expect(openPage(true).nativeElement.querySelector('.upload-container')).not.toBeNull();
    expect(openPage(false).nativeElement.querySelector('.upload-container')).toBeNull();
  });

  it('should only upload once when clicking twice', () => {
    const fixture = openPage(true);
    const fileInput: HTMLInputElement = fixture.nativeElement.querySelector('input[type="file"]');
    const button: HTMLButtonElement = fixture.nativeElement.querySelector('.upload-container button');

    // Choose a file
    Object.defineProperty(fileInput, 'files', { value: [new File(['test'], 'spend.csv')] });
    fileInput.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    button.click();
    button.click();

    // Fails if there are two uploads
    http.expectOne({ method: 'POST', url: '/api/imports' });
  });
});
