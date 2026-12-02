import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Notifications } from '../../noyau/notifications';
import { DecisionDeConsentement, Synthese } from '../../partage/modeles-sante';
import { PanneauInterpretation } from './panneau-interpretation';
import { ServiceInterpretation } from './service-interpretation';

/** Doublure du service : décision, lectures et indisponibilité posées par l'essai, gestes en espions. */
class ServiceInterpretationDouble {
  readonly decision = signal<DecisionDeConsentement | null>(null);
  readonly syntheses = signal<readonly Synthese[]>([]);
  readonly enRedaction = signal(false);
  readonly messageDIndisponibilite = signal<string | null>(null);
  readonly chargerLesSyntheses = jasmine.createSpy('chargerLesSyntheses').and.resolveTo();
  readonly chargerLaDecision = jasmine.createSpy('chargerLaDecision').and.resolveTo();
  readonly consigner = jasmine.createSpy('consigner').and.resolveTo();
  readonly demanderUneLecture = jasmine.createSpy('demanderUneLecture').and.resolveTo();
  readonly statuer = jasmine.createSpy('statuer').and.resolveTo();
  readonly retenirUneSuite = jasmine.createSpy('retenirUneSuite');
}

function decision(changements: Partial<DecisionDeConsentement> = {}): DecisionDeConsentement {
  return {
    usager: 'u1', sollicite: true, accorde: true, autoriseLeRedacteurDistant: false, redacteurConfigure: 'Règles locales v3',
    redacteurTransmetHorsDuParc: false, redacteurFondeSurUnModele: false, lectureActuellementPossible: true, ...changements,
  };
}

function synthese(identifiant: string, changements: Partial<Synthese> = {}): Synthese {
  return {
    identifiant, usager: 'u1', declencheur: 'Demande de l’équipe', redigeeA: '2026-11-30T10:00:00Z',
    fenetreDebut: '2026-11-16T00:00:00Z', fenetreFin: '2026-11-30T00:00:00Z', sourcesLues: 12, niveau: 'A_SURVEILLER',
    niveauLibelle: 'À surveiller', resume: 'Tension en légère hausse.',
    observations: [{ sujet: 'Tension', constat: 'trois valeurs au-dessus du seuil', appui: '145/92 le 29 nov.' }],
    pistes: [{ intitule: 'Hypertension mal contrôlée', raisonnement: 'Hausse soutenue.', certitude: 'Plausible', elementsAVerifier: ['Observance', 'Sel'] }],
    recommandations: [
      { libelle: 'Appeler l’usager', delaiEnHeures: 6, justification: 'Vérifier les symptômes.' },
      { libelle: 'Revoir la médication', delaiEnHeures: 72, justification: 'Ajuster au besoin.' },
    ],
    signature: 'Règles locales v3', etat: 'En attente de revue', statuee: false, opposable: true, perimee: false, ...changements,
  };
}

