import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import {
  Allergie,
  Consultation,
  DossierDeSante,
  EntreeChronologie,
  ListesDuDossier,
  Medicament,
  Probleme,
  Produit,
  VoletsPermis,
} from '../../partage/modeles-sante';
import { ValeursSaisies } from '../../partage/saisie-dans-le-flux';
import { DossierSante } from './dossier-sante';
import { ServiceSante } from './service-sante';

/**
 * Volets du dossier de santé permis (Devis 4.1, US-452) : l'écran ne propose que les volets que la personne
 * peut écrire — permission et champ d'exercice, ensemble —; la lecture du dossier reste entière.
 */
describe('Dossier de santé — volets permis', () => {
  let fixture: ComponentFixture<DossierSante>;
  let http: HttpTestingController;

  const dossier: DossierDeSante = {
    problemes: [],
    allergies: { statut: { etat: 'NON_DOCUMENTE', libelle: 'Allergies non documentées', questionPosee: false }, allergies: [] },
    medication: [],
    consultations: [],
  };
  const referentiels = ['voie-de-temperature', 'categorie-d-allergie', 'criticite-d-allergie',
    'source-de-la-medication', 'niveau-d-urgence'];

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  async function demarrer(volets: VoletsPermis | null): Promise<void> {
    TestBed.configureTestingModule({
      imports: [DossierSante],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DossierSante);
    fixture.componentRef.setInput('identifiant', 'u-1');
    fixture.detectChanges();
    await stabiliser();
    http.expectOne(urlApi('/api/usagers/u-1/sante')).flush(dossier);
    referentiels.forEach((type) => http.expectOne(urlApi(`/api/referentiels/${type}`)).flush([]));
    const requete = http.expectOne(urlApi('/api/sante/volets-permis'));
    if (volets === null) {
      requete.flush({}, { status: 500, statusText: 'Erreur' });
    } else {
      requete.flush(volets);
    }
    await stabiliser();
    http.expectOne(urlApi('/api/usagers/u-1/sante/chronologie')).flush([]);
    await stabiliser();
  }

  function bouton(texte: string): HTMLButtonElement | undefined {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find((b) =>
      b.textContent?.trim().startsWith(texte));
  }

  afterEach(() => http.verify());

  it('montre les cinq volets l’un sous l’autre, chacun une section titrée que désigne son ancre (US-571)', async () => {
    await demarrer({ problemes: true, allergies: true, medication: true, consultations: true });

    expect(racine().querySelector('[role="tablist"], [role="tab"], [role="tabpanel"], h1')).toBeNull();
    const volets = [...racine().querySelectorAll('section.ts-carte')];
    expect(volets.map((volet) => volet.id))
      .toEqual(['volet-problemes', 'volet-allergies', 'volet-medication', 'volet-consultations', 'volet-chronologie']);
    for (const volet of volets) {
      const titre = volet.querySelector('h2')!;
      expect(volet.getAttribute('aria-labelledby')).withContext(volet.id).toBe(titre.id);
      expect(titre.getAttribute('tabindex')).withContext('le lien d’ancrage y place le focus').toBe('-1');
    }
    expect(volets[0].textContent).toContain('0 actif(s)');
    expect(volets[1].textContent).toContain('0 élément(s)');
    expect(volets[4].querySelector('h2')?.textContent).toBe('Chronologie de santé');
  });

  it('ne propose que les volets permis, et chacun des quatre selon sa règle', async () => {
    await demarrer({ problemes: false, allergies: true, medication: false, consultations: true });

    expect(racine().textContent).toContain('Problèmes de santé');
    expect(bouton('Consigner un problème')).toBeUndefined();
    expect(bouton('Consigner une allergie')).toBeDefined();
    expect(bouton('Déclarer « aucune allergie connue »')).toBeDefined();
    expect(bouton('Consigner un médicament')).toBeUndefined();
    expect(bouton('Consigner une consultation')).toBeDefined();
  });

  it('propose chaque volet quand tous sont permis', async () => {
    await demarrer({ problemes: true, allergies: false, medication: true, consultations: false });

    expect(bouton('Consigner un problème')).toBeDefined();
    expect(bouton('Consigner une allergie')).toBeUndefined();
    expect(bouton('Déclarer « aucune allergie connue »')).toBeUndefined();
    expect(bouton('Consigner un médicament')).toBeDefined();
    expect(bouton('Consigner une consultation')).toBeUndefined();
  });

  it('sans réponse du serveur, n’offre aucune écriture et laisse le dossier lisible', async () => {
    await demarrer(null);

    expect(racine().textContent).toContain('Problèmes de santé');
    expect(bouton('Consigner un problème')).toBeUndefined();
    expect(bouton('Consigner une consultation')).toBeUndefined();
  });
});

/** Chaque geste du dossier : ce qu'il envoie au serveur, et l'état qu'il laisse à l'écran. */
describe('Dossier de santé — gestes', () => {
  const USAGER = '/api/usagers/u-1/sante';

  /** Membres réservés au gabarit, atteints ici comme le gabarit les atteint. */
  interface Ecran {
    formProbleme: Record<string, unknown>;
    formAllergie: Record<string, unknown>;
    formMedicament: Record<string, unknown>;
    formConsultation: Record<string, unknown>;
    produits(): readonly Produit[];
    indexActif(): number;
    saisieOuverte(): string | null;
    enregistrement(): boolean;
    listes: { set(listes: ListesDuDossier): void };
    optionActive(): string | null;
    annonceDesProduits(): string;
    allergiesOpposables(): readonly Allergie[];
    chronologieFiltree(): readonly EntreeChronologie[];
    reactionExigee(): boolean;
    prescripteurExige(): boolean;
    derogationRequise(): boolean;
    compte(onglet: string): number;
    ton(gravite: number): string;
    resumeDesFiltres(): string;
    saisieDecalee(entree: EntreeChronologie): boolean;
    basculerLeFiltre(nature: string): void;
    basculerLaSaisie(saisie: string | null): void;
    naviguerDansLesProduits(evenement: KeyboardEvent): void;
    chercherUnProduit(terme: string): Promise<void>;
    choisirLeProduit(produit: Produit): void;
    enregistrerLeProbleme(): Promise<void>;
    resoudre(probleme: Probleme, saisie: ValeursSaisies): Promise<void>;
    signalerUneErreur(probleme: Probleme, saisie: ValeursSaisies): Promise<void>;
    enregistrerLAllergie(): Promise<void>;
    declarerAucuneAllergie(): Promise<void>;
    reviser(allergie: Allergie, statut: string, saisie: ValeursSaisies): Promise<void>;
    enregistrerLeMedicament(): Promise<void>;
    arreter(ligne: Medicament, saisie: ValeursSaisies): Promise<void>;
    enregistrerLaConsultation(): Promise<void>;
    clore(consultation: Consultation, saisie: ValeursSaisies): Promise<void>;
    rectifier(consultation: Consultation): void;
    ouvrir(nature: string, cible: string, declencheur: HTMLElement): void;
    annonce(): string;
  }

  const probleme = { identifiant: 'p-1', libelle: 'Diabète', constateA: '2026-01-01T12:00:00Z', statut: 'ACTIF',
    statutLibelle: 'Actif', consignePar: 'inf.a', consigneA: '2026-01-01T12:00:00Z', actif: true } as Probleme;
  const allergie = { identifiant: 'a-1', substance: 'Pénicilline', categorie: 'cat-med', categorieLibelle: 'Médicament',
    criticite: 'cri-1', criticiteLibelle: 'Sévère', gravite: 4, statut: 'ACTIVE', statutLibelle: 'Active',
    opposable: true, consigneeA: '2026-01-01T12:00:00Z', consigneePar: 'inf.a' } as Allergie;
  const ligne = { identifiant: 'm-1', denomination: 'Metformine', posologie: '500 mg', voie: 'v', voieLibelle: 'Orale',
    source: 's', sourceLibelle: 'Prescrit', debutA: '2026-01-01T12:00:00Z', active: true, derogee: false,
    consigneeA: '2026-01-01T12:00:00Z', consigneePar: 'inf.a' } as Medicament;
  const consultation = { identifiant: 'c-1', type: 't-1', typeLibelle: 'Visite', motif: 'Suivi',
    realiseeA: '2026-02-03T12:00:00Z', consigneeA: '2026-02-03T12:00:00Z', auteur: 'inf.a',
    signesVitaux: { lignes: [] }, problemesFiges: [], medicationFigee: [], allergiesFigees: [] } as unknown as Consultation;
  const dossier: DossierDeSante = {
    problemes: [probleme, { ...probleme, identifiant: 'p-2', actif: false }],
    allergies: { statut: { etat: 'DOCUMENTE', libelle: 'Documentées', questionPosee: true },
      allergies: [allergie, { ...allergie, identifiant: 'a-2', substance: 'Pollen', gravite: 1, categorie: 'cat-env' }] },
    medication: [ligne, { ...ligne, identifiant: 'm-2', active: false }],
    consultations: [consultation],
  };
  const valeur = (id: string, attributs: Record<string, string> = {}) => ({ id, code: id, libelle: id, attributs });
  const listes: ListesDuDossier = {
    categories: [valeur('cat-med', { estMedicamenteuse: 'true' }), valeur('cat-env')],
    criticites: [valeur('cri-1', { exigeLaReaction: 'true' }), valeur('cri-2')],
    sources: [valeur('s-med', { exigeUnPrescripteur: 'true' }), valeur('s-libre')],
    niveaux: [valeur('urgent', { exigeUneSuite: 'true' }), valeur('courant')],
  };
  const produit = { code: 'DIN-1', libelle: 'Metformine 500' } as unknown as Produit;

  let fixture: ComponentFixture<DossierSante>;
  let http: HttpTestingController;
  let ecran: Ecran;

  const tour = (): Promise<void> => new Promise((resolution) => setTimeout(resolution, 0));
  const touche = (key: string): KeyboardEvent => new KeyboardEvent('keydown', { key, cancelable: true });

  /** Lance un geste, répond à sa requête, rend le corps envoyé. */
  async function repondre(geste: Promise<void>, chemin: string, reponse: object): Promise<Record<string, unknown>> {
    await tour();
    const requete = http.expectOne(urlApi(USAGER + chemin));
    requete.flush(reponse);
    await geste;
    return requete.request.body as Record<string, unknown>;
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [DossierSante],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DossierSante);
    fixture.componentRef.setInput('identifiant', 'u-1');
    fixture.detectChanges();
    http.expectOne(urlApi(USAGER)).flush(dossier);
    http.match((r) => r.url.includes('/api/referentiels/')).forEach((r) => r.flush([]));
    http.expectOne(urlApi('/api/sante/volets-permis')).flush({ problemes: true, allergies: true, medication: true, consultations: true });
    await tour();
    http.expectOne(urlApi(`${USAGER}/chronologie`)).flush([]);
    await tour();
    ecran = fixture.componentInstance as unknown as Ecran;
    ecran.listes.set(listes);
  });

  afterEach(() => http.verify());

  it('compte les lignes actives de chaque volet et retient les seules allergies graves', () => {
    expect(['problemes', 'allergies', 'medication', 'consultations'].map((volet) => ecran.compte(volet)))
      .toEqual([1, 2, 1, 1]);
    expect(ecran.allergiesOpposables().map((a) => a.identifiant)).toEqual(['a-1']);
    expect([1, 2, 3, 4].map((g) => ecran.ton(g))).toEqual(['neutre', 'attention', 'grave', 'critique']);
  });

  it('lit la chronologie avec le dossier, puis la filtre par nature', async () => {
    const entree = (nature: string, saisieA: string) =>
      ({ nature, survenueA: '2026-01-01T12:00:00Z', saisieA }) as unknown as EntreeChronologie;
    const mesure = entree('MESURE', '2026-01-01T15:00:00Z');
    const alerte = entree('ALERTE', '2026-01-02T15:00:00Z');
    const geste = TestBed.inject(ServiceSante).chargerLaChronologie();
    http.expectOne(urlApi(`${USAGER}/chronologie`)).flush([mesure, alerte]);
    await geste;

    expect(ecran.chronologieFiltree().length).toBe(2);
    expect(ecran.resumeDesFiltres()).toContain('aucun filtre');
    ecran.basculerLeFiltre('ALERTE');
    expect(ecran.chronologieFiltree()).toEqual([alerte]);
    expect(ecran.resumeDesFiltres()).toContain('1 filtre');
    ecran.basculerLeFiltre('ALERTE');
    expect(ecran.chronologieFiltree()).toEqual([mesure, alerte]);
    expect([mesure, alerte].map((e) => ecran.saisieDecalee(e))).toEqual([false, true]);
  });

  it('ouvre puis referme une saisie', () => {
    ecran.basculerLaSaisie('probleme');
    expect(ecran.saisieOuverte()).toBe('probleme');
    ecran.basculerLaSaisie('probleme');
    expect(ecran.saisieOuverte()).toBeNull();
  });

  it('consigne un problème, l’ajoute en tête et vide le formulaire', async () => {
    Object.assign(ecran.formProbleme, { libelle: 'Asthme', constateA: '2026-01-05' });
    ecran.basculerLaSaisie('probleme');
    const corps = await repondre(ecran.enregistrerLeProbleme(), '/problemes', { ...probleme, identifiant: 'p-9' });

    expect(corps).toEqual(jasmine.objectContaining({ libelle: 'Asthme', code: null, precision: null }));
    expect(ecran.compte('problemes')).toBe(2);
    expect(ecran.formProbleme['libelle']).toBe('');
    expect(ecran.saisieOuverte()).toBeNull();
  });

  it('un refus du serveur garde le formulaire ouvert avec sa saisie', async () => {
    Object.assign(ecran.formProbleme, { libelle: 'Asthme' });
    ecran.basculerLaSaisie('probleme');
    const geste = ecran.enregistrerLeProbleme();
    expect(ecran.enregistrement()).toBeTrue();
    http.expectOne(urlApi(`${USAGER}/problemes`)).flush({}, { status: 422, statusText: 'Refusé' });
    await geste;

    expect(ecran.saisieOuverte()).toBe('probleme');
    expect(ecran.formProbleme['libelle']).toBe('Asthme');
    expect(ecran.enregistrement()).toBeFalse();
  });

  it('résout un problème à la date donnée, le remplace à l’écran et l’annonce', async () => {
    const corps = await repondre(ecran.resoudre(probleme, { date: '2026-03-01' }), '/problemes/p-1/resolution', { ...probleme, actif: false });

    expect(String(corps['resoluA'])).toContain('2026-03-01');
    expect(ecran.compte('problemes')).toBe(0);
    expect(ecran.annonce()).toBe('Problème résolu.');
  });

  it('signale un problème consigné par erreur, avec son motif', async () => {
    expect(await repondre(ecran.signalerUneErreur(probleme, { motif: 'Mauvais dossier' }), '/problemes/p-1/erreur', { ...probleme, actif: false }))
      .toEqual({ motif: 'Mauvais dossier' });
    expect(ecran.annonce()).toBe('Erreur signalée.');
  });

  describe('dans le flux, sans fenêtre du navigateur', () => {
    const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
    const bouton = (texte: string): HTMLButtonElement =>
      [...racine().querySelectorAll<HTMLButtonElement>('button')].find((candidat) => candidat.textContent!.trim() === texte)!;
    const soumettre = (): void => {
      racine().querySelector('ts-saisie-dans-le-flux form')!.dispatchEvent(new Event('submit', { cancelable: true }));
      fixture.detectChanges();
    };
    const saisir = (selecteur: string, valeur: string, evenement = 'input'): void => {
      const champ = racine().querySelector<HTMLInputElement>(selecteur)!;
      champ.value = valeur;
      champ.dispatchEvent(new Event(evenement));
      fixture.detectChanges();
    };

    beforeEach(() => {
      document.body.appendChild(fixture.nativeElement);
      fixture.detectChanges();
    });

    afterEach(() => (fixture.nativeElement as HTMLElement).remove());

    it('« Résoudre » ouvre la date sous la ligne, proposée au jour même; Annuler ne demande rien et rend le focus', () => {
      const resoudre = bouton('Résoudre');
      resoudre.click();
      fixture.detectChanges();

      expect(resoudre.getAttribute('aria-expanded')).toBe('true');
      expect(racine().querySelector('#resolution-p-1-titre')!.textContent).toContain('Résoudre « Diabète »');
      const date = racine().querySelector<HTMLInputElement>('#resolution-p-1-date')!;
      expect(date.type).toBe('date');
      expect(date.value).toMatch(/^\d{4}-\d{2}-\d{2}$/);
      expect(document.activeElement).toBe(date);

      bouton('Annuler').click();
      fixture.detectChanges();
      expect(racine().querySelector('ts-saisie-dans-le-flux')).toBeNull();
      expect(document.activeElement).toBe(resoudre);
    });

    it('« Signaler une erreur » exige le motif, puis l’envoie et referme la saisie', async () => {
      bouton('Signaler une erreur').click();
      fixture.detectChanges();
      expect(racine().querySelector('#erreur-p-1-titre')!.textContent).toContain('Pourquoi « Diabète » a-t-il été consigné par erreur ?');

      soumettre();
      expect(racine().querySelector('#erreur-p-1-motif-erreur')!.textContent).toContain('écrivez-y une réponse');
      http.expectNone(urlApi(`${USAGER}/problemes/p-1/erreur`));

      saisir('#erreur-p-1-motif', 'Mauvais dossier');
      soumettre();
      await repondre(Promise.resolve(), '/problemes/p-1/erreur', { ...probleme, actif: false });
      await tour();
      fixture.detectChanges();
      expect(racine().querySelector('ts-saisie-dans-le-flux')).toBeNull();
      expect(racine().querySelector('[role="status"]')!.textContent).toContain('Erreur signalée.');
    });

    it('« Arrêter » demande le motif dans le flux; un second clic referme la saisie', () => {
      const arreter = bouton('Arrêter');
      arreter.click();
      fixture.detectChanges();
      expect(racine().querySelector('#arret-m-1-titre')!.textContent).toContain('Pourquoi « Metformine » est-il arrêté ?');

      arreter.click();
      fixture.detectChanges();
      expect(racine().querySelector('ts-saisie-dans-le-flux')).toBeNull();
    });

    it('conclure : le niveau se choisit par son libellé, le niveau sans suite est proposé, la suite devient obligatoire', async () => {
      ecran.ouvrir('conclusion', 'c-1', bouton('Consigner une consultation'));
      fixture.detectChanges();

      const niveau = racine().querySelector<HTMLSelectElement>('#conclusion-c-1-niveau')!;
      expect([...niveau.options].map((option) => option.value)).toEqual(['', 'urgent', 'courant']);
      expect(niveau.value).toBe('courant');
      expect(racine().querySelector('label[for="conclusion-c-1-suite"]')!.textContent).toContain('Suite décidée (facultatif)');

      saisir('#conclusion-c-1-constat', 'Grave');
      saisir('#conclusion-c-1-niveau', 'urgent', 'change');
      soumettre();
      expect(racine().querySelector('label[for="conclusion-c-1-suite"]')!.textContent).toContain('Suite décidée (obligatoire)');
      expect(racine().querySelector('#conclusion-c-1-suite-erreur')).not.toBeNull();
      http.expectNone(urlApi(`${USAGER}/consultations/c-1/cloture`));

      saisir('#conclusion-c-1-suite', 'Appeler le médecin');
      soumettre();
      const corps = await repondre(Promise.resolve(), '/consultations/c-1/cloture', consultation);
      expect(corps).toEqual({ constat: 'Grave', niveauDUrgence: 'urgent', suite: 'Appeler le médecin' });
    });
  });

  it('consigne une allergie en gardant catégorie et criticité', async () => {
    Object.assign(ecran.formAllergie, { substance: 'Latex', categorie: 'cat-env', criticite: 'cri-1', reaction: '' });
    expect(ecran.reactionExigee()).toBeTrue();
    const corps = await repondre(ecran.enregistrerLAllergie(), '/allergies', dossier.allergies);

    expect(corps).toEqual({ substance: 'Latex', categorie: 'cat-env', criticite: 'cri-1', reaction: null });
    expect(ecran.formAllergie).toEqual({ substance: '', categorie: 'cat-env', criticite: 'cri-1', reaction: '' });
  });

  it('déclare aucune allergie connue : le volet rendu remplace l’ancien', async () => {
    await repondre(ecran.declarerAucuneAllergie(), '/allergies/aucune-connue', { ...dossier.allergies, allergies: [] });
    expect(ecran.compte('allergies')).toBe(0);
  });

  it('révise une allergie avec le motif', async () => {
    const corps = await repondre(ecran.reviser(allergie, 'INFIRMEE', { motif: 'Test cutané' }), '/allergies/a-1/revision', dossier.allergies);

    expect(corps).toEqual({ statut: 'INFIRMEE', motif: 'Test cutané' });
    expect(ecran.annonce()).toBe('Allergie révisée.');
  });

  it('cherche un produit à partir de trois lettres et le parcourt au clavier', async () => {
    await ecran.chercherUnProduit('me');
    expect(ecran.annonceDesProduits()).toBe('');
    ecran.naviguerDansLesProduits(touche('ArrowDown'));
    expect(ecran.indexActif()).toBe(-1);

    const geste = ecran.chercherUnProduit(' met ');
    http.expectOne((r) => r.url === urlApi(`${USAGER}/produits`) && r.params.get('terme') === 'met')
      .flush([produit, { ...produit, code: 'DIN-2' }]);
    await geste;
    expect(ecran.annonceDesProduits()).toContain('2 produit(s)');
    expect(ecran.optionActive()).toBeNull();
    ecran.naviguerDansLesProduits(touche('ArrowDown'));
    expect(ecran.optionActive()).toBe('produit-0');
    ecran.naviguerDansLesProduits(touche('ArrowUp'));
    expect(ecran.indexActif()).toBe(1);
    ecran.naviguerDansLesProduits(touche('Enter'));
    expect(ecran.formMedicament['codeProduit']).toBe('DIN-2');
    expect(ecran.produits()).toEqual([]);
  });

  it('Échap referme la liste des produits sans rien choisir', async () => {
    const geste = ecran.chercherUnProduit('met');
    http.expectOne((r) => r.url === urlApi(`${USAGER}/produits`)).flush([produit]);
    await geste;
    ecran.naviguerDansLesProduits(touche('Escape'));
    expect(ecran.produits()).toEqual([]);
    expect(ecran.formMedicament['codeProduit']).toBe('');
  });

  it('demande la dérogation pour la seule allergie médicamenteuse opposable', () => {
    const pour = (denomination: string): boolean => {
      ecran.formMedicament['denomination'] = denomination;
      return ecran.derogationRequise();
    };
    expect(pour('pé')).toBeFalse();
    expect(pour('Pénicilline V')).toBeTrue();
    expect(pour('Pollen')).toBeFalse();
  });

  it('consigne un médicament; le prescripteur ne part que si la source l’exige', async () => {
    const saisie = { denomination: 'Metformine', posologie: '500 mg', voie: 'v', prescripteur: 'Dre B' };
    Object.assign(ecran.formMedicament, saisie, { source: 's-libre' });
    const sans = await repondre(ecran.enregistrerLeMedicament(), '/medication', [ligne]);
    Object.assign(ecran.formMedicament, saisie, { source: 's-med' });
    const avec = await repondre(ecran.enregistrerLeMedicament(), '/medication', [ligne, ligne]);

    expect([sans['prescripteur'], avec['prescripteur']]).toEqual([null, 'Dre B']);
    expect(ecran.compte('medication')).toBe(2);
    expect(ecran.formMedicament['source']).toBe('s-med');
    expect(ecran.formMedicament['denomination']).toBe('');
  });

  it('arrête un traitement avec son motif', async () => {
    const corps = await repondre(ecran.arreter(ligne, { motif: 'Intolérance' }), '/medication/m-1/arret', []);
    expect(corps['motif']).toBe('Intolérance');
    expect(ecran.compte('medication')).toBe(0);
    expect(ecran.annonce()).toBe('Traitement arrêté.');
  });

  it('consigne une consultation sans envoyer de mesure vide', async () => {
    Object.assign(ecran.formConsultation, { type: 't-1', motif: 'Suivi', poids: 70 });
    const corps = await repondre(ecran.enregistrerLaConsultation(), '/consultations', { ...consultation, identifiant: 'c-2' });
    expect(corps['consultationRectifiee']).toBeNull();
    expect(corps['signesVitaux']).toEqual(jasmine.objectContaining({ poids: 70, temperature: null }));
    expect(ecran.compte('consultations')).toBe(2);
  });

  it('rectifie une consultation : reprend ses valeurs, la cite, puis recharge le dossier', async () => {
    ecran.rectifier(consultation);
    expect(ecran.saisieOuverte()).toBe('consultation');
    expect(ecran.formConsultation['realiseeA']).toBe('2026-02-03');
    const geste = ecran.enregistrerLaConsultation();
    const requete = http.expectOne(urlApi(`${USAGER}/consultations`));
    expect((requete.request.body as Record<string, unknown>)['consultationRectifiee']).toBe('c-1');
    requete.flush(consultation);
    await tour();
    http.expectOne(urlApi(USAGER)).flush(dossier);
    await geste;
    expect(ecran.compte('consultations')).toBe(1);
  });

  it('clôt une consultation; une suite vide part comme absente, et l’annonce le dit', async () => {
    const corps = await repondre(
      ecran.clore(consultation, { constat: 'Stable', niveau: 'courant', suite: '' }),
      '/consultations/c-1/cloture',
      consultation,
    );
    expect(corps).toEqual({ constat: 'Stable', niveauDUrgence: 'courant', suite: null });
    expect(ecran.annonce()).toBe('Consultation conclue.');
  });

  it('un refus du serveur laisse le geste ouvert, sans annonce', async () => {
    const geste = ecran.clore(consultation, { constat: 'Stable', niveau: 'courant', suite: '' });
    await tour();
    http.expectOne(urlApi(`${USAGER}/consultations/c-1/cloture`)).flush({}, { status: 422, statusText: 'Refusé' });
    await geste;
    expect(ecran.annonce()).toBe('');
  });

  it('un dossier introuvable se dit, sans compter de lignes', async () => {
    fixture.componentRef.setInput('identifiant', 'u-2');
    fixture.detectChanges();
    http.expectOne(urlApi('/api/usagers/u-2/sante')).flush({}, { status: 404, statusText: 'Absent' });
    await tour();
    expect(TestBed.inject(ServiceSante).estIntrouvable()).toBeTrue();
    expect(ecran.compte('problemes')).toBe(0);
    expect(ecran.derogationRequise()).toBeFalse();
  });
});

