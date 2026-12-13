import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { Notifications } from '../../noyau/notifications';
import { Page } from '../../partage/modeles-pagination';
import { DemandesDAccesAuPortail } from './demandes-d-acces-au-portail';
import { LIBELLES_DEMANDES_D_ACCES_AU_PORTAIL as L } from './libelles-demandes-d-acces-au-portail';
import { DemandeEnAttente, ServiceDemandesDAccesAuPortail } from './service-demandes-d-acces-au-portail';

/**
 * US-650 (ADR-0244) — la file des demandes d'accès : vide, lue, paginée; rapprocher une demande d'une fiche par
 * autocomplétion puis l'accepter; la rejeter avec un motif obligatoire; un refus du serveur laisse le geste ouvert.
 */
describe('Demandes d’accès au portail', () => {
  const RITA: DemandeEnAttente = {
    identifiant: 'd-rita', prenom: 'Rita', nom: 'Tremblay', dateDeNaissance: '1948-05-31',
    courriel: 'rita@exemple.ca', recueA: '2026-12-12T15:00:00Z', echeance: '2027-01-11T15:00:00Z', etat: 'EN_ATTENTE',
  };
  const page = (elements: readonly DemandeEnAttente[], total = elements.length, numeroPage = 0): Page<DemandeEnAttente> =>
    ({ elements, numeroPage, taillePage: 10, total });
  let fixture: ComponentFixture<DemandesDAccesAuPortail>;
  let service: jasmine.SpyObj<ServiceDemandesDAccesAuPortail>;
  let succes: jasmine.Spy;

  async function monter(premiere: Promise<Page<DemandeEnAttente>>): Promise<void> {
    service = jasmine.createSpyObj<ServiceDemandesDAccesAuPortail>('Service', ['file', 'fiches', 'accepter', 'rejeter']);
    service.file.and.returnValue(premiere);
    TestBed.configureTestingModule({
      imports: [DemandesDAccesAuPortail],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: ServiceDemandesDAccesAuPortail, useValue: service }],
    });
    succes = spyOn(TestBed.inject(Notifications), 'succes');
    fixture = TestBed.createComponent(DemandesDAccesAuPortail);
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
  const bouton = (texte: string) =>
    [...racine().querySelectorAll<HTMLButtonElement>('button')].find((candidat) => candidat.textContent!.trim() === texte)!;

  async function cliquer(texte: string): Promise<void> {
    bouton(texte).click();
    await stabiliser();
  }

  async function choisirLaFiche(): Promise<void> {
    service.fiches.and.resolveTo([{ identifiant: 'u-rita', nomAffichage: 'Rita Tremblay', namFormate: 'TREM 4805 3112', dateDeNaissance: '1948-05-31' }]);
    const champ = element<HTMLInputElement>('#rapprochement-fiche');
    champ.value = 'Trem';
    champ.dispatchEvent(new Event('input'));
    await new Promise((resolu) => setTimeout(resolu, 300));
    await stabiliser();
    element<HTMLElement>('[role="option"]').click();
    await stabiliser();
  }

  it('vide, le dit', async () => {
    await monter(Promise.resolve(page([])));
    expect(racine().textContent).toContain(L['ecran.demandes-d-acces.vide']);
    expect(element('table')).toBeNull();
  });

  it('dit quand la file ne peut pas être lue', async () => {
    await monter(Promise.reject(new HttpErrorResponse({ status: 403 })));
    expect(racine().textContent).toContain(L['ecran.demandes-d-acces.indisponible']);
  });

  it('montre ce que le demandeur a saisi, et des gestes nommés par la personne', async () => {
    await monter(Promise.resolve(page([RITA])));
    expect(element('h1').textContent).toContain(L['ecran.demandes-d-acces.titre']);
    expect(element('tbody th').textContent).toContain('Rita Tremblay');
    expect(element('tbody').textContent).toContain('rita@exemple.ca');
    expect(bouton(L['ecran.demandes-d-acces.accepter']).getAttribute('aria-label')).toBe(
      'Rapprocher et accepter la demande de Rita Tremblay');
  });

  it('pagine la file au serveur', async () => {
    await monter(Promise.resolve(page([RITA], 12)));
    service.file.and.resolveTo(page([{ ...RITA, identifiant: 'd-2', prenom: 'Léo' }], 12, 1));
    await cliquer('2');
    expect(service.file).toHaveBeenCalledWith(1);
    expect(element('tbody th').textContent).toContain('Léo Tremblay');
  });

  it('rapproche une fiche par autocomplétion, accepte, annonce et relit la file', async () => {
    await monter(Promise.resolve(page([RITA])));
    await cliquer(L['ecran.demandes-d-acces.accepter']);
    expect(element('#titre-rapprochement').textContent).toContain('Accepter la demande de Rita Tremblay');
    expect(document.activeElement).toBe(element('#titre-rapprochement'));
    expect(bouton(L['ecran.demandes-d-acces.confirmer']).disabled).toBeTrue();

    await choisirLaFiche();
    expect(service.fiches).toHaveBeenCalledWith('Trem');
    service.accepter.and.resolveTo();
    service.file.and.resolveTo(page([]));
    await cliquer(L['ecran.demandes-d-acces.confirmer']);

    expect(service.accepter).toHaveBeenCalledOnceWith('d-rita', 'u-rita');
    expect(succes).toHaveBeenCalledWith(L['ecran.demandes-d-acces.acceptee'], jasmine.stringContaining('Rita Tremblay'));
    expect(element('#titre-rapprochement')).toBeNull();
    expect(racine().textContent).toContain(L['ecran.demandes-d-acces.vide']);
  });

  it('un refus du serveur laisse le rapprochement ouvert; « Annuler » le referme et rend le focus', async () => {
    await monter(Promise.resolve(page([RITA])));
    const origine = bouton(L['ecran.demandes-d-acces.accepter']);
    await cliquer(L['ecran.demandes-d-acces.accepter']);
    await choisirLaFiche();
    service.accepter.and.rejectWith(new HttpErrorResponse({ status: 422 }));
    await cliquer(L['ecran.demandes-d-acces.confirmer']);
    expect(element('#titre-rapprochement')).not.toBeNull();
    expect(succes).not.toHaveBeenCalled();

    await cliquer(L['ecran.demandes-d-acces.annuler']);
    expect(element('#titre-rapprochement')).toBeNull();
    expect(document.activeElement).toBe(origine);
  });

  it('rejette avec un motif obligatoire, puis annonce et relit', async () => {
    await monter(Promise.resolve(page([RITA])));
    await cliquer(L['ecran.demandes-d-acces.rejeter']);
    await cliquer(L['ecran.demandes-d-acces.confirmer-le-rejet']);
    expect(service.rejeter).not.toHaveBeenCalled();

    const motif = element<HTMLTextAreaElement>('textarea');
    motif.value = 'Identité non confirmée au téléphone';
    motif.dispatchEvent(new Event('input'));
    service.rejeter.and.resolveTo();
    service.file.and.resolveTo(page([]));
    await cliquer(L['ecran.demandes-d-acces.confirmer-le-rejet']);
    expect(service.rejeter).toHaveBeenCalledOnceWith('d-rita', 'Identité non confirmée au téléphone');
    expect(succes).toHaveBeenCalledWith(L['ecran.demandes-d-acces.rejetee'], jasmine.stringContaining('Rita Tremblay'));
  });

  it('le rejet se referme comme il s’est ouvert', async () => {
    await monter(Promise.resolve(page([RITA])));
    await cliquer(L['ecran.demandes-d-acces.rejeter']);
    expect(element('textarea')).not.toBeNull();
    await cliquer(L['ecran.demandes-d-acces.rejeter']);
    expect(element('textarea')).toBeNull();
    await cliquer(L['ecran.demandes-d-acces.rejeter']);
    await cliquer(L['ecran.demandes-d-acces.garder']);
    expect(element('textarea')).toBeNull();
  });
});
