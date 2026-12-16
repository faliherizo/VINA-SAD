import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { Notifications } from '../../noyau/notifications';
import { occurrence } from './agenda-d-essai.spec';
import { Continuite } from './continuite';
import {
  ApercuDeTransfert, ElementDeCharge, MOTIF_DE_SUSPENSION, MOTIF_DE_TRANSFERT, OccurrenceARemplacer,
  PropositionDeContinuite, Remplacant, ServiceContinuite, Suspension, Transfert,
} from './service-continuite';
import { Conflit, SERVICE_OFFERT, ServicePlanification } from './service-planification';
import { commeLApi } from '../../noyau/reponses-de-l-api.spec';

const choix = (id: string, libelle: string, active = true) => ({ id, code: id.toUpperCase(), libelle, active });
const affiche = (id: string, libelle: string) => ({ id, code: id.toUpperCase(), libelle });

const EQUIPES = [
  { identifiant: 'e-1', libelle: 'SAD Gaspé-Nord', membres: ['inf.tremblay', 'ts.cote'] },
  { identifiant: 'e-2', libelle: 'SAD Gaspé-Sud', membres: ['ts.cote', 'inf.roy'] },
];

const A_REMPLACER: OccurrenceARemplacer[] = [
  { occurrence: occurrence(), indisponible: true },
  { occurrence: occurrence({ identifiant: 'o-2', debut: '11:00', usager: null, participants: [] }), indisponible: false },
];

const AVERTISSEMENT: Conflit = { intervenant: 'inf.roy', nature: 'HORS_QUART', gravite: 'AVERTISSEMENT',
  libelle: 'Hors quart', detail: 'Le quart finit à 08:00.' };

const REMPLACANTS: Remplacant[] = [
  { intervenant: 'inf.roy', proposable: true, conflits: [AVERTISSEMENT], memeTerritoire: true, trajetMinutes: 12 },
  { intervenant: 'ts.cote', proposable: true, conflits: [], memeTerritoire: false },
  { intervenant: 'inf.gagnon', proposable: false, memeTerritoire: false, trajetMinutes: 40,
    conflits: [{ ...AVERTISSEMENT, intervenant: 'inf.gagnon', gravite: 'BLOCAGE', libelle: 'Absent', detail: 'Congé' }] },
];

const USAGER = { identifiant: 'u-1', nomAffichage: 'Tremblay, Louise' };

const EN_COURS: Suspension = {
  identifiant: 's-1', usager: 'u-1', motif: affiche('hospitalisation', 'Hospitalisation'), precision: null,
  du: '2026-12-01', au: null, services: [], par: 'chef.cote', le: '2026-11-30', enCours: true, reprise: null,
  nombreSuspendues: 3, nombreReprises: 0, occurrences: [],
};
const REPRISE: Suspension = {
  ...EN_COURS, identifiant: 's-0', du: '2026-10-01', au: '2026-10-15', services: [affiche('plaie', 'Soins de plaie'),
    affiche('hygiene', 'Hygiène')], enCours: false, nombreReprises: 2,
  reprise: { le: '2026-10-16', note: 'Retour à domicile', par: 'chef.cote', enregistreeA: '2026-10-16T09:00' },
};
// La précision saisie à la suspension se relit à sa ligne, comme celle d'un transfert.
const REPRISE_SANS_NOTE: Suspension = { ...REPRISE, identifiant: 's-00', precision: 'Chirurgie prévue',
  reprise: { ...REPRISE.reprise!, note: null } };

function element(identifiant: string, valeurs: Partial<ElementDeCharge>): ElementDeCharge {
  return { nature: 'SUIVI', libelleNature: 'Suivi', identifiant, usager: 'u-1', libelle: 'Tremblay, Louise',
    transferable: true, empechement: null, avertissements: [], ...valeurs };
}

function apercu(valeurs: Partial<ApercuDeTransfert> = {}): ApercuDeTransfert {
  return {
    sortant: 'inf.tremblay', entrant: 'inf.roy', usager: null, dateDEffet: '2026-12-07', enBloc: true,
    elements: [
      element('el-1', { avertissements: [AVERTISSEMENT] }),
      element('el-2', { nature: 'OCCURRENCE', libelleNature: 'Intervention', libelle: '2026-12-08 à 09:00',
        transferable: false, empechement: 'Déjà rendue', avertissements: [{ ...AVERTISSEMENT, libelle: 'Ignoré' }] }),
    ],
    transferables: 1, laissesEnPlace: 1, avertissements: 1, naturesNonOffertes: ['Plan d’intervention'], jusquAu: null,
    derogeable: false,
    ...valeurs,
  };
}

const TRANSFERT: Transfert = commeLApi<Transfert>({
  identifiant: 't-1', sortant: 'inf.tremblay', entrant: 'inf.roy', usager: null, dateDEffet: '2026-12-07', enBloc: true,
  motif: affiche('depart', 'Départ'), precision: 'Retraite', motifDAcceptation: null, par: 'chef.cote',
  le: '2026-12-02', transferes: 4, laissesEnPlace: 1, elements: [], jusquAu: null, retourDe: null, rendu: false,
});
const TRANSFERT_USAGER: Transfert = { ...TRANSFERT, identifiant: 't-2', usager: 'u-1', enBloc: false, precision: null,
  transferes: 1, laissesEnPlace: 0 };

const TEMPORAIRE: Transfert = { ...TRANSFERT, identifiant: 't-3', jusquAu: '2026-12-11', transferes: 2, laissesEnPlace: 0 };
const RENDU: Transfert = { ...TEMPORAIRE, identifiant: 't-4', rendu: true };
const RETOUR: Transfert = { ...TRANSFERT, identifiant: 't-5', sortant: 'inf.roy', entrant: 'inf.tremblay',
  retourDe: 't-4', transferes: 1, laissesEnPlace: 0 };

