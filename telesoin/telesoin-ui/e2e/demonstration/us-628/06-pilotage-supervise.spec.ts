import { Locator, Page, expect } from '@playwright/test';

import { trouverDePageEnPage } from './aides/pagination-filmee';
import { Scene, motif } from './moteur/scene';
import { filmerLeProfil } from './moteur/tournage';
import { exigerLaChargeDeLUsagere } from './pilotage/charges';
import { CONTINUITE, choisirLaPersonne, interventionsAVenir, remplacer, reprendreLesSuspensionsLaissees } from './pilotage/continuite';
import { cosigner, documentACosigner, exigerUnPlanACosigner, montrerLaFileSansLui } from './pilotage/cosignature';
import { JEUDI, MARDI, MERCREDI, aujourdhui, dansDesJours, iso, jourDuFilm } from './pilotage/dates';
import {
  PartenaireFacturier, exigerLePartenaire, joindreLaFacture, montrerLeTarif, rapprochement,
} from './pilotage/factures';
import { rangerLesMessages, voirLeMessage } from './pilotage/gestes';
import { exigerLInscriptionDeRose, inscriptionDe, retrouverLInscription } from './pilotage/liste-d-attente';
import {
  EQUIPE_DU_FILM, INTERVENANTE, REMPLACANTE, assignerLIntervenante, montrerLaSemaineDe, ouvrirLaVisite, panneau, planifier,
  retirerLesVisites,
} from './pilotage/planification';
import {
  choisirLaPeriode, confirmerLIdentite, exportDuRapport, lignesDuRapport, nombreDeLignes, ouvrirLeRapport, produireLeRapport,
  tableauDuRapport, telecharger,
} from './pilotage/rapports';
import { ADRESSES, choisirLaJournee, exigerUnPlan, sequences } from './pilotage/routes';
import {
  afficherLaPeriode, correctionsAApprouver, ecarts, exigerLesServicesDeLIntervenante, laisserUneVisiteAnnulee,
  planifierLaVisiteDuJour, planifierUneVisiteAssignee,
} from './pilotage/services-rendus';
import { ciblageDuType, ciblerLePlanDeSoins, exigerLeCiblage } from './pilotage/types-de-plan';

/** Acte 6 — le pilote supervise : cosigner, rapprocher, remplacer, mesurer, exporter (`profil-pilotage-clinique.md`). */

const RUBRIQUE_AGENDA = 'Agenda et tournées';
const RUBRIQUE_SERVICES = 'Services rendus';
const RUBRIQUE_INDICATEURS = 'Indicateurs';

const alerte = (page: Page, texte: string | RegExp): Locator => page.getByRole('alert').filter({ hasText: texte }).first();
const formulaire = (page: Page, nom: string | RegExp): Locator => page.getByRole('form', { name: nom });

/** Ce que les préalables d'une diapositive trouvent ou créent, et que ses gestes désignent. */
let visiteDuJour = '';
let demandeDeRose = '';
let partenaire: PartenaireFacturier = { nom: '', entente: '' };

const jourDuRemplacement = (): Date => jourDuFilm(MERCREDI);
const debutDeLaSuspension = (): Date => jourDuFilm(MARDI, 6);
const suspensionDuFilm = (scene: Scene): Locator => scene.page
  .getByRole('list', { name: `Suspensions des services de ${scene.donnee('usager')}` }).locator('> li')
  .filter({ hasText: scene.suffixe(scene.donnee('precision')) }).first();

const rechercheDetaillee = (page: Page): Locator => page.getByRole('search', { name: "Recherche détaillée d'un usager" });
const usagereTrouvee = (scene: Scene): Locator => scene.page.getByRole('list', { name: 'Usagers trouvés' })
  .getByRole('link', { name: scene.donnee('usager') }).first();

async function ouvrirLaRechercheDetaillee(scene: Scene): Promise<void> {
  if (await rechercheDetaillee(scene.page).isVisible()) return;
  await scene.cliquer(scene.page.getByRole('button', { name: 'Recherche détaillée' }));
  await expect(rechercheDetaillee(scene.page)).toBeVisible();
}

/** Un seul critère à la fois : les précédents s'effacent. */
async function chercherPar(scene: Scene, critere: string, saisir: (champ: Locator) => Promise<void>): Promise<void> {
  const recherche = rechercheDetaillee(scene.page);
  await scene.cliquer(recherche.getByRole('button', { name: 'Effacer les critères' }));
  await saisir(recherche.getByLabel(critere, { exact: true }));
  await scene.cliquer(recherche.getByRole('button', { name: 'Rechercher', exact: true }));
}

