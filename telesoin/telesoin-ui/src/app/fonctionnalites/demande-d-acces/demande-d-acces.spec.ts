import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';

import { LibellesDeLInterface } from '../../noyau/libelles';
import { DemandeDAcces, aujourdHui, champsFautifs } from './demande-d-acces';
import { LIBELLES_DEMANDE_D_ACCES } from './libelles-demande-d-acces';
import { EtablissementOuvert, ServiceDemandeDAcces } from './service-demande-d-acces';

/**
 * US-650 (ADR-0244) — le formulaire public « Demander l'accès au portail » : l'établissement choisi ou présélectionné,
 * les erreurs dites champ par champ, l'accord explicite décoché au départ, la confirmation toujours la même, le frein
 * et l'injoignable.
 */
describe('Demande d’accès au portail', () => {
  const L = LIBELLES_DEMANDE_D_ACCES;
  const DEUX: readonly EtablissementOuvert[] = [
    { code: 'SQ-CN', nom: 'CISSS de démonstration' },
    { code: 'SQ-NORD', nom: 'CISSS du Nord' },
  ];
  let fixture: ComponentFixture<DemandeDAcces>;
  let service: jasmine.SpyObj<ServiceDemandeDAcces>;
  let libelles: LibellesDeLInterface;

  async function monter(liste: Promise<readonly EtablissementOuvert[]>, parametres: Record<string, string> = {},
    donnees: Record<string, unknown> = {}) {
    service = jasmine.createSpyObj<ServiceDemandeDAcces>('ServiceDemandeDAcces', ['etablissements', 'deposer']);
    service.etablissements.and.returnValue(liste);
    TestBed.configureTestingModule({
      imports: [DemandeDAcces],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ServiceDemandeDAcces, useValue: service },
        { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: convertToParamMap(parametres), data: donnees } } },
      ],
    });
    libelles = TestBed.inject(LibellesDeLInterface);
    spyOn(libelles, 'chargerAvantConnexion').and.resolveTo();
    fixture = TestBed.createComponent(DemandeDAcces);
    fixture.detectChanges();
    await stabiliser();
  }

  async function stabiliser(): Promise<void> {
    await fixture.whenStable();
    await new Promise((resolu) => setTimeout(resolu, 0));
    fixture.detectChanges();
  }

  const racine = () => fixture.nativeElement as HTMLElement;
  const element = <T extends HTMLElement>(selecteur: string) => racine().querySelector<T>(selecteur)!;

  function saisir(selecteur: string, valeur: string): void {
    const champ = element<HTMLInputElement | HTMLSelectElement>(selecteur);
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    fixture.detectChanges();
  }

  function cocher(): void {
    const caseAccord = element<HTMLInputElement>('#demande-accord');
    caseAccord.checked = true;
    caseAccord.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  function remplir(): void {
    saisir('#demande-etablissement', 'SQ-NORD');
    saisir('#demande-prenom', '  Rita ');
    saisir('#demande-nom', 'Tremblay ');
    saisir('#demande-dateDeNaissance', '1948-05-31');
    saisir('#demande-courriel', ' rita@exemple.ca ');
    cocher();
  }

  async function envoyer(): Promise<void> {
    element<HTMLButtonElement>('button[type="submit"]').click();
    await stabiliser();
  }

  it('présente les établissements; aucun n’est choisi s’il y en a plusieurs; l’accord est décoché', async () => {
    await monter(Promise.resolve(DEUX));
    expect(libelles.chargerAvantConnexion).toHaveBeenCalled();
    expect(element('h1').textContent).toContain(L['ecran.connexion.demande-d-acces.titre']);
    const options = Array.from(racine().querySelectorAll('#demande-etablissement option')).map((o) => o.textContent);
    expect(options).toEqual([L['ecran.connexion.demande-d-acces.etablissement.choisir'], DEUX[0].nom, DEUX[1].nom]);
    expect(element<HTMLSelectElement>('#demande-etablissement').value).toBe('');
    expect(element<HTMLInputElement>('#demande-accord').checked).toBeFalse();
  });

  it('présélectionne l’établissement de l’adresse, ou l’unique établissement', async () => {
    await monter(Promise.resolve(DEUX), { etablissement: 'SQ-NORD' });
    expect(element<HTMLSelectElement>('#demande-etablissement').value).toBe('SQ-NORD');
    TestBed.resetTestingModule();
    await monter(Promise.resolve([DEUX[0]]));
    expect(element<HTMLSelectElement>('#demande-etablissement').value).toBe('SQ-CN');
  });

  it('dit quand la liste des établissements ne peut pas être lue', async () => {
    await monter(Promise.reject(new HttpErrorResponse({ status: 503 })));
    expect(racine().textContent).toContain(L['ecran.connexion.demande-d-acces.etablissements-indisponibles']);
  });

  it('vide, chaque champ dit quoi corriger, lié au champ, et le focus va au premier', async () => {
    await monter(Promise.resolve(DEUX));
    await envoyer();
    expect(service.deposer).not.toHaveBeenCalled();
    expect(element('[role="alert"]').textContent).toContain(L['ecran.connexion.demande-d-acces.erreurs']);
    for (const champ of ['etablissement', 'prenom', 'nom', 'dateDeNaissance', 'courriel', 'accord']) {
      expect(element(`#demande-${champ}`).getAttribute('aria-invalid')).withContext(champ).toBe('true');
      expect(element(`#demande-${champ}`).getAttribute('aria-describedby')).withContext(champ).toContain(`demande-${champ}-erreur`);
      expect(element(`#demande-${champ}-erreur`)).withContext(champ).not.toBeNull();
    }
    expect(element('#demande-courriel').getAttribute('aria-describedby')).toBe('demande-courriel-aide demande-courriel-erreur');
    expect(document.activeElement).toBe(element('#demande-etablissement'));
  });

  it('sans l’accord, seule la case est en défaut, et la demande ne part pas', async () => {
    await monter(Promise.resolve(DEUX));
    remplir();
    element<HTMLInputElement>('#demande-accord').checked = false;
    element('#demande-accord').dispatchEvent(new Event('change'));
    await envoyer();
    expect(service.deposer).not.toHaveBeenCalled();
    expect(element('#demande-accord-erreur').textContent).toContain(L['ecran.connexion.demande-d-acces.erreur.accord']);
    expect(element('#demande-prenom').getAttribute('aria-invalid')).toBeNull();
    expect(element('#demande-prenom').getAttribute('aria-describedby')).toBeNull();
  });

  it('complète, dépose la saisie nettoyée et montre la même confirmation, quel que soit le résultat', async () => {
    await monter(Promise.resolve(DEUX));
    service.deposer.and.resolveTo();
    remplir();
    await envoyer();
    expect(service.deposer).toHaveBeenCalledOnceWith({
      etablissement: 'SQ-NORD', prenom: 'Rita', nom: 'Tremblay', dateDeNaissance: '1948-05-31',
      courriel: 'rita@exemple.ca', accord: true, langue: 'fr-CA', siteWeb: '',
    });
    expect(element('[role="status"]').textContent).toContain(L['ecran.connexion.demande-d-acces.recue']);
    expect(element('h1').textContent).toContain(L['ecran.connexion.demande-d-acces.recue.titre']);
    expect(racine().querySelector('form')).toBeNull();
    expect(element('a').getAttribute('href')).toBe('/connexion');
  });

  it('US-645 : en « mot de passe oublié », mêmes champs et même dépôt; seuls le titre et les textes changent', async () => {
    await monter(Promise.resolve(DEUX), {}, { oubli: true });
    expect(element('h1').textContent).toContain(L['ecran.connexion.mot-de-passe-oublie.titre']);
    expect(racine().textContent).toContain(L['ecran.connexion.mot-de-passe-oublie.introduction']);
    service.deposer.and.resolveTo();
    remplir();
    await envoyer();
    expect(service.deposer).toHaveBeenCalledOnceWith({
      etablissement: 'SQ-NORD', prenom: 'Rita', nom: 'Tremblay', dateDeNaissance: '1948-05-31',
      courriel: 'rita@exemple.ca', accord: true, langue: 'fr-CA', siteWeb: '',
    });
    expect(element('[role="status"]').textContent).toContain(L['ecran.connexion.mot-de-passe-oublie.recue']);
    expect(racine().textContent).toContain(L['ecran.connexion.mot-de-passe-oublie.recue.aide']);
    expect(element('h1').textContent).toContain(L['ecran.connexion.demande-d-acces.recue.titre']);
  });

  it('transmet le champ piège tel que rempli, et la langue anglaise si elle est choisie', async () => {
    await monter(Promise.resolve(DEUX));
    service.deposer.and.resolveTo();
    (libelles as unknown as { choisie: { set(langue: string): void } }).choisie.set('en');
    remplir();
    saisir('#demande-site-web', 'http://robot.example');
    await envoyer();
    expect(service.deposer.calls.mostRecent().args[0]).toEqual(
      jasmine.objectContaining({ langue: 'en-CA', siteWeb: 'http://robot.example' }),
    );
  });

  for (const [status, cle] of [
    [400, 'ecran.connexion.demande-d-acces.refus-saisie'],
    [429, 'ecran.connexion.demande-d-acces.trop-d-essais'],
    [0, 'ecran.connexion.demande-d-acces.injoignable'],
  ] as const) {
    it(`un échec ${status} se dit sans rien révéler, et le formulaire reste rempli`, async () => {
      await monter(Promise.resolve(DEUX));
      service.deposer.and.rejectWith(new HttpErrorResponse({ status }));
      remplir();
      await envoyer();
      expect(element('[role="alert"]').textContent).toContain(L[cle]);
      expect(element<HTMLInputElement>('#demande-prenom').value).toBe('  Rita ');
      expect(element<HTMLButtonElement>('button[type="submit"]').disabled).toBeFalse();
    });
  }

  it('pendant l’envoi, le bouton se désactive et la vérification s’annonce poliment', async () => {
    await monter(Promise.resolve(DEUX));
    let terminer!: () => void;
    service.deposer.and.returnValue(new Promise<void>((resolu) => (terminer = resolu)));
    remplir();
    element<HTMLButtonElement>('button[type="submit"]').click();
    fixture.detectChanges();
    expect(element<HTMLButtonElement>('button[type="submit"]').disabled).toBeTrue();
    expect(element('[role="status"]').textContent).toContain(L['ecran.connexion.demande-d-acces.verification']);
    terminer();
    await stabiliser();
  });

  describe('règles de la saisie', () => {
    const valides = {
      etablissement: 'SQ-CN', prenom: 'Rita', nom: 'Tremblay', dateDeNaissance: '1948-05-31',
      courriel: 'rita@exemple.ca', accord: true,
    };

    it('une saisie complète n’a aucun défaut', () => {
      expect(champsFautifs(valides, '2026-12-12')).toEqual([]);
    });

    it('la naissance doit précéder aujourd’hui; le courriel, être complet; les noms, non blancs', () => {
      expect(champsFautifs({ ...valides, dateDeNaissance: '2026-12-12' }, '2026-12-12')).toEqual(['dateDeNaissance']);
      expect(champsFautifs({ ...valides, courriel: 'rita@exemple' }, '2026-12-12')).toEqual(['courriel']);
      expect(champsFautifs({ ...valides, prenom: '  ', nom: ' ' }, '2026-12-12')).toEqual(['prenom', 'nom']);
    });

    it('aujourd’hui s’écrit AAAA-MM-JJ au fuseau du navigateur', () => {
      expect(aujourdHui(new Date(2026, 0, 5))).toBe('2026-01-05');
      expect(aujourdHui()).toMatch(/^\d{4}-\d{2}-\d{2}$/);
    });
  });
});
