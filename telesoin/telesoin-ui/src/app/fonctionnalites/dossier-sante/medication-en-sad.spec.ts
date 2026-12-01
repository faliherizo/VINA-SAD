import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { MedicationEnSad } from './medication-en-sad';
import { Administration, MedicationEnSad as VueDeLaMedication, Observation } from './service-medication-en-sad';

/**
 * Addenda 1, Q40 (ADR-0176) : la médication en SAD au dossier — administrations prévues, données, non données,
 * documentées ou corrigées par addendum; suivi infirmier avec réaction versée au volet et tâche de suivi. Rien du
 * circuit pharmaceutique.
 */
describe('Médication en SAD au dossier', () => {
  let http: HttpTestingController;
  let succes: jasmine.Spy;

  const ADRESSE = urlApi('/api/usagers/u-1/sante/suivi-de-la-medication');
  const ORALE = { id: 'v-orale', code: 'ORALE', libelle: 'Voie orale', active: true };
  const INHALEE = { id: 'v-inhalee', code: 'INHALEE', libelle: 'Voie inhalée', active: true };
  const RETIREE = { id: 'v-retiree', code: 'RECTALE', libelle: 'Voie rectale', active: false };
  const CONFORME = { id: 'a-conforme', code: 'PRISE_CONFORME', libelle: 'Prise conforme', active: true };
  const REFUS = { id: 'a-refus', code: 'REFUS', libelle: 'Refus de la personne', active: true };

  function administration(identifiant: string, valeurs: Partial<Administration>): Administration {
    return {
      identifiant, medicament: 'm-1', denomination: 'Metoprolol 50 mg', issue: 'DONNEE', etat: 'CONSIGNEE',
      administreeA: '2026-12-01T13:00:00Z', dose: '1 comprimé', voie: ORALE, consigneePar: 'inf.annie',
      consigneeA: '2026-12-01T13:05:00Z', ...valeurs,
    };
  }

  function observation(identifiant: string, valeurs: Partial<Observation>): Observation {
    return {
      identifiant, medicament: 'm-1', denomination: 'Metoprolol 50 mg', observeeA: '2026-12-01T13:30:00Z',
      adhesion: CONFORME, ecart: false, consigneePar: 'inf.annie', consigneeA: '2026-12-01T13:35:00Z', ...valeurs,
    };
  }

  const PREVUE = administration('ad-prevue', { issue: 'PREVUE', etat: 'A_FAIRE', administreeA: null,
    prevueA: '2026-12-01T20:00:00Z' });
  const DONNEE = administration('ad-donnee', { realise: 'ad-ancienne' });
  const REALISEE = administration('ad-ancienne', { issue: 'PREVUE', etat: 'REALISEE', administreeA: null,
    prevueA: '2026-12-01T13:00:00Z', realiseePar: 'ad-donnee' });
  const CORRIGEE = administration('ad-corrigee', { etat: 'CORRIGEE', corrigeePar: 'ad-addendum' });
  const ADDENDUM = administration('ad-addendum', { issue: 'NON_DONNEE', administreeA: null, dose: null,
    motif: 'Refus : nausées', corrige: 'ad-corrigee', motifDeCorrection: 'Consignée donnée par erreur' });
  const SANS_HEURE = administration('ad-sans-heure', { issue: 'NON_DONNEE', administreeA: null, dose: null,
    motif: 'Absente' });
  const ECART = observation('ob-ecart', { adhesion: REFUS, ecart: true, effetsSecondaires: 'Somnolence',
    reaction: 'Urticaire', intervention: 'Médecin avisé', allergie: 'al-1', tache: 'ta-1' });
  const OBS_CORRIGEE = observation('ob-corrigee', { medicament: null, denomination: null, corrigeePar: 'ob-addendum' });
  const OBS_ADDENDUM = observation('ob-addendum', { corrige: 'ob-corrigee', motifDeCorrection: 'Adhésion mal saisie' });

  const VUE: VueDeLaMedication = {
    usager: 'u-1',
    medicaments: [
      { identifiant: 'm-1', denomination: 'Metoprolol 50 mg', posologie: '1 comprimé par jour', voie: ORALE, actif: true },
      { identifiant: 'm-2', denomination: 'Salbutamol', posologie: '2 inhalations au besoin', voie: INHALEE, actif: true },
      { identifiant: 'm-3', denomination: 'Ancien', posologie: '—', voie: RETIREE, actif: false },
    ],
    voies: [ORALE, INHALEE],
    adhesions: [
      { id: CONFORME.id, code: CONFORME.code, libelle: CONFORME.libelle, estUnEcart: false },
      { id: REFUS.id, code: REFUS.code, libelle: REFUS.libelle, estUnEcart: true },
    ],
    administrations: [PREVUE, DONNEE, REALISEE, CORRIGEE, ADDENDUM, SANS_HEURE],
    observations: [ECART, OBS_ADDENDUM, OBS_CORRIGEE],
  };
  const VIDE: VueDeLaMedication = { usager: 'u-1', medicaments: [], voies: [ORALE], adhesions: [], administrations: [],
    observations: [] };

  function monter(peutConsigner = true): ComponentFixture<MedicationEnSad> {
    const fixture = TestBed.createComponent(MedicationEnSad);
    fixture.componentRef.setInput('usager', 'u-1');
    fixture.componentRef.setInput('peutConsigner', peutConsigner);
    fixture.detectChanges();
    return fixture;
  }

  async function stable(fixture: ComponentFixture<MedicationEnSad>): Promise<void> {
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function page(fixture: ComponentFixture<MedicationEnSad>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function bouton(fixture: ComponentFixture<MedicationEnSad>, texte: string, rang = 0): HTMLButtonElement {
    return [...page(fixture).querySelectorAll('button')].filter((un) => un.textContent?.trim() === texte)[rang];
  }

  function boutonNomme(fixture: ComponentFixture<MedicationEnSad>, nom: string): HTMLButtonElement {
    return page(fixture).querySelector<HTMLButtonElement>(`button[aria-label="${nom}"]`)!;
  }

  async function saisir(fixture: ComponentFixture<MedicationEnSad>, selecteur: string, valeur: string): Promise<void> {
    const champ = page(fixture).querySelector<HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    await stable(fixture);
  }

  async function cocher(fixture: ComponentFixture<MedicationEnSad>, nom: string): Promise<void> {
    const caseACocher = page(fixture).querySelector<HTMLInputElement>(`input[name="${nom}"]`)!;
    caseACocher.click();
    await stable(fixture);
  }

  async function soumettre(fixture: ComponentFixture<MedicationEnSad>): Promise<void> {
    page(fixture).querySelector('form')!.dispatchEvent(new Event('submit'));
    await stable(fixture);
  }

  async function lu(fixture: ComponentFixture<MedicationEnSad>, vue: VueDeLaMedication): Promise<void> {
    http.expectOne(ADRESSE).flush(vue);
    await stable(fixture);
  }

  function options(fixture: ComponentFixture<MedicationEnSad>, selecteur: string): string[] {
    return [...page(fixture).querySelectorAll(`${selecteur} option`)].map((option) => option.textContent?.trim() ?? '');
  }

  beforeEach(() => {
    succes = jasmine.createSpy('succes');
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: Notifications, useValue: { succes } }],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('montre administrations et suivi : états, doses, motifs, addenda, suites; jamais le circuit pharmaceutique', async () => {
    const fixture = monter();
    await lu(fixture, VUE);

    const texte = page(fixture).textContent ?? '';
    const lignes = [...page(fixture).querySelectorAll('li')].map((ligne) => ligne.textContent ?? '');
    expect(lignes[0]).toContain('Metoprolol 50 mg — Prise prévue');
    expect(lignes[0]).toContain('À faire');
    expect(lignes[0]).toContain('Prévue le');
    expect(lignes[1]).toContain('Consignée');
    expect(lignes[1]).toContain('1 comprimé — Voie orale');
    expect(lignes[1]).toContain('Administrée le');
    expect(lignes[2]).toContain('Documentée');
    expect(lignes[3]).toContain('Corrigée par addendum');
    expect(lignes[4]).toContain('Non donnée');
    expect(lignes[4]).toContain('Motif : Refus : nausées');
    expect(lignes[4]).toContain('Addendum : Consignée donnée par erreur');
    expect(lignes[5]).not.toContain('Prévue le');
    expect(lignes[6]).toContain('Refus de la personne');
    expect(lignes[6]).toContain('Écart');
    expect(lignes[6]).toContain('Effets secondaires : Somnolence');
    expect(lignes[6]).toContain('Réaction observée : Urticaire');
    expect(lignes[6]).toContain('Intervention : Médecin avisé');
    expect(lignes[6]).toContain('Réaction versée au volet allergique.');
    expect(lignes[6]).toContain('Tâche de suivi ouverte.');
    expect(lignes[7]).toContain('Sans écart');
    expect(lignes[7]).toContain('Addendum : Adhésion mal saisie');
    expect(lignes[8]).toContain('Toute la médication');
    expect(lignes[8]).toContain('Corrigée par addendum');
    expect(texte).toContain('La validation, la préparation et la distribution pharmaceutiques ne sont pas tenues ici.');
    expect(bouton(fixture, 'Documenter')).toBeDefined();
    expect(page(fixture).querySelectorAll('button[aria-label^="Corriger"]').length)
      .withContext('ni les corrigées ni la prise réalisée ne se corrigent').toBe(6);
  });

  it('avant la lecture, aucune liste n’est proposée', async () => {
    const fixture = monter();
    const composant = fixture.componentInstance;
    expect(composant['actifs']()).toEqual([]);
    expect(composant['medicamentsProposes']()).toEqual([]);
    expect(composant['voiesProposees']()).toEqual([]);
    await lu(fixture, VIDE);
  });

  it('vide, sans droit de consigner : le dit, sans bouton; lecture refusée : la carte le dit', async () => {
    const fixture = monter(false);
    await lu(fixture, VIDE);
    expect(page(fixture).textContent).toContain("Aucune administration n'est consignée au dossier.");
    expect(page(fixture).textContent).toContain("Aucun suivi de la médication n'est consigné au dossier.");
    expect(page(fixture).textContent).not.toContain('Aucun médicament actif');
    expect(page(fixture).querySelectorAll('button').length).toBe(0);

    const refusee = monter();
    http.expectOne(ADRESSE).flush('refus', { status: 403, statusText: 'Forbidden' });
    await stable(refusee);
    expect(page(refusee).textContent).toContain('La médication en SAD ne peut pas être lue pour le moment.');
    expect(page(refusee).querySelectorAll('button').length).toBe(0);
  });

  it('sans médicament actif : l’administration est désactivée et l’écran dit pourquoi', async () => {
    const fixture = monter();
    await lu(fixture, VIDE);
    expect(page(fixture).textContent).toContain('Aucun médicament actif au profil');
    expect(bouton(fixture, 'Consigner une administration').disabled).toBeTrue();
    bouton(fixture, 'Consigner une administration').click();
    await stable(fixture);
  });

  it('consigne une prise donnée; la voie suit le médicament choisi; incomplète, elle se dit', async () => {
    const fixture = monter();
    await lu(fixture, VUE);
    bouton(fixture, 'Consigner une administration').click();
    await stable(fixture);
    expect(options(fixture, '#administration-medicament')).not.toContain('Ancien — —');
    expect(options(fixture, '#administration-issue')).toEqual(['Prise prévue', 'Donnée', 'Non donnée']);

    await saisir(fixture, '#administration-medicament', 'm-2');
    expect((page(fixture).querySelector('#administration-voie') as HTMLSelectElement).value).toBe('v-inhalee');
    await saisir(fixture, '#administration-dose', '');
    await soumettre(fixture);
    expect(page(fixture).textContent).toContain("Indiquez le médicament et, selon l'issue, l'heure et la dose, ou le motif.");

    await saisir(fixture, '#administration-dose', '2 inhalations');
    await soumettre(fixture);
    const requete = http.expectOne(`${ADRESSE}/administrations`);
    expect(requete.request.body).toEqual(jasmine.objectContaining({ medicament: 'm-2', issue: 'DONNEE',
      voie: 'v-inhalee', dose: '2 inhalations' }));
    requete.flush(VUE);
    await stable(fixture);
    expect(succes).toHaveBeenCalledWith('Administration consignée.');
    expect(page(fixture).querySelector('form')).toBeNull();
  });

  it('prévoit une prise, puis une non donnée exige son motif; un refus du serveur garde le formulaire', async () => {
    const fixture = monter();
    await lu(fixture, VUE);
    bouton(fixture, 'Consigner une administration').click();
    await stable(fixture);
    await saisir(fixture, '#administration-issue', 'PREVUE');
    expect(page(fixture).querySelector('#administration-prevue-a')).not.toBeNull();
    await soumettre(fixture);
    expect(page(fixture).querySelector('#erreur-medication-en-sad')).not.toBeNull();
    await saisir(fixture, '#administration-prevue-a', '2026-12-01T20:00');
    await saisir(fixture, '#administration-dose', '1 comprimé');
    await soumettre(fixture);
    http.expectOne(`${ADRESSE}/administrations`).flush(VUE);
    await stable(fixture);

    bouton(fixture, 'Consigner une administration').click();
    await stable(fixture);
    await saisir(fixture, '#administration-issue', 'NON_DONNEE');
    expect(page(fixture).querySelector('#administration-dose')).toBeNull();
    await soumettre(fixture);
    expect(page(fixture).querySelector('#erreur-medication-en-sad')).not.toBeNull();
    await saisir(fixture, '#administration-motif', 'Absente');
    await soumettre(fixture);
    http.expectOne(`${ADRESSE}/administrations`).flush('refus', { status: 403, statusText: 'Forbidden' });
    await stable(fixture);
    expect(page(fixture).querySelector('form')).not.toBeNull();
    bouton(fixture, 'Annuler').click();
    await stable(fixture);
    expect(page(fixture).querySelector('form')).toBeNull();
  });

  it('documente une prise prévue : le médicament est figé, l’issue donnée ou non donnée', async () => {
    const fixture = monter();
    await lu(fixture, VUE);
    boutonNomme(fixture, 'Documenter la prise prévue de Metoprolol 50 mg').click();
    await stable(fixture);
    expect(page(fixture).textContent).toContain('Documenter la prise prévue de Metoprolol 50 mg');
    expect((page(fixture).querySelector('#administration-medicament') as HTMLSelectElement).disabled).toBeTrue();
    expect(options(fixture, '#administration-issue')).toEqual(['Donnée', 'Non donnée']);
    await soumettre(fixture);
    const requete = http.expectOne(`${ADRESSE}/administrations`);
    expect(requete.request.body).toEqual(jasmine.objectContaining({ realise: 'ad-prevue', issue: 'DONNEE',
      prevueA: '2026-12-01T20:00:00.000Z' }));
    requete.flush(VUE);
    await stable(fixture);
  });

  it('corrige par addendum : le motif est exigé, la nature est gardée', async () => {
    const fixture = monter();
    await lu(fixture, VUE);
    page(fixture).querySelectorAll<HTMLButtonElement>('button[aria-label^="Corriger l\'administration"]')[1].click();
    await stable(fixture);
    expect(page(fixture).textContent).toContain("Corriger l'administration de Metoprolol 50 mg par addendum");
    expect(options(fixture, '#administration-issue')).toEqual(['Donnée', 'Non donnée']);
    await soumettre(fixture);
    expect(page(fixture).textContent).toContain("Dites pourquoi l'addendum corrige.");
    await saisir(fixture, '#administration-motif-de-correction', 'Dose mal saisie');
    await soumettre(fixture);
    const requete = http.expectOne(`${ADRESSE}/administrations`);
    expect(requete.request.body).toEqual(jasmine.objectContaining({
      correction: { corrige: 'ad-donnee', motif: 'Dose mal saisie' } }));
    requete.flush(VUE);
    await stable(fixture);

    page(fixture).querySelectorAll<HTMLButtonElement>('button[aria-label^="Corriger l\'administration"]')[0].click();
    await stable(fixture);
    expect(options(fixture, '#administration-issue')).withContext('une prévision corrige une prévision')
      .toEqual(['Prise prévue']);
    bouton(fixture, 'Annuler').click();
    await stable(fixture);
  });

  it('consigne un suivi : adhésion exigée, réaction versée au volet, tâche de suivi', async () => {
    const fixture = monter();
    await lu(fixture, VUE);
    bouton(fixture, 'Consigner un suivi').click();
    await stable(fixture);
    expect(options(fixture, '#suivi-medicament')[0]).toBe('Toute la médication');
    await soumettre(fixture);
    expect(page(fixture).textContent).toContain("Indiquez l'heure de l'observation et l'adhésion observée.");

    await saisir(fixture, '#suivi-adhesion', 'a-refus');
    await saisir(fixture, '#suivi-reaction', 'Urticaire');
    await saisir(fixture, '#suivi-intervention', 'Médecin avisé');
    await cocher(fixture, 'verserLAllergie');
    http.expectOne(urlApi('/api/referentiels/categorie-d-allergie')).flush([{ id: 'c-1', code: 'MEDICAMENT',
      libelle: 'Médicament', active: true }]);
    http.expectOne(urlApi('/api/referentiels/criticite-d-allergie')).flush([{ id: 'k-1', code: 'MODEREE',
      libelle: 'Modérée', active: true }]);
    await stable(fixture);
    await saisir(fixture, '#suivi-substance', 'Metoprolol');
    await saisir(fixture, '#suivi-categorie', 'c-1');
    await saisir(fixture, '#suivi-criticite', 'k-1');
    await cocher(fixture, 'ouvrirUneSuite');
    await saisir(fixture, '#suivi-libelle', 'Réévaluer la peau');
    await saisir(fixture, '#suivi-echeance', '2026-12-02T09:00');
    await soumettre(fixture);
    const requete = http.expectOne(`${ADRESSE}/observations`);
    expect(requete.request.body).toEqual(jasmine.objectContaining({
      adhesion: 'a-refus', allergie: { substance: 'Metoprolol', categorie: 'c-1', criticite: 'k-1' },
      suite: jasmine.objectContaining({ libelle: 'Réévaluer la peau' }),
    }));
    requete.flush(VUE);
    await stable(fixture);
    expect(succes).toHaveBeenCalledWith('Suivi de la médication consigné.');

    bouton(fixture, 'Consigner un suivi').click();
    await stable(fixture);
    await cocher(fixture, 'verserLAllergie');
    await cocher(fixture, 'verserLAllergie');
    await cocher(fixture, 'verserLAllergie');
    expect(options(fixture, '#suivi-categorie')).toContain('Médicament');
    await saisir(fixture, '#suivi-adhesion', 'a-conforme');
    await soumettre(fixture);
    http.expectOne(`${ADRESSE}/observations`).flush('refus', { status: 422, statusText: 'Unprocessable Entity' });
    await stable(fixture);
    expect(page(fixture).querySelector('form')).not.toBeNull();
  });

  it('les listes d’allergie indisponibles restent vides; un suivi se corrige par addendum motivé', async () => {
    const fixture = monter();
    await lu(fixture, VUE);
    bouton(fixture, 'Consigner un suivi').click();
    await stable(fixture);
    await cocher(fixture, 'verserLAllergie');
    http.expectOne(urlApi('/api/referentiels/categorie-d-allergie')).flush('x', { status: 503, statusText: 'Indisponible' });
    http.expectOne(urlApi('/api/referentiels/criticite-d-allergie')).flush([]);
    await stable(fixture);
    expect(options(fixture, '#suivi-categorie')).toEqual(['Choisir']);
    bouton(fixture, 'Annuler').click();
    await stable(fixture);

    page(fixture).querySelector<HTMLButtonElement>('button[aria-label^="Corriger le suivi"]')!.click();
    await stable(fixture);
    expect(page(fixture).textContent).toContain('par addendum');
    expect(page(fixture).querySelector('input[name="verserLAllergie"]')).toBeNull();
    expect((page(fixture).querySelector('#suivi-adhesion') as HTMLSelectElement).value).toBe('a-refus');
    await soumettre(fixture);
    expect(page(fixture).textContent).toContain("Dites pourquoi l'addendum corrige.");
    await saisir(fixture, '#suivi-motif-de-correction', 'Adhésion mal saisie');
    await soumettre(fixture);
    const requete = http.expectOne(`${ADRESSE}/observations`);
    expect(requete.request.body).toEqual(jasmine.objectContaining({
      correction: { corrige: 'ob-ecart', motif: 'Adhésion mal saisie' }, allergie: null, suite: null }));
    requete.flush(VUE);
    await stable(fixture);
  });
});
