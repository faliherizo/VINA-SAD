import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { Session } from '../../noyau/session';
import { SecondFacteurRequis } from './second-facteur-requis';
import { ServiceSecondFacteur } from './service-second-facteur';

/** Second facteur imposé (devis 18.5) : l'écran explique, puis relit la session avant de continuer. */
describe('Second facteur requis', () => {
  it('explique l’obligation, et continue vers l’accueil après avoir relu la session', async () => {
    TestBed.configureTestingModule({
      imports: [SecondFacteurRequis],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    spyOn(TestBed.inject(ServiceSecondFacteur), 'charger').and.resolveTo();
    const reprise = spyOn(TestBed.inject(Session), 'reprendreDepuisLeServeur').and.resolveTo(true);
    const navigation = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    const fixture = TestBed.createComponent(SecondFacteurRequis);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('obligatoire');
    await (fixture.componentInstance as unknown as { continuer(): Promise<void> }).continuer();
    expect(reprise).toHaveBeenCalled();
    expect(navigation).toHaveBeenCalledWith(['/accueil']);
  });
});
