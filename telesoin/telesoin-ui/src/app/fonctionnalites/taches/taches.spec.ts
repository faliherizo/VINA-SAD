import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { WritableSignal, computed, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Horloge } from '../../noyau/horloge';
import { PaginationServeur } from '../../partage/pagination-serveur';
import { CompteursTaches, ServiceTaches, VueHistorique, VueTache, VueTransition } from './service-taches';
import { Taches } from './taches';

const ecarter: VueTransition = { code: 'ECARTER', libelle: 'Écarter', motifExige: true, realisationExigee: false };
const soumettre: VueTransition = { code: 'SOUMETTRE', libelle: 'Soumettre', motifExige: false, realisationExigee: false };
const terminer: VueTransition = { code: 'TERMINER', libelle: 'Terminer', motifExige: false, realisationExigee: true };

const tache = (partiel: Partial<VueTache> = {}): VueTache =>
  ({
    identifiant: 't-1', usager: 'u-1', nomUsager: 'Jeanne Roy', libelle: 'Rappeler la famille', echeance: '2026-12-03',
    assigneA: 'inf.roy', equipeAssignee: null, etat: 'A_FAIRE', libelleEtat: 'À faire', origine: 'MANUELLE',
    libelleOrigine: 'Manuelle', enRetard: false, motifDeCloture: null, creePar: 'inf.roy', creeeA: '2026-12-01',
    etatDuCycle: 'A_FAIRE', transitions: [ecarter, soumettre], motifDeReassignationExige: false,
    ...partiel,
  }) as unknown as VueTache;

/** Il est 15 h le 2 décembre 2026 : la réalisation ne peut pas être datée plus tard. */
const MAINTENANT = new Date(2026, 11, 2, 15, 0);

