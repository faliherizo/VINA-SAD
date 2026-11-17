import { ComponentFixture, TestBed } from '@angular/core/testing';

import { VueDetection, VueEvenementDeSecurite, formaterEcart, libelleDeRubrique } from './modeles-securite';
import { DemandeDAction, RegistreSecurite } from './registre-securite';

export const A_SIGNALER: VueEvenementDeSecurite = {
  identifiant: 'e1',
  etablissement: 'SQ-GIM',
  titre: 'Refus répétés d’un compte',
  origine: 'DETECTION',
  priseDeConnaissance: '2027-03-16T13:00:00Z',
  ouvertPar: 'exploitation.a',
  ouvertA: '2027-03-16T13:20:00Z',
  etape: 'A_SIGNALER',
  signale: false,
  ecartDeSignalementSecondes: 7500,
  signalement: null,
  inscriptions: [],
  rapport: null,
};

export const SIGNALE: VueEvenementDeSecurite = {
  ...A_SIGNALER,
  identifiant: 'e2',
  titre: 'Courriel mal adressé',
  origine: 'SAISIE',
  etape: 'SIGNALE',
  signale: true,
  ecartDeSignalementSecondes: 3900,
  signalement: {
    renseignementsVises: null,
    raisonSiInconnus: 'Journal en cours d’analyse',
    circonstances: 'Envoi à un mauvais destinataire',
    cause: null,
    survenuDu: '2027-03-15',
    survenuAu: '2027-03-16',
    periodeApproximative: true,
    personnes: 4,
    personnesAuQuebec: 4,
    nombresApproximatifs: true,
    signalePar: 'exploitation.a',
    signaleA: '2027-03-16T14:05:00Z',
  },
  inscriptions: [
    { identifiant: 'm1', nature: 'MESURE', texte: 'Rappel du courriel', precision: 'PRISE', date: '2027-03-16', mesure: null, auteur: 'exploitation.a', a: '2027-03-16T14:05:00Z' },
    { identifiant: 'm2', nature: 'MESURE', texte: 'Formation', precision: 'ENVISAGEE', date: '2027-04-01', mesure: null, auteur: 'exploitation.a', a: '2027-03-16T14:06:00Z' },
    { identifiant: 'c1', nature: 'COMPLEMENT', texte: '5 personnes', precision: 'PERSONNES_CONCERNEES', date: null, mesure: null, auteur: 'exploitation.a', a: '2027-03-16T15:00:00Z' },
    { identifiant: 'p1', nature: 'PREUVE', texte: 'Copie du courriel', precision: 'Coffre ESSAI', date: null, mesure: null, auteur: 'exploitation.a', a: '2027-03-16T15:01:00Z' },
    { identifiant: 'r1', nature: 'COMPTE_RENDU', texte: 'Rappel efficace', precision: null, date: null, mesure: 'm1', auteur: 'exploitation.a', a: '2027-03-16T15:02:00Z' },
    { identifiant: 'o1', nature: 'OBSERVATION', texte: 'Qui a été avisé ?', precision: null, date: null, mesure: null, auteur: 'admin.gim', a: '2027-03-16T16:00:00Z' },
  ],
};

export const RAPPORTE: VueEvenementDeSecurite = {
  ...SIGNALE,
  identifiant: 'e3',
  titre: 'Mot de passe partagé',
  etape: 'RAPPORT_PRODUIT',
  inscriptions: [],
  signalement: { ...SIGNALE.signalement!, renseignementsVises: 'Noms de 4 usagers', raisonSiInconnus: null, cause: 'Partage', survenuAu: null, periodeApproximative: false, nombresApproximatifs: false },
  rapport: {
    causes: 'Mot de passe partagé',
    actions: 'Compte suspendu',
    mesuresDePrevention: 'Second facteur exigé',
    produitPar: 'exploitation.a',
    produitA: '2027-03-20T12:00:00Z',
  },
};

export const DETECTION: VueDetection = {
  identifiant: 'd1',
  etablissement: 'SQ-GIM',
  regle: 'REFUS_REPETES',
  sujet: 'curieux',
  occurrences: 6,
  premiere: '2027-03-16T14:10:00Z',
  derniere: '2027-03-16T14:50:00Z',
  seuil: 5,
  fenetreMinutes: 60,
  releveA: '2027-03-16T15:00:00Z',
  decision: null,
  motif: null,
  evenement: null,
  qualifieePar: null,
};

