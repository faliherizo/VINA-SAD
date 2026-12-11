import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { FormulairePublie } from '../../partage/formulaire-dynamique';
import {
  DELAI_DE_SAUVEGARDE_MS,
  FormulairesCliniques,
  VueFiche,
  VueResumeSaisie,
  VueSaisie,
} from './formulaires-cliniques';

/**
 * Formulaires de l'intervenant au dossier (DYN-07, lot A3) : applicables, saisie progressive
 * préremplie, sauvegarde automatique, reprise, finalisation et abandon.
 */
describe('Formulaires cliniques du dossier', () => {
  const USAGER = 'u-1';
  const BASE = `/api/formulaires/usagers/${USAGER}`;
  const grille: FormulairePublie = {
    code: 'GRILLE',
    numeroVersion: 1,
    titre: 'Grille de chute',
    questions: [
      {
        code: 'CHUTE',
        libelle: 'Chute récente?',
        aide: null,
        type: 'OUI_NON',
        choix: [],
        obligatoire: true,
        condition: null,
      },
      {
        code: 'MODALITE',
        libelle: 'Modalité',
        aide: null,
        type: 'CHOIX_UNIQUE',
        choix: [
          { code: 'APPEL', libelle: 'Appel' },
          { code: 'VISITE', libelle: 'Visite' },
        ],
        obligatoire: false,
        condition: null,
      },
      {
        code: 'ALLERGIES',
        libelle: 'Allergies',
        aide: null,
        type: 'TEXTE',
        choix: [],
        obligatoire: false,
        condition: null,
        source: 'SANTE.ALLERGIES',
      },
    ],
  };
  const fiche = (numeroVersion: number): VueFiche => ({
    identifiant: `f-${numeroVersion}`,
    codeFormulaire: 'GRILLE',
    numeroVersion,
    titre: 'Grille de chute',
    rempliA: '2027-11-15T12:00:00Z',
    auteur: 'inf.tremblay',
    reponses: { CHUTE: 'OUI', MODALITE: 'VISITE', AUTRE: 'brut', ALLERGIES: 'Pénicilline' },
  });
  const saisie: VueSaisie = {
    identifiant: 's-1',
    formulaire: grille,
    statut: 'EN_COURS',
    reponses: { ALLERGIES: 'Pénicilline' },
    origines: {
      ALLERGIES: {
        source: 'SANTE.ALLERGIES',
        libelle: 'Allergies au dossier de santé',
        valeurLue: 'Pénicilline',
        dateDeLaDonnee: '2027-11-15T12:00:00Z',
      },
    },
    contexte: 'DOMICILE',
    ouverteA: '2027-11-15T12:00:00Z',
    modifieeA: '2027-11-15T12:00:00Z',
    aujourdhui: '2027-11-15',
  };
  const brouillon: VueResumeSaisie = {
    identifiant: 's-1',
    codeFormulaire: 'GRILLE',
    numeroVersion: 1,
    ouverteA: '2027-11-15T12:00:00Z',
    modifieeA: '2027-11-15T12:05:00Z',
    nombreDeReponses: 1,
  };

  let fixture: ComponentFixture<FormulairesCliniques>;
  let http: HttpTestingController;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  /** Laisse aboutir les promesses en chaîne des chargements, puis rend. */
  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((resolve) => setTimeout(resolve, 0));
    }
    fixture.detectChanges();
  }

  interface Depart {
    readonly applicables?: FormulairePublie[];
    readonly fiches?: VueFiche[] | null;
    readonly enCours?: VueResumeSaisie[];
  }

  async function demarrer(depart: Depart = {}): Promise<void> {
    fixture.detectChanges();
    http.expectOne(urlApi('/api/formulaires')).flush([grille]);
    http.expectOne((requete) => requete.url === urlApi(`${BASE}/applicables`)).flush(depart.applicables ?? [grille]);
    http.expectOne(urlApi('/api/referentiels/contexte-d-intervention')).flush([
      { id: 'c1', code: 'DOMICILE', libelle: 'Visite à domicile', active: true, parent: null },
      { id: 'c2', code: 'ANCIEN', libelle: 'Ancien', active: false, parent: null },
    ]);
    const lecture = http.expectOne(urlApi(`${BASE}/fiches`));
    if (depart.fiches === null) {
      lecture.flush('refus', { status: 403, statusText: 'Forbidden' });
    } else {
      lecture.flush(depart.fiches ?? []);
    }
    http.expectOne(urlApi(`${BASE}/saisies`)).flush(depart.enCours ?? []);
    http.expectOne(urlApi(`${BASE}/provenances`)).flush({ 'f-1': saisie.origines });
    await stabiliser();
  }

  function choisir(selecteur: string, valeur: string): void {
    const select = racine().querySelector<HTMLSelectElement>(selecteur)!;
    select.value = valeur;
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  async function ouvrirLaGrille(): Promise<void> {
    choisir('#formulaire-choisi', 'GRILLE');
    racine().querySelector<HTMLButtonElement>('#ouvrir-saisie')!.click();
    const ouverture = http.expectOne(urlApi(`/api/formulaires/GRILLE/usagers/${USAGER}/saisies`));
    expect(ouverture.request.body).toEqual({ contexte: null });
    ouverture.flush(saisie);
    await stabiliser();
    http.expectOne(urlApi(`${BASE}/saisies`)).flush([brouillon]);
    await stabiliser();
  }

  function cocherOui(): void {
    const oui = racine().querySelector<HTMLInputElement>('input[name="grille-chute"][value="OUI"]')!;
    oui.checked = true;
    oui.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [FormulairesCliniques],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(FormulairesCliniques);
    fixture.componentRef.setInput('identifiantUsager', USAGER);
  });

  afterEach(() => http.verify());

  it('dit qu’aucun formulaire ne s’applique, et qu’aucune fiche n’existe', async () => {
    await demarrer({ applicables: [], fiches: null });
    expect(racine().textContent).toContain("Aucun formulaire de l'intervenant ne s'applique");
    expect(racine().textContent).toContain('Aucune fiche remplie');
    expect(racine().querySelectorAll('#contexte-intervention option').length).toBe(2);
  });

  it('relit une fiche avec les libellés de sa version, ses codes à défaut, et la provenance', async () => {
    await demarrer({ fiches: [fiche(1), fiche(3)] });
    const fiches = racine().querySelectorAll('.fiches li');
    expect(fiches[0].textContent).toContain('Chute récente?');
    expect(fiches[0].textContent).toContain('Oui');
    expect(fiches[0].textContent).toContain('Visite');
    expect(fiches[0].textContent).toContain('brut');
    expect(fiches[0].textContent).toContain('prérempli depuis : Allergies au dossier de santé');
    expect(fiches[1].textContent).toContain('CHUTE');
  });

  it('ouvre et ferme le panneau de signature d’une fiche (critère 4.8)', async () => {
    await demarrer({ fiches: [fiche(1)] });
    const bouton = (): HTMLButtonElement =>
      [...racine().querySelectorAll('.fiches button')].find((un) => un.textContent?.trim() === 'Signature') as HTMLButtonElement;
    bouton().click();
    fixture.detectChanges();
    expect(bouton().getAttribute('aria-expanded')).toBe('true');
    http.expectOne((requete) => requete.url.includes('/api/signatures/usagers/') && requete.url.endsWith('/f-1'))
      .flush({ type: 'fiche-de-formulaire', libelleDuType: 'Fiche', document: 'f-1', titre: 'Grille de chute',
        auteur: 'inf.tremblay', etat: 'NON_SIGNE', empreinte: null, integre: null, regle: null, actes: [], actions: [],
        fuseau: 'America/Toronto' });
    await stabiliser();
    expect(racine().textContent).toContain('Non signé');
    bouton().click();
    fixture.detectChanges();
    expect(racine().textContent).not.toContain('Non signé');
  });

  it('recharge les formulaires applicables au contexte d’intervention choisi', async () => {
    await demarrer();
    choisir('#contexte-intervention', 'DOMICILE');
    const lecture = http.expectOne((requete) => requete.url === urlApi(`${BASE}/applicables`));
    expect(lecture.request.params.get('contexte')).toBe('DOMICILE');
    lecture.flush([]);
    await stabiliser();
    expect(racine().querySelector('#formulaire-choisi')).toBeNull();
  });

  it('ouvre une saisie préremplie, avec la provenance sous le champ', async () => {
    await demarrer();
    await ouvrirLaGrille();
    const allergies = racine().querySelector<HTMLTextAreaElement>('#grille-allergies')!;
    expect(allergies.value).toBe('Pénicilline');
    expect(allergies.getAttribute('aria-describedby')).toBe('grille-allergies-provenance');
    expect(racine().textContent).toContain('Prérempli depuis : Allergies au dossier de santé');
    expect(racine().querySelector('.brouillons')!.textContent).toContain('Grille de chute');
  });

  it('enregistre le brouillon après un silence de frappe, et l’annonce sans déplacer le focus', async () => {
    await demarrer();
    await ouvrirLaGrille();
    const actif = document.activeElement;
    jasmine.clock().install();
    try {
      cocherOui();
      expect(racine().querySelector('.sauvegarde')!.textContent).toContain('non enregistrées');
      jasmine.clock().tick(DELAI_DE_SAUVEGARDE_MS);
    } finally {
      jasmine.clock().uninstall();
    }
    const sauvegarde = http.expectOne(urlApi(`${BASE}/saisies/s-1`));
    expect(sauvegarde.request.method).toBe('PUT');
    expect(sauvegarde.request.body).toEqual({ reponses: { ALLERGIES: 'Pénicilline', CHUTE: 'OUI' } });
    sauvegarde.flush({ modifieeA: '2027-11-15T12:06:00Z' });
    await stabiliser();
    expect(racine().querySelector('.sauvegarde')!.textContent).toContain('Brouillon enregistré à');
    expect(racine().querySelector('.sauvegarde')!.getAttribute('role')).toBe('status');
    expect(document.activeElement).toBe(actif);
  });

  it('dit qu’un brouillon n’a pas pu être enregistré, et n’a rien à enregistrer sans modification', async () => {
    await demarrer();
    await ouvrirLaGrille();
    racine().querySelector<HTMLButtonElement>('#enregistrer-brouillon')!.click();
    await stabiliser();
    expect(racine().querySelector('.sauvegarde')!.textContent).toContain('Aucune modification');

    cocherOui();
    racine().querySelector<HTMLButtonElement>('#enregistrer-brouillon')!.click();
    http.expectOne(urlApi(`${BASE}/saisies/s-1`)).flush('refus', { status: 500, statusText: 'Erreur' });
    await stabiliser();
    expect(racine().querySelector('.sauvegarde')!.textContent).toContain('n’a pas pu être enregistré');
  });

  it('reprend une saisie en cours, puis la finalise en fiche', async () => {
    await demarrer({ enCours: [brouillon] });
    racine().querySelector<HTMLButtonElement>('.brouillons button')!.click();
    http.expectOne(urlApi(`${BASE}/saisies/s-1`)).flush(saisie);
    await stabiliser();
    expect(racine().querySelector('ts-formulaire-dynamique')).not.toBeNull();

    cocherOui();
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));
    const finalisation = http.expectOne(urlApi(`${BASE}/saisies/s-1/finalisation`));
    expect(finalisation.request.body).toEqual({ reponses: { CHUTE: 'OUI', ALLERGIES: 'Pénicilline' } });
    finalisation.flush({ identifiant: 'f-9', message: 'Fiche enregistrée au dossier.' });
    await stabiliser();
    http.expectOne(urlApi(`${BASE}/fiches`)).flush([fiche(1)]);
    http.expectOne(urlApi(`${BASE}/saisies`)).flush([]);
    http.expectOne(urlApi(`${BASE}/provenances`)).flush({});
    await stabiliser();

    expect(racine().querySelector('[role="status"]')!.textContent).toContain('Grille de chute');
    expect(racine().querySelector('ts-formulaire-dynamique')).toBeNull();
    expect(racine().querySelectorAll('.fiches li').length).toBe(1);
  });

  it('garde la saisie à l’écran quand le serveur refuse, puis l’abandonne', async () => {
    await demarrer();
    await ouvrirLaGrille();
    cocherOui();
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectOne(urlApi(`${BASE}/saisies/s-1/finalisation`)).flush('refus', {
      status: 422,
      statusText: 'Unprocessable',
    });
    await stabiliser();
    expect(racine().querySelector('ts-formulaire-dynamique')).not.toBeNull();

    racine().querySelector<HTMLButtonElement>('#abandonner-saisie')!.click();
    const abandon = http.expectOne(urlApi(`${BASE}/saisies/s-1`));
    expect(abandon.request.method).toBe('DELETE');
    abandon.flush(null);
    await stabiliser();
    http.expectOne(urlApi(`${BASE}/saisies`)).flush([]);
    await stabiliser();
    expect(racine().querySelector('ts-formulaire-dynamique')).toBeNull();
    expect(racine().querySelector('[role="status"]')!.textContent).toContain('abandonnée');
  });

  describe('correction d’une fiche par ajout (Devis 4.6, 4.7)', () => {
    function boutonCorriger(): HTMLButtonElement | null {
      return Array.from(racine().querySelectorAll<HTMLButtonElement>('.fiches button')).find(
        (bouton) => bouton.textContent?.includes('Corriger cette fiche')) ?? null;
    }

    /** Une fiche dont toutes les réponses répondent à une question de sa version. */
    const corrigible = (): VueFiche => ({ ...fiche(1), reponses: { CHUTE: 'OUI' } });

    function enregistrerLaCorrection(): void {
      const oui = racine().querySelector<HTMLInputElement>('.correction input[value="OUI"]');
      if (oui && !oui.checked) {
        oui.checked = true;
        oui.dispatchEvent(new Event('change'));
        fixture.detectChanges();
      }
      racine().querySelector('.correction form')!.dispatchEvent(new Event('submit'));
      fixture.detectChanges();
    }

    function saisirLeMotif(motif: string): void {
      const zone = racine().querySelector<HTMLTextAreaElement>('#motif-correction-f-1')!;
      zone.value = motif;
      zone.dispatchEvent(new Event('input'));
      fixture.detectChanges();
    }

    it('exige le motif par défaut, puis corrige par une fiche nouvelle et relit les fiches', async () => {
      await demarrer({ fiches: [corrigible()] });
      boutonCorriger()!.click();
      await stabiliser();
      expect(racine().textContent).toContain('Motif de la correction (obligatoire)');
      expect(racine().querySelector('#motif-correction-f-1')!.hasAttribute('required')).toBeTrue();

      enregistrerLaCorrection();
      await stabiliser();
      expect(racine().querySelector('[role="status"]')!.textContent).toContain('motif de la correction est obligatoire');

      saisirLeMotif('Chute rapportée par la fille');
      enregistrerLaCorrection();
      const envoi = http.expectOne(urlApi(`${BASE}/fiches/f-1/correction`));
      expect(envoi.request.body.motif).toBe('Chute rapportée par la fille');
      expect(envoi.request.body.reponses.CHUTE).toBe('OUI');
      envoi.flush({ identifiant: 'f-9', message: 'Fiche corrigée.' });
      await stabiliser();
      http.expectOne(urlApi(`${BASE}/fiches`)).flush([
        { ...fiche(1), identifiant: 'f-9', ficheCorrigee: 'f-1', motifCorrection: 'Chute rapportée par la fille' },
        { ...fiche(1), corrigeePar: 'f-9' },
      ]);
      await stabiliser();

      expect(racine().textContent).toContain('Corrige une fiche antérieure, qui demeure lisible. Motif :');
      expect(racine().textContent).toContain('Corrigée par une fiche plus récente');
      expect(racine().querySelector('.correction')).toBeNull();
    });

    it('sans motif quand la règle le rend facultatif; un refus garde la correction ouverte; on peut y renoncer', async () => {
      await demarrer({ fiches: [{ ...corrigible(), motifDeCorrectionExige: false }] });
      boutonCorriger()!.click();
      await stabiliser();
      expect(racine().textContent).toContain('Motif de la correction (facultatif)');

      enregistrerLaCorrection();
      const envoi = http.expectOne(urlApi(`${BASE}/fiches/f-1/correction`));
      expect(envoi.request.body.motif).toBeNull();
      envoi.flush('refus', { status: 403, statusText: 'Forbidden' });
      await stabiliser();
      expect(racine().querySelector('.correction')).not.toBeNull();

      Array.from(racine().querySelectorAll<HTMLButtonElement>('.correction button')).find(
        (bouton) => bouton.textContent?.includes('Renoncer'))!.click();
      fixture.detectChanges();
      expect(racine().querySelector('.correction')).toBeNull();
    });

    it('une fiche déjà corrigée ne se corrige plus à l’écran', async () => {
      await demarrer({ fiches: [{ ...fiche(1), corrigeePar: 'f-9', motifCorrection: null }] });
      expect(boutonCorriger()).toBeNull();
    });

    it('US-620 : la fiche d’une version retirée se corrige à l’écran, sur sa version lue au serveur', async () => {
      const retiree: FormulairePublie = { ...grille, numeroVersion: 3, titre: 'Grille de chute (v3)',
        questions: [{ ...grille.questions[0], libelle: 'Chute depuis la visite?' }] };
      await demarrer({ fiches: [{ ...fiche(3), reponses: { CHUTE: 'NON' } }] });
      expect(racine().textContent).not.toContain('Chute depuis la visite?');

      boutonCorriger()!.click();
      const lecture = http.expectOne(urlApi(`${BASE}/fiches/f-3/version`));
      expect(lecture.request.method).toBe('GET');
      lecture.flush(retiree);
      await stabiliser();
      expect(racine().querySelector('.correction')!.textContent)
        .toContain('remplie sur la version 3, qui n’est plus offerte');
      expect(racine().textContent).toContain('Chute depuis la visite?');

      const zone = racine().querySelector<HTMLTextAreaElement>('#motif-correction-f-3')!;
      zone.value = 'Chute rapportée par la fille';
      zone.dispatchEvent(new Event('input'));
      const oui = racine().querySelector<HTMLInputElement>('.correction input[value="OUI"]')!;
      oui.checked = true;
      oui.dispatchEvent(new Event('change'));
      fixture.detectChanges();
      racine().querySelector('.correction form')!.dispatchEvent(new Event('submit'));
      const envoi = http.expectOne(urlApi(`${BASE}/fiches/f-3/correction`));
      expect(envoi.request.body).toEqual({ reponses: { CHUTE: 'OUI' }, motif: 'Chute rapportée par la fille' });
      envoi.flush({ identifiant: 'f-10', message: 'Fiche corrigée.' });
      await stabiliser();
      http.expectOne(urlApi(`${BASE}/fiches`)).flush([{ ...fiche(3), corrigeePar: 'f-10' }, { ...fiche(3), identifiant: 'f-4' }]);
      await stabiliser();

      // La version déjà lue sert à la fiche suivante de la même version : aucune nouvelle lecture.
      boutonCorriger()!.click();
      await stabiliser();
      expect(racine().querySelector('#motif-correction-f-4')).not.toBeNull();
    });

    it('US-620 : un refus de lire la version laisse la correction fermée', async () => {
      await demarrer({ fiches: [fiche(3)] });
      boutonCorriger()!.click();
      http.expectOne(urlApi(`${BASE}/fiches/f-3/version`)).flush('refus', { status: 403, statusText: 'Forbidden' });
      await stabiliser();
      expect(racine().querySelector('.correction')).toBeNull();
      expect(boutonCorriger()).not.toBeNull();
    });
  });

  it('ne change rien quand l’ouverture, la reprise ou l’abandon sont refusés', async () => {
    await demarrer({ enCours: [brouillon] });
    racine().querySelector<HTMLButtonElement>('.brouillons button')!.click();
    http.expectOne(urlApi(`${BASE}/saisies/s-1`)).flush('refus', { status: 403, statusText: 'Forbidden' });
    await fixture.whenStable();

    choisir('#formulaire-choisi', 'GRILLE');
    racine().querySelector<HTMLButtonElement>('#ouvrir-saisie')!.click();
    http.expectOne(urlApi(`/api/formulaires/GRILLE/usagers/${USAGER}/saisies`)).flush('refus', {
      status: 422,
      statusText: 'Unprocessable',
    });
    await stabiliser();
    expect(racine().querySelector('ts-formulaire-dynamique')).toBeNull();

    await ouvrirLaGrille();
    racine().querySelector<HTMLButtonElement>('#abandonner-saisie')!.click();
    http.expectOne(urlApi(`${BASE}/saisies/s-1`)).flush('refus', { status: 409, statusText: 'Conflict' });
    await stabiliser();
    expect(racine().querySelector('ts-formulaire-dynamique')).not.toBeNull();
  });
});
