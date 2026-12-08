import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { EchangeAvecUnPartenaire, HistoriqueDesEchanges, HistoriqueDesEchangesLu } from './historique-des-echanges';

/** Addenda 2, Q21 (US-599) : une seule chronologie des échanges avec les partenaires, par demande. */
describe('Historique des échanges avec les partenaires', () => {
  let fixture: ComponentFixture<HistoriqueDesEchanges>;
  let http: HttpTestingController;
  const deLaDemande = urlApi('/api/mandats-partenaires/demandes/d-1/historique');
  const auPortail = urlApi('/api/portail-partenaire/orientations/o-1/historique');
  const propose: EchangeAvecUnPartenaire = { le: '2027-03-10T15:00:00Z', nature: 'ORIENTATION_PROPOSEE',
    cote: 'ETABLISSEMENT', auteur: 'inf.gagnon', personne: 'Gagnon, Isabelle', organisation: 'Soutien à domicile Nord',
    mandat: null, contenu: 'Aide au bain' };
  const accepte: EchangeAvecUnPartenaire = { le: '2027-03-10T16:00:00Z', nature: 'ORIENTATION_ACCEPTEE',
    cote: 'PARTENAIRE', auteur: 'eesad.julie', personne: 'eesad.julie', organisation: 'EÉSAD de la Côte',
    mandat: null, contenu: null };
  const vue = (changements: Partial<HistoriqueDesEchangesLu> = {}): HistoriqueDesEchangesLu => ({
    demande: 'd-1', contenuRetenu: false, echanges: [propose, accepte], ...changements,
  });

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function creer(entrees: Record<string, unknown>): void {
    TestBed.configureTestingModule({ imports: [HistoriqueDesEchanges],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(HistoriqueDesEchanges);
    Object.entries(entrees).forEach(([nom, valeur]) => fixture.componentRef.setInput(nom, valeur));
    fixture.detectChanges();
  }

  afterEach(() => http.verify());

  it('depuis la demande : une carte, chaque échange daté, son côté en mots, qui et quoi', async () => {
    creer({ demande: 'd-1' });
    http.expectOne(deLaDemande).flush(vue());
    await stabiliser();

    const titre = racine().querySelector('section.ts-carte h2')!;
    expect(titre.textContent).toContain('Échanges avec les partenaires');
    expect(racine().querySelector('section')!.getAttribute('aria-labelledby')).toBe(titre.id);
    const lignes = racine().querySelectorAll('ol.chronologie > li');
    expect(lignes.length).toBe(2);
    expect(lignes[0].textContent).toContain('Établissement');
    expect(lignes[0].textContent).toContain('Orientation proposée');
    expect(lignes[0].textContent).toContain('Gagnon, Isabelle · Soutien à domicile Nord');
    expect(lignes[0].textContent).toContain('Aide au bain');
    expect(lignes[0].querySelector('time')!.getAttribute('datetime')).toBe('2027-03-10T15:00:00Z');
    expect(lignes[1].textContent).toContain('Partenaire');
    expect(lignes[1].textContent).toContain('Orientation acceptée, mandat confié');
    expect(lignes[1].classList).toContain('echange--partenaire');
    expect(lignes[1].querySelector('.contenu')).toBeNull();
    expect(racine().querySelector('[role="note"]')).toBeNull();
  });

  it('au portail : une section de niveau 3, lue par l’orientation reçue', async () => {
    creer({ orientation: 'o-1', demande: 'd-1', niveauDeTitre: 3 });
    http.expectOne(auPortail).flush(vue({ echanges: [propose] }));
    await stabiliser();

    expect(racine().querySelector('h2')).toBeNull();
    expect(racine().querySelector('h3')!.id).toBe('titre-echanges-o-1');
    expect(racine().querySelector('section')!.classList).not.toContain('ts-carte');
    expect(racine().querySelectorAll('ol.chronologie > li').length).toBe(1);
  });

  it('sans consentement, une note le dit; sans échange, une phrase le dit', async () => {
    creer({ demande: 'd-1' });
    http.expectOne(deLaDemande).flush(vue({ contenuRetenu: true, echanges: [] }));
    await stabiliser();

    expect(racine().querySelector('[role="note"]')!.textContent).toContain('son contenu est caché');
    expect(racine().textContent).toContain('Aucun échange avec un partenaire sur cette demande.');
    expect(racine().querySelector('ol')).toBeNull();
  });

  it('sans droit ou hors de portée, rien ne s’affiche; sans demande ni orientation, rien n’est demandé', async () => {
    creer({ demande: 'd-1' });
    http.expectOne(deLaDemande).flush({ message: 'Interdit' }, { status: 403, statusText: 'Forbidden' });
    await stabiliser();
    expect(racine().querySelector('section')).toBeNull();

    fixture.componentRef.setInput('demande', null);
    fixture.detectChanges();
    await stabiliser();
    http.expectNone(deLaDemande);
    expect(racine().querySelector('section')).toBeNull();
  });
});
