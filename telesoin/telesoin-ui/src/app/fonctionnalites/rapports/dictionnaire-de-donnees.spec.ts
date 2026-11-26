import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { LibellesDeLInterface } from '../../noyau/libelles';
import { DictionnaireDeDonneesEcran } from './dictionnaire-de-donnees';
import { DictionnaireDeDonnees } from './service-dictionnaire-de-donnees';

/**
 * Critère 11.3 (ADR-0034) — dictionnaire de données; critère 1.2 (ADR-0122) — l'écran, les portées et les natures
 * de colonnes suivent la langue choisie, les commentaires de la base s'annoncent en français.
 */
describe('Dictionnaire de données', () => {
  let fixture: ComponentFixture<DictionnaireDeDonneesEcran>;
  let http: HttpTestingController;
  const ADRESSE = urlApi('/api/rapports/dictionnaire-de-donnees');

  const DICTIONNAIRE: DictionnaireDeDonnees = {
    versionDuSchema: '163',
    tables: [
      {
        nom: 'usager', fichier: 'usager.csv', portee: 'établissement', signification: 'Personne suivie.',
        colonnes: [
          { nom: 'identifiant', type: 'uuid', obligatoire: true, signification: 'Identifiant.' },
          { nom: 'note', type: 'text', obligatoire: false, signification: '' },
        ],
      },
      {
        nom: 'analytique.mesures', fichier: '/api/analytique/odata/mesures', portee: 'vue analytique pseudonymisée',
        signification: '', colonnes: [
          { nom: 'valeur', type: 'nombre', obligatoire: false, signification: 'Valeur mesurée.' },
          { nom: 'prise', type: 'instant (UTC)', obligatoire: false, signification: 'Prise.' },
        ],
      },
      {
        nom: 'module_catalogue', fichier: 'module_catalogue.csv', portee: 'portée inédite', signification: 'Modules.',
        colonnes: [{ nom: 'actif', type: 'booléen', obligatoire: false, signification: 'Actif.' }],
      },
    ],
    exclusions: [{ objet: 'spring_session', motif: 'État technique éphémère.' }],
  };

  const element = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const texte = (): string => (element().textContent ?? '').replace(/\s+/g, ' ');

  async function ouvrir(reponse: DictionnaireDeDonnees | 'echec' = DICTIONNAIRE): Promise<void> {
    fixture = TestBed.createComponent(DictionnaireDeDonneesEcran);
    fixture.detectChanges();
    const requete = http.expectOne(ADRESSE);
    if (reponse === 'echec') {
      requete.flush(null, { status: 503, statusText: 'x' });
    } else {
      requete.flush(reponse);
    }
    await fixture.whenStable();
    fixture.detectChanges();
  }

  async function passerALAnglais(): Promise<void> {
    const choix = TestBed.inject(LibellesDeLInterface).choisirLaLangue('en');
    http.expectOne(urlApi('/api/interface/libelles')).flush({
      'ecran.dictionnaire-de-donnees.portee.etablissement': 'establishment',
      'ecran.dictionnaire-de-donnees.portee.vue-analytique-pseudonymisee': 'pseudonymized analytical view',
      'ecran.dictionnaire-de-donnees.type.nombre': 'number',
      'ecran.dictionnaire-de-donnees.type.booleen': 'boolean',
      'ecran.dictionnaire-de-donnees.sans-description': 'No description',
      'ecran.dictionnaire-de-donnees.descriptions-en-francais': 'Descriptions are written in French.',
    });
    await choix;
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [DictionnaireDeDonneesEcran],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    localStorage.removeItem('telesoin.langue');
    document.documentElement.lang = 'fr';
  });

  it('décrit chaque table, ses colonnes, et ce que l’export laisse', async () => {
    await ouvrir();

    expect(texte()).toContain('Tables (3 sur 3)');
    expect(texte()).toContain('Version du schéma : 163');
    expect(texte()).toContain('portée : établissement');
    expect(texte()).toContain('portée : portée inédite');
    expect(texte()).toContain('uuid, obligatoire');
    expect(texte()).toContain('Sans description');
    expect(texte()).toContain('État technique éphémère.');
    expect(element().querySelector('[lang]')).toBeNull();
  });

  it('cherche sans égard aux accents, et annonce le nombre de tables trouvées', async () => {
    await ouvrir();
    const champ = element().querySelector<HTMLInputElement>('#recherche-dictionnaire')!;

    champ.value = 'mesuree';
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(element().querySelectorAll('.tables > li').length).toBe(1);
    expect(element().querySelector('[role="status"]')?.textContent).toContain('1 table(s) correspondent.');
  });

  it('dit que le dictionnaire est indisponible si la lecture échoue', async () => {
    await ouvrir('echec');

    expect(texte()).toContain('Dictionnaire indisponible');
  });

  it('ADR-0122 — en anglais : portées et natures traduites, commentaires de la base annoncés en français', async () => {
    await ouvrir();

    await passerALAnglais();

    expect(texte()).toContain('establishment');
    expect(texte()).toContain('pseudonymized analytical view');
    expect(texte()).toContain('number');
    expect(texte()).toContain('boolean');
    expect(texte()).toContain('instant (UTC)');
    expect(texte()).toContain('portée inédite');
    expect(texte()).toContain('Descriptions are written in French.');
    expect(element().getAttribute('lang')).toBe('en');
    const enFrancais = Array.from(element().querySelectorAll('[lang="fr"]')).map((noeud) => noeud.textContent?.trim());
    expect(enFrancais).toEqual(jasmine.arrayContaining([
      'Personne suivie.', 'Identifiant.', 'Valeur mesurée.', 'État technique éphémère.',
    ]));
    expect(enFrancais).not.toContain('No description');
  });
});
