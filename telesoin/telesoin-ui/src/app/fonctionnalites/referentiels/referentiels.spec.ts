import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Referentiels } from './referentiels';

/**
 * Écran des référentiels (US-202) : choisir un type, ajouter, modifier, réordonner, désactiver —
 * et rien qui supprime.
 */
describe('Écran des référentiels', () => {
  let fixture: ComponentFixture<Referentiels>;
  let http: HttpTestingController;
  let composant: Referentiels & Record<string, (...args: never[]) => unknown>;

  const types = [
    {
      cle: 'categorie',
      libelle: 'Catégories',
      module: 'sad',
      parent: null,
      attributs: [{ cle: 'estClinique', type: 'boolean', obligatoire: true, defaut: 'false', minimum: null, maximum: null, choix: [] }],
      valeurs: 2,
      actives: 2,
    },
    { cle: 'sous-categorie', libelle: 'Sous-catégories', module: 'sad', parent: 'categorie', attributs: [], valeurs: 0, actives: 0 },
  ];
  const valeurs = [
    { id: 'v1', code: 'SOINS', libelleFrancais: 'Soins', libelleAnglais: 'Care', ordre: 0, active: true, parent: null, attributs: { estClinique: 'true' }, codeExterne: 'X1' },
    { id: 'v2', code: 'AIDE', libelleFrancais: 'Aide', libelleAnglais: null, ordre: 1, active: false, parent: null, attributs: {}, codeExterne: null },
  ];
  const racine = urlApi('/api/administration/referentiels');
  const adresseValeurs = `${racine}/categorie/valeurs`;

  async function stabiliser(): Promise<void> {
    await fixture.whenStable();
    fixture.detectChanges();
  }

  async function chargerLEcran(): Promise<void> {
    fixture.detectChanges();
    http.expectOne(racine).flush(types);
    await fixture.whenStable();
    http.expectOne(adresseValeurs).flush(valeurs);
    await stabiliser();
  }

  async function rafraichissement(): Promise<void> {
    await fixture.whenStable();
    http.match(adresseValeurs).forEach((r) => r.flush(valeurs));
    http.match(racine).forEach((r) => r.flush(types));
    await stabiliser();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [Referentiels],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Referentiels);
    composant = fixture.componentInstance as never;
  });

  afterEach(() => http.verify());

  it('ouvre le premier type, liste ses valeurs dans l’ordre, sans aucun bouton de suppression', async () => {
    await chargerLEcran();

    expect(texte()).toContain('Catégories');
    expect(texte()).toContain('2 actives sur 2');
    expect(texte()).toContain('Désactivée');
    expect(texte()).not.toContain('Supprimer');
    expect((fixture.nativeElement as HTMLElement).querySelector('[aria-current="true"]')?.textContent).toContain('Catégories');
  });

  it('ajoute une valeur : code en majuscules, attribut sémantique, puis annonce', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    await chargerLEcran();

    composant['ouvrirLAjout']();
    composant['modifier']('libelleFrancais' as never, 'Transport' as never);
    composant['modifier']('code' as never, 'TRANSPORT' as never);
    composant['modifierAttribut']('estClinique' as never, 'true' as never);
    composant['modifierParent'](null as never);
    const enregistrement = composant['enregistrer']() as Promise<void>;

    const envoi = http.expectOne((r) => r.method === 'POST' && r.url === adresseValeurs);
    expect(envoi.request.body).toEqual({
      code: 'TRANSPORT',
      libelleFrancais: 'Transport',
      libelleAnglais: null,
      codeExterne: null,
      parent: null,
      attributs: { estClinique: 'true' },
    });
    envoi.flush({});
    await rafraichissement();
    await enregistrement;
    expect(succes).toHaveBeenCalledWith('Référentiel mis à jour', '« Transport » enregistrée.');
  });

  it('modifie une valeur existante par PUT, sans renvoyer de nouveau code', async () => {
    await chargerLEcran();
    composant['ouvrirLaModification'](valeurs[0] as never);
    await stabiliser();
    expect(texte()).toContain('Modifier une valeur');
    void composant['enregistrer']();

    const envoi = http.expectOne((r) => r.method === 'PUT');
    expect(envoi.request.url).toBe(`${adresseValeurs}/v1`);
    expect(envoi.request.body.libelleAnglais).toBe('Care');
    envoi.flush({});
    await rafraichissement();
  });

  it('un refus du serveur garde le dialogue ouvert', async () => {
    await chargerLEcran();
    composant['ouvrirLAjout']();
    void composant['enregistrer']();
    http.expectOne((r) => r.method === 'POST').flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(texte()).toContain('Ajouter une valeur');
    composant['fermer']();
  });

  it('réordonne, désactive et réactive, en disant ce qui change', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    await chargerLEcran();

    void composant['deplacer'](valeurs[1] as never, 0 as never);
    const rang = http.expectOne(`${adresseValeurs}/v2/rang`);
    expect(rang.request.body).toEqual({ rang: 0 });
    rang.flush([]);
    await rafraichissement();

    const desactivation = composant['basculer'](valeurs[0] as never) as Promise<void>;
    http.expectOne(`${adresseValeurs}/v1/desactivation`).flush({});
    await rafraichissement();
    await desactivation;
    expect(succes).toHaveBeenCalledWith('Valeur désactivée', jasmine.stringContaining('restent lisibles'));

    const reactivation = composant['basculer'](valeurs[1] as never) as Promise<void>;
    http.expectOne(`${adresseValeurs}/v2/reactivation`).flush({});
    await rafraichissement();
    await reactivation;
    expect(succes).toHaveBeenCalledWith('Valeur réactivée', jasmine.stringContaining('de nouveau proposée'));

    const echec = composant['basculer'](valeurs[0] as never) as Promise<void>;
    http.expectOne(`${adresseValeurs}/v1/desactivation`).flush({}, { status: 500, statusText: 'Panne' });
    await echec;
    expect(succes).toHaveBeenCalledTimes(2);
  });

  it('dit qu’aucun référentiel n’est offert, et survit à une panne', async () => {
    fixture.detectChanges();
    http.expectOne(racine).flush('panne', { status: 503, statusText: 'Indisponible' });
    await stabiliser();
    expect(texte()).toContain('Aucun référentiel pour vos modules.');
  });
});