/** File des tâches de suivi : chaque geste, ce qu'il demande au service, et l'état qu'il laisse à l'écran. */
describe('Tâches de suivi', () => {
  let elements: WritableSignal<readonly VueTache[]>;
  let enChargement: WritableSignal<boolean>;
  let compteurs: WritableSignal<CompteursTaches | null>;
  let roles: boolean;
  let service: jasmine.SpyObj<ServiceTaches>;
  let fixture: ComponentFixture<Taches>;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const textes = (selecteur: string): string[] =>
    [...racine().querySelectorAll(selecteur)].map((noeud) => noeud.textContent!.replace(/\s+/g, ' ').trim());
  const bouton = (debut: string): HTMLButtonElement =>
    [...racine().querySelectorAll<HTMLButtonElement>('button')].find((candidat) => candidat.textContent!.trim().startsWith(debut))!;
  const ecran = (): { usagerChoisi: WritableSignal<string> } => fixture.componentInstance as unknown as { usagerChoisi: WritableSignal<string> };

  async function stabiliser(): Promise<void> {
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise((suite) => setTimeout(suite));
    fixture.detectChanges();
  }

  function saisir(selecteur: string, valeur: string): void {
    const champ = racine().querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  /** « close » est émis par une tâche du navigateur, non pendant le clic. */
  async function fermerLeDialogue(rang: number): Promise<void> {
    racine().querySelectorAll<HTMLButtonElement>('.ts-dialogue__fermeture')[rang].click();
    await new Promise((suite) => setTimeout(suite, 20));
    await stabiliser();
  }

  function confirmer(): void {
    racine().querySelector('ts-saisie-dans-le-flux form')!.dispatchEvent(new Event('submit', { cancelable: true }));
  }

  async function monter(): Promise<void> {
    service = jasmine.createSpyObj<ServiceTaches>(
      'ServiceTaches',
      ['rafraichir', 'transiter', 'achever', 'historique', 'reassigner', 'chercherDesPorteurs', 'ouvrir', 'filtrerParEtat', 'basculerLeRetard',
        'consulter'],
      {
        elements,
        enChargement,
        compteurs,
        etat: signal('A_FAIRE'),
        enRetardSeulement: signal(false),
        total: computed(() => elements().length),
        nombreCharges: computed(() => elements().length),
        pages: new PaginationServeur(computed(() => ({ elements: elements(), numeroPage: 0, taillePage: 10, total: elements().length })), () => Promise.resolve()),
      },
    );
    service.chercherDesPorteurs.and.resolveTo([]);
    service.rafraichir.and.resolveTo();
    service.transiter.and.resolveTo(true);
    service.consulter.and.resolveTo();
    TestBed.configureTestingModule({
      imports: [Taches],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ServiceTaches, useValue: service },
        { provide: ContexteUtilisateur, useValue: { possedeUnDes: () => roles, possedeLaPermission: () => roles } },
        { provide: Horloge, useValue: { maintenant: () => MAINTENANT, aujourdHui: () => '2026-12-02' } },
      ],
    });
    fixture = TestBed.createComponent(Taches);
    document.body.appendChild(fixture.nativeElement);
    await stabiliser();
  }

  beforeEach(() => {
    elements = signal<readonly VueTache[]>([tache()]);
    enChargement = signal(false);
    compteurs = signal<CompteursTaches | null>(null);
    roles = true;
  });

  afterEach(() => racine().remove());

  describe('transition à motif, dans le flux', () => {
    beforeEach(() => monter());

    it('sans motif exigé, la transition part aussitôt', async () => {
      bouton('Soumettre').click();
      await stabiliser();
      expect(service.transiter).toHaveBeenCalledOnceWith('t-1', soumettre);
      expect(racine().querySelector('ts-saisie-dans-le-flux')).toBeNull();
    });

    it('le motif s’ouvre sous la ligne, exige une réponse, puis part et se referme', async () => {
      const declencheur = bouton('Écarter…');
      declencheur.click();
      await stabiliser();

      expect(declencheur.getAttribute('aria-expanded')).toBe('true');
      const ligne = racine().querySelector('tr.saisie-du-motif')!;
      expect(ligne.querySelector('td')!.getAttribute('colspan')).toBe('7');
      expect(ligne.querySelector('#motif-t-1-titre')!.textContent).toContain('Écarter — « Rappeler la famille »');
      const motif = ligne.querySelector<HTMLTextAreaElement>('#motif-t-1-motif')!;
      expect(document.activeElement).toBe(motif);
      expect(ligne.querySelector('label')!.textContent).toBe('Motif (obligatoire)');

      confirmer();
      await stabiliser();
      expect(service.transiter).not.toHaveBeenCalled();
      expect(ligne.querySelector('#motif-t-1-motif-erreur')).not.toBeNull();

      motif.value = 'Doublon d’une autre demande';
      motif.dispatchEvent(new Event('input'));
      confirmer();
      await stabiliser();
      expect(service.transiter).toHaveBeenCalledOnceWith('t-1', ecarter, 'Doublon d’une autre demande');
      expect(racine().querySelector('tr.saisie-du-motif')).toBeNull();
      expect(document.activeElement).toBe(declencheur);
    });

    it('un refus garde le motif ouvert; Annuler, comme un second clic, le referme sans rien envoyer', async () => {
      service.transiter.and.resolveTo(false);
      bouton('Écarter…').click();
      await stabiliser();
      const motif = racine().querySelector<HTMLTextAreaElement>('#motif-t-1-motif')!;
      motif.value = 'Hors délai';
      motif.dispatchEvent(new Event('input'));
      confirmer();
      await stabiliser();
      expect(racine().querySelector('tr.saisie-du-motif')).not.toBeNull();

      bouton('Annuler').click();
      await stabiliser();
      expect(racine().querySelector('tr.saisie-du-motif')).toBeNull();

      bouton('Écarter…').click();
      await stabiliser();
      bouton('Écarter…').click();
      await stabiliser();
      expect(racine().querySelector('tr.saisie-du-motif')).toBeNull();
      expect(service.transiter).toHaveBeenCalledTimes(1);
    });
  });

  describe('file, filtres et liens', () => {
    it('lit la file au démarrage; les indicateurs paraissent avec les compteurs, les filtres passent au service', async () => {
      await monter();
      expect(service.rafraichir).toHaveBeenCalled();
      expect(racine().querySelector('.indicateurs')).toBeNull();

      compteurs.set({ ouvertes: 4, enRetard: 1, faitesTrenteJours: 9 });
      await stabiliser();
      expect(racine().querySelectorAll('ts-tuile-indicateur').length).toBe(4);

      const filtres = [...racine().querySelectorAll<HTMLButtonElement>('.groupe button')];
      expect(filtres.map((filtre) => filtre.getAttribute('aria-pressed'))).toEqual(['true', 'false', 'false', 'false', 'false']);
      filtres[2].click();
      filtres[4].click();
      bouton('En retard seulement').click();
      expect(service.filtrerParEtat.calls.allArgs()).toEqual([['FAITE'], [null]]);
      expect(service.basculerLeRetard).toHaveBeenCalledTimes(1);
    });

    it('ramène la puce focalisée dans sa rangée défilante, anneau compris (ADR-0195)', async () => {
      await monter();
      const derniere = [...racine().querySelectorAll<HTMLButtonElement>('.groupe button')].at(-1)!;
      const defilement = spyOn(derniere, 'scrollIntoView');
      derniere.focus();
      expect(defilement).toHaveBeenCalledOnceWith({ block: 'nearest', inline: 'nearest' });
    });

    it('en chargement, des squelettes; une file vide le dit', async () => {
      elements.set([]);
      enChargement.set(true);
      await monter();
      expect(racine().querySelectorAll('.squelette-ligne').length).toBe(5);

      enChargement.set(false);
      await stabiliser();
      expect(textes('.ts-etat-vide strong')).toEqual(['Aucune tâche']);
    });

    it('le lien mène au dossier, ou à la lecture pour une tâche née d’une interprétation; sans droit, le nom seul', async () => {
      elements.set([
        tache({ enRetard: true, motifDeCloture: 'Doublon' }),
        tache({ identifiant: 't-2', origine: 'INTERPRETATION', assigneA: null, equipeAssignee: 'e-1' } as Partial<VueTache>),
        tache({ identifiant: 't-3', origine: 'SYNCHRONISATION', assigneA: null, etat: 'FAITE', transitions: [] } as Partial<VueTache>),
      ]);
      await monter();
      const liens = [...racine().querySelectorAll<HTMLAnchorElement>('tbody td:nth-child(2) a')].map((lien) => lien.getAttribute('href'));
      expect(liens).toEqual(['/usagers/u-1', '/usagers/u-1/sante#interpretation', '/usagers/u-1']);
      expect(textes('tbody td.identifiant')).toEqual(['inf.roy', 'Équipe', '—']);
      expect(textes('.en-retard .ts-badge--urgente')).toEqual(['En retard']);
      expect(racine().querySelector('a[href="/taches/t-3/reconciliation"]')).not.toBeNull();
      expect(textes('.motif')).toEqual(['Motif : Doublon']);

      fixture.destroy();
      TestBed.resetTestingModule();
      roles = false;
      await monter();
      expect(racine().querySelectorAll('tbody td:nth-child(2) a').length).toBe(0);
      expect(racine().querySelector('a[href="/taches/t-3/reconciliation"]')).toBeNull();
    });

    it('chaque état a sa pastille', async () => {
      elements.set((['A_FAIRE', 'EN_COURS', 'FAITE', 'ANNULEE'] as const).map((etat, rang) =>
        tache({ identifiant: `t-${rang}`, etat, libelleEtat: etat, transitions: [] } as Partial<VueTache>)));
      await monter();
      expect([...racine().querySelectorAll('tbody .ts-badge')].map((badge) => badge.className.match(/ts-badge--\w+/)![0]))
        .toEqual(['ts-badge--vigilance', 'ts-badge--information', 'ts-badge--succes', 'ts-badge--neutre']);
    });
  });

  describe('ouverture d’une tâche', () => {
    beforeEach(() => monter());

    it('dit ce qui manque, puis ouvre la tâche échue en fin de journée et referme le formulaire', async () => {
      service.ouvrir.and.resolveTo(true);
      bouton('Ouvrir une tâche').click();
      await stabiliser();
      const ouvrir = bouton('Ouvrir la tâche');
      expect(ouvrir.disabled).toBeTrue();

      ecran().usagerChoisi.set('u-9');
      await stabiliser();
      ouvrir.click();
      await stabiliser();
      expect(racine().querySelector('#formulaire-tache [role="alert"]')).not.toBeNull();
      expect(service.ouvrir).not.toHaveBeenCalled();

      const [libelle, echeance] = [...racine().querySelectorAll<HTMLInputElement>('#formulaire-tache input.ts-champ__controle')].slice(-2);
      libelle.value = '  Appeler la pharmacie ';
      echeance.value = '2026-12-10';
      ouvrir.click();
      await stabiliser();

      expect(service.ouvrir).toHaveBeenCalledOnceWith('u-9', 'Appeler la pharmacie', new Date('2026-12-10T23:59:00').toISOString());
      expect(racine().querySelector('#formulaire-tache')).toBeNull();
      expect(ecran().usagerChoisi()).toBe('');
    });

    it('un refus du service garde le formulaire; « Annuler » le referme', async () => {
      service.ouvrir.and.resolveTo(false);
      bouton('Ouvrir une tâche').click();
      await stabiliser();
      ecran().usagerChoisi.set('u-9');
      const [libelle, echeance] = [...racine().querySelectorAll<HTMLInputElement>('#formulaire-tache input.ts-champ__controle')].slice(-2);
      libelle.value = 'Appeler';
      echeance.value = '2026-12-10';
      await stabiliser();
      bouton('Ouvrir la tâche').click();
      await stabiliser();
      expect(racine().querySelector('#formulaire-tache')).not.toBeNull();

      racine().querySelector<HTMLButtonElement>('#formulaire-tache .formulaire__actions button')!.click();
      await stabiliser();
      expect(racine().querySelector('#formulaire-tache')).toBeNull();
    });
  });

  describe('réassignation', () => {
    it('exige la personne, et le motif quand l’établissement l’exige; acceptée, le dialogue se vide', async () => {
      elements.set([tache({ motifDeReassignationExige: true } as Partial<VueTache>)]);
      await monter();
      service.reassigner.and.resolveTo(false);
      bouton('Réassigner…').click();
      await stabiliser();
      const envoyer = (): void => {
        racine().querySelector('form.reassignation__forme')!.dispatchEvent(new Event('submit', { cancelable: true }));
      };
      const reassigner = (): HTMLButtonElement => racine().querySelector<HTMLButtonElement>('form.reassignation__forme button')!;
      expect(textes('.dialogue__contexte')).toEqual(['Rappeler la famille — Jeanne Roy']);

      saisir('#qui-reassignation', 'inf.cote');
      expect(reassigner().disabled).withContext('motif exigé, encore vide').toBeTrue();
      envoyer();
      await stabiliser();
      expect(service.reassigner).not.toHaveBeenCalled();

      saisir('#motif-reassignation', ' Absence ');
      envoyer();
      await stabiliser();
      expect(service.reassigner).toHaveBeenCalledOnceWith('t-1', 'inf.cote', 'Absence');
      expect(racine().querySelector('#qui-reassignation')).withContext('refusée : la saisie reste').not.toBeNull();

      service.reassigner.and.resolveTo(true);
      envoyer();
      await stabiliser();
      expect(racine().querySelector('#qui-reassignation')).toBeNull();
    });

    it('propose dès trois caractères les personnes qui gèrent les tâches, et retient celle qu’on choisit', async () => {
      await monter();
      service.chercherDesPorteurs.and.resolveTo([{ valeur: 'inf.gagnon', libelle: 'Émilie Gagnon', details: 'inf.gagnon' }]);
      bouton('Réassigner…').click();
      await stabiliser();

      saisir('#qui-reassignation', 'gag');
      await new Promise((suite) => setTimeout(suite, 300));
      await stabiliser();
      expect(service.chercherDesPorteurs).toHaveBeenCalledOnceWith('gag');
      racine().querySelector<HTMLElement>('[role="option"]')!.click();
      await stabiliser();

      expect(racine().querySelector<HTMLInputElement>('#qui-reassignation')!.value).toBe('inf.gagnon');
    });

    it('la fermeture du dialogue le vide, et la saisie repart de zéro', async () => {
      await monter();
      bouton('Réassigner…').click();
      await stabiliser();
      saisir('#qui-reassignation', 'inf.cote');
      await fermerLeDialogue(0);
      expect(racine().querySelector('#qui-reassignation')).toBeNull();

      bouton('Réassigner…').click();
      await stabiliser();
      expect(racine().querySelector<HTMLInputElement>('#qui-reassignation')!.value).toBe('');
    });
  });

  describe('historique', () => {
    const historique: VueHistorique = {
      complet: false,
      transitions: [
        { nature: 'OUVERTURE', intervenantAvant: null, intervenantApres: 'inf.roy', de: null, libelleDe: null, vers: 'A_FAIRE',
          libelleVers: 'À faire', transition: null, libelleTransition: null, versionDuCycle: 1, auteur: 'inf.roy',
          survenueA: '2026-12-01T12:00:00Z', motif: null, realisation: null },
        { nature: 'REASSIGNATION', intervenantAvant: 'inf.roy', intervenantApres: null, de: 'A_FAIRE', libelleDe: 'À faire',
          vers: 'A_FAIRE', libelleVers: 'À faire', transition: null, libelleTransition: null, versionDuCycle: 1, auteur: 'inf.roy',
          survenueA: '2026-12-01T13:00:00Z', motif: 'Absence', realisation: null },
        { nature: 'TRANSITION', intervenantAvant: null, intervenantApres: null, de: 'A_FAIRE', libelleDe: 'À faire', vers: 'FAITE',
          libelleVers: 'Faite', transition: 'TERMINER', libelleTransition: 'Terminer', versionDuCycle: 1, auteur: 'inf.cote',
          survenueA: '2026-12-02T12:00:00Z', motif: null,
          realisation: { constat: 'Famille jointe', dureeEnMinutes: 15, realiseeLe: '2026-12-02T11:30', fuseau: 'America/Toronto',
            realiseeA: '2026-12-02T16:30:00Z' } },
      ],
    };

    beforeEach(() => monter());

    it('se lit dans un dialogue : lacune signalée, porteurs, motif et réalisation', async () => {
      let rendre!: (lu: VueHistorique | null) => void;
      service.historique.and.returnValue(new Promise((resolution) => (rendre = resolution)));
      bouton('Historique').click();
      await stabiliser();
      expect(textes('ts-dialogue [role="status"]')).toEqual(["Chargement de l'historique…"]);

      rendre(historique);
      await stabiliser();
      expect(racine().querySelector('.historique__lacune')).not.toBeNull();
      expect(textes('.historique__action')).toEqual([
        'Ouverture À faire',
        'Réassignation inf.roy → confiée à l’équipe',
        'Terminer À faire → vers Faite',
      ]);
      expect(textes('.historique__motif')).toEqual(['Motif : Absence']);
      expect(textes('.historique__realisation p')[1]).toBe('Constat : Famille jointe');
      expect(textes('.historique__realisation p')[0]).toContain('— durée réelle : 15 min');
    });

    it('ouvrir l’historique, c’est ouvrir la tâche : elle est consultée (US-632)', async () => {
      service.historique.and.resolveTo({ complet: true, transitions: [] });
      bouton('Historique').click();
      await stabiliser();
      expect(service.consulter).toHaveBeenCalledOnceWith(elements()[0]);
    });

    it('un historique vide le dit; un échec aussi; une réponse arrivée après la fermeture est ignorée', async () => {
      service.historique.and.resolveTo({ complet: true, transitions: [] });
      bouton('Historique').click();
      await stabiliser();
      expect(racine().querySelector('.historique__lacune')).toBeNull();
      expect(racine().querySelector('ts-dialogue ol')).toBeNull();
      expect(racine().querySelector('ts-dialogue [role="alert"]')).toBeNull();
      expect(textes('ts-dialogue p').at(-1)).toBe('Aucune action conservée pour cette tâche.');
      await fermerLeDialogue(1);

      service.historique.and.resolveTo(null);
      bouton('Historique').click();
      await stabiliser();
      expect(racine().querySelector('ts-dialogue [role="alert"]')).not.toBeNull();
      await fermerLeDialogue(1);

      let rendre!: (lu: VueHistorique | null) => void;
      service.historique.and.returnValue(new Promise((resolution) => (rendre = resolution)));
      bouton('Historique').click();
      await stabiliser();
      await fermerLeDialogue(1);
      expect(racine().querySelector('.dialogue__contexte')).toBeNull();
      rendre(historique);
      await stabiliser();
      expect(racine().querySelector('.historique')).toBeNull();
    });
  });

  describe('achèvement documenté', () => {
    beforeEach(async () => {
      elements.set([tache({ transitions: [terminer] } as Partial<VueTache>)]);
      await monter();
      bouton('Terminer…').click();
      await stabiliser();
    });

    it('s’ouvre au-dessus de la file, daté de maintenant, le focus sur son titre', async () => {
      await new Promise((suite) => setTimeout(suite));
      expect(document.activeElement).toBe(racine().querySelector('#titre-realisation'));
      expect(racine().querySelector<HTMLInputElement>('#moment-realisation')!.value).toBe('2026-12-02T15:00');
      expect(bouton('Terminer…').getAttribute('aria-expanded')).toBe('true');

      bouton('Annuler').click();
      await stabiliser();
      expect(racine().querySelector('#realisation-tache')).toBeNull();
    });

    it('dit ce qui manque avant l’envoi, puis consigne constat, durée et moment; un refus s’affiche', async () => {
      const envoyer = async (): Promise<void> => {
        racine().querySelector('form.realisation')!.dispatchEvent(new Event('submit', { cancelable: true }));
        await stabiliser();
      };
      await envoyer();
      expect(textes('#erreur-realisation')[0]).toContain('constat');
      expect(service.achever).not.toHaveBeenCalled();

      saisir('#constat-realisation', ' Famille jointe ');
      saisir('#duree-realisation', '15');
      saisir('#moment-realisation', '2026-12-02T14:30');
      let rendre!: (refus: string | null) => void;
      service.achever.and.returnValue(new Promise((resolution) => (rendre = resolution)));
      await envoyer();
      await envoyer();
      expect(service.achever).withContext('un seul envoi à la fois').toHaveBeenCalledTimes(1);
      expect(service.achever).toHaveBeenCalledWith('t-1', terminer, {
        constat: 'Famille jointe', dureeEnMinutes: 15, realiseeLe: '2026-12-02T14:30',
      });
      rendre('Tâche déjà close.');
      await stabiliser();
      expect(textes('#erreur-realisation')).toEqual(['Tâche déjà close.']);

      saisir('#duree-realisation', '');
      service.achever.and.resolveTo(null);
      await envoyer();
      expect(service.achever.calls.mostRecent().args[2].dureeEnMinutes).toBeNull();
      expect(racine().querySelector('#realisation-tache')).toBeNull();
    });
  });

  describe('tâches à voir (US-632)', () => {
    it('la ligne jamais ouverte le dit en toutes lettres; la tuile « À voir » donne le compte', async () => {
      elements.set([tache({ aVoir: true } as Partial<VueTache>), tache({ identifiant: 't-2', aVoir: false } as Partial<VueTache>)]);
      compteurs.set({ ouvertes: 2, enRetard: 0, faitesTrenteJours: 0, aVoir: 1 });
      await monter();
      expect(textes('tbody .ts-badge--information')).toEqual(['À voir — jamais ouverte']);
      expect(racine().textContent).toContain('À voir');
      expect(racine().textContent).toContain("Tâches que vous n'avez pas encore ouvertes");
    });

    it('un serveur antérieur, sans « à voir », montre zéro plutôt que rien', async () => {
      compteurs.set({ ouvertes: 2, enRetard: 0, faitesTrenteJours: 0 });
      await monter();
      expect(textes('tbody .ts-badge--information')).toEqual([]);
    });
  });
});
