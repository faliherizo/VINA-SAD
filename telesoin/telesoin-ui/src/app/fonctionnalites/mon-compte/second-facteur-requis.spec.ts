import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { Session } from '../../noyau/session';
import { SecondFacteurRequis } from './second-facteur-requis';
import { EtatDuFacteur, ServiceSecondFacteur } from './service-second-facteur';

/**
 * Second facteur imposé (devis 18.5) et enrôlement guidé du partenaire externe (addenda no 3, Q16; US-624) : l'écran
 * explique et numérote les étapes; « Continuer » n'existe qu'une fois le facteur actif et les codes notés.
 */
describe('Second facteur requis', () => {
  const etat = signal<EtatDuFacteur | null>(null);
  const codes = signal<readonly string[] | null>(null);

  function demarrer(roles: readonly Role[]) {
    const service = TestBed.inject(ServiceSecondFacteur);
    spyOn(service, 'charger').and.resolveTo();
    Object.defineProperty(service, 'etat', { value: etat.asReadonly() });
    Object.defineProperty(service, 'codesDeSecours', { value: codes.asReadonly() });
    TestBed.inject(ContexteUtilisateur).definir({
      identifiant: 'eesad.julie',
      nomAffichage: 'Julie',
      etablissement: 'SQ-CN',
      nomEtablissement: 'Capitale-Nationale',
      roles,
    });
    const fixture = TestBed.createComponent(SecondFacteurRequis);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [SecondFacteurRequis],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    etat.set({ configure: false, actif: false, codesDeSecoursRestants: 0 });
    codes.set(null);
  });

  it('au partenaire, dit l’obligation dans ses mots, numérote les étapes et ne laisse pas passer', () => {
    const fixture = demarrer(['ROLE_TS_PARTENAIRE']);
    const page = fixture.nativeElement as HTMLElement;

    expect(page.textContent).toContain('Votre compte de partenaire');
    expect(page.querySelectorAll('ol li').length).toBe(4);
    expect(page.querySelector('ol')?.closest('section')?.getAttribute('aria-labelledby')).toBe('titre-etapes');
    expect(page.querySelector('.continuer')).toBeNull();
    expect(page.querySelector('[role="note"]')?.textContent).toContain('une fois le second facteur actif');
  });

  it('au compte privilégié, garde l’explication des droits étendus', () => {
    const page = demarrer(['ROLE_TS_ADMINISTRATION']).nativeElement as HTMLElement;

    expect(page.textContent).toContain('droits étendus');
    expect(page.textContent).not.toContain('Votre compte de partenaire');
  });

  it('actif mais codes de secours non notés : pas encore de passage', () => {
    etat.set({ configure: true, actif: true, codesDeSecoursRestants: 10 });
    codes.set(['AAAA-1111']);
    const page = demarrer(['ROLE_TS_PARTENAIRE']).nativeElement as HTMLElement;

    expect(page.querySelector('.continuer')).toBeNull();
  });

  it('actif et codes notés : continue vers l’accueil après avoir relu la session; le retrait n’est pas offert', async () => {
    etat.set({ configure: true, actif: true, codesDeSecoursRestants: 10 });
    const reprise = spyOn(TestBed.inject(Session), 'reprendreDepuisLeServeur').and.resolveTo(true);
    const navigation = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    const page = demarrer(['ROLE_TS_PARTENAIRE']).nativeElement as HTMLElement;

    const continuer = page.querySelector('.continuer') as HTMLButtonElement;
    expect(continuer.textContent).toContain('Continuer');
    expect(page.textContent).not.toContain('Retirer le second facteur');
    continuer.click();
    await Promise.resolve();
    await Promise.resolve();

    expect(reprise).toHaveBeenCalled();
    expect(navigation).toHaveBeenCalledWith(['/accueil']);
  });
});
