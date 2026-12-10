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

    void composant['deplacerVers'](valeurs[1] as never, -1 as never);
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

  it('pagine par dix et suit la valeur montée d’une page à l’autre; seules les bornes de la liste désactivent', async () => {
    const douze = Array.from({ length: 12 }, (_, rang) => ({
      ...valeurs[0], id: `w${rang}`, code: `C${rang}`, libelleFrancais: `Valeur ${rang}`, ordre: rang,
    }));
    fixture.detectChanges();
    http.expectOne(racine).flush(types);
    await fixture.whenStable();
    http.expectOne(adresseValeurs).flush(douze);
    await stabiliser();
    const element = fixture.nativeElement as HTMLElement;
    const monter = (): HTMLButtonElement[] =>
      [...element.querySelectorAll<HTMLButtonElement>('button')].filter((b) => b.textContent!.includes('Monter'));

    expect(element.querySelectorAll('tbody tr').length).toBe(10);
    expect(monter()[0].disabled).withContext('première valeur de la liste').toBeTrue();

    (element.querySelector('[aria-label="Page 2"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(element.querySelectorAll('tbody tr').length).toBe(2);
    expect(monter()[0].disabled).withContext('première de la page, non de la liste').toBeFalse();

    const deplacement = composant['deplacerVers'](douze[10] as never, -1 as never) as Promise<void>;
    http.expectOne(`${adresseValeurs}/w10/rang`).flush([]);
    await fixture.whenStable();
    const remontee = [...douze.slice(0, 9), douze[10], douze[9], douze[11]];
    http.match(adresseValeurs).forEach((r) => r.flush(remontee));
    http.match(racine).forEach((r) => r.flush(types));
    await deplacement;
    await stabiliser();
    expect(element.querySelector('[aria-current="page"]')!.getAttribute('aria-label')).toBe('Page 1');
    expect(element.querySelector('tbody tr:last-child')!.textContent).toContain('Valeur 10');
  });

  it('masque les valeurs désactivées sur demande, et monte ou descend par-dessus celles qu’il masque', async () => {
    const trois = [valeurs[0], valeurs[1], { ...valeurs[0], id: 'v3', code: 'REPIT', libelleFrancais: 'Répit', ordre: 2 }];
    fixture.detectChanges();
    http.expectOne(racine).flush(types);
    await fixture.whenStable();
    http.expectOne(adresseValeurs).flush(trois);
    await stabiliser();
    const relire = async (): Promise<void> => {
      await fixture.whenStable();
      http.match(adresseValeurs).forEach((r) => r.flush(trois));
      http.match(racine).forEach((r) => r.flush(types));
      await stabiliser();
    };
    const element = fixture.nativeElement as HTMLElement;
    const masque = element.querySelector<HTMLInputElement>('#masquer-desactivees')!;
    expect(masque.closest('label')!.textContent).toContain('Masquer les valeurs désactivées (1)');
    expect(element.querySelectorAll('tbody tr').length).withContext('montrées par défaut (FONC-T04)').toBe(3);

    masque.click();
    fixture.detectChanges();
    expect(element.querySelectorAll('tbody tr').length).toBe(2);
    expect(texte()).not.toContain('Aide');

    const montee = composant['deplacerVers'](trois[2] as never, -1 as never) as Promise<void>;
    const montant = http.expectOne(`${adresseValeurs}/v3/rang`);
    expect(montant.request.body).withContext('rang de la voisine visible').toEqual({ rang: 0 });
    montant.flush([]);
    await relire();
    await montee;

    const descente = composant['deplacerVers'](trois[0] as never, 1 as never) as Promise<void>;
    const descendant = http.expectOne(`${adresseValeurs}/v1/rang`);
    expect(descendant.request.body).toEqual({ rang: 2 });
    descendant.flush([]);
    await relire();
    await descente;

    await composant['deplacerVers'](trois[2] as never, 1 as never);
    http.expectNone(`${adresseValeurs}/v3/rang`);

    masque.click();
    fixture.detectChanges();
    expect(element.querySelectorAll('tbody tr').length).toBe(3);
  });

  it('ne propose pas de masquer quand aucune valeur n’est désactivée', async () => {
    fixture.detectChanges();
    http.expectOne(racine).flush(types);
    await fixture.whenStable();
    http.expectOne(adresseValeurs).flush([valeurs[0]]);
    await stabiliser();
    expect((fixture.nativeElement as HTMLElement).querySelector('#masquer-desactivees')).toBeNull();
  });

  it('dit qu’aucun référentiel n’est offert, et survit à une panne', async () => {
    fixture.detectChanges();
    http.expectOne(racine).flush('panne', { status: 503, statusText: 'Indisponible' });
    await stabiliser();
    expect(texte()).toContain('Aucun référentiel pour vos modules.');
  });

  describe('échange CSV (DYN-03)', () => {
    const importer = `${racine}/categorie/import`;
    const rapportRefuse = {
      applique: false,
      lignes: [
        { numero: 2, code: 'SOINS', issue: 'INCHANGEE', raison: null },
        { numero: 3, code: 'mauvais', issue: 'REFUSEE', raison: 'Code de valeur invalide' },
      ],
    };

    async function deposer(contenu: string): Promise<void> {
      const champ = (fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>('input[type="file"]')!;
      const fichier = new File([contenu], 'categories.csv', { type: 'text/csv' });
      Object.defineProperty(champ, 'files', { value: [fichier], configurable: true });
      champ.dispatchEvent(new Event('change'));
    }

    /** La lecture du fichier est asynchrone : on attend que la requête parte, au plus une seconde. */
    async function requeteDImport() {
      for (let essai = 0; essai < 100; essai++) {
        const trouvees = http.match((r) => r.url === importer);
        if (trouvees.length > 0) {
          return trouvees[0]!;
        }
        await new Promise((resolve) => setTimeout(resolve, 10));
      }
      throw new Error('Aucune requête d’import envoyée.');
    }

    it('simule d’abord; un refus dit de corriger le fichier et n’offre pas d’appliquer', async () => {
      await chargerLEcran();
      await deposer('code,libelle_fr\nSOINS,Soins\nmauvais,X');
      const simulation = await requeteDImport();
      expect(simulation.request.params.get('simulation')).toBe('true');
      expect(simulation.request.body).toBe('code,libelle_fr\nSOINS,Soins\nmauvais,X');
      expect(simulation.request.headers.get('Content-Type')).toBe('text/csv');
      simulation.flush(rapportRefuse);
      await stabiliser();

      expect(texte()).toContain('Import de « categories.csv » — aperçu');
      expect(texte()).toContain('0 créée(s), 0 modifiée(s), 1 inchangée(s), 1 refusée(s).');
      expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')?.textContent).toContain('Rien n\'a été enregistré');
      expect(texte()).toContain('Code de valeur invalide');
      expect(texte()).not.toContain('Appliquer l\'import');
      (fixture.nativeElement as HTMLElement).querySelectorAll('button').forEach((b) => {
        if (b.textContent?.includes('Fermer le rapport')) b.click();
      });
      await stabiliser();
      expect(texte()).not.toContain('Import de « categories.csv »');
    });

    it('sans refus, l’import s’applique sur demande et la liste se recharge', async () => {
      await chargerLEcran();
      await deposer('code,libelle_fr\nREPIT,Répit');
      (await requeteDImport()).flush({ applique: false, lignes: [{ numero: 2, code: 'REPIT', issue: 'CREEE', raison: null }] });
      await stabiliser();
      const appliquer = [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')].find((b) => b.textContent?.includes('Appliquer l\'import'))!;
      appliquer.click();
      const reelle = await requeteDImport();
      expect(reelle.request.params.get('simulation')).toBe('false');
      reelle.flush({ applique: true, lignes: [{ numero: 2, code: 'REPIT', issue: 'CREEE', raison: null }] });
      await rafraichissement();
      expect(texte()).toContain('— appliqué');
      expect((fixture.nativeElement as HTMLElement).querySelector('[role="status"]')?.textContent).toContain('Import appliqué.');
    });

    it('un fichier illisible ne laisse pas de rapport; sans fichier choisi, rien n’est envoyé', async () => {
      await chargerLEcran();
      await deposer('libelle_fr\nX');
      (await requeteDImport()).flush({ detail: 'Colonne « code » absente du fichier.' }, { status: 422, statusText: 'x' });
      await stabiliser();
      expect(texte()).not.toContain('Import de «');
      const champ = (fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>('input[type="file"]')!;
      Object.defineProperty(champ, 'files', { value: [], configurable: true });
      champ.dispatchEvent(new Event('change'));
      await fixture.whenStable();
      http.expectNone((r) => r.url === importer);
    });

    it('exporte le CSV et annonce le fichier téléchargé; un refus ne casse rien', async () => {
      await chargerLEcran();
      spyOn(URL, 'createObjectURL').and.returnValue('blob:essai');
      spyOn(URL, 'revokeObjectURL');
      const clic = spyOn(HTMLAnchorElement.prototype, 'click');
      [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')].find((b) => b.textContent?.includes('Exporter (CSV)'))!.click();
      http.expectOne(`${racine}/categorie/export`).flush(new Blob(['code']), {
        headers: { 'Content-Disposition': 'attachment; filename="referentiel-categorie.csv"' },
      });
      await stabiliser();
      expect(clic).toHaveBeenCalled();
      expect((fixture.nativeElement as HTMLElement).querySelector('[role="status"]')?.textContent).toContain('referentiel-categorie.csv');

      [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')].find((b) => b.textContent?.includes('Exporter (CSV)'))!.click();
      http.expectOne(`${racine}/categorie/export`).flush(new Blob(['x']), { status: 403, statusText: 'Forbidden' });
      await stabiliser();
      [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')].find((b) => b.textContent?.includes('Exporter (CSV)'))!.click();
      http.expectOne(`${racine}/categorie/export`).flush(new Blob(['code']));
      await stabiliser();
      expect((fixture.nativeElement as HTMLElement).querySelector('[role="status"]')?.textContent).toContain('categorie.csv');
    });
  });
});
