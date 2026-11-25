import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { ConstructeurDeRapports } from './constructeur-de-rapports';
import { CatalogueAnalytique, RapportEnregistre, definitionComplete } from './service-constructeur-de-rapports';

/** Constructeur de rapports sur les vues analytiques (critère 11.3, ADR-0098). */
describe('Constructeur de rapports', () => {
  let fixture: ComponentFixture<ConstructeurDeRapports>;
  let http: HttpTestingController;
  let partage = true;
  const CATALOGUE: CatalogueAnalytique = {
    vues: [{
      nom: 'demandes', description: 'Demandes de services',
      colonnes: [
        { nom: 'etat', nature: 'TEXTE', description: 'État', comparaisons: ['CONTIENT', 'EGAL'] },
        { nom: 'heures', nature: 'NOMBRE', description: 'Délai', comparaisons: ['AU_MOINS', 'AU_PLUS', 'EGAL'] },
        { nom: 'recue_a', nature: 'INSTANT', description: 'Reçue', comparaisons: ['AU_MOINS', 'AU_PLUS', 'EGAL'] },
        { nom: 'annulee', nature: 'BOOLEEN', description: 'Annulée', comparaisons: ['EGAL'] },
      ],
    }],
  };
  const ENREGISTRE: RapportEnregistre = {
    identifiant: 'r-1', nom: 'Par état', partage: 'ETABLISSEMENT', mien: true, modifieA: '2026-11-24T14:00:00Z',
    definition: { vue: 'demandes', colonnes: ['etat'], filtres: [], compter: true },
  };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const element = <T extends HTMLElement>(selecteur: string): T => racine().querySelector<T>(selecteur)!;
  const bouton = (texte: string): HTMLButtonElement =>
    [...racine().querySelectorAll<HTMLButtonElement>('button')].find((b) => b.textContent!.trim().startsWith(texte))!;

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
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

  function cocher(rang: number, coche = true): void {
    const caseACocher = racine().querySelectorAll<HTMLInputElement>('.colonnes input[type="checkbox"]')[rang]!;
    caseACocher.checked = coche;
    caseACocher.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  async function ouvrir(enregistres: RapportEnregistre[] = []): Promise<void> {
    http.expectOne(urlApi('/api/rapports/analytique/catalogue')).flush(CATALOGUE);
    await stabiliser();
    http.expectOne(urlApi('/api/rapports/analytique/enregistres')).flush(enregistres);
    await stabiliser();
  }

  beforeEach(() => {
    partage = true;
    TestBed.configureTestingModule({
      imports: [ConstructeurDeRapports],
      providers: [provideHttpClient(), provideHttpClientTesting(),
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: () => partage } }],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ConstructeurDeRapports);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('compose une vue, des colonnes, des filtres typés, compte et affiche le résultat', async () => {
    await ouvrir();
    expect(bouton('Afficher le rapport')).toBeUndefined();
    choisir('#vue-analytique', 'demandes');
    expect(racine().textContent).toContain('Demandes de services');
    expect(bouton('Afficher le rapport').disabled).toBeTrue();
    cocher(2);
    cocher(0);
    cocher(2, false);
    cocher(0, false);
    cocher(0);

    bouton('Ajouter un filtre').click();
    fixture.detectChanges();
    expect(element<HTMLSelectElement>('#filtre-comparaison-0').options.length).toBe(2);
    choisir('#filtre-colonne-0', 'heures');
    expect(element<HTMLInputElement>('#filtre-valeur-0').getAttribute('inputmode')).toBe('decimal');
    choisir('#filtre-comparaison-0', 'AU_MOINS');
    saisir('#filtre-valeur-0', '2');
    bouton('Ajouter un filtre').click();
    fixture.detectChanges();
    choisir('#filtre-colonne-1', 'recue_a');
    expect(element<HTMLInputElement>('#filtre-valeur-1').type).toBe('date');
    saisir('#filtre-valeur-1', '2026-11-20');
    bouton('Ajouter un filtre').click();
    fixture.detectChanges();
    choisir('#filtre-colonne-2', 'annulee');
    choisir('#filtre-valeur-2', 'faux');
    bouton('Retirer le filtre 2').click();
    fixture.detectChanges();
    const compter = racine().querySelectorAll<HTMLInputElement>('label.case input')[4]!;
    compter.checked = true;
    compter.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    bouton('Afficher le rapport').click();
    const apercu = http.expectOne(urlApi('/api/rapports/analytique/apercu'));
    expect(apercu.request.body).toEqual({
      vue: 'demandes', colonnes: ['etat'], compter: true,
      filtres: [{ colonne: 'heures', operateur: 'AU_MOINS', valeur: '2' },
        { colonne: 'annulee', operateur: 'EGAL', valeur: 'faux' }],
    });
    apercu.flush({ entetes: ['etat', 'nombre'], lignes: [['RECUE', '2']], suite: true });
    await stabiliser();
    expect(element('table').textContent).toContain('RECUE');
    expect(racine().textContent).toContain('Les 500 premières lignes');
    expect(racine().textContent).toContain('1 ligne(s) affichée(s).');
  });

  it('un rapport sans ligne le dit; une erreur du serveur laisse l’écran en place', async () => {
    await ouvrir();
    choisir('#vue-analytique', 'demandes');
    cocher(0);
    bouton('Afficher le rapport').click();
    http.expectOne(urlApi('/api/rapports/analytique/apercu')).flush({ entetes: ['etat'], lignes: [], suite: false });
    await stabiliser();
    expect(racine().textContent).toContain('Aucune ligne ne correspond.');
    bouton('Afficher le rapport').click();
    http.expectOne(urlApi('/api/rapports/analytique/apercu')).flush({ detail: 'refus' }, { status: 422, statusText: 'x' });
    await stabiliser();
    expect(racine().textContent).toContain('Aucune ligne ne correspond.');
  });

  it('exporte en CSV par un téléchargement', async () => {
    await ouvrir();
    choisir('#vue-analytique', 'demandes');
    cocher(0);
    const clic = spyOn(HTMLAnchorElement.prototype, 'click');
    bouton('Exporter en CSV').click();
    const csv = http.expectOne(urlApi('/api/rapports/analytique/csv'));
    expect(csv.request.responseType).toBe('blob');
    csv.flush(new Blob(['etat\r\n']));
    await stabiliser();
    expect(clic).toHaveBeenCalled();
    expect(racine().textContent).toContain('Rapport exporté en CSV.');
    bouton('Exporter en CSV').click();
    http.expectOne(urlApi('/api/rapports/analytique/csv')).flush(new Blob(), { status: 500, statusText: 'x' });
    await stabiliser();
  });

  it('enregistre, met à jour, ouvre et supprime un rapport', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    await ouvrir([{ ...ENREGISTRE, identifiant: 'r-0', nom: 'D’autrui', mien: false, partage: 'PERSONNELLE' }]);
    expect(racine().textContent).toContain('personnel');
    expect(bouton('Supprimer « D’autrui »')).toBeUndefined();
    choisir('#vue-analytique', 'demandes');
    cocher(0);
    saisir('#nom-du-rapport', ' Par état ');
    choisir('#partage-du-rapport', 'ETABLISSEMENT');
    bouton('Enregistrer comme nouveau rapport').click();
    const enregistrement = http.expectOne(urlApi('/api/rapports/analytique/enregistres'));
    expect(enregistrement.request.method).toBe('POST');
    expect(enregistrement.request.body.nom).toBe('Par état');
    expect(enregistrement.request.body.partage).toBe('ETABLISSEMENT');
    enregistrement.flush(ENREGISTRE);
    await stabiliser();
    http.expectOne(urlApi('/api/rapports/analytique/enregistres')).flush([ENREGISTRE]);
    await stabiliser();
    expect(succes).toHaveBeenCalled();

    bouton('Mettre à jour « Par état »').click();
    const miseAJour = http.expectOne(urlApi('/api/rapports/analytique/enregistres/r-1'));
    expect(miseAJour.request.method).toBe('PUT');
    miseAJour.flush(ENREGISTRE);
    await stabiliser();
    http.expectOne(urlApi('/api/rapports/analytique/enregistres')).flush([ENREGISTRE]);
    await stabiliser();

    choisir('#vue-analytique', '');
    bouton('Ouvrir « Par état »').click();
    http.expectOne(urlApi('/api/rapports/analytique/apercu')).flush({ entetes: ['etat'], lignes: [['RECUE']], suite: false });
    await stabiliser();
    expect(element<HTMLInputElement>('#nom-du-rapport').value).toBe('Par état');
    expect(racine().textContent).toContain('partagé à l’établissement');

    bouton('Supprimer « Par état »').click();
    http.expectOne(urlApi('/api/rapports/analytique/enregistres/r-1')).flush(null);
    await stabiliser();
    http.expectOne(urlApi('/api/rapports/analytique/enregistres')).flush([]);
    await stabiliser();
    expect(racine().textContent).toContain('Aucun rapport enregistré.');
    expect(bouton('Mettre à jour')).toBeUndefined();
  });

  it('les refus d’enregistrement, de mise à jour et de suppression laissent la liste', async () => {
    await ouvrir([ENREGISTRE]);
    bouton('Ouvrir « Par état »').click();
    http.expectOne(urlApi('/api/rapports/analytique/apercu')).flush({ entetes: ['etat'], lignes: [], suite: false });
    await stabiliser();
    bouton('Enregistrer comme nouveau rapport').click();
    http.expectOne(urlApi('/api/rapports/analytique/enregistres')).flush({}, { status: 422, statusText: 'x' });
    bouton('Mettre à jour « Par état »').click();
    http.expectOne(urlApi('/api/rapports/analytique/enregistres/r-1')).flush({}, { status: 422, statusText: 'x' });
    bouton('Supprimer « Par état »').click();
    http.expectOne(urlApi('/api/rapports/analytique/enregistres/r-1')).flush({}, { status: 403, statusText: 'x' });
    await stabiliser();
    expect(racine().textContent).toContain('Par état');
  });

  it('sans droit de partage, le choix du partage n’est pas offert', async () => {
    partage = false;
    await ouvrir();
    expect(racine().querySelector('#partage-du-rapport')).toBeNull();
  });

  it('un constructeur non activé le dit avec le refus du serveur', async () => {
    http.expectOne(urlApi('/api/rapports/analytique/catalogue')).flush(
      { detail: 'L’établissement n’a pas activé le constructeur de rapports.' }, { status: 403, statusText: 'x' });
    await stabiliser();
    expect(racine().textContent).toContain('Constructeur non activé');
    expect(racine().textContent).toContain('pas activé le constructeur');
  });

  it('un 403 sans détail, ou une panne, se disent autrement', async () => {
    http.expectOne(urlApi('/api/rapports/analytique/catalogue')).flush(null, { status: 403, statusText: 'x' });
    await stabiliser();
    expect(racine().textContent).toContain('ne vous est pas ouvert');
    fixture = TestBed.createComponent(ConstructeurDeRapports);
    fixture.detectChanges();
    http.expectOne(urlApi('/api/rapports/analytique/catalogue')).flush(null, { status: 500, statusText: 'x' });
    await stabiliser();
    expect(racine().textContent).toContain('Catalogue indisponible');
  });

  it('une définition est complète avec une vue, une colonne et des filtres valués', async () => {
    await ouvrir();
    expect(definitionComplete({ vue: '', colonnes: ['a'], filtres: [], compter: false })).toBeFalse();
    expect(definitionComplete({ vue: 'v', colonnes: [], filtres: [], compter: false })).toBeFalse();
    expect(definitionComplete({ vue: 'v', colonnes: ['a'], filtres: [{ colonne: 'a', operateur: 'EGAL', valeur: ' ' }],
      compter: false })).toBeFalse();
    expect(definitionComplete({ vue: 'v', colonnes: ['a'], filtres: [{ colonne: 'a', operateur: 'EGAL', valeur: 'x' }],
      compter: false })).toBeTrue();
  });
});
