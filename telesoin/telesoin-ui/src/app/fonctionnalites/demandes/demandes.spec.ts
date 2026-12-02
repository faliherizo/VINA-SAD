import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { Router, provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { Demandes, VueDesDemandes } from './demandes';
import { ReceptionDeDemande } from './reception-de-demande';
import { Orientation } from './service-demandes';

@Component({ template: '' })
class Vide {}

/**
 * Page « Demandes de services » (US-574, maquette E02) : l'en-tête, la réception dans le flux, puis trois vues à leur
 * adresse, offertes selon les permissions; une demande reçue relit la file et rend le focus au bouton d'origine.
 */
describe('Page des demandes', () => {
  let fixture: ComponentFixture<Demandes>;
  let http: HttpTestingController;
  let permissions: Set<string>;
  let succes: jasmine.Spy;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  function orientation(identifiant: string, autres: Partial<Orientation> = {}): Orientation {
    return {
      identifiant,
      demande: 'd1',
      nomUsager: 'Arsenault, Gérard',
      emettrice: { identifiant: 'e1', libelle: 'SAD Nord' },
      typeDeDestinataire: 'EQUIPE',
      destinataire: { identifiant: 'e2', libelle: 'SAD Sud' },
      partenaire: null,
      motif: 'Secteur',
      statut: 'PROPOSEE',
      libelleStatut: 'Proposée',
      proposeePar: 'inf.roy',
      proposeeA: '2027-03-01T15:00:00Z',
      reponduePar: null,
      reponduA: null,
      motifDeReponse: null,
      peutRepondre: true,
      peutRetirer: false,
      commentaires: [],
      ...autres,
    };
  }

  /** Répond à tout ce qui attend : la file, ses compteurs, les listes des formulaires, les orientations. */
  function repondre(orientations: Orientation[] | 'panne' = []): TestRequest[] {
    const requetes = http.match(() => true);
    for (const requete of requetes) {
      const url = requete.request.url;
      if (url === urlApi('/api/demandes/orientations/a-repondre')) {
        if (orientations === 'panne') requete.flush({}, { status: 500, statusText: 'Panne' });
        else requete.flush(orientations);
      } else if (url === urlApi('/api/demandes')) {
        requete.flush({ elements: [], numeroPage: 0, taillePage: 25, total: 0 });
      } else if (url === urlApi('/api/demandes/compteurs')) {
        requete.flush({});
      } else {
        requete.flush([]);
      }
    }
    return requetes;
  }

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function creer(vue: VueDesDemandes, permises: string[]): void {
    permissions = new Set(permises);
    TestBed.configureTestingModule({
      imports: [Demandes],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([{ path: 'demandes', component: Vide }]),
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: (permission: string) => permissions.has(permission) } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    succes = spyOn(TestBed.inject(Notifications), 'succes');
    fixture = TestBed.createComponent(Demandes);
    fixture.componentRef.setInput('vue', vue);
    fixture.detectChanges();
  }

  const TOUTES = ['demandes.demandes.recevoir', 'demandes.listes-d-attente.consulter', 'demandes.orientations.gerer'];

  afterEach(() => http.verify());

  it('offre la réception et les trois vues, l’orientation comptée, la file affichée', async () => {
    creer('file', TOUTES);
    repondre([orientation('o1'), orientation('o2')]);
    await stabiliser();
    repondre();
    await stabiliser();

    expect(racine().querySelector('h1')!.textContent).toContain('Demandes de services');
    const vues = Array.from(racine().querySelectorAll<HTMLAnchorElement>('nav.vues a'));
    expect(vues.map((lien) => lien.textContent?.trim())).toEqual(['File de travail', "Listes d'attente", 'Orientations à traiter (2)']);
    expect(vues.map((lien) => lien.getAttribute('href'))).toEqual(['/demandes', '/demandes/listes-d-attente', '/demandes/orientations']);
    expect(racine().querySelector('ts-file-des-demandes')).not.toBeNull();
    expect(racine().querySelector('ts-reception-de-demande')).toBeNull();
  });

  it('ouvre la réception dans le flux, la referme, et rend le focus au bouton', async () => {
    creer('file', TOUTES);
    repondre();
    await stabiliser();
    repondre();
    const recevoir = racine().querySelector<HTMLButtonElement>('.ts-entete-page__actions button')!;

    recevoir.click();
    fixture.detectChanges();
    expect(recevoir.getAttribute('aria-expanded')).toBe('true');
    expect(racine().querySelector('#reception-demande ts-reception-de-demande')).not.toBeNull();
    repondre();
    await stabiliser();

    recevoir.click();
    fixture.detectChanges();
    await stabiliser();
    expect(racine().querySelector('ts-reception-de-demande')).toBeNull();
    expect(document.activeElement).toBe(recevoir);
  });

  it('une demande reçue est annoncée, et la file se relit depuis sa première page', async () => {
    creer('file', TOUTES);
    repondre();
    await stabiliser();
    repondre();
    racine().querySelector<HTMLButtonElement>('.ts-entete-page__actions button')!.click();
    fixture.detectChanges();
    repondre();
    await stabiliser();

    const reception = fixture.debugElement.query(By.directive(ReceptionDeDemande)).componentInstance as ReceptionDeDemande;
    reception.recue.emit('Arsenault, Gérard');
    await stabiliser();

    expect(succes).toHaveBeenCalledWith('Demande de Arsenault, Gérard reçue.');
    expect(racine().querySelector('p[role="status"]')!.textContent).toContain('Demande de Arsenault, Gérard reçue.');
    expect(racine().querySelector('ts-reception-de-demande')).toBeNull();
    expect(http.match((r) => r.url === urlApi('/api/demandes')).length).toBe(1);
    repondre();
  });

  it('reçue depuis une autre vue, ramène à la file', async () => {
    creer('orientations', TOUTES);
    repondre();
    await stabiliser();
    const navigation = spyOn(TestBed.inject(Router), 'navigateByUrl').and.resolveTo(true);
    racine().querySelector<HTMLButtonElement>('.ts-entete-page__actions button')!.click();
    fixture.detectChanges();
    repondre();
    await stabiliser();

    const reception = fixture.debugElement.query(By.directive(ReceptionDeDemande)).componentInstance as ReceptionDeDemande;
    reception.recue.emit('Arsenault, Gérard');
    await stabiliser();
    expect(navigation).toHaveBeenCalledWith('/demandes');
  });

  it('une réception fermée par le formulaire rend aussi le focus', async () => {
    creer('listes-d-attente', TOUTES);
    repondre();
    await stabiliser();
    expect(racine().querySelector('ts-listes-d-attente h1')).toBeNull();
    const recevoir = racine().querySelector<HTMLButtonElement>('.ts-entete-page__actions button')!;
    recevoir.click();
    fixture.detectChanges();
    repondre();
    await stabiliser();

    (fixture.debugElement.query(By.directive(ReceptionDeDemande)).componentInstance as ReceptionDeDemande).fermee.emit();
    await stabiliser();
    expect(racine().querySelector('ts-reception-de-demande')).toBeNull();
    expect(document.activeElement).toBe(recevoir);
  });

  it('vue « Orientations à traiter » : de qui, vers qui, le motif; le partenaire nommé; vide, le dit', async () => {
    creer('orientations', TOUTES);
    repondre([
      orientation('o1'),
      orientation('o2', { destinataire: null, partenaire: { identifiant: 'p1', nom: 'Coop de services' } }),
      orientation('o3', { destinataire: null, partenaire: null }),
    ]);
    await stabiliser();

    const lignes = racine().querySelectorAll('.liste > li');
    expect(lignes.length).toBe(3);
    expect(lignes[0].textContent).toContain('De SAD Nord vers SAD Sud');
    expect(lignes[0].textContent).toContain(': Secteur');
    expect(lignes[1].textContent).toContain('vers Coop de services');
    expect(lignes[2].textContent).toContain('vers Destinataire retiré');
    expect(lignes[0].querySelector('a')!.getAttribute('href')).toBe('/demandes/d1');
    expect(racine().querySelector('[aria-current="page"]')).toBeNull();
    TestBed.resetTestingModule();

    creer('orientations', TOUTES);
    repondre('panne');
    await stabiliser();
    expect(racine().textContent).toContain("Aucune orientation n'attend la réponse de vos équipes.");
  });

  it('sans permission, n’offre ni réception, ni listes, ni orientations, et ne les lit pas', async () => {
    creer('file', []);
    const lues = repondre();
    await stabiliser();
    repondre();
    expect(lues.map((r) => r.request.url)).not.toContain(urlApi('/api/demandes/orientations/a-repondre'));
    expect(racine().querySelector('.ts-entete-page__actions')).toBeNull();
    expect(racine().querySelectorAll('nav.vues a').length).toBe(1);
  });
});