/** Registre des événements de sécurité (FONC-S08) : délai, rubriques, suites, rapport et actions offertes. */
describe('Registre des événements de sécurité', () => {
  let fixture: ComponentFixture<RegistreSecurite>;

  function afficher(evenements: readonly VueEvenementDeSecurite[], exploitation: boolean): HTMLElement {
    TestBed.configureTestingModule({ imports: [RegistreSecurite] });
    fixture = TestBed.createComponent(RegistreSecurite);
    fixture.componentRef.setInput('evenements', evenements);
    fixture.componentRef.setInput('libelle', 'Registre');
    fixture.componentRef.setInput('exploitation', exploitation);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  function boutons(element: Element): string[] {
    return Array.from(element.querySelectorAll('button')).map((bouton) => bouton.textContent?.trim() ?? '');
  }

  it('dit en toutes lettres un événement non signalé et l’écart qui grandit', () => {
    const page = afficher([A_SIGNALER], true);
    expect(page.textContent).toContain('Non signalé à l’organisme');
    expect(page.textContent).toContain('2 h 05 min depuis la prise de connaissance');
    expect(page.textContent).toContain('Issu d’une détection qualifiée');
    expect(page.textContent).toContain('SQ-GIM');
    expect(boutons(page)).toEqual([
      'Signaler à l’organisme — Refus répétés d’un compte',
      'Consigner une mesure — Refus répétés d’un compte',
      'Consigner une preuve — Refus répétés d’un compte',
    ]);
  });

  it('montre les six rubriques, les suites et les actions d’un événement signalé', () => {
    const page = afficher([SIGNALE], true);
    const texte = page.textContent ?? '';
    expect(texte).toContain('Signalé 1 h 05 min après la prise de connaissance.');
    expect(texte).toContain('Non connus : Journal en cours d’analyse');
    expect(texte).toContain('cause : non encore établie');
    expect(texte).toContain('(approximation)');
    expect(texte).toContain('4, dont 4 au Québec');
    expect(texte).toContain('Rappel du courriel (prise le 2027-03-16) · Formation (envisagée pour le 2027-04-01)');
    expect(texte).toContain('v) Personnes concernées');
    expect(texte).toContain('conservée : Coffre ESSAI');
    expect(texte).toContain('Observation de l’organisme');
    expect(texte).toContain('Saisi par l’exploitation');
    let demande: DemandeDAction | undefined;
    fixture.componentInstance.action.subscribe((emise) => (demande = emise));
    expect(boutons(page).map((libelle) => libelle.split(' — ')[0])).toEqual([
      'Consigner une mesure',
      'Consigner une preuve',
      'Ajouter un complément',
      'Rendre compte d’une mesure',
      'Produire le rapport',
    ]);
    page.querySelectorAll('button')[4].click();
    expect(demande).toEqual({ evenement: SIGNALE, action: 'rapport' });
  });

  it('montre le rapport post-événement, et n’offre plus de le produire', () => {
    const page = afficher([RAPPORTE], true);
    expect(page.textContent).toContain('Rapport post-événement (10.23.05 c)');
    expect(page.textContent).toContain('Second facteur exigé');
    expect(page.textContent).toContain('Noms de 4 usagers');
    expect(page.textContent).toContain('Aucune mesure inscrite pour l’instant.');
    expect(boutons(page).map((libelle) => libelle.split(' — ')[0])).toEqual([
      'Consigner une mesure',
      'Consigner une preuve',
      'Ajouter un complément',
    ]);
  });

  it('n’offre à l’établissement que l’observation, et dit un registre vide', () => {
    const page = afficher([SIGNALE], false);
    expect(boutons(page)).toEqual(['Ajouter une observation — Courriel mal adressé']);
    expect(page.textContent).not.toContain('SQ-GIM');
    fixture.componentRef.setInput('evenements', []);
    fixture.detectChanges();
    expect(page.textContent).toContain('Aucun événement de sécurité inscrit.');
  });

  it('formate l’écart et nomme les rubriques', () => {
    expect(formaterEcart(20)).toBe('moins d’une minute');
    expect(formaterEcart(-5)).toBe('moins d’une minute');
    expect(formaterEcart(600)).toBe('10 min');
    expect(formaterEcart(3 * 86400)).toBe('3 j');
    expect(formaterEcart(86400 + 7200)).toBe('1 j 2 h');
    expect(libelleDeRubrique('MESURES')).toBe('vi) Mesures');
    expect(libelleDeRubrique(null)).toBe('');
  });
});
