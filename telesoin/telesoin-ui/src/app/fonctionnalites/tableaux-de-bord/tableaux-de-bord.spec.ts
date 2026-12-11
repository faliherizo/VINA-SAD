import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { CatalogueAnalytique } from '../rapports/service-constructeur-de-rapports';
import { LIBELLES_DES_AGREGATS, LIBELLES_DES_GRANULARITES, LIBELLES_DES_TYPES, TableauEnregistre, graphiqueComplet } from './service-tableaux-de-bord';
import { TableauxDeBord } from './tableaux-de-bord';

/** Tableaux de bord graphiques (critère 11.3, ADR-0139). */
describe('Tableaux de bord analytiques', () => {
  let fixture: ComponentFixture<TableauxDeBord>;
  let http: HttpTestingController;
  let partage = true;
  const CATALOGUE: CatalogueAnalytique = {
    vues: [{
      nom: 'demandes', description: 'Demandes de services',
      colonnes: [
        { nom: 'etat', nature: 'TEXTE', description: 'État', comparaisons: ['CONTIENT', 'EGAL'] },
        { nom: 'heures', nature: 'NOMBRE', description: 'Délai', comparaisons: ['AU_MOINS', 'AU_PLUS', 'EGAL'] },
        { nom: 'recue_a', nature: 'INSTANT', description: 'Reçue', comparaisons: ['AU_MOINS', 'AU_PLUS', 'EGAL'] },
      ],
    }, {
      nom: 'textes', description: 'Sans nombre',
      colonnes: [{ nom: 'etat', nature: 'TEXTE', description: 'État', comparaisons: ['EGAL'] }],
    }],
  };
  const PAR_ETAT = {
    vue: 'demandes', type: 'BARRES' as const, mesure: { agregat: 'COMPTE' as const, colonne: null },
    regroupement: { colonne: 'etat', granularite: 'VALEUR' as const }, filtres: [],
  };
  const ENREGISTRE: TableauEnregistre = {
    identifiant: 't-1', nom: 'Suivi', partage: 'ETABLISSEMENT', mien: true, modifieA: '2026-11-26T14:00:00Z',
    tuiles: [{ titre: 'Par état', graphique: PAR_ETAT }],
  };
  const GRAPHIQUE = { type: 'BARRES', points: [{ etiquette: 'RECUE', vide: false, valeur: 2, autres: false }], tronque: false };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const element = <T extends HTMLElement>(selecteur: string): T => racine().querySelector<T>(selecteur)!;
  const bouton = (texte: string): HTMLButtonElement =>
    [...racine().querySelectorAll<HTMLButtonElement>('button')].find((b) => b.textContent!.trim().startsWith(texte))!;

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 4; tour++) {
      await new Promise((resolution) => setTimeout(resolution, 0));
      fixture.detectChanges();
    }
  }

  function choisir(selecteur: string, valeur: string): void {
    const liste = element<HTMLSelectElement>(selecteur);
    liste.value = valeur;
    liste.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  function saisir(selecteur: string, valeur: string): void {
    const champ = element<HTMLInputElement>(selecteur);
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function type(valeur: string): void {
    const radio = racine().querySelector<HTMLInputElement>(`input[type="radio"][value="${valeur}"]`)!;
    radio.checked = true;
    radio.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  async function ouvrir(tableaux: TableauEnregistre[] = []): Promise<void> {
    http.expectOne(urlApi('/api/rapports/analytique/catalogue')).flush(CATALOGUE);
    await stabiliser();
    http.expectOne(urlApi('/api/rapports/analytique/tableaux-de-bord')).flush(tableaux);
    await stabiliser();
  }

  async function repondre(corps: object, statut = 200): Promise<void> {
    const requete = http.expectOne(urlApi('/api/rapports/analytique/graphique'));
    if (statut === 200) {
      requete.flush(corps);
    } else {
      requete.flush(corps, { status: statut, statusText: 'Refus' });
    }
    await stabiliser();
  }

  beforeEach(() => {
    partage = true;
    TestBed.configureTestingModule({
      imports: [TableauxDeBord],
      providers: [provideHttpClient(), provideHttpClientTesting(),
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: () => partage } }],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(TableauxDeBord);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('compose une tuile en barres, l’aperçoit, l’ajoute au tableau et l’enregistre partagée', async () => {
    await ouvrir();
    expect(racine().textContent).toContain('Aucune tuile');
    expect(racine().textContent).toContain('Aucun tableau enregistré.');
    choisir('#tdb-vue', 'demandes');
    expect(racine().textContent).toContain('Demandes de services');
    expect(bouton('Afficher l’aperçu').disabled).toBeTrue();
    choisir('#tdb-regroupement', 'etat');
    expect(element('#tdb-granularite')).toBeNull();
    saisir('#tdb-titre', 'Par état');
    bouton('Afficher l’aperçu').click();
    fixture.detectChanges();
    expect(racine().textContent).toContain('Lecture en cours…');
    const apercu = http.expectOne(urlApi('/api/rapports/analytique/graphique'));
    expect(apercu.request.body).toEqual(PAR_ETAT);
    expect(apercu.request.context.get((await import('../../noyau/sans-annonce')).SANS_ANNONCE)).toBeTrue();
    apercu.flush(GRAPHIQUE);
    await stabiliser();
    expect(racine().textContent).toContain('Aperçu affiché.');
    expect(racine().querySelector('#titre-apercu')!.textContent).toContain('Par état');

    bouton('Ajouter au tableau').click();
    await repondre(GRAPHIQUE);
    expect(racine().querySelectorAll('.grille .tuile').length).toBe(1);
    expect(element<HTMLInputElement>('#tdb-titre').value).toBe('');

    saisir('#tdb-nom', 'Suivi');
    choisir('#tdb-partage', 'ETABLISSEMENT');
    bouton('Enregistrer comme nouveau tableau').click();
    const enregistrement = http.expectOne(urlApi('/api/rapports/analytique/tableaux-de-bord'));
    expect(enregistrement.request.method).toBe('POST');
    expect(enregistrement.request.body).toEqual({ nom: 'Suivi', tuiles: [{ titre: 'Par état', graphique: PAR_ETAT }],
      partage: 'ETABLISSEMENT' });
    enregistrement.flush(ENREGISTRE);
    await stabiliser();
    http.expectOne(urlApi('/api/rapports/analytique/tableaux-de-bord')).flush([ENREGISTRE]);
    await stabiliser();
    expect(racine().textContent).toContain('1 tuile(s)');
    expect(bouton('Mettre à jour « Suivi »')).toBeDefined();
    expect(element('#titre-tableau').textContent).toContain('Suivi');
  });

  it('critère 11.3 : une tuile se filtre comme un rapport; le filtre part au serveur et se lit sous son titre', async () => {
    await ouvrir();
    choisir('#tdb-vue', 'demandes');
    choisir('#tdb-regroupement', 'etat');
    saisir('#tdb-titre', 'Longues attentes');
    bouton('Ajouter un filtre').click();
    fixture.detectChanges();
    choisir('#tdb-filtre-colonne-0', 'heures');
    expect(element<HTMLInputElement>('#tdb-filtre-valeur-0').getAttribute('inputmode')).toBe('decimal');
    expect(bouton('Afficher l’aperçu').disabled).withContext('un filtre sans valeur n’est pas complet').toBeTrue();
    saisir('#tdb-filtre-valeur-0', '48');

    bouton('Ajouter au tableau').click();
    const lecture = http.expectOne(urlApi('/api/rapports/analytique/graphique'));
    expect(lecture.request.body.filtres).toEqual([{ colonne: 'heures', operateur: 'AU_MOINS', valeur: '48' }]);
    lecture.flush(GRAPHIQUE);
    await stabiliser();
    expect(racine().querySelector('.grille .tuile')!.textContent).toContain('Filtrée par : heures');
    expect(racine().querySelector('.grille .tuile')!.textContent).toContain('48');

    choisir('#tdb-vue', 'textes');
    expect(racine().querySelector('#tdb-filtre-colonne-0')).withContext('une autre vue vide les filtres').toBeNull();
  });

  it('une courbe mensuelle sur une colonne datée, une moyenne sur une colonne numérique', async () => {
    await ouvrir();
    choisir('#tdb-vue', 'demandes');
    type('LIGNES');
    const regroupables = [...element<HTMLSelectElement>('#tdb-regroupement').options].map((option) => option.value);
    expect(regroupables).toEqual(['', 'heures', 'recue_a']);
    expect(racine().textContent).toContain('axe ordonné');
    choisir('#tdb-regroupement', 'recue_a');
    expect(element<HTMLSelectElement>('#tdb-granularite').value).toBe('MOIS');
    choisir('#tdb-granularite', 'ANNEE');
    choisir('#tdb-agregat', 'MOYENNE');
    expect(bouton('Afficher l’aperçu').disabled).toBeTrue();
    choisir('#tdb-colonne-mesuree', 'heures');
    bouton('Afficher l’aperçu').click();
    const requete = http.expectOne(urlApi('/api/rapports/analytique/graphique'));
    expect(requete.request.body).toEqual({ vue: 'demandes', type: 'LIGNES', mesure: { agregat: 'MOYENNE', colonne: 'heures' },
      regroupement: { colonne: 'recue_a', granularite: 'ANNEE' }, filtres: [] });
    requete.flush({ type: 'LIGNES', points: [], tronque: false });
    await stabiliser();
    expect(racine().querySelector('#titre-apercu')!.textContent).toContain('Lignes');
    choisir('#tdb-agregat', 'COMPTE');
    expect(element('#tdb-colonne-mesuree')).toBeNull();
    type('BARRES');
    expect(element<HTMLSelectElement>('#tdb-regroupement').value).toBe('recue_a');
    type('LIGNES');
    choisir('#tdb-regroupement', 'heures');
    type('ANNEAU');
    expect(element<HTMLSelectElement>('#tdb-regroupement').value).toBe('heures');
  });

  it('un anneau ne propose que le compte et la somme; un indicateur ne regroupe pas', async () => {
    await ouvrir();
    choisir('#tdb-vue', 'demandes');
    choisir('#tdb-agregat', 'MAXIMUM');
    type('ANNEAU');
    expect([...element<HTMLSelectElement>('#tdb-agregat').options].map((option) => option.value)).toEqual(['COMPTE', 'SOMME']);
    expect(element<HTMLSelectElement>('#tdb-agregat').value).toBe('COMPTE');
    expect(racine().textContent).toContain('parts d’un tout');
    type('LIGNES');
    expect(element<HTMLSelectElement>('#tdb-regroupement').value).toBe('');
    type('INDICATEUR');
    expect(element('#tdb-regroupement')).toBeNull();
    bouton('Afficher l’aperçu').click();
    const requete = http.expectOne(urlApi('/api/rapports/analytique/graphique'));
    expect(requete.request.body.regroupement).toBeNull();
    requete.flush({ type: 'INDICATEUR', points: [{ etiquette: '', vide: true, valeur: 7, autres: false }], tronque: false });
    await stabiliser();
    expect(racine().querySelector('.indicateur__valeur')!.textContent).toBe('7');
  });

  it('une vue sans colonne numérique ne propose que le compte', async () => {
    await ouvrir();
    choisir('#tdb-vue', 'demandes');
    choisir('#tdb-agregat', 'SOMME');
    choisir('#tdb-vue', 'textes');
    expect([...element<HTMLSelectElement>('#tdb-agregat').options].map((option) => option.value)).toEqual(['COMPTE']);
    expect(racine().textContent).toContain('aucune colonne numérique');
  });

  it('un refus du serveur s’écrit dans la tuile, avec son motif ou un message général', async () => {
    await ouvrir();
    choisir('#tdb-vue', 'demandes');
    choisir('#tdb-regroupement', 'etat');
    bouton('Afficher l’aperçu').click();
    await repondre({ detail: 'La colonne « etat » n’est pas datée.' }, 422);
    expect(racine().querySelector('.erreur')!.textContent).toContain('La colonne « etat » n’est pas datée.');
    expect(racine().querySelector('.erreur')!.getAttribute('role')).toBe('alert');
    saisir('#tdb-titre', 'T');
    bouton('Ajouter au tableau').click();
    const requete = http.expectOne(urlApi('/api/rapports/analytique/graphique'));
    requete.error(new ProgressEvent('panne'));
    await stabiliser();
    expect(racine().querySelector('.grille .erreur')!.textContent).toContain("La vue n'a pas pu être lue.");
    bouton('Retirer « T »').click();
    fixture.detectChanges();
    expect(racine().textContent).toContain('Tuile « T » retirée.');
  });

  it('ouvre un tableau enregistré, le rafraîchit, le met à jour, puis le supprime', async () => {
    await ouvrir([ENREGISTRE, { ...ENREGISTRE, identifiant: 't-2', nom: 'Autre', mien: false, partage: 'PERSONNELLE' }]);
    expect(bouton('Supprimer « Autre »')).toBeUndefined();
    expect(racine().textContent).toContain('personnel');
    bouton('Ouvrir « Suivi »').click();
    await repondre(GRAPHIQUE);
    expect(racine().textContent).toContain('Tableau « Suivi » ouvert et rafraîchi.');
    expect(element<HTMLInputElement>('#tdb-nom').value).toBe('Suivi');
    bouton('Rafraîchir le tableau').click();
    await repondre(GRAPHIQUE);
    expect(racine().textContent).toContain('Tableau rafraîchi.');

    bouton('Mettre à jour « Suivi »').click();
    const modification = http.expectOne(urlApi('/api/rapports/analytique/tableaux-de-bord/t-1'));
    expect(modification.request.method).toBe('PUT');
    modification.flush(ENREGISTRE);
    await stabiliser();
    http.expectOne(urlApi('/api/rapports/analytique/tableaux-de-bord')).flush([ENREGISTRE]);
    await stabiliser();

    bouton('Supprimer « Suivi »').click();
    http.expectOne(urlApi('/api/rapports/analytique/tableaux-de-bord/t-1')).flush(null);
    await stabiliser();
    http.expectOne(urlApi('/api/rapports/analytique/tableaux-de-bord')).flush([]);
    await stabiliser();
    expect(racine().textContent).toContain('Tableau « Suivi » supprimé.');
    expect(element('#titre-tableau').textContent).toContain('Tableau en cours');
  });

  it('un tableau d’un autre ne se met pas à jour; « Nouveau tableau » vide le tableau en cours', async () => {
    await ouvrir([{ ...ENREGISTRE, mien: false }]);
    bouton('Ouvrir « Suivi »').click();
    await repondre(GRAPHIQUE);
    expect(bouton('Mettre à jour')).toBeUndefined();
    bouton('Nouveau tableau').click();
    fixture.detectChanges();
    expect(racine().textContent).toContain('Aucune tuile');
    expect(element<HTMLInputElement>('#tdb-nom').value).toBe('');
  });

  it('les refus d’enregistrement, de mise à jour et de suppression laissent l’écran en place', async () => {
    partage = false;
    await ouvrir([ENREGISTRE]);
    expect(element('#tdb-partage')).toBeNull();
    bouton('Ouvrir « Suivi »').click();
    await repondre(GRAPHIQUE);
    bouton('Enregistrer comme nouveau tableau').click();
    http.expectOne(urlApi('/api/rapports/analytique/tableaux-de-bord')).flush({ detail: 'pris' }, { status: 422, statusText: 'Refus' });
    await stabiliser();
    bouton('Mettre à jour « Suivi »').click();
    http.expectOne(urlApi('/api/rapports/analytique/tableaux-de-bord/t-1')).flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    bouton('Supprimer « Suivi »').click();
    http.expectOne(urlApi('/api/rapports/analytique/tableaux-de-bord/t-1')).flush({}, { status: 403, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelectorAll('.grille .tuile').length).toBe(1);
  });

  it('US-618 (critère 11.2) : le détail d’un point lit les lignes pseudonymisées, par pages, puis se ferme', async () => {
    await ouvrir([ENREGISTRE]);
    bouton('Ouvrir « Suivi »').click();
    await repondre(GRAPHIQUE);
    racine().querySelector<HTMLButtonElement>('.grille .tuile tbody button')!.click();
    fixture.detectChanges();
    expect(element('#titre-detail-tuile').textContent).toContain('Détail de « Par état » — RECUE');
    const requete = http.expectOne(urlApi('/api/rapports/analytique/graphique/detail'));
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({ graphique: PAR_ETAT, etiquette: 'RECUE', vide: false, autres: false });
    expect(requete.request.context.get((await import('../../noyau/sans-annonce')).SANS_ANNONCE)).toBeTrue();
    const lignes = Array.from({ length: 30 }, (_, rang) => [`P-${rang}`, 'RECUE']);
    requete.flush({ entetes: ['usager', 'etat'], lignes, suite: true });
    await stabiliser();
    expect(racine().textContent).toContain('usagers pseudonymisés');
    expect(racine().textContent).toContain('Seules les 30 premières lignes');
    expect(racine().textContent).toContain('Détail affiché : 30 ligne(s).');
    const section = element('#titre-detail-tuile').closest('section')!;
    expect([...section.querySelectorAll('thead th')].map((th) => th.textContent!.trim())).toEqual(['usager', 'etat']);
    expect(section.querySelectorAll('tbody tr').length).toBeLessThan(30);
    expect(section.querySelector('ts-pagination')).not.toBeNull();
    expect(document.activeElement).toBe(element('#titre-detail-tuile'));

    bouton('Fermer le détail').click();
    fixture.detectChanges();
    expect(element('#titre-detail-tuile')).toBeNull();
    expect(racine().textContent).toContain('Détail fermé.');
  });

  it('US-618 : un point sans ligne le dit; un refus du serveur s’affiche avec son motif, ou un motif générique', async () => {
    await ouvrir([ENREGISTRE]);
    bouton('Ouvrir « Suivi »').click();
    await repondre(GRAPHIQUE);
    const forer = (): void => racine().querySelector<HTMLButtonElement>('.grille .tuile tbody button')!.click();
    forer();
    http.expectOne(urlApi('/api/rapports/analytique/graphique/detail')).flush({ entetes: ['usager'], lignes: [], suite: false });
    await stabiliser();
    expect(racine().textContent).toContain('Aucune ligne ne compose ce point.');
    expect(racine().textContent).not.toContain('premières lignes');

    forer();
    http.expectOne(urlApi('/api/rapports/analytique/graphique/detail'))
      .flush({ detail: 'La part « Autres » n’a pas de détail.' }, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().textContent).toContain('Détail indisponible');
    expect(racine().textContent).toContain('La part « Autres » n’a pas de détail.');

    forer();
    http.expectOne(urlApi('/api/rapports/analytique/graphique/detail')).error(new ProgressEvent('panne'));
    await stabiliser();
    expect(element('#titre-detail-tuile').closest('section')!.querySelector('[role="alert"]')).not.toBeNull();
  });

  it('un constructeur non activé dit pourquoi; une panne du catalogue le dit aussi', async () => {
    http.expectOne(urlApi('/api/rapports/analytique/catalogue'))
      .flush({ detail: 'Paramètre « constructeurDeRapports » non activé.' }, { status: 403, statusText: 'Interdit' });
    await stabiliser();
    expect(racine().textContent).toContain('Tableaux de bord non activés');
    expect(racine().textContent).toContain('constructeurDeRapports');
  });

  it('un 403 sans motif dit que les tableaux ne sont pas ouverts', async () => {
    http.expectOne(urlApi('/api/rapports/analytique/catalogue')).flush(null, { status: 403, statusText: 'Interdit' });
    await stabiliser();
    expect(racine().textContent).toContain('ne vous sont pas ouverts');
  });

  it('une panne du catalogue est annoncée', async () => {
    http.expectOne(urlApi('/api/rapports/analytique/catalogue')).flush({}, { status: 500, statusText: 'Panne' });
    await stabiliser();
    expect(racine().textContent).toContain('Catalogue indisponible');
  });
});

describe('Règles de forme d’un graphique (ADR-0139)', () => {
  const VUE = { nom: 'demandes', description: 'd', colonnes: [] };
  const base = { vue: 'demandes', type: 'BARRES' as const, mesure: { agregat: 'COMPTE' as const, colonne: null },
    regroupement: { colonne: 'etat', granularite: 'VALEUR' as const }, filtres: [] };

  it('exige la vue choisie, une colonne pour un agrégat, un regroupement hors indicateur, un cumul pour l’anneau', () => {
    expect(graphiqueComplet(base, VUE)).toBeTrue();
    expect(graphiqueComplet(base, null)).toBeFalse();
    expect(graphiqueComplet({ ...base, vue: 'autre' }, VUE)).toBeFalse();
    expect(graphiqueComplet({ ...base, mesure: { agregat: 'SOMME', colonne: null } }, VUE)).toBeFalse();
    expect(graphiqueComplet({ ...base, regroupement: null }, VUE)).toBeFalse();
    expect(graphiqueComplet({ ...base, type: 'INDICATEUR' }, VUE)).toBeFalse();
    expect(graphiqueComplet({ ...base, type: 'INDICATEUR', regroupement: null }, VUE)).toBeTrue();
    expect(graphiqueComplet({ ...base, type: 'ANNEAU', mesure: { agregat: 'MOYENNE', colonne: 'h' } }, VUE)).toBeFalse();
    expect(graphiqueComplet({ ...base, filtres: [{ colonne: 'etat', operateur: 'EGAL', valeur: ' ' }] }, VUE)).toBeFalse();
    expect(graphiqueComplet({ ...base, filtres: [{ colonne: '', operateur: 'EGAL', valeur: 'x' }] }, VUE)).toBeFalse();
    expect(graphiqueComplet({ ...base, filtres: [{ colonne: 'etat', operateur: 'EGAL', valeur: 'x' }] }, VUE)).toBeTrue();
  });

  it('les libellés livrés des listes codées', () => {
    expect(LIBELLES_DES_TYPES().ANNEAU).toContain('Anneau');
    expect(LIBELLES_DES_AGREGATS().MAXIMUM).toBe('Maximum');
    expect(LIBELLES_DES_GRANULARITES().JOUR).toBe('Par jour');
    expect(Object.values(LIBELLES_DES_TYPES()).length).toBe(4);
    expect(Object.values(LIBELLES_DES_AGREGATS()).length).toBe(5);
    expect(Object.values(LIBELLES_DES_GRANULARITES()).length).toBe(4);
  });
});
