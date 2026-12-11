import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, input } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormsModule } from '@angular/forms';
import { NgTemplateOutlet } from '@angular/common';
import { RouterLink, provideRouter } from '@angular/router';

import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { Notifications } from '../../noyau/notifications';
import { PortailPartenaire } from './portail-partenaire';
import { cibleDeLAvis, fonctionsOuvertes, sectionsDuPortail } from './sections-du-portail';
import { Avis, Mandat, OrientationRecue, Portail, ServicePartenaires, VisiteDuMandat } from './service-partenaires';

/** Doublures des panneaux intégrés : le portail les range et les ouvre selon les règles du type; ils ont leurs essais. */
@Component({ selector: 'ts-disponibilites-du-partenaire', template: '<h2>Mes disponibilités</h2>' })
class DisponibilitesDouble {
  readonly mode = input('');
}
@Component({ selector: 'ts-pieces-partagees', template: '<h2>Documents partagés</h2>' })
class PiecesPartageesDouble {
  readonly mode = input('');
}
@Component({ selector: 'ts-historique-des-echanges', template: '<p class="historique">historique {{ orientation() }}</p>' })
class HistoriqueDouble {
  readonly orientation = input<string | null>(null);
  readonly niveauDeTitre = input<2 | 3>(2);
}
@Component({ selector: 'ts-plans-partages', template: '<h2>Plans partagés avec vous</h2>' })
class PlansDouble {}
@Component({ selector: 'ts-services-declares', template: '<p class="services">services</p>' })
class ServicesDeclaresDouble {
  readonly mode = input('');
  readonly mandat = input('');
  readonly enCours = input(false);
}
@Component({ selector: 'ts-pieces-deposees', template: '<p class="depots">dépôts</p>' })
class PiecesDeposeesDouble {
  readonly mode = input('');
  readonly mandat = input('');
  readonly enCours = input(false);
}

const TOUTES = [
  'ORIENTATIONS', 'MESSAGES', 'SIGNALEMENTS', 'CONFIRMATION_DES_SERVICES', 'SERVICES_DECLARES', 'DISPONIBILITES',
  'PIECES_PARTAGEES', 'DEPOT_DE_PIECES', 'PLANS_PARTAGES',
];

function orientation(identifiant: string, partiel: Partial<OrientationRecue> = {}): OrientationRecue {
  return {
    identifiant, nomUsager: 'Tremblay, Louise', service: { identifiant: 's', libelle: 'Aide à domicile' },
    objet: 'Hygiène', motif: 'Perte d’autonomie', proposeeLe: '2026-11-30T09:00:00Z', echeance: '2026-12-05T00:00:00Z',
    statut: 'PROPOSEE', libelleStatut: 'Proposée', motifDeReponse: null, partageAdmis: true,
    commentaires: [{ auteur: 'coord', ecritLe: '2026-11-30T10:00:00Z', texte: 'Urgent' }], ...partiel,
  };
}

function mandat(identifiant: string, partiel: Partial<Mandat> = {}): Mandat {
  return {
    identifiant, partenaire: { identifiant: 'p', libelle: 'EÉSAD de la Côte' }, nomUsager: 'Gagnon, Paul', demande: 'd',
    objet: 'Repas', service: { identifiant: 's', libelle: 'Popote' }, equipe: { identifiant: 'e', libelle: 'SAD Est' },
    acceptePar: 'partenaire', confieLe: '2026-11-01T09:00:00Z', echeance: '2026-12-04T00:00:00Z', enCours: true,
    terminePar: null, termineLe: null, motifDeFin: null, partageAdmis: true,
    messages: [
      { auteur: 'coord', cote: 'ETABLISSEMENT', ecritLe: '2026-11-29T09:00:00Z', texte: 'Bonjour' },
      { auteur: 'moi', cote: 'PARTENAIRE', ecritLe: '2026-11-29T10:00:00Z', texte: 'Reçu' },
    ],
    signalements: [
      { identifiant: 'g1', nature: { identifiant: 'n', libelle: 'Chute' }, description: 'Au salon', signalePar: 'moi',
        signaleLe: '2026-11-28T09:00:00Z', prisEnChargePar: 'coord', prisEnChargeLe: '2026-11-28T10:00:00Z', suite: 'Visite' },
      { identifiant: 'g2', nature: { identifiant: 'n', libelle: 'Refus' }, description: 'Porte close', signalePar: 'moi',
        signaleLe: '2026-11-28T09:00:00Z', prisEnChargePar: null, prisEnChargeLe: null, suite: null },
    ],
    ...partiel,
  };
}