async function montrerQuElleEstTrouvee(scene: Scene): Promise<void> {
  await scene.page.waitForLoadState('networkidle');
  await scene.montrer(usagereTrouvee(scene), 1800);
}

async function exporterLeDossier(scene: Scene, nomAttendu: RegExp): Promise<void> {
  const fichier = await telecharger(scene, scene.page.getByRole('button', { name: 'Exporter le dossier' }), 800);
  expect(fichier.nom).toMatch(nomAttendu);
  const exporte = scene.page.getByRole('status').filter({ hasText: 'Dossier exporté' }).first();
  await expect(exporte).toContainText(/[0-9a-f]{16,}/);
  await scene.montrer(exporte, 2500);
}

async function apercevoirLeTransfert(scene: Scene, recoit: string): Promise<void> {
  const transfert = formulaire(scene.page, 'Préparer un transfert de charge');
  await choisirLaPersonne(scene, transfert.getByLabel('Intervenant qui reçoit'), recoit);
  await scene.cliquer(transfert.getByRole('button', { name: "Voir l'aperçu" }));
}

/** Le décompte affiché d'un état; le suivi ne nomme que ceux de la période. */
async function nombreDansLEtat(scene: Scene, etat: string): Promise<string> {
  const ligne = scene.page.getByRole('list', { name: "Nombre d'interventions par état" }).getByRole('listitem')
    .filter({ hasText: new RegExp(`^\\s*${etat}\\s*\\d+\\s*$`) });
  await scene.montrer(ligne, 1200);
  return /(\d+)\s*$/.exec((await ligne.innerText()).trim())![1]!;
}