const LONGUE: PropositionDeContinuite = {
  absence: 'a-1', intervenant: 'inf.tremblay', type: affiche('vacances', 'Vacances'), du: '2026-12-01',
  au: '2026-12-11', jours: 11, seuil: 5, voie: 'TRANSFERT_TEMPORAIRE', reaffecterDu: '2026-12-02',
  reaffecterAu: '2026-12-02', transfererDu: '2026-12-03', transfererAu: '2026-12-11',
};
const COURTE: PropositionDeContinuite = {
  ...LONGUE, absence: 'a-2', type: affiche('maladie', 'Maladie'), du: '2026-12-15', au: '2026-12-16', jours: 2,
  voie: 'REAFFECTATION_A_L_OCCURRENCE', reaffecterDu: '2026-12-15', reaffecterAu: '2026-12-16', transfererDu: null,
  transfererAu: null,
};

/** Continuité des suivis : remplacer, suspendre puis reprendre, transférer une charge (critères 2.7, 5.5, 5.11, 5.12). */
describe('Continuité des suivis', () => {
  let continuite: jasmine.SpyObj<ServiceContinuite>;
  let planification: jasmine.SpyObj<ServicePlanification>;
  let fixture: ComponentFixture<Continuite>;
  let succes: jasmine.Spy;

  const page = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const textes = (selecteur: string): string[] =>
    [...page().querySelectorAll(selecteur)].map((element) => element.textContent!.replace(/\s+/g, ' ').trim());
  const bouton = (texte: string): HTMLButtonElement =>
    [...page().querySelectorAll<HTMLButtonElement>('button')].find((b) => b.textContent?.trim() === texte)!;
  const statut = (): string | null | undefined => page().querySelector('[role="status"]')?.textContent;
  const alerte = (section: string): string[] => textes(`section[aria-labelledby="${section}"] [role="alert"]`);

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((suite) => setTimeout(suite));
      fixture.detectChanges();
    }
  }

  async function saisir(selecteur: string, valeur: string): Promise<void> {
    const champ = page().querySelector<HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    await stabiliser();
  }

  /** US-635 : les suggestions d'une combobox, après la pause de frappe de 250 ms. */
  async function suggestions(identifiant: string, saisie: string): Promise<string[]> {
    await saisir(`#${identifiant}`, saisie);
    await new Promise((fin) => setTimeout(fin, 300));
    await stabiliser();
    return [...page().querySelectorAll(`#${identifiant}-suggestions [role="option"]`)]
      .map((option) => option.textContent!.replace(/\s+/g, ' ').trim());
  }

  async function cliquer(element: HTMLElement): Promise<void> {
    element.click();
    await stabiliser();
  }

  async function monter(): Promise<void> {
    fixture = TestBed.createComponent(Continuite);
    fixture.detectChanges();
    await stabiliser();
  }

  async function afficherLesInterventions(): Promise<void> {
    await monter();
    await saisir('#remplacer-sortant', 'inf.tremblay');
    await cliquer(bouton('Afficher ses interventions'));
  }

  async function choisirLUsager(): Promise<void> {
    await saisir('#continuite-terme', 'Tremblay');
    await cliquer(bouton('Rechercher'));
    await cliquer(bouton('Choisir Tremblay, Louise'));
  }

  async function preparerLeTransfert(): Promise<void> {
    await saisir('#transfert-sortant', 'inf.tremblay');
    await saisir('#transfert-entrant', 'inf.roy');
    await saisir('#transfert-date', '2026-12-07');
    await saisir('#transfert-motif', 'depart');
  }

  beforeEach(() => {
    continuite = jasmine.createSpyObj<ServiceContinuite>('ServiceContinuite', [
      'aRemplacer', 'remplacants', 'remplacer', 'suspendre', 'suspensions', 'reprendre', 'apercu', 'transferer', 'transferts',
      'propositions', 'rendre',
    ]);
    planification = jasmine.createSpyObj<ServicePlanification>('ServicePlanification',
      ['equipes', 'referentiel', 'rechercherDesUsagers']);
    planification.equipes.and.resolveTo(EQUIPES);
    planification.referentiel.and.callFake((type) => Promise.resolve({
      [MOTIF_DE_TRANSFERT]: [choix('depart', 'Départ'), choix('ancien', 'Ancien motif', false)],
      [MOTIF_DE_SUSPENSION]: [choix('hospitalisation', 'Hospitalisation')],
      [SERVICE_OFFERT]: [choix('plaie', 'Soins de plaie'), choix('hygiene', 'Hygiène'), choix('retire', 'Retiré', false)],
    }[type] ?? []));
    planification.rechercherDesUsagers.and.resolveTo([USAGER]);
    continuite.aRemplacer.and.resolveTo(A_REMPLACER);
    continuite.remplacants.and.resolveTo(REMPLACANTS);
    continuite.remplacer.and.resolveTo({ occurrences: [], avertissementsAcceptes: [] });
    continuite.suspensions.and.resolveTo([EN_COURS, REPRISE, REPRISE_SANS_NOTE]);
    continuite.suspendre.and.resolveTo(EN_COURS);
    continuite.reprendre.and.resolveTo(REPRISE);
    continuite.apercu.and.resolveTo(apercu());
    continuite.transferer.and.resolveTo(TRANSFERT);
    continuite.transferts.and.resolveTo([TRANSFERT, TRANSFERT_USAGER]);
    continuite.propositions.and.resolveTo([LONGUE, COURTE]);
    continuite.rendre.and.resolveTo(RETOUR);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ServiceContinuite, useValue: continuite },
        { provide: ServicePlanification, useValue: planification },
      ],
    });
    succes = spyOn(TestBed.inject(Notifications), 'succes');
  });

  describe('à l’ouverture', () => {
    it('propose les membres des équipes, une fois chacun et triés, et les seuls motifs et services actifs', async () => {
      await monter();
      // US-635 : les membres se proposent dès trois caractères, triés, une fois chacun.
      expect(await suggestions('remplacer-sortant', 'in')).toEqual([]);
      expect(await suggestions('remplacer-sortant', 'inf')).toEqual(['inf.roy', 'inf.tremblay']);
      expect(await suggestions('transfert-entrant', 'cot')).toEqual(['ts.cote']);
      expect(await suggestions('transfert-sortant', 'TREMB')).toEqual(['inf.tremblay']);
      expect(textes('#transfert-motif option')).toEqual(['Choisir…', 'Départ']);
      expect(textes('ul[aria-labelledby="titre-transferts"] .ligne__titre')).toEqual([
        'inf.tremblay → inf.roy, à compter du 2026-12-07 (en bloc)',
        'inf.tremblay → inf.roy, à compter du 2026-12-07 (suivi d’un usager)',
      ]);
      expect(textes('ul[aria-labelledby="titre-transferts"] .detail')).toEqual([
        'Départ — Retraite; par chef.cote. 4 élément(s) transféré(s), 1 laissé(s) en place.',
        'Départ; par chef.cote. 1 élément(s) transféré(s), 0 laissé(s) en place.',
      ]);
    });

    it('des listes illisibles laissent l’écran utilisable, vide', async () => {
      planification.equipes.and.rejectWith(new Error('panne'));
      planification.referentiel.and.rejectWith(new Error('panne'));
      continuite.transferts.and.rejectWith(new Error('panne'));
      await monter();
      expect(await suggestions('remplacer-sortant', 'inf')).toEqual([]);
      expect(page().querySelector('#remplacer-sortant-etat')?.textContent).toContain('Aucune suggestion');
      expect(textes('#transfert-motif option')).toEqual(['Choisir…']);
      expect(textes('ul[aria-labelledby="titre-transferts"] li')).toEqual(['Aucun transfert.']);
    });
  });

  describe('remplacer un intervenant', () => {
    it('exige l’intervenant à remplacer avant de chercher', async () => {
      await monter();
      await cliquer(bouton('Afficher ses interventions'));
      expect(continuite.aRemplacer).not.toHaveBeenCalled();
      expect(alerte('titre-remplacer')).toEqual(['Choisissez l’intervenant à remplacer.']);
    });

    it('liste ses interventions à venir, disponibilité et participants dits', async () => {
      await monter();
      await saisir('#remplacer-sortant', 'inf.tremblay');
      await saisir('#remplacer-du', '2026-12-01');
      await saisir('#remplacer-au', '2026-12-31');
      await cliquer(bouton('Afficher ses interventions'));
      expect(continuite.aRemplacer).toHaveBeenCalledWith('inf.tremblay', '2026-12-01', '2026-12-31');
      expect(statut()).toBe('Interventions à venir de inf.tremblay affichées.');
      const liste = '[aria-label="Interventions à venir de inf.tremblay"]';
      expect(textes(`${liste} .ligne__titre`)).toEqual([
        '2026-12-01 à 08:30 — Visite à domicile chez Tremblay, Louise', '2026-12-01 à 11:00 — Visite à domicile',
      ]);
      expect(textes(`${liste} .detail`)).toEqual([
        'Indisponible à ce moment (absence, horaire ou pause). Participants : inf.tremblay.',
        'Disponible à ce moment. Participants : À assigner.',
      ]);
    });

    it('sans intervention à venir, le dit; un refus efface la liste et le dit', async () => {
      continuite.aRemplacer.and.resolveTo([]);
      await afficherLesInterventions();
      expect(continuite.aRemplacer).toHaveBeenCalledWith('inf.tremblay', null, null);
      expect(textes('section[aria-labelledby="titre-remplacer"] li.vide')).toEqual([
        jasmine.stringContaining('Aucune intervention à venir') as unknown as string,
      ]);
      continuite.aRemplacer.and.rejectWith(new HttpErrorResponse({ status: 403 }));
      await cliquer(bouton('Afficher ses interventions'));
      expect(page().querySelector('[aria-label="Interventions à venir de inf.tremblay"]')).toBeNull();
      expect(alerte('titre-remplacer')).toEqual([jasmine.stringContaining('permission') as unknown as string]);
    });

    it('propose les remplaçants : conflits dits, seuls les proposables au choix', async () => {
      await afficherLesInterventions();
      await cliquer(bouton('Remplaçants pour le 2026-12-01 à 08:30'));
      expect(continuite.remplacants).toHaveBeenCalledWith('o-1', 'inf.tremblay');
      expect(statut()).toBe('Remplaçants possibles affichés.');
      expect(page().querySelector('#titre-remplacement')?.textContent?.trim()).toBe('Remplacer inf.tremblay le 2026-12-01 à 08:30');
      const possibles = '[aria-label="Remplaçants possibles"] > li';
      expect(textes(`${possibles} .ligne__titre`)).toEqual([
        'inf.roy — proposable', 'ts.cote — proposable', 'inf.gagnon — bloqué',
      ]);
      expect(textes(`${possibles} .conflits li`)).toEqual(['Hors quart : Le quart finit à 08:00.', 'Absent : Congé']);
      expect(textes(`${possibles} .detail:not(.proximite)`)).toEqual(['Aucun conflit.']);
      expect(textes(`${possibles} .proximite`)).withContext('US-598 : territoire et trajet, « lorsque l\'information est disponible »').toEqual([
        'même territoire · trajet estimé : 12 min', 'autre territoire · trajet non disponible', 'autre territoire · trajet estimé : 40 min',
      ]);
      // Les proposables d'abord; un remplaçant bloqué ne se choisit que par dérogation, et la suggestion le dit.
      expect(await suggestions('remplacement-entrant', 'inf')).toEqual(['inf.roy proposable', 'inf.gagnon bloqué']);
      expect(await suggestions('remplacement-entrant', 'proposable')).toEqual(['inf.roy proposable', 'ts.cote proposable']);
    });

    it('sans remplaçant, le dit; des remplaçants illisibles sont dits sans ouvrir le formulaire', async () => {
      continuite.remplacants.and.resolveTo([]);
      await afficherLesInterventions();
      await cliquer(bouton('Remplaçants pour le 2026-12-01 à 08:30'));
      expect(textes('[aria-label="Remplaçants possibles"] li')).toEqual(['Aucun remplaçant dans vos équipes.']);

      continuite.remplacants.and.rejectWith(new HttpErrorResponse({ status: 404 }));
      await afficherLesInterventions();
      await cliquer(bouton('Remplaçants pour le 2026-12-01 à 11:00'));
      expect(page().querySelector('#titre-remplacement')).toBeNull();
      expect(alerte('titre-remplacer')).toEqual([jasmine.stringContaining('introuvable') as unknown as string]);
    });

    it('un avertissement refusé s’affiche dans le flux; accepté avec un motif, le remplacement passe et la liste est relue',
      async () => {
        const avertir = new HttpErrorResponse({ status: 409,
          error: { detail: 'Avertissements à accepter.', conflits: [AVERTISSEMENT] } });
        continuite.remplacer.and.rejectWith(avertir);
        await afficherLesInterventions();
        await cliquer(bouton('Remplaçants pour le 2026-12-01 à 08:30'));
        await saisir('#remplacement-entrant', 'inf.roy');
        await saisir('#remplacement-motif', 'depart');
        await saisir('#remplacement-precision', '  ');
        await cliquer(page().querySelector<HTMLInputElement>('#remplacement-suivantes')!);
        await cliquer(bouton('Remplacer'));
        expect(textes('[aria-label="Conflits du remplacement"] li')).toEqual(['Hors quart : Le quart finit à 08:00.']);
        expect(textes('form[aria-labelledby="titre-remplacement"] [role="alert"]')).toEqual(['Avertissements à accepter.']);

        continuite.remplacer.and.resolveTo({ occurrences: [], avertissementsAcceptes: [AVERTISSEMENT] });
        continuite.aRemplacer.calls.reset();
        await saisir('#remplacement-acceptation', 'Aucun autre infirmier disponible');
        await cliquer(bouton('Remplacer'));
        expect(continuite.remplacer).toHaveBeenCalledWith('o-1', {
          sortant: 'inf.tremblay', entrant: 'inf.roy', motif: 'depart', precision: null, toutesLesOccurrencesAVenir: true,
          motifDAcceptation: 'Aucun autre infirmier disponible', derogation: false,
        });
        expect(succes).toHaveBeenCalledWith('Intervenant remplacé.');
        expect(statut()).toBe('inf.roy remplace inf.tremblay.');
        expect(page().querySelector('#titre-remplacement')).toBeNull();
        expect(continuite.aRemplacer).toHaveBeenCalledWith('inf.tremblay', null, null);
      });

    it('US-585 : un blocage dérogeable ouvre le motif de la dérogation et le geste exprès, qui exige le motif',
      async () => {
        const bloquer = new HttpErrorResponse({ status: 422, error: { detail: 'Assignation refusée : un conflit la bloque.',
          derogeable: true, conflits: [REMPLACANTS[2].conflits[0]] } });
        continuite.remplacer.and.rejectWith(bloquer);
        await afficherLesInterventions();
        await cliquer(bouton('Remplaçants pour le 2026-12-01 à 08:30'));
        expect(bouton('Déroger et remplacer')).withContext('aucune dérogation avant le refus du serveur').toBeUndefined();
        await saisir('#remplacement-entrant', 'inf.gagnon');
        await saisir('#remplacement-motif', 'depart');
        await cliquer(bouton('Remplacer'));
        expect(textes('label[for="remplacement-acceptation"]')).toEqual(['Motif de la dérogation']);
        expect(page().querySelector('#remplacement-acceptation')?.getAttribute('aria-describedby'))
          .toBe('aide-derogation-remplacement');
        expect(textes('#aide-derogation-remplacement')[0]).toContain('Vous pouvez déroger à cette règle');

        continuite.remplacer.calls.reset();
        await cliquer(bouton('Déroger et remplacer'));
        expect(continuite.remplacer).withContext('une dérogation sans motif ne part pas').not.toHaveBeenCalled();
        expect(textes('form[aria-labelledby="titre-remplacement"] [role="alert"]'))
          .toEqual(['Donnez le motif de la dérogation avant de déroger.']);

        continuite.remplacer.and.resolveTo({ occurrences: [], avertissementsAcceptes: [] });
        await saisir('#remplacement-acceptation', 'Seule infirmière de garde');
        await cliquer(bouton('Déroger et remplacer'));
        expect(continuite.remplacer).toHaveBeenCalledWith('o-1', jasmine.objectContaining({
          entrant: 'inf.gagnon', motifDAcceptation: 'Seule infirmière de garde', derogation: true }));
        expect(succes).toHaveBeenCalledWith('Intervenant remplacé.');
      });

    it('US-585 : un blocage non dérogeable n’offre aucune dérogation', async () => {
      continuite.remplacer.and.rejectWith(new HttpErrorResponse({ status: 422, error: { detail: 'Refusée.',
        derogeable: false, conflits: [REMPLACANTS[2].conflits[0]] } }));
      await afficherLesInterventions();
      await cliquer(bouton('Remplaçants pour le 2026-12-01 à 08:30'));
      await cliquer(bouton('Remplacer'));
      expect(textes('label[for="remplacement-acceptation"]')).toEqual(['Motif d\'acceptation des avertissements']);
      expect(bouton('Déroger et remplacer')).toBeUndefined();
    });

    it('un refus sans conflit est dit sans liste de conflits', async () => {
      continuite.remplacer.and.rejectWith(new Error('réseau'));
      await afficherLesInterventions();
      await cliquer(bouton('Remplaçants pour le 2026-12-01 à 08:30'));
      await cliquer(bouton('Remplacer'));
      expect(page().querySelector('[aria-label="Conflits du remplacement"]')).toBeNull();
      expect(textes('form[aria-labelledby="titre-remplacement"] [role="alert"]')).toEqual(['Le serveur a refusé la demande.']);
      expect(succes).not.toHaveBeenCalled();
    });
  });

  describe('suspendre les services d’un usager', () => {
    it('la recherche ignore un nom vide; sans résultat ou en panne, dit qu’aucun usager ne répond', async () => {
      await monter();
      await cliquer(bouton('Rechercher'));
      expect(planification.rechercherDesUsagers).not.toHaveBeenCalled();
      planification.rechercherDesUsagers.and.rejectWith(new Error('panne'));
      await saisir('#continuite-terme', ' Inconnu ');
      await cliquer(bouton('Rechercher'));
      expect(planification.rechercherDesUsagers).toHaveBeenCalledWith('Inconnu');
      expect(textes('section[aria-labelledby="titre-suspendre"] p.vide')).toEqual(['Aucun usager ne répond à ce nom.']);
    });

    it('choisir un usager montre ses suspensions, en cours ou reprises, et ferme la recherche', async () => {
      await monter();
      await choisirLUsager();
      expect(continuite.suspensions).toHaveBeenCalledWith('u-1');
      expect(statut()).toBe('Suspensions de Tremblay, Louise affichées.');
      expect(page().querySelector('[aria-label="Usagers trouvés"]')).toBeNull();
      const liste = '[aria-label="Suspensions des services de Tremblay, Louise"] > li';
      expect(textes(`${liste} .ligne__titre`)).toEqual([
        'Hospitalisation — à compter du 2026-12-01, jusqu\'à la reprise — tous les services (en cours)',
        'Hospitalisation — du 2026-10-01 au 2026-10-15 — Soins de plaie, Hygiène (reprise)',
        'Hospitalisation — Chirurgie prévue — du 2026-10-01 au 2026-10-15 — Soins de plaie, Hygiène (reprise)',
      ]);
      expect(textes(`${liste} .detail`)).toEqual([
        'Suspendue par chef.cote; 3 intervention(s) tenue(s) en attente.',
        'Suspendue par chef.cote; 3 intervention(s) tenue(s) en attente. Reprise le 2026-10-16 par chef.cote : Retour à '
          + 'domicile; 2 intervention(s) rendue(s).',
        'Suspendue par chef.cote; 3 intervention(s) tenue(s) en attente. Reprise le 2026-10-16 par chef.cote; 2 '
          + 'intervention(s) rendue(s).',
      ]);
      expect(page().querySelectorAll(`${liste} form`).length).withContext('seule l’en cours se reprend').toBe(1);
      expect(textes('label[for^="suspension-service-"]')).toEqual(['Soins de plaie', 'Hygiène']);
    });

    it('un usager sans suspension le dit; des suspensions illisibles sont dites', async () => {
      continuite.suspensions.and.resolveTo([]);
      await monter();
      await choisirLUsager();
      expect(textes('[aria-label="Suspensions des services de Tremblay, Louise"] li')).toEqual(['Aucune suspension pour cet usager.']);

      continuite.suspensions.and.rejectWith(new HttpErrorResponse({ status: 500, error: { detail: 'Base indisponible.' } }));
      await monter();
      await choisirLUsager();
      expect(alerte('titre-suspendre')).toEqual([]);
      expect(page().querySelector('#titre-suspension')).toBeNull();
    });

    it('suspend les services cochés pour la période, puis relit les suspensions; un refus est dit', async () => {
      await monter();
      await choisirLUsager();
      await saisir('#suspension-motif', 'hospitalisation');
      await saisir('#suspension-du', '2026-12-03');
      await saisir('#suspension-au', '2026-12-10');
      await saisir('#suspension-precision', ' Chirurgie ');
      await cliquer(page().querySelector<HTMLInputElement>('#suspension-service-plaie')!);
      await cliquer(page().querySelector<HTMLInputElement>('#suspension-service-hygiene')!);
      await cliquer(page().querySelector<HTMLInputElement>('#suspension-service-plaie')!);
      continuite.suspensions.calls.reset();
      await cliquer(bouton('Suspendre les services'));
      expect(continuite.suspendre).toHaveBeenCalledWith('u-1', {
        motif: 'hospitalisation', precision: 'Chirurgie', du: '2026-12-03', au: '2026-12-10', services: ['hygiene'],
      });
      expect(succes).toHaveBeenCalledWith('Services suspendus.');
      expect(statut()).toBe('Les services de Tremblay, Louise sont suspendus.');
      expect(continuite.suspensions).toHaveBeenCalledWith('u-1');

      continuite.suspendre.and.rejectWith(new HttpErrorResponse({ status: 422, error: { detail: 'Période invalide.' } }));
      await saisir('#suspension-au', '');
      await cliquer(bouton('Suspendre les services'));
      expect(continuite.suspendre).toHaveBeenCalledWith('u-1', jasmine.objectContaining({ au: null }));
      expect(textes('form[aria-labelledby="titre-suspension"] [role="alert"]')).toEqual(['Période invalide.']);
    });

    it('reprend une suspension en cours à sa date, avec sa note; un refus est dit sous la suspension', async () => {
      await monter();
      await choisirLUsager();
      continuite.reprendre.and.rejectWith(new HttpErrorResponse({ status: 422, error: { detail: 'La date est requise.' } }));
      await cliquer(bouton('Reprendre les services'));
      expect(continuite.reprendre).toHaveBeenCalledWith('s-1', '', null);
      expect(textes('form[aria-label="Reprendre les services suspendus le 2026-12-01"] [role="alert"]'))
        .toEqual(['La date est requise.']);

      continuite.reprendre.and.resolveTo(REPRISE);
      continuite.suspensions.and.resolveTo([REPRISE]);
      await saisir('#reprise-le-s-1', '2026-12-05');
      await saisir('#reprise-note-s-1', 'Retour à domicile');
      await cliquer(bouton('Reprendre les services'));
      expect(continuite.reprendre).toHaveBeenCalledWith('s-1', '2026-12-05', 'Retour à domicile');
      expect(succes).toHaveBeenCalledWith('Services repris.');
      expect(statut()).toBe('Les services sont repris.');
      expect(bouton('Reprendre les services')).toBeUndefined();
    });
  });

  describe('transférer une charge', () => {
    it('sans usager choisi, transfère en bloc : l’aperçu dit ce qui passe, ce qui reste et pourquoi', async () => {
      await monter();
      expect(textes('form[aria-label="Préparer un transfert de charge"] .note')).toEqual([
        'Sans usager choisi plus haut, le transfert déplace en bloc toute la charge de l\'intervenant.',
      ]);
      expect(page().querySelector('#transfert-usager')).toBeNull();
      await preparerLeTransfert();
      await saisir('#transfert-precision', 'Retraite');
      await cliquer(bouton('Voir l\'aperçu'));
      expect(continuite.apercu).toHaveBeenCalledWith({
        sortant: 'inf.tremblay', entrant: 'inf.roy', usager: null, dateDEffet: '2026-12-07', motif: 'depart',
        precision: 'Retraite', motifDAcceptation: null, jusquAu: null, derogation: false,
      });
      expect(statut()).toContain('Aperçu du transfert affiché');
      expect(page().querySelector('#titre-apercu')?.textContent?.trim())
        .toBe('Aperçu : transfert en bloc de inf.tremblay à inf.roy, à compter du 2026-12-07');
      expect(textes('form[aria-labelledby="titre-apercu"] > p.detail')).toEqual([
        '1 élément(s) passent, 1 reste(nt) en place, 1 avertissement(s).',
      ]);
      expect(textes('[aria-label="Éléments de la charge"] .ligne__titre')).toEqual([
        'Suivi — Tremblay, Louise', 'Intervention — 2026-12-08 à 09:00',
      ]);
      expect(textes('[aria-label="Éléments de la charge"] .detail')).toEqual([
        'Passe à inf.roy.', 'Reste en place : Déjà rendue',
      ]);
      expect(textes('form[aria-labelledby="titre-apercu"] .note')).toEqual(['Ne peut pas être déplacé ici : Plan d’intervention.']);
      expect(page().querySelector('#transfert-acceptation')).withContext('un avertissement transférable s’accepte').not.toBeNull();
      expect(bouton('Transférer').disabled).toBeFalse();
    });

    it('avec un usager choisi et « seulement son suivi », l’aperçu vise ce seul usager', async () => {
      continuite.apercu.and.resolveTo(apercu({ enBloc: false, usager: 'u-1', elements: [], transferables: 0,
        laissesEnPlace: 0, avertissements: 0, naturesNonOffertes: [] }));
      await monter();
      await choisirLUsager();
      await preparerLeTransfert();
      await cliquer(bouton('Voir l\'aperçu'));
      expect(continuite.apercu).toHaveBeenCalledWith(jasmine.objectContaining({ usager: null }));
      expect(textes('label[for="transfert-usager"]')).toEqual(['Seulement le suivi de Tremblay, Louise']);
      await cliquer(page().querySelector<HTMLInputElement>('#transfert-usager')!);
      await cliquer(bouton('Voir l\'aperçu'));
      expect(continuite.apercu).toHaveBeenCalledWith(jasmine.objectContaining({ usager: 'u-1' }));
      expect(page().querySelector('#titre-apercu')?.textContent?.trim())
        .toBe('Aperçu : suivi d’un usager de inf.tremblay à inf.roy, à compter du 2026-12-07');
      expect(textes('[aria-label="Éléments de la charge"] li')).toEqual(['Aucune charge à transférer.']);
      expect(page().querySelector('#transfert-acceptation')).toBeNull();
      expect(page().querySelector('form[aria-labelledby="titre-apercu"] .note')).toBeNull();
      expect(bouton('Transférer').disabled).withContext('rien à transférer').toBeTrue();
    });

    it('US-585 : l’aperçu dérogeable offre la case; cochée, l’aperçu est refait par dérogation et le transfert la porte',
      async () => {
        const bloquee = element('el-2', { nature: 'OCCURRENCE', libelleNature: 'Intervention', libelle: '2026-12-08 à 09:00',
          transferable: false, empechement: 'Absent : Congé', avertissements: [] });
        continuite.apercu.and.resolveTo(apercu({ elements: [bloquee], transferables: 0, avertissements: 0,
          naturesNonOffertes: [], derogeable: true }));
        await monter();
        await preparerLeTransfert();
        await cliquer(bouton('Voir l\'aperçu'));
        const caseADeroger = page().querySelector<HTMLInputElement>('#transfert-derogation')!;
        expect(caseADeroger.checked).toBeFalse();
        expect(caseADeroger.getAttribute('aria-describedby')).toBe('aide-derogation-transfert');
        expect(page().querySelector('#transfert-acceptation')).toBeNull();

        const conflit: Conflit = { ...AVERTISSEMENT, gravite: 'BLOCAGE', libelle: 'Absent', detail: 'Congé' };
        continuite.apercu.and.resolveTo(apercu({ elements: [{ ...bloquee, transferable: true, empechement: null,
          avertissements: [conflit] }], transferables: 1, laissesEnPlace: 0, avertissements: 1, naturesNonOffertes: [],
          derogeable: true }));
        caseADeroger.checked = true;
        caseADeroger.dispatchEvent(new Event('change'));
        await stabiliser();
        expect(continuite.apercu).toHaveBeenCalledWith(jasmine.objectContaining({ derogation: true }));
        expect(statut()).toBe('Aperçu par dérogation affiché; rien n’est encore transféré.');
        expect(page().querySelector<HTMLInputElement>('#transfert-derogation')!.checked).toBeTrue();
        expect(textes('label[for="transfert-acceptation"]')).toEqual(['Motif de la dérogation']);

        await saisir('#transfert-acceptation', 'Seule infirmière de garde');
        await cliquer(bouton('Transférer'));
        expect(continuite.transferer).toHaveBeenCalledWith(jasmine.objectContaining({
          motifDAcceptation: 'Seule infirmière de garde', derogation: true }));

        continuite.apercu.and.rejectWith(new HttpErrorResponse({ status: 503 }));
        await cliquer(bouton('Voir l\'aperçu'));
        expect(continuite.apercu).toHaveBeenCalledWith(jasmine.objectContaining({ derogation: false }));
      });

    it('US-585 : la case retirée refait l’aperçu sans dérogation; un refus de l’aperçu est dit', async () => {
      continuite.apercu.and.resolveTo(apercu({ derogeable: true }));
      await monter();
      await preparerLeTransfert();
      await cliquer(bouton('Voir l\'aperçu'));
      const caseADeroger = page().querySelector<HTMLInputElement>('#transfert-derogation')!;
      caseADeroger.checked = true;
      caseADeroger.dispatchEvent(new Event('change'));
      await stabiliser();
      continuite.apercu.and.rejectWith(new HttpErrorResponse({ status: 422, error: { detail: 'Même intervenant.' } }));
      caseADeroger.checked = false;
      caseADeroger.dispatchEvent(new Event('change'));
      await stabiliser();
      expect(continuite.apercu).toHaveBeenCalledWith(jasmine.objectContaining({ derogation: false }));
      expect(textes('form[aria-label="Préparer un transfert de charge"] [role="alert"]')).toEqual(['Même intervenant.']);
      expect(page().querySelector('#titre-apercu')).withContext('l’aperçu affiché reste en place').not.toBeNull();
    });

    it('un aperçu refusé est dit, sans aperçu', async () => {
      continuite.apercu.and.rejectWith(new HttpErrorResponse({ status: 422, error: { detail: 'Même intervenant.' } }));
      await monter();
      await cliquer(bouton('Voir l\'aperçu'));
      expect(textes('form[aria-label="Préparer un transfert de charge"] [role="alert"]')).toEqual(['Même intervenant.']);
      expect(page().querySelector('#titre-apercu')).toBeNull();
    });

    it('transfère avec le motif d’acceptation, l’annonce et relit les transferts; un refus est dit', async () => {
      await monter();
      await preparerLeTransfert();
      await cliquer(bouton('Voir l\'aperçu'));
      continuite.transferer.and.rejectWith(new HttpErrorResponse({ status: 409, error: { detail: 'Acceptation requise.' } }));
      await cliquer(bouton('Transférer'));
      expect(textes('form[aria-label="Préparer un transfert de charge"] [role="alert"]')).toEqual(['Acceptation requise.']);
      expect(page().querySelector('#titre-apercu')).not.toBeNull();

      continuite.transferer.and.resolveTo(TRANSFERT);
      continuite.transferts.calls.reset();
      await saisir('#transfert-acceptation', 'Pas d’autre choix');
      await cliquer(bouton('Transférer'));
      expect(continuite.transferer).toHaveBeenCalledWith(jasmine.objectContaining({ motifDAcceptation: 'Pas d’autre choix' }));
      expect(succes).toHaveBeenCalledWith('Charge transférée.');
      expect(statut()).toBe('4 élément(s) transféré(s) à inf.roy.');
      expect(page().querySelector('#titre-apercu')).toBeNull();
      expect(continuite.transferts).toHaveBeenCalled();
    });
  });

  describe('seuil par type d’absence et transfert temporaire (US-584)', () => {
    it('propose, pour l’intervenant choisi, la voie de chaque absence sans rien faire', async () => {
      await afficherLesInterventions();
      expect(continuite.propositions).toHaveBeenCalledWith('inf.tremblay');
      expect(textes('#titre-propositions')).toEqual(['Absences de inf.tremblay et continuité proposée']);
      expect(textes('section[aria-labelledby="titre-propositions"] .ligne__titre')).toEqual([
        'Vacances du 2026-12-01 au 2026-12-11 : 11 jour(s), seuil du type 5 jour(s)',
        'Maladie du 2026-12-15 au 2026-12-16 : 2 jour(s), seuil du type 5 jour(s)',
      ]);
      expect(continuite.transferer).not.toHaveBeenCalled();
      expect(continuite.remplacer).not.toHaveBeenCalled();
    });

    it('prépare le transfert temporaire proposé dans le formulaire, le focus sur qui reçoit', async () => {
      await afficherLesInterventions();
      await cliquer(bouton('Préparer le transfert temporaire de inf.tremblay du 2026-12-03 au 2026-12-11'));
      expect(page().querySelector<HTMLInputElement>('#transfert-sortant')!.value).toBe('inf.tremblay');
      expect(page().querySelector<HTMLInputElement>('#transfert-date')!.value).toBe('2026-12-03');
      expect(page().querySelector<HTMLInputElement>('#transfert-jusqu-au')!.value).toBe('2026-12-11');
      expect(document.activeElement?.id).toBe('transfert-entrant');
      expect(statut()).toContain('Transfert temporaire du 2026-12-03 au 2026-12-11 préparé');
      continuite.apercu.and.resolveTo(apercu({ jusquAu: '2026-12-11' }));
      await saisir('#transfert-entrant', 'inf.roy');
      await saisir('#transfert-motif', 'depart');
      await cliquer(bouton('Voir l\'aperçu'));
      expect(continuite.apercu).toHaveBeenCalledWith(jasmine.objectContaining({ jusquAu: '2026-12-11' }));
      expect(textes('form[aria-labelledby="titre-apercu"] > p.detail')[0])
        .toBe('Transfert temporaire jusqu’au 2026-12-11.');
    });

    it('liste les interventions à réaffecter pour les jours proposés', async () => {
      await afficherLesInterventions();
      continuite.aRemplacer.calls.reset();
      await cliquer(bouton('Lister les interventions de inf.tremblay du 2026-12-15 au 2026-12-16'));
      expect(continuite.aRemplacer).toHaveBeenCalledWith('inf.tremblay', '2026-12-15', '2026-12-16');
    });

    it('s’ouvre sur l’intervenant nommé dans l’adresse', async () => {
      await monter();
      await TestBed.inject(Router).navigate([], { queryParams: { intervenant: 'inf.roy' } });
      await stabiliser();
      expect(continuite.aRemplacer).toHaveBeenCalledWith('inf.roy', null, null);
      expect(continuite.propositions).toHaveBeenCalledWith('inf.roy');
    });

    it('dit l’état des transferts temporaires et ne rend que ceux qui restent à rendre', async () => {
      continuite.transferts.and.resolveTo([TEMPORAIRE, RENDU, RETOUR]);
      await monter();
      expect(textes('ul[aria-labelledby="titre-transferts"] .detail').filter((texte) => !texte.startsWith('Départ')))
        .toEqual(['Transfert temporaire jusqu’au 2026-12-11.', 'Transfert temporaire jusqu’au 2026-12-11, rendu.',
          'Retour d’un transfert temporaire.']);
      expect(textes('ul[aria-labelledby="titre-transferts"] button')).toEqual(['Rendre la charge de inf.roy à inf.tremblay']);
    });

    it('rend un transfert temporaire avec son motif, l’annonce et relit; un refus est dit', async () => {
      continuite.transferts.and.resolveTo([TEMPORAIRE]);
      await monter();
      const rendre = bouton('Rendre la charge de inf.roy à inf.tremblay');
      await cliquer(rendre);
      expect(rendre.getAttribute('aria-expanded')).toBe('true');
      await saisir('#retour-motif', 'depart');
      await saisir('#retour-precision', 'Retour de vacances');
      continuite.rendre.and.rejectWith(new HttpErrorResponse({ status: 422, error: { detail: 'Déjà rendu.' } }));
      await cliquer(bouton('Rendre'));
      expect(textes('#retour-t-3 [role="alert"]')).toEqual(['Déjà rendu.']);

      continuite.rendre.and.resolveTo(RETOUR);
      continuite.transferts.calls.reset();
      await saisir('#retour-acceptation', 'Seule disponible');
      await cliquer(bouton('Rendre'));
      expect(continuite.rendre).toHaveBeenCalledWith('t-3', { motif: 'depart', precision: 'Retour de vacances',
        motifDAcceptation: 'Seule disponible', derogation: false });
      expect(succes).toHaveBeenCalledWith('Charge rendue.');
      expect(statut()).toBe('1 élément(s) rendu(s) à inf.tremblay.');
      expect(page().querySelector('#retour-t-3')).toBeNull();
      expect(continuite.transferts).toHaveBeenCalled();
    });

    it('US-585 : un retour bloqué et dérogeable offre « Déroger et rendre », qui exige le motif', async () => {
      continuite.transferts.and.resolveTo([TEMPORAIRE]);
      await monter();
      await cliquer(bouton('Rendre la charge de inf.roy à inf.tremblay'));
      await saisir('#retour-motif', 'depart');
      continuite.rendre.and.rejectWith(new HttpErrorResponse({ status: 422, error: { detail: 'Bloqué.', derogeable: true,
        conflits: [AVERTISSEMENT] } }));
      await cliquer(bouton('Rendre'));
      continuite.rendre.calls.reset();
      await cliquer(bouton('Déroger et rendre'));
      expect(continuite.rendre).not.toHaveBeenCalled();
      expect(textes('#retour-t-3 [role="alert"]')).toEqual(['Donnez le motif de la dérogation avant de déroger.']);

      continuite.rendre.and.resolveTo(RETOUR);
      await saisir('#retour-acceptation', 'Seule disponible');
      await cliquer(bouton('Déroger et rendre'));
      expect(continuite.rendre).toHaveBeenCalledWith('t-3', jasmine.objectContaining({ derogation: true,
        motifDAcceptation: 'Seule disponible' }));
      expect(succes).toHaveBeenCalledWith('Charge rendue.');
    });

    it('referme le formulaire de retour au second clic', async () => {
      continuite.transferts.and.resolveTo([TEMPORAIRE]);
      await monter();
      await cliquer(bouton('Rendre la charge de inf.roy à inf.tremblay'));
      await cliquer(bouton('Rendre la charge de inf.roy à inf.tremblay'));
      expect(page().querySelector('#retour-t-3')).toBeNull();
    });
  });
});