function avis(nature: string, reference: string, actionRequise: boolean): Avis {
  return { nature, libelle: `Avis ${nature}`, actionRequise, le: '2026-11-30T08:00:00Z', reference };
}

function portail(partiel: Partial<Portail> = {}): Portail {
  return {
    partenaire: { identifiant: 'p', libelle: 'EÉSAD de la Côte' },
    fonctions: TOUTES,
    avis: [
      avis('NOUVELLE_DEMANDE', 'o1', true),
      avis('MESSAGE_RECU', 'm1', true),
      avis('SIGNALEMENT_PRIS_EN_CHARGE', 'm1', false),
      avis('FIN_D_ENTENTE', 'x', false),
    ],
    orientations: [orientation('o1'), orientation('o2', { statut: 'ACCEPTEE', libelleStatut: 'Acceptée', partageAdmis: false,
      echeance: null, motifDeReponse: 'ok', commentaires: [] })],
    mandats: [mandat('m1'), mandat('m2', { enCours: false, motifDeFin: 'Fin du besoin', objet: null, echeance: null, messages: [],
      signalements: [] })],
    naturesDeSignalement: [{ identifiant: 'n1', libelle: 'Chute' }],
    ...partiel,
  };
}

const VISITES: VisiteDuMandat[] = [
  { occurrence: 'v1', jour: '2026-11-30', debut: '2026-11-30T09:00:00', usager: 'Gagnon, Paul',
    service: { id: 's', libelle: 'Popote' }, confirmee: false },
  { occurrence: 'v2', jour: '2026-11-29', debut: '2026-11-29T09:00:00', usager: null,
    service: { id: 's', libelle: 'Popote' }, confirmee: true },
];