filmerLeProfil('pilotage-clinique', 'Pilotage clinique', {
  'DEMO-PIL-16': {
    avant: (scene) => exigerUnPlanACosigner(scene),
    gestes: {
      connexion: (scene) => scene.seConnecter(),
      file: async (scene) => {
        await scene.aller('Coordination', 'À cosigner ou approuver', 'Documents à cosigner ou à approuver');
        await scene.montrer(documentACosigner(scene), 2000);
        await scene.cliquer(documentACosigner(scene).getByRole('button', { name: /^Ouvrir / }));
        await scene.montrer(scene.page.getByRole('region', { name: 'Signature' }));
      },
      cosigner: async (scene) => {
        const titre = (await documentACosigner(scene).getByRole('heading', { level: 3 }).first().innerText()).trim();
        await cosigner(scene);
        await montrerLaFileSansLui(scene, titre);
      },
    },
  },
  'DEMO-PIL-17': {
    avant: (scene) => exigerLesServicesDeLIntervenante(scene),
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller(RUBRIQUE_SERVICES, 'Services rendus', 'Services rendus');
        await afficherLaPeriode(scene, aujourdhui(), aujourdhui());
        await scene.montrer(ecarts(scene.page));
      },
      ecarts: async (scene) => {
        for (const nature of [scene.donnee('ecart'), scene.donnee('sansAutorisation')]) {
          const ligne = ecarts(scene.page).getByRole('row').filter({ hasText: nature });
          await trouverDePageEnPage(scene, scene.page.locator('ts-file-des-ecarts'), ligne);
          await scene.montrer(ligne.first().getByText(nature), 2000);
        }
      },
      inverse: async (scene) => {
        await afficherLaPeriode(scene, aujourdhui(), iso(dansDesJours(-1)));
        await scene.montrer(alerte(scene.page, 'La période va du premier au dernier jour'), 2000);
      },
      corrections: async (scene) => {
        await scene.cliquer(scene.page.getByRole('navigation', { name: 'Vues de la page Services rendus' })
          .getByRole('link', { name: /^Corrections à approuver/ }));
        await scene.montrer(correctionsAApprouver(scene.page).getByText(scene.donnee('motifDeCorrection')), 2500);
      },
      approuver: async (scene) => {
        const enAttente = correctionsAApprouver(scene.page).getByRole('button', { name: 'Approuver' });
        const nombre = await enAttente.count();
        await scene.cliquer(enAttente);
        await voirLeMessage(scene, 'Correction approuvée.');
        await expect(enAttente).toHaveCount(nombre - 1);
        await scene.montrer(correctionsAApprouver(scene.page));
      },
    },
  },
  'DEMO-PIL-18': {
    avant: async (scene) => {
      await rangerLesMessages(scene);
      visiteDuJour = await planifierLaVisiteDuJour(scene.page, scene.suffixe(scene.donnee('lieu')));
    },
    gestes: {
      ouvrir: async (scene) => {
        const { page } = scene;
        await scene.aller(RUBRIQUE_SERVICES, 'Services rendus', 'Services rendus');
        await afficherLaPeriode(scene, aujourdhui(), aujourdhui());
        // Le tableau porte sa période : le parcourir avant qu'il change chercherait dans la liste précédente.
        await expect(ecarts(page)).toBeVisible();
        const visite = ecarts(page).locator(`[data-occurrence="${visiteDuJour}"]`);
        await trouverDePageEnPage(scene, page.locator('ts-file-des-ecarts'), visite);
        await scene.cliquer(visite);
        const mecanisme = page.getByLabel('Mécanisme de confirmation');
        await expect(mecanisme.locator('option')).toHaveText([scene.donnee('mecanisme')]);
        await scene.montrer(mecanisme, 2500);
      },
      sansProvenance: async (scene) => {
        await scene.choisir(scene.page.getByLabel('Statut de réalisation'), scene.donnee('statut'));
        await scene.cliquer(scene.page.getByRole('button', { name: 'Confirmer le service' }));
        await scene.montrer(alerte(scene.page, 'cite sa provenance'), 2000);
      },
      provenance: async (scene) => {
        await scene.taper(scene.page.getByLabel('Provenance (feuille de route, appel…)'), scene.donnee('provenance'));
        await scene.cliquer(scene.page.getByRole('button', { name: 'Confirmer le service' }));
        const version = scene.page.getByRole('list', { name: 'Versions du service rendu' }).getByRole('listitem').first();
        await expect(version).toContainText('Saisie administrative a posteriori par');
        await expect(version).toContainText(`provenance : ${scene.donnee('provenance')}`);
        await scene.montrer(version.getByText('Saisie administrative a posteriori par'), 2500);
      },
    },
  },
  'DEMO-PIL-19': {
    avant: ({ page }) => exigerUnPlan(page),
    gestes: {
      lire: async (scene) => {
        await scene.aller(RUBRIQUE_AGENDA, "Routes de l'équipe", "Routes de l'équipe");
        await choisirLaJournee(scene);
        await scene.cliquer(scene.page.getByRole('button', { name: 'Lire le plan' }));
        await scene.montrer(sequences(scene.page), 2000);
      },
      executee: async (scene) => {
        const { page } = scene;
        await scene.cliquer(page.getByRole('button', { name: 'Route exécutée', exact: true }));
        await scene.cliquer(page.getByRole('button', { name: 'Comparer au réalisé' }));
        const executees = page.getByRole('table', { name: /^Route exécutée de / });
        await expect(executees.first()).toBeVisible({ timeout: 60_000 });
        for (const adresse of ADRESSES) {
          const visite = executees.getByRole('row').filter({ hasText: adresse.split(',').slice(0, 2).join(',') });
          await scene.montrer(visite, 900);
        }
      },
    },
  },
  'DEMO-PIL-20': {
    avant: (scene) => retirerLesVisites(scene.page, scene.donnee('lieu'), jourDuRemplacement()),
    gestes: {
      planifier: async (scene) => {
        await scene.aller(RUBRIQUE_AGENDA, 'Agenda', 'Agenda');
        await planifier(scene, jourDuRemplacement());
        await montrerLaSemaineDe(scene, jourDuRemplacement());
        await ouvrirLaVisite(scene, jourDuRemplacement());
        await assignerLIntervenante(scene);
      },
      continuite: async (scene) => {
        await scene.aller(RUBRIQUE_AGENDA, CONTINUITE, CONTINUITE);
        const recherche = formulaire(scene.page, "Interventions à venir d'un intervenant");
        await choisirLaPersonne(scene, recherche.getByLabel('Intervenant à remplacer'), INTERVENANTE);
        await scene.fixer(recherche.getByLabel('Du', { exact: true }), iso(jourDuRemplacement()));
        await scene.fixer(recherche.getByLabel('Au', { exact: true }), iso(jourDuRemplacement()));
        await scene.cliquer(recherche.getByRole('button', { name: 'Afficher ses interventions' }));
        await scene.montrer(aRemplacer(scene), 2000);
      },
      remplacants: async (scene) => {
        await scene.cliquer(aRemplacer(scene));
        await scene.montrer(scene.page.getByRole('list', { name: 'Remplaçants possibles' }).getByText(REMPLACANTE));
        await choisirLaPersonne(scene, scene.page.getByLabel('Remplaçant', { exact: true }), REMPLACANTE);
        await remplacer(scene, aRemplacer(scene));
        await scene.montrer(interventionsAVenir(scene.page, INTERVENANTE));
      },
      verifier: async (scene) => {
        await scene.aller(RUBRIQUE_AGENDA, 'Agenda', 'Agenda');
        await montrerLaSemaineDe(scene, jourDuRemplacement());
        await ouvrirLaVisite(scene, jourDuRemplacement());
        await scene.montrer(panneau(scene.page).getByText(REMPLACANTE), 2500);
      },
    },
    apres: (scene) => retirerLesVisites(scene.page, scene.donnee('lieu'), jourDuRemplacement()),
  },
  'DEMO-PIL-21': {
    avant: async (scene) => {
      const { page } = scene;
      await retirerLesVisites(page, scene.donnee('lieu'), jourDuRemplacement());
      await planifierUneVisiteAssignee(page, scene.suffixe(scene.donnee('lieu')), {
        jour: iso(jourDuRemplacement()), de: scene.donnee('de'), a: scene.donnee('a'),
      });
    },
    gestes: {
      part: async (scene) => {
        await scene.aller(RUBRIQUE_AGENDA, CONTINUITE, CONTINUITE);
        const transfert = formulaire(scene.page, 'Préparer un transfert de charge');
        await choisirLaPersonne(scene, transfert.getByLabel('Intervenant qui part'), INTERVENANTE);
        await scene.fixer(transfert.getByLabel('À compter du'), iso(dansDesJours(1)));
        await scene.choisir(transfert.getByLabel('Motif', { exact: true }), scene.donnee('motif'));
        await apercevoirLeTransfert(scene, INTERVENANTE);
        await scene.montrer(alerte(scene.page, /d.un intervenant à un autre|lui-même/), 2000);
      },
      collegue: async (scene) => {
        await apercevoirLeTransfert(scene, REMPLACANTE);
        await scene.montrer(scene.page.getByRole('heading', { name: new RegExp(`^Aperçu : transfert en bloc de ${motif(INTERVENANTE)}`) }));
        await expect(scene.page.getByRole('status').filter({ hasText: /rien n.est encore transféré/ })).toHaveCount(1);
        const elements = scene.page.getByRole('list', { name: 'Éléments de la charge' }).locator('> li').filter({ hasText: `Passe à ${REMPLACANTE}` });
        await expect(elements.first()).toBeVisible();
        for (const element of (await elements.all()).slice(0, 4)) await scene.montrer(element, 900);
        await scene.montrer(scene.page.getByRole('button', { name: 'Transférer', exact: true }), 1800);
      },
    },
    apres: (scene) => retirerLesVisites(scene.page, scene.donnee('lieu'), jourDuRemplacement()),
  },
  'DEMO-PIL-22': {
    avant: (scene) => reprendreLesSuspensionsLaissees(scene),
    gestes: {
      chercher: async (scene) => {
        const { page } = scene;
        if (!(await scene.titre(CONTINUITE).isVisible())) await scene.aller(RUBRIQUE_AGENDA, CONTINUITE, CONTINUITE);
        await scene.taper(page.getByLabel("Nom de l'usager"), scene.donnee('recherche'));
        await scene.cliquer(page.getByRole('button', { name: 'Rechercher', exact: true }));
        await scene.cliquer(page.getByRole('button', { name: `Choisir ${scene.donnee('usager')}` }));
        await scene.choisir(suspension(scene).getByLabel('Motif'), scene.donnee('motif'));
      },
      passe: async (scene) => {
        await scene.fixer(suspension(scene).getByLabel('À compter du'), iso(dansDesJours(-2)));
        await scene.cliquer(suspension(scene).getByRole('button', { name: 'Suspendre les services' }));
        await scene.montrer(alerte(scene.page, 'ne commence pas dans le passé'), 2000);
      },
      suspendre: async (scene) => {
        await scene.fixer(suspension(scene).getByLabel('À compter du'), iso(debutDeLaSuspension()));
        await scene.taper(suspension(scene).getByLabel('Précision (facultative)'), scene.suffixe(scene.donnee('precision')));
        await scene.cliquer(suspension(scene).getByRole('checkbox', { name: scene.donnee('service') }));
        await scene.cliquer(suspension(scene).getByRole('button', { name: 'Suspendre les services' }));
        await expect(suspensionDuFilm(scene)).toContainText(scene.donnee('service'));
        await scene.montrer(suspensionDuFilm(scene).locator('.ligne__titre'), 2000);
      },
      reprendre: async (scene) => {
        await scene.fixer(suspensionDuFilm(scene).getByLabel('Reprise le'), iso(jourDuFilm(JEUDI, 6)));
        await scene.taper(suspensionDuFilm(scene).getByLabel('Note (facultative)'), scene.donnee('note'));
        await scene.cliquer(suspensionDuFilm(scene).getByRole('button', { name: 'Reprendre les services' }));
        await expect(suspensionDuFilm(scene)).toContainText('(reprise)');
        await scene.montrer(suspensionDuFilm(scene).getByText(scene.donnee('note')), 2500);
      },
    },
  },
  'DEMO-PIL-23': {
    avant: ({ page, suffixe }) => laisserUneVisiteAnnulee(page, suffixe('Visite annulée')),
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller(RUBRIQUE_SERVICES, 'Suivi des interventions', 'Services rendus');
        await scene.page.waitForLoadState('networkidle');
        await scene.choisir(suivi(scene).getByRole('combobox', { name: 'Équipe' }), EQUIPE_DU_FILM);
        const recu = scene.page.waitForResponse((une) => /suivi-des-interventions\?.*equipe=/.test(une.url()));
        await scene.cliquer(suivi(scene).getByRole('button', { name: 'Afficher' }));
        await recu;
        const decompte = scene.page.getByRole('list', { name: "Nombre d'interventions par état" });
        await expect(decompte.getByRole('listitem')).toHaveCount(10);
        await scene.montrer(decompte, 2500);
      },
      filtrer: async (scene) => {
        const etat = scene.donnee('etat');
        const nombre = await nombreDansLEtat(scene, etat);
        expect(Number(nombre), 'au moins une intervention annulée').toBeGreaterThan(0);
        await scene.choisir(suivi(scene).getByRole('combobox', { name: 'État' }), etat);
        await scene.cliquer(suivi(scene).getByRole('button', { name: 'Afficher' }));
        await scene.montrer(scene.page.getByText(new RegExp(`intervention\\(s\\), dont ${nombre} à l'état « ${etat} »`)), 2500);
      },
    },
  },
  'DEMO-PIL-24': {
    avant: (scene) => exigerLaChargeDeLUsagere(scene),
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller(RUBRIQUE_AGENDA, 'Charge de travail', 'Charge de travail');
        await scene.choisir(charge(scene).getByRole('combobox', { name: 'Équipe' }), EQUIPE_DU_FILM);
        await scene.cliquer(charge(scene).getByRole('button', { name: 'Afficher' }));
        await scene.montrer(heures(scene).getByRole('rowheader', { name: INTERVENANTE }));
        await scene.montrer(heures(scene).getByRole('columnheader', { name: 'Planifié', exact: true }));
        await scene.montrer(heures(scene).getByRole('columnheader', { name: 'Réalisé', exact: true }));
      },
      filtres: async (scene) => {
        await scene.choisir(charge(scene).getByLabel("Territoire de l'usager"), scene.donnee('territoire'));
        await scene.choisir(charge(scene).getByLabel("Type d'activité"), scene.donnee('activite'));
        await scene.cliquer(charge(scene).getByRole('button', { name: 'Afficher' }));
        await scene.page.waitForLoadState('networkidle');
        await scene.montrer(heures(scene).getByRole('columnheader', { name: 'Direct planifié', exact: true }));
        await scene.montrer(heures(scene).getByRole('columnheader', { name: 'Direct réalisé', exact: true }), 1800);
      },
      inverser: async (scene) => {
        await scene.fixer(charge(scene).getByLabel('Du', { exact: true }), iso(dansDesJours(4)));
        await scene.fixer(charge(scene).getByLabel('Au', { exact: true }), aujourdhui());
        await scene.cliquer(charge(scene).getByRole('button', { name: 'Afficher' }));
        await scene.montrer(alerte(scene.page, /fin|début|période/i), 2500);
      },
    },
  },
  'DEMO-PIL-25': {
    avant: (scene) => exigerLaChargeDeLUsagere(scene),
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller(RUBRIQUE_AGENDA, 'Charges de cas', 'Charges de cas');
        const tableau = scene.page.getByRole('table', { name: 'Usagers attribués à chaque intervenant et cible' });
        await scene.montrer(tableau.getByRole('rowheader', { name: INTERVENANTE }), 2500);
      },
      filtrer: async (scene) => {
        const filtres = formulaire(scene.page, 'Filtrer la charge de cas');
        await scene.choisir(filtres.getByLabel("Territoire de l'usager"), scene.donnee('territoire'));
        await scene.choisir(filtres.getByLabel('Programme'), scene.donnee('programme'));
        await scene.cliquer(filtres.getByRole('button', { name: 'Afficher' }));
        const parTerritoire = scene.page.getByRole('list', { name: 'Charge de cas par territoire' });
        await expect(parTerritoire).toContainText(scene.donnee('territoire'));
        await scene.montrer(parTerritoire, 2000);
      },
    },
  },
  'DEMO-PIL-26': {
    avant: async (scene) => { demandeDeRose = await exigerLInscriptionDeRose(scene); },
    gestes: {
      liste: async (scene) => {
        await scene.aller('Demandes', "Listes d'attente", 'Demandes de services');
        await scene.choisir(scene.page.getByLabel('Service', { exact: true }), scene.donnee('service'));
        await retrouverLInscription(scene, demandeDeRose);
        await scene.montrer(deRose(scene).locator('.ligne__meta'), 2000);
      },
      priorite: async (scene) => {
        await scene.cliquer(deRose(scene).getByRole('button', { name: /^Changer la priorité de / }));
        await scene.choisir(scene.page.getByLabel('Nouvelle priorité'), scene.donnee('priorite'));
        await scene.cliquer(scene.page.getByRole('button', { name: 'Enregistrer la priorité' }));
        await voirLeMessage(scene, /exige un motif/);
      },
      motif: async (scene) => {
        await scene.taper(scene.page.getByLabel('Motif', { exact: true }), scene.donnee('motif'));
        await scene.cliquer(scene.page.getByRole('button', { name: 'Enregistrer la priorité' }));
        await voirLeMessage(scene, /^Priorité de .* changée\.$/);
        await retrouverLInscription(scene, demandeDeRose);
        await scene.montrer(deRose(scene).getByText(scene.donnee('priorite')), 1800);
      },
      historique: async (scene) => {
        await scene.cliquer(deRose(scene).getByRole('button', { name: /^Historique des priorités de / }));
        await scene.montrer(deRose(scene).getByRole('listitem').filter({ hasText: scene.donnee('motif') }), 2000);
      },
      sortir: async (scene) => {
        await scene.cliquer(deRose(scene).getByRole('button', { name: /^Sortir .* de la liste$/ }));
        await scene.taper(scene.page.getByLabel('Motif de la sortie'), scene.donnee('motifSortie'));
        await scene.cliquer(scene.page.getByRole('button', { name: 'Confirmer la sortie' }));
        await expect(deRose(scene)).toHaveCount(0);
        await scene.montrer(scene.page.getByText(/demande\(s\) en attente/).first(), 1800);
      },
    },
  },
  'DEMO-PIL-27': {
    avant: async (scene) => { await confirmerLIdentite(scene); },
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller(RUBRIQUE_INDICATEURS, 'Rapports', 'Rapports');
        await choisirLaPeriode(scene);
        await scene.montrer(scene.page.getByRole('region', { name: 'Rapports offerts' }));
      },
      rapport: async (scene) => {
        await produireLeRapport(scene);
        await scene.montrer(tableauDuRapport(scene), 3000);
      },
      exporter: async (scene) => {
        const lignes = await nombreDeLignes(scene);
        const { contenu } = await telecharger(scene, exportDuRapport(scene.page));
        expect(contenu.trim().split(/\r?\n/).length - 1, "l'export porte les lignes du tableau").toBe(lignes);
      },
    },
  },
  'DEMO-PIL-28': {
    depart: (scene) => ouvrirLeRapport(scene),
    gestes: {
      trier: async (scene) => {
        const entete = tableauDuRapport(scene).getByRole('columnheader').filter({ has: scene.page.getByRole('button') }).first();
        for (const ordre of ['ascending', 'descending']) {
          await scene.cliquer(entete.getByRole('button'));
          await expect(entete).toHaveAttribute('aria-sort', ordre);
          await scene.tenir(1800);
        }
      },
      filtrer: async (scene) => {
        const { page } = scene;
        const lignes = await lignesDuRapport(scene).count();
        await scene.choisir(page.getByLabel('Colonne', { exact: true }), { index: 1 });
        await scene.choisir(page.getByLabel('Comparaison'), 'égal à');
        await scene.taper(page.getByLabel('Valeur', { exact: true }), scene.donnee('valeurIntrouvable'));
        await scene.cliquer(page.getByRole('button', { name: 'Ajouter le filtre' }));
        await scene.montrer(page.getByText('Aucune ligne ne correspond aux filtres.'), 2000);
        await scene.cliquer(page.getByRole('button', { name: /^Retirer le filtre/ }));
        await expect(lignesDuRapport(scene)).toHaveCount(lignes);
        await scene.montrer(tableauDuRapport(scene));
      },
      vue: async (scene) => {
        await scene.taper(scene.page.getByLabel('Nom de la vue'), scene.suffixe(scene.donnee('vue')));
        await scene.cliquer(scene.page.getByRole('button', { name: 'Enregistrer cette vue' }));
        await scene.montrer(vueDuFilm(scene), 2000);
      },
      detail: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: /^Voir le détail/ }));
        const titre = scene.page.getByRole('heading', { name: `Détail — ${scene.donnee('rapport')}` });
        await scene.montrer(titre, 2500);
        await scene.cliquer(scene.page.getByRole('button', { name: 'Fermer le détail' }));
        await expect(titre).toHaveCount(0);
      },
      supprimer: async (scene) => {
        await scene.cliquer(vueDuFilm(scene).getByRole('button', { name: /^Supprimer la vue/ }));
        await expect(vueDuFilm(scene)).toHaveCount(0);
        await scene.montrer(scene.page.getByRole('list', { name: 'Vues enregistrées' }));
      },
    },
  },
  'DEMO-PIL-29': {
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller(RUBRIQUE_INDICATEURS, 'Dictionnaire de données', 'Dictionnaire de données');
        await expect.poll(() => tablesDecrites(scene.page).count()).toBeGreaterThan(100);
        await scene.montrer(tablesDecrites(scene.page), 2000);
      },
      chercher: async (scene) => {
        const toutes = await tablesDecrites(scene.page).count();
        await scene.taper(scene.page.getByRole('searchbox', { name: 'Chercher une table, une colonne ou un mot' }), scene.donnee('mot'));
        await expect.poll(() => tablesDecrites(scene.page).count()).toBeLessThan(toutes);
        await expect(tablesDecrites(scene.page).first()).toContainText(scene.donnee('mot'));
        await scene.montrer(tablesDecrites(scene.page), 2000);
      },
      telecharger: async (scene) => {
        const { contenu } = await telecharger(scene, scene.page.getByRole('link', { name: 'Télécharger le dictionnaire (CSV)' }));
        expect(contenu.split(/\r?\n/).length, 'le dictionnaire téléchargé a des lignes').toBeGreaterThan(100);
      },
    },
  },
  'DEMO-PIL-30': {
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller('Usagers', 'Usagers', /^Usagers$/);
        await ouvrirLaRechercheDetaillee(scene);
        await scene.montrer(rechercheDetaillee(scene.page), 1800);
      },
      nom: async (scene) => {
        await chercherPar(scene, 'Nom', (champ) => scene.taper(champ, scene.donnee('nom')));
        await montrerQuElleEstTrouvee(scene);
      },
      nam: async (scene) => {
        await chercherPar(scene, "Numéro d'assurance maladie", (champ) => scene.taper(champ, scene.donnee('nam')));
        await montrerQuElleEstTrouvee(scene);
      },
      naissance: async (scene) => {
        await chercherPar(scene, 'Date de naissance', (champ) => scene.fixer(champ, scene.donnee('naissance')));
        await montrerQuElleEstTrouvee(scene);
      },
      introuvable: async (scene) => {
        await chercherPar(scene, 'Nom', (champ) => scene.taper(champ, scene.donnee('introuvable')));
        await scene.montrer(scene.page.getByText(/Aucun usager ne répond/).filter({ visible: true }), 2000);
      },
    },
  },
  'DEMO-PIL-31': {
    depart: async (scene) => { await scene.page.goto('/registre-usagers', { waitUntil: 'networkidle' }); },
    gestes: {
      ouvrir: async (scene) => {
        await ouvrirLaRechercheDetaillee(scene);
        await chercherPar(scene, 'Nom', (champ) => scene.taper(champ, scene.donnee('nom')));
        await scene.cliquer(usagereTrouvee(scene));
        await scene.cliquer(scene.page.getByRole('navigation', { name: 'Sections du dossier' }).getByRole('link', { name: 'Documents', exact: true }));
        await scene.montrer(scene.page.getByRole('heading', { level: 2, name: 'Export du dossier' }));
      },
      archive: (scene) => exporterLeDossier(scene, /^dossier-.*\.zip$/),
      fhir: async (scene) => {
        await scene.choisir(scene.page.getByLabel("Format de l'export"), { value: 'FHIR_R4' });
        await exporterLeDossier(scene, /\.fhir\.json$/);
      },
    },
  },
  'DEMO-PIL-32': {
    avant: async (scene) => { partenaire = await exigerLePartenaire(scene); },
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller(RUBRIQUE_SERVICES, 'Factures des prestataires', 'Services rendus');
        await scene.choisir(scene.page.getByLabel('Prestataire', { exact: true }), partenaire.nom);
        await scene.choisir(scene.page.getByLabel('Entente', { exact: true }), partenaire.entente);
      },
      tarif: async (scene) => {
        const { page } = scene;
        await scene.choisir(page.getByLabel('Service', { exact: true }), scene.donnee('service'));
        await scene.choisir(page.getByLabel('Unité', { exact: true }), scene.donnee('unite'));
        await scene.taper(page.getByLabel('Prix unitaire ($)'), scene.donnee('prix'));
        await scene.fixer(page.getByLabel('À compter du'), aujourdhui());
        await scene.cliquer(page.getByRole('button', { name: 'Ajouter le tarif' }));
        await montrerLeTarif(scene);
      },
      facture: (scene) => joindreLaFacture(scene),
      rapprocher: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: 'Importer et rapprocher' }));
        const tableau = rapprochement(scene).getByRole('table');
        await expect(tableau).not.toContainText('Concorde');
        await scene.montrer(tableau, 2500);
      },
      contester: async (scene) => {
        const raison = scene.suffixe(scene.donnee('motif'));
        await scene.choisir(rapprochement(scene).getByLabel('Décision'), { value: 'CONTESTEE' });
        await scene.taper(rapprochement(scene).getByLabel('Motif'), raison);
        await scene.cliquer(rapprochement(scene).getByRole('button', { name: 'Décider' }));
        await scene.montrer(rapprochement(scene).getByText(new RegExp(`Contestée par .* — ${motif(raison)}`)), 2500);
      },
    },
  },
  'DEMO-PIL-33': {
    gestes: {
      ouvrir: async (scene) => {
        const { page } = scene;
        await scene.aller('Administration', 'Suivi des interfaces', 'Suivi des interfaces');
        const periode = page.getByLabel('Derniers jours');
        await scene.choisir(periode, { index: (await periode.locator('option').count()) - 1 });
        await scene.cliquer(page.getByRole('button', { name: 'Actualiser', exact: true }));
        await scene.montrer(page.getByRole('region', { name: 'Flux' }), 2000);
      },
      etat: async (scene) => {
        await scene.montrer(scene.page.getByRole('region', { name: 'Alertes' }), 1500);
        await scene.aller(RUBRIQUE_SERVICES, 'Reçus d’I-CLSC', 'Reçus d’I-CLSC');
        await scene.montrer(scene.titre(), 2500);
      },
    },
  },
  'DEMO-PIL-34': {
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller(RUBRIQUE_AGENDA, 'Changements de situation', 'Changements de situation');
        await scene.montrer(scene.titre(), 2000);
      },
      etat: async (scene) => {
        await scene.page.waitForLoadState('networkidle');
        const vide = scene.page.getByText('Aucun changement de situation à décider.');
        await scene.montrer(vide.or(scene.page.locator('main ul.liste > li')), 2500);
      },
    },
  },
  'DEMO-PIL-35': {
    avant: (scene) => exigerLeCiblage(scene),
    gestes: {
      retablir: async (scene) => {
        await scene.aller('Administration', 'Types et gabarits de plan', 'Types et gabarits de plan');
        await ciblerLePlanDeSoins(scene, null);
        await expect(ciblageDuType(scene)).toContainText('Proposé à tous.');
        await scene.montrer(ciblageDuType(scene), 2500);
      },
    },
  },
  'DEMO-PIL-36': {
    gestes: {
      tenter: (scene) => scene.tenterUneAdresseFermee('/exploitation'),
      menu: (scene) => scene.montrerQuAucunMenuNyMene('/exploitation'),
    },
    apres: (scene) => scene.verifierLeRefusDuServeur('/api/administration/roles', '/api/exploitation/incidents'),
  },
}, { de: 'DEMO-PIL-16', a: 'DEMO-PIL-36' });

/** La visite de la diapositive dans la liste de l'intervenante : son jour et son heure. */
const aRemplacer = (scene: Scene): Locator => interventionsAVenir(scene.page, INTERVENANTE)
  .getByRole('button', { name: `Remplaçants pour le ${iso(jourDuRemplacement())} à ${scene.donnee('de')}` }).first();

const suspension = (scene: Scene): Locator => formulaire(scene.page, `Suspendre les services de ${scene.donnee('usager')}`);
const suivi = (scene: Scene): Locator => formulaire(scene.page, 'Choisir la période et les filtres du suivi');
const charge = (scene: Scene): Locator => formulaire(scene.page, 'Choisir la période et les filtres');
const heures = (scene: Scene): Locator => scene.page.getByRole('table', { name: 'Heures planifiées et réalisées par intervenant' });
const deRose = (scene: Scene): Locator => inscriptionDe(scene, demandeDeRose);
const vueDuFilm = (scene: Scene): Locator => scene.page.getByRole('list', { name: 'Vues enregistrées' }).getByRole('listitem')
  .filter({ hasText: scene.suffixe(scene.donnee('vue')) });
const tablesDecrites = (page: Page): Locator => page.getByRole('list', { name: 'Tables décrites' }).getByRole('listitem');