/**
 * Chaque geste d'une ligne nomme ce qu'il touche (WCAG 2.4.6) : dix « Résoudre » identiques ne disent pas
 * lequel on s'apprête à activer. Le texte visible reste contenu dans le nom accessible (2.5.3), pour qu'une
 * commande vocale « Résoudre » atteigne le bouton.
 */
describe('Dossier de santé — noms accessibles des gestes de ligne', () => {
  it('chaque bouton de ligne porte son sujet, et son texte visible est contenu dans ce nom', async () => {
    TestBed.configureTestingModule({
      imports: [DossierSante],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(DossierSante);
    fixture.componentRef.setInput('identifiant', 'u-1');
    fixture.detectChanges();
    const base = { constateA: '2026-01-01T12:00:00Z', statut: 'ACTIF', statutLibelle: 'Actif', consignePar: 'inf.a',
      consigneA: '2026-01-01T12:00:00Z', actif: true };
    const allergie = { categorie: 'c', categorieLibelle: 'Médicament', criticite: 'k', criticiteLibelle: 'Sévère', gravite: 2,
      statut: 'CONFIRMEE', statutLibelle: 'Confirmée', opposable: false, consigneeA: '2026-01-01T12:00:00Z', consigneePar: 'inf.a' };
    const medicament = { posologie: '1 co', voie: 'v', voieLibelle: 'Orale', source: 's', sourceLibelle: 'Prescrit',
      debutA: '2026-01-01T12:00:00Z', active: true, derogee: false, consigneeA: '2026-01-01T12:00:00Z', consigneePar: 'inf.a' };
    const consultation = { type: 't', typeLibelle: 'Visite', realiseeA: '2026-02-03T12:00:00Z', consigneeA: '2026-02-03T12:00:00Z',
      auteur: 'inf.a', signesVitaux: { lignes: [] }, problemesFiges: [], medicationFigee: [], allergiesFigees: [] };
    const dossier = {
      problemes: [{ ...base, identifiant: 'p-1', libelle: 'Diabète' }, { ...base, identifiant: 'p-2', libelle: 'Asthme' }],
      allergies: { statut: { etat: 'DOCUMENTE', libelle: 'Documentées', questionPosee: true },
        allergies: [{ ...allergie, identifiant: 'a-1', substance: 'Latex' }, { ...allergie, identifiant: 'a-2', substance: 'Iode' }] },
      medication: [{ ...medicament, identifiant: 'm-1', denomination: 'Metformine' }, { ...medicament, identifiant: 'm-2', denomination: 'Ramipril' }],
      consultations: [
        { ...consultation, identifiant: 'c-1', motif: 'Suivi', statut: 'EN_COURS' },
        { ...consultation, identifiant: 'c-2', motif: 'Chute', statut: 'CLOSE' },
      ],
    };
    await new Promise((suite) => setTimeout(suite));
    http.expectOne(urlApi('/api/usagers/u-1/sante')).flush(dossier);
    http.match((requete) => requete.url.includes('/api/referentiels/')).forEach((requete) => requete.flush([]));
    http.expectOne(urlApi('/api/sante/volets-permis')).flush({ problemes: true, allergies: true, medication: true, consultations: true });
    await new Promise((suite) => setTimeout(suite));
    http.expectOne(urlApi('/api/usagers/u-1/sante/chronologie')).flush([]);
    await new Promise((suite) => setTimeout(suite));
    fixture.detectChanges();

    const gestes = [...(fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('.ligne__actions button')]
      .map((bouton) => ({ nom: bouton.getAttribute('aria-label')!, visible: bouton.textContent!.trim() }));
    expect(gestes.map(({ nom }) => nom)).toEqual([
      'Résoudre « Diabète »', 'Signaler une erreur sur « Diabète »',
      'Résoudre « Asthme »', 'Signaler une erreur sur « Asthme »',
      'Infirmer l’allergie à « Latex »', 'Requalifier l’allergie à « Latex »',
      'Infirmer l’allergie à « Iode »', 'Requalifier l’allergie à « Iode »',
      'Arrêter « Metformine »', 'Arrêter « Ramipril »',
      'Conclure la consultation « Suivi »', 'Rectifier la consultation « Chute »',
    ]);
    expect(new Set(gestes.map(({ nom }) => nom)).size).toBe(gestes.length);
    gestes.forEach(({ nom, visible }) => expect(nom).withContext(visible).toContain(visible));
    http.verify();
  });
});