/** US-578 (maquette E13 b; critères 2.4, 8.2 à 8.6) : le portail du partenaire, dans l'ordre de la maquette. */
describe('Portail partenaire', () => {
  let service: jasmine.SpyObj<ServicePartenaires>;
  let notifications: jasmine.SpyObj<Notifications>;
  let fixture: ComponentFixture<PortailPartenaire>;

  beforeEach(() => {
    service = jasmine.createSpyObj<ServicePartenaires>('ServicePartenaires', [
      'portail', 'visitesAConfirmer', 'repondre', 'commenter', 'ecrireALEtablissement', 'signaler',
    ]);
    notifications = jasmine.createSpyObj<Notifications>('Notifications', ['succes']);
    service.portail.and.resolveTo(portail());
    service.visitesAConfirmer.and.resolveTo(VISITES);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ServicePartenaires, useValue: service },
        { provide: Notifications, useValue: notifications },
      ],
    });
    TestBed.overrideComponent(PortailPartenaire, {
      set: {
        imports: [
          AnnonceDuRefus, DisponibilitesDouble, FormsModule, HistoriqueDouble, PiecesDeposeesDouble, PiecesPartageesDouble, PlansDouble,
          ServicesDeclaresDouble, NgTemplateOutlet, RouterLink,
        ],
      },
    });
  });

  afterEach(() => fixture?.destroy());

  async function monter(): Promise<HTMLElement> {
    fixture = TestBed.createComponent(PortailPartenaire);
    document.body.appendChild(fixture.nativeElement);
    await stabiliser();
    return fixture.nativeElement as HTMLElement;
  }

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      fixture.detectChanges();
      await fixture.whenStable();
      await new Promise((resolution) => setTimeout(resolution, 0));
    }
    fixture.detectChanges();
  }

  function bouton(racine: HTMLElement, nom: string): HTMLButtonElement {
    const trouve = [...racine.querySelectorAll<HTMLButtonElement>('button')]
      .find((un) => (un.getAttribute('aria-label') ?? un.textContent?.trim()) === nom);
    if (!trouve) {
      throw new Error(`Bouton introuvable : ${nom}`);
    }
    return trouve;
  }

  async function saisir(racine: HTMLElement, selecteur: string, valeur: string): Promise<void> {
    const champ = racine.querySelector<HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    await stabiliser();
  }

  async function soumettre(racine: HTMLElement): Promise<void> {
    racine.querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
    await stabiliser();
  }

  it('dans l’ordre de la maquette : portée, sections, avis, demandes, mandats, visites, plans, disponibilités, documents', async () => {
    const racine = await monter();
    expect(racine.querySelector('h1')?.textContent?.trim()).toBe('Portail partenaire — EÉSAD de la Côte');
    expect(racine.querySelector('.portee')?.textContent).toContain(
      'Votre accès ouvre : les demandes orientées, les messages à l’établissement, les signalements');
    const titres = [...racine.querySelectorAll('h2')].map((titre) => titre.textContent?.trim());
    expect(titres).toEqual([
      'Avis — les actions requises d’abord', 'Demandes orientées vers vous', 'Mes mandats', 'Visites à confirmer',
      'Plans partagés avec vous', 'Mes disponibilités', 'Documents partagés',
    ]);
    const liens = [...racine.querySelectorAll<HTMLAnchorElement>('nav[aria-label="Sections du portail"] a')];
    expect(liens.map((lien) => lien.textContent?.trim())).toEqual([
      'Avis', 'Demandes orientées', 'Mes mandats', 'Visites à confirmer', 'Plans partagés', 'Mes disponibilités',
      'Documents partagés', 'Échanges',
    ]);
    expect(liens.at(-1)?.getAttribute('href')).toBe('/echanges');
    expect(liens[0].getAttribute('href')).toBe('/#avis');
  });

  it('chaque avis dit en mots s’il attend un geste, et mène à ce qu’il désigne', async () => {
    const racine = await monter();
    const avisAffiches = [...racine.querySelectorAll('ul[aria-label="Avis du portail"] > li')];
    expect(avisAffiches.map((un) => un.querySelector('strong')?.textContent?.trim())).toEqual([
      'Action requise', 'Action requise', 'Information', 'Information',
    ]);
    expect(avisAffiches[3].querySelector('button')).withContext('une fin d’entente ne mène à rien').toBeNull();

    bouton(racine, 'Voir la demande de Tremblay, Louise').click();
    expect(document.activeElement?.id).toBe('orientation-o1');
    bouton(racine, 'Lire le message au sujet de Gagnon, Paul').click();
    expect(document.activeElement?.id).toBe('mandat-m1');
    bouton(racine, 'Voir le mandat de Gagnon, Paul').click();
    expect(document.activeElement?.id).toBe('mandat-m1');
  });

  it('un lien de section place le focus sur le titre de la section', async () => {
    const racine = await monter();
    racine.querySelector<HTMLAnchorElement>('nav[aria-label="Sections du portail"] a[href="/#plans"]')!.click();
    await new Promise((resolution) => setTimeout(resolution, 0));
    expect(document.activeElement?.textContent).toBe('Plans partagés avec vous');
    expect(document.activeElement?.getAttribute('tabindex')).toBe('-1');
    racine.querySelector<HTMLAnchorElement>('a[href="/#mandats"]')!.click();
    await new Promise((resolution) => setTimeout(resolution, 0));
    expect(document.activeElement?.id).toBe('titre-mandats');
    racine.querySelector<HTMLAnchorElement>('a[href="/#mandats"]')!.click();
    await new Promise((resolution) => setTimeout(resolution, 0));
    expect(document.activeElement?.id).withContext('tabindex déjà posé').toBe('titre-mandats');
  });

  it('les demandes, mandats et visites se lisent en entier, états écrits', async () => {
    const texte = (await monter()).textContent ?? '';
    expect(texte).toContain('Proposée — Tremblay, Louise');
    expect(texte).toContain('Aide à domicile : Hygiène');
    expect(texte).toContain('Motif de l\'orientation : Perte d’autonomie');
    expect(texte).toContain('· échéance 2026-12-05 00:00');
    expect(texte).toContain('coord (2026-11-30 10:00) : Urgent');
    expect(texte).toContain('· ok');
    expect(texte).toContain('Suivi par SAD Est · confié le 2026-11-01 09:00');
    expect(texte).toContain('Terminé : Fin du besoin');
    expect(texte).toContain('Établissement — coord, 2026-11-29 09:00 : Bonjour');
    expect(texte).toContain('Vous — moi, 2026-11-29 10:00 : Reçu');
    expect(texte).toContain('Signalement « Chute » : Au salon — suite : Visite');
    expect(texte).toContain('— en attente de prise en charge');
    expect(texte).toContain('Aucun message.');
    expect(texte).toContain('2026-11-30 09:00 · Popote');
    expect(texte).toContain('Gagnon, Paul · à confirmer');
    expect(texte).toContain('Sans usager · confirmée');
    expect(texte).toContain('Confirmer la visite du 2026-11-30 09:00');
    expect(texte).toContain('Voir la visite du 2026-11-29 09:00');
  });

  it('US-599 : l’historique des échanges d’une demande se déplie sous elle, une à la fois', async () => {
    const racine = await monter();
    const bascule = (orientation: string) =>
      racine.querySelector<HTMLButtonElement>(`button[aria-controls="historique-${orientation}"]`)!;
    expect(bascule('o1').getAttribute('aria-expanded')).toBe('false');
    expect(bascule('o1').getAttribute('aria-label')).toBe('Historique des échanges — demande de Tremblay, Louise');
    expect(bascule('o1').textContent!.trim()).toBe('Historique des échanges');
    expect(racine.querySelector('.historique')).toBeNull();

    bascule('o1').click();
    await stabiliser();
    expect(bascule('o1').getAttribute('aria-expanded')).toBe('true');
    expect(racine.querySelector('#historique-o1 .historique')!.textContent).toContain('historique o1');

    bascule('o2').click();
    await stabiliser();
    expect(racine.querySelector('#historique-o1 .historique')).toBeNull();
    expect(racine.querySelector('#historique-o2 .historique')).not.toBeNull();

    bascule('o2').click();
    await stabiliser();
    expect(racine.querySelector('.historique')).toBeNull();
  });

  it('accepte une demande : le mandat est annoncé, les visites relues', async () => {
    const racine = await monter();
    service.repondre.and.resolveTo(portail({ orientations: [] }));
    bouton(racine, 'Accepter la demande de Tremblay, Louise').click();
    await stabiliser();
    expect(service.repondre).toHaveBeenCalledWith('o1', 'ACCEPTEE', null);
    expect(notifications.succes).toHaveBeenCalledWith('Demande acceptée : un mandat vous est confié.');
    expect(racine.querySelector('[role="status"]')?.textContent).toBe('Demande acceptée : un mandat vous est confié.');
    expect(racine.textContent).toContain('Aucune demande ne vous est orientée.');
    expect(service.visitesAConfirmer).toHaveBeenCalledTimes(2);
  });

  it('refuse une demande, motif saisi sous la demande; « Annuler » referme', async () => {
    const racine = await monter();
    const refuser = bouton(racine, 'Refuser la demande de Tremblay, Louise');
    refuser.click();
    await stabiliser();
    expect(refuser.getAttribute('aria-expanded')).toBe('true');
    bouton(racine, 'Annuler').click();
    await stabiliser();
    expect(racine.querySelector('form')).toBeNull();

    refuser.click();
    await stabiliser();
    await saisir(racine, '#refus-o1', 'Plus de places');
    service.repondre.and.resolveTo(portail());
    await soumettre(racine);
    expect(service.repondre).toHaveBeenCalledWith('o1', 'REFUSEE', 'Plus de places');
    expect(notifications.succes).toHaveBeenCalledWith('Demande refusée.');
  });

  it('commente une demande', async () => {
    const racine = await monter();
    bouton(racine, 'Commenter la demande de Tremblay, Louise').click();
    await stabiliser();
    await saisir(racine, '#commentaire-o1', 'Dès lundi');
    service.commenter.and.resolveTo(portail());
    await soumettre(racine);
    expect(service.commenter).toHaveBeenCalledWith('o1', 'Dès lundi');
    expect(notifications.succes).toHaveBeenCalledWith('Commentaire envoyé.');
  });

  it('écrit à l’établissement au sujet d’un usager', async () => {
    const racine = await monter();
    bouton(racine, 'Écrire à l’établissement au sujet de Gagnon, Paul').click();
    await stabiliser();
    await saisir(racine, '#message-m1', 'Visite faite');
    service.ecrireALEtablissement.and.resolveTo(portail());
    await soumettre(racine);
    expect(service.ecrireALEtablissement).toHaveBeenCalledWith('m1', 'Visite faite');
    expect(notifications.succes).toHaveBeenCalledWith('Message envoyé.');
  });

  it('signale un écart; un refus du serveur reste sous le formulaire, saisie conservée', async () => {
    const racine = await monter();
    bouton(racine, 'Signaler un écart ou un événement au sujet de Gagnon, Paul').click();
    await stabiliser();
    await saisir(racine, '#nature-m1', 'n1');
    await saisir(racine, '#description-m1', 'Chute au salon');
    service.signaler.and.rejectWith(new HttpErrorResponse({ status: 422, error: { detail: 'Mandat terminé.' } }));
    await soumettre(racine);
    expect(service.signaler).toHaveBeenCalledWith('m1', 'n1', 'Chute au salon');
    expect(racine.querySelector('form [role="alert"]')?.textContent).toBe('Mandat terminé.');
    expect(racine.querySelector<HTMLTextAreaElement>('#description-m1')?.value).toBe('Chute au salon');

    service.signaler.and.resolveTo(portail());
    await soumettre(racine);
    expect(notifications.succes).toHaveBeenCalledWith('Signalement envoyé.');
    expect(racine.querySelector('form')).toBeNull();
  });

  it('un geste sans formulaire refusé : le refus s’affiche en tête', async () => {
    const racine = await monter();
    service.repondre.and.rejectWith(new HttpErrorResponse({ status: 403 }));
    bouton(racine, 'Accepter la demande de Tremblay, Louise').click();
    await stabiliser();
    expect(racine.querySelector(':scope > [role="alert"]')?.textContent?.trim()).toBeTruthy();
  });

  it('portail fermé : le refus du serveur dit pourquoi, et rien d’autre ne s’affiche', async () => {
    service.portail.and.rejectWith(new HttpErrorResponse({ status: 403, error: { detail: 'Partenaire suspendu.' } }));
    const racine = await monter();
    expect(racine.querySelector('[role="alert"]')?.textContent).toBe('Partenaire suspendu.');
    expect(racine.querySelector('h1')?.textContent?.trim()).toBe('Portail partenaire');
    expect(racine.querySelector('nav')).toBeNull();
  });

  it('les règles du type ferment des sections : ni lien, ni section, ni bouton d’avis vers elles', async () => {
    service.portail.and.resolveTo(portail({
      fonctions: [], orientations: [], mandats: [mandat('m3', { partageAdmis: false })],
      avis: [avis('NOUVELLE_DEMANDE', 'o1', true), avis('ECHEANCE_DE_LA_DEMANDE', 'inconnu', true)],
    }));
    const racine = await monter();
    expect(service.visitesAConfirmer).not.toHaveBeenCalled();
    expect(racine.querySelector('.portee')).toBeNull();
    expect([...racine.querySelectorAll('nav a')].map((lien) => lien.textContent?.trim()))
      .toEqual(['Avis', 'Mes mandats', 'Échanges']);
    expect([...racine.querySelectorAll('h2')].map((titre) => titre.textContent?.trim()))
      .toEqual(['Avis — les actions requises d’abord', 'Mes mandats']);
    expect(racine.querySelector('ul[aria-label="Avis du portail"] button')).toBeNull();
    expect(racine.querySelector('.services')).toBeNull();
    expect(racine.querySelector('.depots')).toBeNull();
    expect(racine.querySelector('#mandat-m3 .actions')).toBeNull();
  });

  it('les visites illisibles laissent la liste vide; un portail sans avis ni mandat le dit', async () => {
    service.portail.and.resolveTo(portail({ avis: [], mandats: [], orientations: [] }));
    service.visitesAConfirmer.and.rejectWith(new Error('panne'));
    const texte = (await monter()).textContent ?? '';
    expect(texte).toContain('Aucun avis.');
    expect(texte).toContain('Aucun mandat ne vous est confié.');
    expect(texte).toContain('Aucune visite de vos mandats ces 31 derniers jours.');
  });

  it('le rangement : sections offertes, fonctions nommées, cible d’un avis', () => {
    expect(sectionsDuPortail([])).toEqual(['avis', 'mandats']);
    expect(sectionsDuPortail(['PLANS_PARTAGES', 'INCONNUE'])).toEqual(['avis', 'mandats', 'plans']);
    expect(fonctionsOuvertes(['PLANS_PARTAGES', 'ORIENTATIONS', 'INCONNUE'])).toEqual(['orientations', 'plans-partages']);
    const lu = portail();
    expect(cibleDeLAvis(avis('DEMANDE_RETIREE', 'o2', false), lu)).toEqual(
      { geste: 'demande', element: 'orientation-o2', usager: 'Tremblay, Louise' });
    expect(cibleDeLAvis(avis('MANDAT_TERMINE', 'm2', false), lu)).toEqual(
      { geste: 'mandat', element: 'mandat-m2', usager: 'Gagnon, Paul' });
    expect(cibleDeLAvis(avis('NOUVELLE_DEMANDE', 'absente', true), lu)).toBeNull();
    expect(cibleDeLAvis(avis('FIN_D_ENTENTE', 'x', false), lu)).toBeNull();
  });

  it('US-617 : une modification de l’établissement mène au mandat qu’elle touche; celle d’un plan, nulle part', () => {
    const lu = portail();
    for (const nature of ['PRIORITE_DE_LA_DEMANDE_MODIFIEE', 'ECHEANCE_DE_LA_DEMANDE_MODIFIEE', 'PIECE_PARTAGEE',
      'PIECE_RETIREE_DU_PARTAGE', 'DEPOT_ACCEPTE', 'DEPOT_REFUSE', 'SERVICE_DECLARE_RECONNU',
      'SERVICE_DECLARE_CONTESTE']) {
      expect(cibleDeLAvis(avis(nature, 'm2', false), lu)).withContext(nature).toEqual(
        { geste: 'mandat', element: 'mandat-m2', usager: 'Gagnon, Paul' });
    }
    expect(cibleDeLAvis(avis('PLAN_PARTAGE_MODIFIE', 'acces-1', false), lu)).toBeNull();
  });
});