/** L'aide à l'interprétation : consentement, état de la revue et signature avant le contenu; suites retenues une à une. */
describe('Panneau d’aide à l’interprétation', () => {
  let service: ServiceInterpretationDouble;
  let notifications: jasmine.SpyObj<Notifications>;

  beforeEach(() => {
    service = new ServiceInterpretationDouble();
    notifications = jasmine.createSpyObj<Notifications>('Notifications', ['succes']);
    TestBed.configureTestingModule({
      providers: [
        { provide: ServiceInterpretation, useValue: service },
        { provide: Notifications, useValue: notifications },
      ],
    });
  });

  async function monter(entrees: Record<string, unknown> = {}): Promise<ComponentFixture<PanneauInterpretation>> {
    const fixture = TestBed.createComponent(PanneauInterpretation);
    fixture.componentRef.setInput('identifiant', 'u1');
    for (const [nom, valeur] of Object.entries(entrees)) {
      fixture.componentRef.setInput(nom, valeur);
    }
    await stabiliser(fixture);
    return fixture;
  }

  async function stabiliser(fixture: ComponentFixture<PanneauInterpretation>): Promise<void> {
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise((fin) => setTimeout(fin));
    fixture.detectChanges();
  }

  function page(fixture: ComponentFixture<PanneauInterpretation>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function bouton(fixture: ComponentFixture<PanneauInterpretation>, texte: string, racine: ParentNode = page(fixture)): HTMLButtonElement {
    const trouve = [...racine.querySelectorAll<HTMLButtonElement>('button')].find((b) => b.textContent?.trim() === texte);
    if (!trouve) throw new Error(`Bouton introuvable : ${texte}`);
    return trouve;
  }

  function annonce(fixture: ComponentFixture<PanneauInterpretation>): string {
    return page(fixture).querySelector('p[role="status"].ts-lecteur-ecran')?.textContent ?? '';
  }

  function consentement(fixture: ComponentFixture<PanneauInterpretation>): string {
    return page(fixture).querySelector('.consentement')?.textContent?.replace(/\s+/g, ' ') ?? '';
  }

  it('charge lectures et décision de l’usager; sans titre pour recueillir, la décision n’est pas demandée', async () => {
    await monter();
    expect(service.chargerLesSyntheses).toHaveBeenCalledWith('u1');
    expect(service.chargerLaDecision).toHaveBeenCalledWith('u1');

    service.chargerLaDecision.calls.reset();
    const fixture = await monter({ peutRecueillir: false });
    expect(service.chargerLaDecision).not.toHaveBeenCalled();
    expect(page(fixture).textContent).toContain('Aucune lecture n\'a encore été produite pour ce dossier.');
    expect(page(fixture).querySelector('.consentement')).toBeNull();
  });

  it('consentement jamais sollicité : dit, sans formulaire de demande', async () => {
    service.decision.set(decision({ sollicite: false, accorde: false, lectureActuellementPossible: false }));
    const fixture = await monter();
    expect(consentement(fixture)).toContain('Consentement non recueilli');
    expect(consentement(fixture)).toContain('La question n\'a jamais été posée à cette personne.');
    expect(consentement(fixture)).toContain('— aucune donnée ne sort du parc');
    expect(consentement(fixture)).toContain('règles déterministes');
    expect(page(fixture).querySelector('form.demande')).toBeNull();
  });

  it('consentement accordé mais établissement non autorisé à faire rédiger par un modèle : l’empêchement est dit', async () => {
    service.decision.set(decision({
      redacteurFondeSurUnModele: true, redacteurTransmetHorsDuParc: true, empechementDeLAutorisationIa: 'autorisation expirée',
      lectureActuellementPossible: false,
    }));
    const fixture = await monter();
    expect(consentement(fixture)).toContain('Consentement accordé');
    expect(consentement(fixture)).toContain('c\'est l\'établissement qui n\'est pas autorisé');
    expect(consentement(fixture)).toContain('— transmet des données hors de l\'établissement');
    expect(consentement(fixture)).toContain('modèle d\'intelligence artificielle');
    expect(page(fixture).querySelector('.consentement [role="status"]')?.textContent).toContain('autorisation expirée (Contrat 10.26)');
  });

  it('consentement accordé sans transmission hors du parc, rédacteur distant : la lecture n’est pas possible, et c’est dit', async () => {
    service.decision.set(decision({ redacteurTransmetHorsDuParc: true, lectureActuellementPossible: false }));
    const fixture = await monter();
    expect(consentement(fixture)).toContain('refuse que ses données sortent de l\'établissement');
  });

  it('aide refusée : la note de la décision est montrée', async () => {
    service.decision.set(decision({ accorde: false, note: 'Préfère un appel.', lectureActuellementPossible: false }));
    const fixture = await monter();
    expect(consentement(fixture)).toContain('Aide automatisée refusée par la personne');
    expect(consentement(fixture)).toContain('Préfère un appel.');
  });

  it('recueille la décision : formulaire prérempli, le rédacteur distant n’est jamais autorisé sans l’aide elle-même', async () => {
    service.decision.set(decision({ autoriseLeRedacteurDistant: true, note: 'Accord verbal' }));
    const fixture = await monter();
    bouton(fixture, 'Recueillir la décision').click();
    await stabiliser(fixture);
    const accorde = page(fixture).querySelector<HTMLInputElement>('#consentement-accorde')!;
    const distant = page(fixture).querySelector<HTMLInputElement>('#consentement-distant')!;
    expect(accorde.checked).toBeTrue();
    expect(distant.checked).toBeTrue();
    expect(page(fixture).querySelector<HTMLTextAreaElement>('#consentement-note')?.value).toBe('Accord verbal');

    accorde.click();
    fixture.detectChanges();
    await stabiliser(fixture);
    expect(distant.disabled).toBeTrue();
    page(fixture).querySelector<HTMLFormElement>('form.consentement__choix')!.dispatchEvent(new Event('submit'));
    await stabiliser(fixture);
    expect(service.consigner).toHaveBeenCalledWith('u1', { accorde: false, autoriseLeRedacteurDistant: false, note: 'Accord verbal' });
    expect(annonce(fixture)).toBe('Décision de consentement consignée.');
    expect(page(fixture).querySelector('form.consentement__choix')).toBeNull();
  });

  it('recueillir sans décision connue part des valeurs par défaut; « Annuler » referme; un refus garde le formulaire ouvert', async () => {
    service.decision.set(decision({ note: undefined }));
    const fixture = await monter();
    bouton(fixture, 'Recueillir la décision').click();
    await stabiliser(fixture);
    bouton(fixture, 'Annuler').click();
    await stabiliser(fixture);
    expect(page(fixture).querySelector('form.consentement__choix')).toBeNull();

    bouton(fixture, 'Recueillir la décision').click();
    await stabiliser(fixture);
    expect(page(fixture).querySelector<HTMLTextAreaElement>('#consentement-note')?.value).toBe('');
    service.consigner.and.rejectWith(new Error('403'));
    page(fixture).querySelector<HTMLFormElement>('form.consentement__choix')!.dispatchEvent(new Event('submit'));
    await stabiliser(fixture);
    expect(service.consigner).toHaveBeenCalledWith('u1', { accorde: true, autoriseLeRedacteurDistant: false, note: null });
    expect(page(fixture).querySelector('form.consentement__choix')).not.toBeNull();
    expect(annonce(fixture)).toBe('');

    // Sans décision chargée, le bouton ouvre le formulaire tel qu'il était.
    const composant = fixture.componentInstance as unknown as { basculerLeConsentement(): void; consentementOuvert(): boolean };
    service.decision.set(null);
    composant.basculerLeConsentement();
    expect(composant.consentementOuvert()).toBeFalse();
  });

  it('demande une lecture avec motif et fenêtre; échec annoncé; indisponibilité avec « Réessayer »', async () => {
    service.decision.set(decision());
    const fixture = await monter();
    const motif = page(fixture).querySelector<HTMLInputElement>('#lecture-motif')!;
    motif.value = 'Tousse depuis trois jours';
    motif.dispatchEvent(new Event('input'));
    const fenetre = page(fixture).querySelector<HTMLSelectElement>('#lecture-fenetre')!;
    fenetre.value = '30';
    fenetre.dispatchEvent(new Event('change'));
    page(fixture).querySelector<HTMLFormElement>('form.demande')!.dispatchEvent(new Event('submit'));
    await stabiliser(fixture);
    const [usager, jours, texte] = service.demanderUneLecture.calls.mostRecent().args;
    expect([usager, String(jours), texte]).toEqual(['u1', '30', 'Tousse depuis trois jours']);
    expect(annonce(fixture)).toBe('Lecture produite. Elle attend votre revue.');

    service.demanderUneLecture.and.rejectWith(new Error('503'));
    service.messageDIndisponibilite.set('Le rédacteur ne répond pas.');
    fixture.detectChanges();
    const alerte = page(fixture).querySelector('p.indisponible[role="alert"]')!;
    expect(alerte.textContent).toContain('Le rédacteur ne répond pas.');
    bouton(fixture, 'Réessayer', alerte).click();
    await stabiliser(fixture);
    expect(service.demanderUneLecture.calls.mostRecent().args[2]).toBeNull();
    expect(annonce(fixture)).toBe('La lecture n\'a pas pu être produite.');

    service.enRedaction.set(true);
    fixture.detectChanges();
    const soumettre = page(fixture).querySelector<HTMLButtonElement>('form.demande button')!;
    expect(soumettre.disabled).toBeTrue();
    expect(soumettre.textContent?.trim()).toBe('Lecture en cours…');
  });

  it('le pilotage lit sans rien provoquer : ni demande, ni suite retenue, ni revue', async () => {
    service.decision.set(decision());
    service.syntheses.set([synthese('s1')]);
    const fixture = await monter({ peutDemander: false, peutStatuer: false, peutRecueillir: false });
    expect(page(fixture).querySelector('form.demande')).toBeNull();
    expect(page(fixture).querySelector('article button')).toBeNull();
  });

  it('montre une lecture : niveau, revue en attente, observations, pistes, suites avec délai, signature', async () => {
    service.syntheses.set([
      synthese('s1'),
      synthese('s2', {
        niveau: 'A_EVALUER_SANS_DELAI', niveauLibelle: 'À évaluer sans délai', perimee: true, statuee: true, opposable: false,
        etat: 'Corrigée', revue: { auteur: 'inf', statut: 'CORRIGEE', commentaire: 'Valeur erronée', faiteA: '2026-11-30T12:00:00Z' },
        observations: [], pistes: [], recommandations: [],
      }),
    ]);
    const fixture = await monter();
    const [premiere, seconde] = [...page(fixture).querySelectorAll('article.synthese')];
    expect(premiere.querySelector('.synthese__niveau')?.className).toBe('synthese__niveau synthese__niveau--attention');
    expect(premiere.querySelector('.revue')?.classList).toContain('revue--attente');
    expect(premiere.querySelector('.revue')?.textContent).toContain('ne fonde aucune décision');
    // L'espace avant le deux-points est insécable : on compare le texte normalisé.
    expect(premiere.querySelector('.observation .observation__appui')?.textContent?.replace(/\s+/g, ' '))
      .toBe('Appui : 145/92 le 29 nov.');
    expect([...premiere.querySelectorAll('.piste__verifier li')].map((li) => li.textContent)).toEqual(['Observance', 'Sel']);
    expect([...premiere.querySelectorAll('.suite__delai')].map((d) => d.textContent?.trim()))
      .toEqual(['— dans les 6 heures', '— dans les 3 jours']);
    expect(premiere.querySelector('.synthese__signature')?.textContent).toContain('Rédigée par Règles locales v3 · 12 donnée(s) lue(s)');
    expect(premiere.querySelectorAll('.suite button').length).toBe(2);

    expect(seconde.classList).toContain('synthese--perimee');
    expect(seconde.querySelector('.synthese__niveau')?.className).toContain('--critique');
    expect(seconde.textContent).toContain('lecture ancienne');
    expect(seconde.querySelector('.revue')?.textContent).toContain('— Valeur erronée');
    expect(seconde.querySelector('.revue')?.classList).not.toContain('revue--attente');
    expect(seconde.querySelector('.bloc')).toBeNull();
    expect(seconde.querySelector('.actions')).toBeNull();
  });

  it('retient une suite, une à une : tâche ouverte, ou déjà ouverte; un refus ne notifie rien', async () => {
    service.syntheses.set([synthese('s1')]);
    const fixture = await monter();
    service.retenirUneSuite.and.resolveTo({ identifiantTache: 't1', libelle: 'Appeler l’usager', echeance: 'x', dejaOuverte: false });
    page(fixture).querySelectorAll<HTMLButtonElement>('.suite button')[0].click();
    await stabiliser(fixture);
    expect(service.retenirUneSuite).toHaveBeenCalledWith('s1', 0);
    expect(notifications.succes).toHaveBeenCalledWith('Tâche ouverte : « Appeler l’usager ».');
    expect(annonce(fixture)).toBe('Tâche ouverte.');

    service.retenirUneSuite.and.resolveTo({ identifiantTache: 't2', libelle: 'Revoir', echeance: 'x', dejaOuverte: true });
    page(fixture).querySelectorAll<HTMLButtonElement>('.suite button')[1].click();
    await stabiliser(fixture);
    expect(service.retenirUneSuite).toHaveBeenCalledWith('s1', 1);
    expect(notifications.succes).toHaveBeenCalledWith('« Revoir la médication » avait déjà été retenue : la tâche existe.');
    expect(annonce(fixture)).toBe('Tâche déjà ouverte.');

    notifications.succes.calls.reset();
    service.retenirUneSuite.and.rejectWith(new Error('409'));
    page(fixture).querySelectorAll<HTMLButtonElement>('.suite button')[0].click();
    await stabiliser(fixture);
    expect(notifications.succes).not.toHaveBeenCalled();
  });

  it('statue : valider sans motif; corriger ou écarter ouvre le motif dans le flux, et l’exige', async () => {
    service.syntheses.set([synthese('s1')]);
    const fixture = await monter();
    const actions = page(fixture).querySelector('article .actions')!;
    const confirmer = (): void => {
      page(fixture).querySelector('ts-saisie-dans-le-flux form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    };

    bouton(fixture, 'Valider', actions).click();
    await stabiliser(fixture);
    expect(service.statuer).toHaveBeenCalledWith('s1', 'VALIDEE', null);
    expect(annonce(fixture)).toBe('Revue enregistrée.');

    const corriger = bouton(fixture, 'Corriger', actions);
    corriger.click();
    await stabiliser(fixture);
    expect(corriger.getAttribute('aria-expanded')).toBe('true');
    expect(page(fixture).querySelector('#revue-s1-titre')!.textContent).toContain('Que corrigez-vous dans cette lecture ?');
    confirmer();
    await stabiliser(fixture);
    expect(page(fixture).querySelector('#revue-s1-motif-erreur')).not.toBeNull();
    expect(service.statuer).toHaveBeenCalledTimes(1);
    corriger.click();
    await stabiliser(fixture);
    expect(page(fixture).querySelector('ts-saisie-dans-le-flux')).toBeNull();

    bouton(fixture, 'Écarter', actions).click();
    await stabiliser(fixture);
    expect(page(fixture).querySelector('#revue-s1-titre')!.textContent).toContain('Pourquoi écartez-vous cette lecture ?');
    service.statuer.and.rejectWith(new Error('409'));
    const motif = page(fixture).querySelector<HTMLTextAreaElement>('#revue-s1-motif')!;
    motif.value = 'Hors sujet';
    motif.dispatchEvent(new Event('input'));
    confirmer();
    await stabiliser(fixture);
    expect(service.statuer).toHaveBeenCalledWith('s1', 'ECARTEE', 'Hors sujet');
    expect(page(fixture).querySelector('ts-saisie-dans-le-flux')).withContext('refusé : le motif reste').not.toBeNull();

    service.statuer.and.resolveTo();
    confirmer();
    await stabiliser(fixture);
    expect(page(fixture).querySelector('ts-saisie-dans-le-flux')).toBeNull();

    bouton(fixture, 'Écarter', actions).click();
    await stabiliser(fixture);
    bouton(fixture, 'Annuler', page(fixture)).click();
    await stabiliser(fixture);
    expect(page(fixture).querySelector('ts-saisie-dans-le-flux')).toBeNull();
  });
});
