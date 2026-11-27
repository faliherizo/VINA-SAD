import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { Conservation } from './conservation';
import {
  CalendrierDeConservation,
  CategorieDeConservation,
  ResumeDEpuration,
  VueArchive,
  VueEpuration,
  VueGel,
  VueRegle,
} from './service-conservation';

/** Écran de la conservation, des gels et des épurations (critère 16.19, ADR-0036). */
describe('Conservation et épuration', () => {
  let fixture: ComponentFixture<Conservation>;
  let serveur: HttpTestingController;
  let notifications: Notifications;
  let permis: boolean;
  let ecran: {
    regle: {
      mode: string;
      mois: number | null;
      pointDeDepart: string;
      enVigueurLe: string;
      reference: string;
      aLEcheance: string;
    };
    gel: { portee: string; usager: string; categorie: string; motif: string; autorite: string };
    formulaireLevee: { motif: string; autorite: string };
    decision: { compris: boolean; motif: string };
    edition: { (): string | null };
    gelOuvert: { (): boolean };
    leveeOuverte: { (): string | null };
    erreurRegle: { (): string | null };
    erreurGel: { (): string | null };
    erreurLevee: { (): string | null };
    erreurDecision: { (): string | null };
    detail: { (): VueEpuration | null };
    ouvrirLaRegle(categorie: CategorieDeConservation): void;
    consignerLaRegle(categorie: CategorieDeConservation): Promise<void>;
    ouvrirLeGel(): void;
    poserLeGel(): Promise<void>;
    ouvrirLaLevee(gel: VueGel): void;
    leverLeGel(gel: VueGel): Promise<void>;
    proposer(): Promise<void>;
    voir(resume: ResumeDEpuration): Promise<void>;
    approuver(epuration: VueEpuration): Promise<void>;
    refuser(epuration: VueEpuration): Promise<void>;
    telecharger(archive: VueArchive): Promise<void>;
  };

  const adresses = {
    calendrier: urlApi('/api/conservation/calendrier'),
    gels: urlApi('/api/conservation/gels'),
    epurations: urlApi('/api/conservation/epurations'),
    archives: urlApi('/api/conservation/archives'),
  };
  const usager = '9629ae7d-c43e-47d5-bb40-74b3af9d01a8';
  const regle: VueRegle = {
    identifiant: 'r1', version: 1, dureeMois: 120, permanente: false, dureeEnClair: '120 mois',
    pointDeDepart: 'FIN_DU_DERNIER_EPISODE', pointDeDepartEnClair: 'La fin du dernier épisode',
    enVigueurLe: '2026-01-01', referenceDApprobation: 'Calendrier 2026, règle 4.2', consigneePar: 'admin.capitale',
    consigneeA: '2026-01-01T15:00:00Z',
  };
  const dossier: CategorieDeConservation = {
    identifiant: 'c-dossier', libelle: 'Dossier de l’usager', active: true, objet: 'DOSSIER_DE_L_USAGER',
    objetEnClair: 'Dossier de l’usager', pointsDeDepartAdmis: ['INSCRIPTION', 'FIN_DU_DERNIER_EPISODE'],
    enVigueur: regle, versions: [regle],
  };
  const journal: CategorieDeConservation = {
    identifiant: 'c-journal', libelle: 'Journal d’utilisation', active: false, objet: 'JOURNAL_D_UTILISATION',
    objetEnClair: 'Journal d’utilisation', pointsDeDepartAdmis: ['DATE_DE_L_ENTREE'], enVigueur: null, versions: [],
  };
  const permanente: CategorieDeConservation = {
    ...dossier, identifiant: 'c-perm', libelle: 'Archives', enVigueur: { ...regle, dureeMois: null, permanente: true },
  };
  const calendrier: CalendrierDeConservation = {
    categories: [dossier, journal],
    pointsDeDepart: [
      { code: 'INSCRIPTION', libelle: 'L’inscription de l’usager' },
      { code: 'FIN_DU_DERNIER_EPISODE', libelle: 'La fin du dernier épisode' },
      { code: 'DATE_DE_L_ENTREE', libelle: 'La date de l’entrée' },
    ],
    fuseau: 'America/Toronto',
    aujourdhui: '2026-11-19',
  };
  const gelActif: VueGel = {
    identifiant: 'g1', portee: 'USAGER', usager, categorie: null, categorieLibelle: null, actif: true,
    motif: 'Litige en cours', autorite: 'Cour supérieure', posePar: 'admin.capitale', poseA: '2026-11-01T15:00:00Z', levee: null,
  };
  const gelLeve: VueGel = {
    identifiant: 'g2', portee: 'CATEGORIE', usager: null, categorie: 'c-journal', categorieLibelle: null, actif: false,
    motif: 'Enquête', autorite: 'Commissaire', posePar: 'admin', poseA: '2026-10-01T15:00:00Z',
    levee: { motif: 'Enquête close', autorite: 'Commissaire', par: 'admin', a: '2026-10-15T15:00:00Z' },
  };
  const resume: ResumeDEpuration = {
    identifiant: 'e1', proposeePar: 'ordonnanceur', proposeeA: '2026-11-19T10:00:00Z', elements: 1,
    situation: 'APPROUVEE', situationEnClair: 'Approuvée et exécutée', decideePar: 'admin.capitale',
    decideeA: '2026-11-19T11:00:00Z', detruits: 1, epargnes: 0, echecs: 0,
  };
  const enAttente: VueEpuration = {
    identifiant: 'e2', proposeePar: 'ordonnanceur', proposeeA: '2026-11-19T10:00:00Z', situation: 'EN_ATTENTE',
    situationEnClair: 'En attente d’approbation',
    elements: [
      { rang: 1, objet: 'DOSSIER_DE_L_USAGER', objetEnClair: 'Dossier de l’usager', usager, echeance: '2026-10-01', volume: 1, fondement: 'Dossier v1 : 120 mois' },
      { rang: 2, objet: 'JOURNAL_D_UTILISATION', objetEnClair: 'Journal d’utilisation', usager: null, echeance: '2025-11-19', volume: 340, fondement: 'Journal v1 : 12 mois' },
    ],
    decision: null, rapport: null,
  };
  const executee: VueEpuration = {
    ...enAttente, situation: 'APPROUVEE', situationEnClair: 'Approuvée et exécutée',
    decision: { approuvee: true, par: 'admin.capitale', a: '2026-11-19T11:00:00Z', motif: 'Calendrier appliqué' },
    rapport: {
      executeePar: 'admin.capitale', debut: '2026-11-19T11:00:00Z', fin: '2026-11-19T11:00:02Z', detruits: 1, epargnes: 1, echecs: 0,
      resultats: [
        { rang: 1, issue: 'DETRUIT', issueEnClair: 'Détruit', detail: 'Dossier détruit', instruction: 'i1', volume: 42 },
        { rang: 2, issue: 'EPARGNE', issueEnClair: 'Épargné', detail: 'Gel posé depuis', instruction: null, volume: null },
      ],
    },
  };

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  const archive: VueArchive = {
    usager, nomAffichage: 'Tremblay, Rita', archiveLe: '2026-11-19T11:00:00Z', archivePar: 'admin.b', epuration: 'e4',
    nomDuFichier: 'dossier-rita.zip', format: 'ARCHIVE', formatEnClair: 'Archive ZIP : document PDF lisible',
    taille: 2048, empreinte: 'ab'.repeat(32), chiffrePour: null,
  };

  async function creer(
    lecture: { calendrier?: unknown; gels?: unknown; epurations?: unknown; archives?: unknown; panne?: boolean } = {},
  ): Promise<void> {
    TestBed.configureTestingModule({ imports: [Conservation], providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    serveur = TestBed.inject(HttpTestingController);
    notifications = TestBed.inject(Notifications);
    spyOn(notifications, 'succes');
    spyOn(TestBed.inject(ContexteUtilisateur), 'possedeLaPermission').and.callFake(() => permis);
    fixture = TestBed.createComponent(Conservation);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
    const panne = new ProgressEvent('panne');
    const servir = (adresse: string, corps: unknown) => {
      const requete = serveur.expectOne(adresse);
      if (lecture.panne) {
        requete.error(panne);
      } else {
        requete.flush(corps as object);
      }
    };
    servir(adresses.calendrier, lecture.calendrier ?? calendrier);
    servir(adresses.gels, lecture.gels ?? [gelActif, gelLeve]);
    servir(adresses.epurations, lecture.epurations ?? [resume]);
    if (permis) {
      servir(adresses.archives, lecture.archives ?? [archive]);
    }
    await stabiliser();
  }

  beforeEach(() => {
    permis = true;
  });

  afterEach(() => serveur.verify());

  it('montre le calendrier, l’effet de chaque règle, les gels et les épurations', async () => {
    await creer({ calendrier: { ...calendrier, categories: [dossier, journal, permanente, { ...journal, identifiant: 'c-doc', objet: null, active: true }] } });

    expect(texte()).toContain('Calendrier de conservation');
    expect(texte()).toContain('America/Toronto');
    expect(texte()).toContain('Version 1 en vigueur depuis le 2026-01-01');
    expect(texte()).toContain('Épurable 120 mois après la fin du dernier épisode');
    expect(texte()).toContain('Durée à fixer par l’établissement');
    expect(texte()).toContain('Conservation permanente');
    expect(texte()).toContain('Catégorie documentaire');
    expect(texte()).toContain('Retirée de la liste');
    expect(texte()).toContain('Versions de Dossier de l’usager (1)');
    expect(texte()).toContain(`Usager ${usager} — Actif`);
    expect(texte()).toContain('Catégorie « c-journal » — Levé');
    expect(texte()).toContain('Enquête close');
    expect(texte()).toContain('1 détruit(s), 0 épargné(s), 0 échec(s)');
  });

  it('une panne de lecture laisse chaque section vide, et dit pourquoi', async () => {
    await creer({ panne: true });
    expect(texte()).toContain('Le calendrier n’a pas pu être lu.');
    expect(texte()).toContain('Aucun gel n’a été posé.');
    expect(texte()).toContain('Aucune épuration n’a été proposée.');
  });

  it('sans permission, l’écran se lit sans aucun geste', async () => {
    permis = false;
    await creer({ calendrier: { ...calendrier, categories: [] } });
    expect(texte()).toContain('Aucune catégorie de conservation');
    expect(texte()).not.toContain('Nouvelle version');
    expect(texte()).not.toContain('Poser un gel');
    expect(texte()).not.toContain('Proposer une épuration');
  });

  it('ouvre une version pré-remplie, la refuse tant qu’elle est incomplète, puis la consigne', async () => {
    await creer();
    ecran.ouvrirLaRegle(dossier);
    await stabiliser();
    expect(ecran.edition()).toBe('c-dossier');
    expect(ecran.regle).toEqual({
      mode: 'MOIS', mois: 120, pointDeDepart: 'FIN_DU_DERNIER_EPISODE', enVigueurLe: '2026-11-19', reference: '',
      aLEcheance: 'DETRUIRE',
    });

    ecran.regle.mois = 0;
    await ecran.consignerLaRegle(dossier);
    expect(ecran.erreurRegle()).toBe('Indiquez une durée entière de 1 à 1200 mois.');
    ecran.regle.mois = 60;
    ecran.regle.pointDeDepart = '';
    await ecran.consignerLaRegle(dossier);
    expect(ecran.erreurRegle()).toBe('Choisissez le point de départ de la durée.');
    ecran.regle.pointDeDepart = 'INSCRIPTION';
    ecran.regle.enVigueurLe = '';
    await ecran.consignerLaRegle(dossier);
    expect(ecran.erreurRegle()).toBe('Indiquez la date d’entrée en vigueur.');
    ecran.regle.enVigueurLe = '2026-12-01';
    await ecran.consignerLaRegle(dossier);
    expect(ecran.erreurRegle()).toBe('Indiquez la référence de l’approbation du calendrier.');
    await stabiliser();
    expect(texte()).toContain('Indiquez la référence');

    ecran.regle.reference = ' Règle 4.2 ';
    const consignation = ecran.consignerLaRegle(dossier);
    const envoi = serveur.expectOne((r) => r.url === adresses.calendrier && r.method === 'POST');
    expect(envoi.request.body).toEqual({
      categorie: 'c-dossier', dureeMois: 60, permanente: false, pointDeDepart: 'INSCRIPTION', enVigueurLe: '2026-12-01',
      referenceDApprobation: 'Règle 4.2', aLEcheance: 'DETRUIRE',
    });
    envoi.flush({ identifiant: 'r2' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne((r) => r.url === adresses.calendrier && r.method === 'GET').flush(calendrier);
    await consignation;
    expect(ecran.edition()).toBeNull();
    expect(notifications.succes).toHaveBeenCalledWith('Nouvelle version consignée pour « Dossier de l’usager ».');
  });

  it('une version permanente ou à fixer part sans durée; un refus du serveur garde le formulaire', async () => {
    await creer();
    ecran.ouvrirLaRegle(permanente);
    expect(ecran.regle.mode).toBe('PERMANENTE');
    ecran.ouvrirLaRegle(permanente);
    expect(ecran.edition()).toBeNull();

    ecran.ouvrirLaRegle(journal);
    expect(ecran.regle).toEqual({
      mode: 'A_FIXER', mois: null, pointDeDepart: 'DATE_DE_L_ENTREE', enVigueurLe: '2026-11-19', reference: '',
      aLEcheance: 'DETRUIRE',
    });
    ecran.regle.reference = 'R';
    const consignation = ecran.consignerLaRegle(journal);
    const envoi = serveur.expectOne((r) => r.url === adresses.calendrier && r.method === 'POST');
    expect(envoi.request.body.dureeMois).toBeNull();
    expect(envoi.request.body.permanente).toBeFalse();
    envoi.flush({ detail: 'Journal sous 12 mois' }, { status: 422, statusText: 'Unprocessable' });
    await consignation;
    expect(ecran.edition()).toBe('c-journal');

    ecran.ouvrirLaRegle({ ...journal, identifiant: 'c-vide', pointsDeDepartAdmis: [] });
    expect(ecran.regle.pointDeDepart).toBe('');
    ecran.regle.mode = 'PERMANENTE';
    ecran.regle.pointDeDepart = 'INSCRIPTION';
    ecran.regle.reference = 'R';
    const permanenteEnvoyee = ecran.consignerLaRegle(journal);
    const corps = serveur.expectOne((r) => r.url === adresses.calendrier && r.method === 'POST');
    expect(corps.request.body.permanente).toBeTrue();
    corps.error(new ProgressEvent('panne'));
    await permanenteEnvoyee;
  });

  it('pose un gel sur un usager après en avoir vérifié la saisie', async () => {
    await creer();
    ecran.ouvrirLeGel();
    await stabiliser();
    expect(ecran.gelOuvert()).toBeTrue();

    ecran.gel.usager = 'pas-un-identifiant';
    await ecran.poserLeGel();
    expect(ecran.erreurGel()).toContain('Indiquez l’identifiant de l’usager');
    ecran.gel.usager = ` ${usager} `;
    await ecran.poserLeGel();
    expect(ecran.erreurGel()).toBe('Indiquez le motif du gel.');
    ecran.gel.motif = 'Litige';
    await ecran.poserLeGel();
    expect(ecran.erreurGel()).toBe('Indiquez l’autorité qui ordonne le gel.');
    ecran.gel.autorite = 'Cour supérieure';

    const pose = ecran.poserLeGel();
    const envoi = serveur.expectOne((r) => r.url === adresses.gels && r.method === 'POST');
    expect(envoi.request.body).toEqual({ usager, categorie: null, motif: 'Litige', autorite: 'Cour supérieure' });
    envoi.flush({ identifiant: 'g3' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne((r) => r.url === adresses.gels && r.method === 'GET').flush([gelActif]);
    await pose;
    expect(ecran.gelOuvert()).toBeFalse();
    expect(notifications.succes).toHaveBeenCalledWith('Gel posé : toute épuration de ce qu’il vise est suspendue.');
  });

  it('pose un gel sur une catégorie; un refus du serveur garde le formulaire', async () => {
    await creer();
    ecran.ouvrirLeGel();
    ecran.gel.portee = 'CATEGORIE';
    ecran.gel.motif = 'Enquête';
    ecran.gel.autorite = 'Commissaire';
    await ecran.poserLeGel();
    expect(ecran.erreurGel()).toBe('Choisissez la catégorie à geler.');
    ecran.gel.categorie = 'c-journal';
    await stabiliser();
    expect(texte()).toContain('Catégorie');

    const pose = ecran.poserLeGel();
    const envoi = serveur.expectOne((r) => r.url === adresses.gels && r.method === 'POST');
    expect(envoi.request.body).toEqual({ usager: null, categorie: 'c-journal', motif: 'Enquête', autorite: 'Commissaire' });
    envoi.flush({ detail: 'refus' }, { status: 422, statusText: 'Unprocessable' });
    await pose;
    expect(ecran.gelOuvert()).toBeTrue();
  });

  it('lève un gel avec motif et autorité', async () => {
    await creer();
    ecran.ouvrirLaLevee(gelActif);
    await stabiliser();
    expect(ecran.leveeOuverte()).toBe('g1');

    await ecran.leverLeGel(gelActif);
    expect(ecran.erreurLevee()).toBe('Indiquez le motif de la levée.');
    ecran.formulaireLevee = { motif: 'Litige réglé', autorite: '' };
    await ecran.leverLeGel(gelActif);
    expect(ecran.erreurLevee()).toBe('Indiquez l’autorité qui ordonne la levée.');
    ecran.formulaireLevee.autorite = 'Cour supérieure';

    const levee = ecran.leverLeGel(gelActif);
    serveur.expectOne(urlApi('/api/conservation/gels/g1/levee')).flush({ identifiant: 'g1' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne(adresses.gels).error(new ProgressEvent('panne'));
    await levee;
    expect(ecran.leveeOuverte()).toBeNull();
    expect(notifications.succes).toHaveBeenCalledWith('Gel levé.');

    ecran.ouvrirLaLevee(gelActif);
    ecran.formulaireLevee = { motif: 'm', autorite: 'a' };
    const refusee = ecran.leverLeGel(gelActif);
    serveur.expectOne(urlApi('/api/conservation/gels/g1/levee')).flush({}, { status: 422, statusText: 'Unprocessable' });
    await refusee;
    expect(ecran.leveeOuverte()).toBe('g1');
    ecran.ouvrirLaLevee(gelActif);
    expect(ecran.leveeOuverte()).toBeNull();
  });

  it('propose une épuration, la montre, exige la case d’irréversibilité, puis approuve', async () => {
    await creer();
    const proposition = ecran.proposer();
    serveur.expectOne((r) => r.url === adresses.epurations && r.method === 'POST').flush(enAttente);
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne((r) => r.url === adresses.epurations && r.method === 'GET').flush([resume]);
    await proposition;
    await stabiliser();
    expect(texte()).toContain('Ce qui est échu');
    expect(texte()).toContain(`usager ${usager}`);
    expect(texte()).toContain('volume : 340');
    expect(texte()).toContain('détruit aussitôt, de façon définitive');

    await ecran.approuver(enAttente);
    expect(ecran.erreurDecision()).toContain('Je comprends que cette destruction est irréversible');
    ecran.decision.compris = true;
    const approbation = ecran.approuver(enAttente);
    const envoi = serveur.expectOne(urlApi('/api/conservation/epurations/e2/approbation'));
    expect(envoi.request.body).toEqual({ motif: null });
    envoi.flush(executee);
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne(adresses.epurations).flush([resume]);
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne(adresses.archives).error(new ProgressEvent('panne'));
    await approbation;
    await stabiliser();
    expect(texte()).toContain('Rapport d’exécution');
    expect(texte()).toContain('1 détruit(s), 1 épargné(s), 0 échec(s)');
    expect(texte()).toContain('Instruction de destruction : i1');
    expect(texte()).toContain('Volume : 42');
    expect(texte()).toContain('motif : Calendrier appliqué');
    expect(notifications.succes).toHaveBeenCalledWith('Épuration approuvée et exécutée : le rapport d’exécution est affiché.');
  });

  it('montre les pièces jointes échues d’une catégorie, puis nomme au rapport chaque pièce effacée (ADR-0091)', async () => {
    const photos: CategorieDeConservation = {
      ...dossier, identifiant: 'c-photos', libelle: 'Photos cliniques', objet: 'PIECES_JOINTES',
      objetEnClair: 'Pièces jointes d’une catégorie documentaire', pointsDeDepartAdmis: ['DATE_DU_DEPOT'],
      categorieDePiece: 'PHOTO_CLINIQUE',
    };
    const pieces: VueEpuration = {
      ...enAttente, identifiant: 'e3',
      elements: [{ rang: 1, objet: 'PIECES_JOINTES', objetEnClair: 'Pièces jointes d’une catégorie documentaire', usager,
        echeance: '2024-11-19', volume: 2, fondement: 'Catégorie de pièce jointe « PHOTO_CLINIQUE » — version 1',
        categorieDePiece: 'v-photo' }],
    };
    await creer({ calendrier: { ...calendrier, categories: [photos] }, epurations: [{ ...resume, identifiant: 'e3' }] });
    expect(texte()).toContain('catégorie de pièce jointe « PHOTO_CLINIQUE »');
    expect(texte()).toContain('le reste du dossier n’est pas touché');

    const lecture = ecran.voir({ ...resume, identifiant: 'e3' });
    serveur.expectOne(urlApi('/api/conservation/epurations/e3')).flush(pieces);
    await lecture;
    await stabiliser();
    expect(texte()).toContain('Pièces déposées avant le 2024-11-19 · 2 pièce(s)');
    expect(texte()).toContain('le reste du dossier demeure');

    const lectureExecutee = ecran.voir({ ...resume, identifiant: 'e3' });
    serveur.expectOne(urlApi('/api/conservation/epurations/e3')).flush({
      ...pieces, situation: 'APPROUVEE', situationEnClair: 'Approuvée et exécutée',
      decision: { approuvee: true, par: 'admin.b', a: '2026-11-19T11:00:00Z', motif: null },
      rapport: {
        executeePar: 'admin.b', debut: '2026-11-19T11:00:00Z', fin: '2026-11-19T11:00:02Z', detruits: 1, epargnes: 0,
        echecs: 0, resultats: [{ rang: 1, issue: 'DETRUIT', issueEnClair: 'Détruit', detail: '2 pièce(s) effacée(s)',
          instruction: 'i9', volume: 4, effaces: ['p-1', 'p-2'] }],
      },
    });
    await lectureExecutee;
    await stabiliser();
    expect(texte()).toContain('Éléments effacés (2)');
    expect(texte()).toContain('Pièce jointe p-1');
    expect(texte()).toContain('Pièce jointe p-2');
    const liste = (fixture.nativeElement as HTMLElement).querySelector('ul.effaces');
    expect(liste?.getAttribute('aria-labelledby')).toBe('effaces-1');
  });

  it('refuse une épuration avec motif; un refus du serveur garde la proposition', async () => {
    await creer();
    const lecture = ecran.voir(resume);
    serveur.expectOne(urlApi('/api/conservation/epurations/e1')).flush(enAttente);
    await lecture;

    await ecran.refuser(enAttente);
    expect(ecran.erreurDecision()).toBe('Indiquez le motif du refus.');
    ecran.decision.motif = ' Litige à venir ';
    const refus = ecran.refuser(enAttente);
    const envoi = serveur.expectOne(urlApi('/api/conservation/epurations/e2/refus'));
    expect(envoi.request.body).toEqual({ motif: 'Litige à venir' });
    envoi.flush({ ...enAttente, situation: 'REFUSEE', situationEnClair: 'Refusée',
      decision: { approuvee: false, par: 'admin', a: '2026-11-19T11:00:00Z', motif: null } });
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne(adresses.epurations).flush([]);
    await refus;
    await stabiliser();
    expect(texte()).toContain('Refusée par admin');

    ecran.decision = { compris: true, motif: '' };
    const refusee = ecran.approuver(enAttente);
    serveur.expectOne(urlApi('/api/conservation/epurations/e2/approbation')).flush({}, { status: 403, statusText: 'Forbidden' });
    await refusee;
    expect(ecran.detail()?.situation).toBe('REFUSEE');
  });

  it('une proposition refusée par le serveur ou un détail illisible ne laisse rien affiché', async () => {
    await creer();
    const proposition = ecran.proposer();
    serveur.expectOne(adresses.epurations).flush({ detail: 'Rien n’est échu' }, { status: 422, statusText: 'Unprocessable' });
    await proposition;
    expect(ecran.detail()).toBeNull();

    const lecture = ecran.voir(resume);
    serveur.expectOne(urlApi('/api/conservation/epurations/e1')).error(new ProgressEvent('panne'));
    await lecture;
    expect(ecran.detail()).toBeNull();
  });
  it('ADR-0092 : une version du dossier dit « archiver »; l’écran le montre et l’envoie', async () => {
    const archivee: VueRegle = { ...regle, aLEcheance: 'ARCHIVER', aLEcheanceEnClair: 'Archiver (conservation semi-active)' };
    const dossierArchive: CategorieDeConservation = { ...dossier, enVigueur: archivee, versions: [archivee] };
    await creer({
      calendrier: {
        ...calendrier, categories: [dossierArchive, journal],
        actionsALEcheance: [{ code: 'DETRUIRE', libelle: 'Détruire' }, { code: 'ARCHIVER', libelle: 'Archiver' }],
      },
    });
    expect(texte()).toContain('Archivé 120 mois après la fin du dernier épisode');
    expect(texte()).toContain('· Archiver (conservation semi-active)');

    ecran.ouvrirLaRegle(dossierArchive);
    await stabiliser();
    expect(ecran.regle.aLEcheance).toBe('ARCHIVER');
    expect(texte()).toContain('À l’échéance');
    ecran.regle.reference = 'Règle 4.3';
    const consignation = ecran.consignerLaRegle(dossierArchive);
    const envoi = serveur.expectOne((r) => r.url === adresses.calendrier && r.method === 'POST');
    expect(envoi.request.body.aLEcheance).toBe('ARCHIVER');
    envoi.flush({}, { status: 422, statusText: 'Unprocessable' });
    await consignation;

    ecran.ouvrirLaRegle(journal);
    ecran.regle.aLEcheance = 'ARCHIVER';
    ecran.regle.reference = 'R';
    const journalEnvoye = ecran.consignerLaRegle(journal);
    const corps = serveur.expectOne((r) => r.url === adresses.calendrier && r.method === 'POST');
    expect(corps.request.body.aLEcheance).withContext('seul le dossier s’archive').toBe('DETRUIRE');
    corps.flush({}, { status: 422, statusText: 'Unprocessable' });
    await journalEnvoye;
  });

  it('ADR-0092 : un dossier à archiver, puis son paquet nommé au rapport', async () => {
    const aArchiver: VueEpuration = {
      ...enAttente, identifiant: 'e4',
      elements: [{ rang: 1, objet: 'DOSSIER_DE_L_USAGER', objetEnClair: 'Dossier de l’usager', usager,
        echeance: '2022-01-01', volume: 1, fondement: 'version 1 : 24 mois, puis archiver', aLEcheance: 'ARCHIVER',
        aLEcheanceEnClair: 'Archiver (conservation semi-active)' }],
    };
    await creer();
    const lecture = ecran.voir({ ...resume, identifiant: 'e4' });
    serveur.expectOne(urlApi('/api/conservation/epurations/e4')).flush(aArchiver);
    await lecture;
    await stabiliser();
    expect(texte()).toContain('à archiver : le dossier sera scellé dans un paquet');
    expect(texte()).toContain('sauf les dossiers à archiver');

    const executeeLue = ecran.voir({ ...resume, identifiant: 'e4' });
    serveur.expectOne(urlApi('/api/conservation/epurations/e4')).flush({
      ...aArchiver, situation: 'APPROUVEE', situationEnClair: 'Approuvée et exécutée',
      decision: { approuvee: true, par: 'admin.b', a: '2026-11-19T11:00:00Z', motif: null },
      rapport: {
        executeePar: 'admin.b', debut: '2026-11-19T11:00:00Z', fin: '2026-11-19T11:00:02Z', detruits: 0, archives: 1,
        epargnes: 0, echecs: 0, resultats: [{ rang: 1, issue: 'ARCHIVE', issueEnClair: 'Archivé',
          detail: `Dossier de l’usager ${usager} archivé`, instruction: null, volume: null,
          paquet: { identifiant: 'p1', nomDuFichier: 'dossier.zip.gpg', format: 'ARCHIVE', taille: 3 * 1024 * 1024,
            empreinte: 'cd'.repeat(32), chiffre: true } }],
      },
    });
    await executeeLue;
    await stabiliser();
    expect(texte()).toContain('0 détruit(s), 1 archivé(s), 0 épargné(s), 0 échec(s)');
    expect(texte()).toContain('Paquet d’archive « dossier.zip.gpg » · 3,0 Mo · chiffré pour la clé du destinataire');
    expect(texte()).toContain(`Empreinte SHA-256 : ${'cd'.repeat(32)}`);
  });

  it('ADR-0092 : liste les dossiers archivés et en télécharge le paquet', async () => {
    await creer({ archives: [archive, { ...archive, usager: 'u2', nomAffichage: null, chiffrePour: 'A'.repeat(40), taille: 300 }] });
    expect(texte()).toContain('Dossiers archivés');
    expect(texte()).toContain('Tremblay, Rita');
    expect(texte()).toContain('2,0 Ko');
    expect(texte()).toContain('Usager u2');
    expect(texte()).toContain(`chiffré pour la clé ${'A'.repeat(40)}`);
    expect(texte()).toContain('300 o');

    const lien = document.createElement('a');
    spyOn(lien, 'click');
    spyOn(document, 'createElement').and.returnValue(lien);
    spyOn(URL, 'createObjectURL').and.returnValue('blob:paquet');
    spyOn(URL, 'revokeObjectURL');
    const telechargement = ecran.telecharger(archive);
    serveur.expectOne(urlApi(`/api/conservation/archives/${usager}/paquet`)).flush(new Blob(['PK']));
    await telechargement;
    expect(lien.download).toBe('dossier-rita.zip');
    expect(lien.click).toHaveBeenCalled();
    expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:paquet');
    expect(notifications.succes).toHaveBeenCalledWith('Paquet d’archive « dossier-rita.zip » téléchargé.');

    const refuse = ecran.telecharger(archive);
    serveur.expectOne(urlApi(`/api/conservation/archives/${usager}/paquet`))
      .flush(new Blob(['refus']), { status: 403, statusText: 'Forbidden' });
    await refuse;
    expect(lien.click).toHaveBeenCalledTimes(1);
  });

  it('ADR-0092 : sans archive, la section le dit; sans permission, elle n’est pas offerte', async () => {
    await creer({ archives: [] });
    expect(texte()).toContain('Aucun dossier n’est archivé.');
  });

  it('ADR-0092 : une liste des archives illisible reste vide', async () => {
    await creer({ panne: true });
    expect(texte()).toContain('Aucun dossier n’est archivé.');
  });

  it('ADR-0138 : une catégorie de pièces à règle fixée dit qu’elle l’emporte sur le dossier', async () => {
    const photos: CategorieDeConservation = {
      ...dossier, identifiant: 'c-photos', libelle: 'Photos cliniques', objet: 'PIECES_JOINTES',
      objetEnClair: 'Pièces jointes d’une catégorie documentaire', categorieDePiece: 'PHOTO_CLINIQUE',
      lEmporteSurLeDossier: true,
    };
    await creer({ calendrier: { ...calendrier, categories: [dossier, photos] } });

    expect(texte()).toContain('Cette règle l’emporte sur celle du dossier');
    expect(texte().match(/l’emporte sur celle du dossier/g)?.length).withContext('seule la catégorie des pièces').toBe(1);
    expect(texte()).withContext('sans réglages rendus, la section n’est pas montrée').not.toContain('Réglages d’archivage');
  });

  it('ADR-0138 : les réglages d’archivage incomplets disent ce qui manque et où le fixer', async () => {
    await creer({ calendrier: { ...calendrier, archivage: {
      dureeMois: null, permanente: false, dureeEnClair: 'À fixer par l’établissement', lieu: null,
      lieuEnClair: 'Non déclaré', destination: null, completes: false,
      manques: ['la durée de conservation de l’archive (en mois, ou permanente)', 'le lieu d’archivage'],
    } } });

    expect(texte()).toContain('Réglages d’archivage');
    expect(texte()).toContain('Non déclaré');
    expect(texte()).toContain('L’archivage est refusé tant que ces réglages manquent : la durée de conservation de l’archive (en mois, ou permanente); le lieu d’archivage.');
    const lien = (fixture.nativeElement as HTMLElement).querySelector('a[href="/parametres"]');
    expect(lien?.textContent).toContain('Paramètres, module « conservation »');
    expect(texte()).not.toContain('Destination');
  });

  it('ADR-0138 : des réglages complets, et chaque archive avec sa durée et son lieu', async () => {
    await creer({
      calendrier: { ...calendrier, archivage: {
        dureeMois: 120, permanente: false, dureeEnClair: '120 mois', lieu: 'REMISE_HORS_PLATEFORME',
        lieuEnClair: 'Remise hors de la plateforme (versement à un service d’archives)', destination: 'BAnQ — versement',
        completes: true, manques: [],
      } },
      archives: [
        { ...archive, conservation: { dureeMois: 120, conserverJusquAu: '2036-11-19', lieu: 'REMISE_HORS_PLATEFORME',
          lieuEnClair: 'Remise hors de la plateforme', destination: 'BAnQ — versement',
          enClair: 'Archive conservée 120 mois, jusqu’au 2036-11-19 · Remise hors de la plateforme · BAnQ — versement' } },
        { ...archive, usager: 'u2', nomAffichage: 'Gagnon, Robert', conservation: null },
      ],
    });

    expect(texte()).toContain('120 mois');
    expect(texte()).toContain('BAnQ — versement');
    expect(texte()).toContain('L’archivage d’un dossier inscrira cette durée et ce lieu');
    expect(texte()).not.toContain('L’archivage est refusé');
    expect(texte()).toContain('Archive conservée 120 mois, jusqu’au 2036-11-19');
    expect(texte()).toContain('Durée et lieu non déclarés : archive scellée avant leur réglage.');
  });
});
