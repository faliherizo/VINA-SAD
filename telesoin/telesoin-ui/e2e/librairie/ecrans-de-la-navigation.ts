import { Page, expect } from '@playwright/test';

import tachesAReassigner from '../donnees/taches-a-reassigner.json' with { type: 'json' };
import { simulerLApi } from './api-simulee';
import { NomDeCompte } from './connexion';
import { simulerLesEchanges } from './echanges-simules';

/**
 * Les écrans de la navigation, tels que les éprouvent les contrôles de mise en page, d'espacement et
 * de focus.
 *
 * <p>Une seule liste pour toutes les suites : un écran ajouté ici hérite de chaque contrôle visuel
 * (débordement, recouvrement, éléments collés, focus, contraste des limites, texte espacé). La liste
 * vivait dans `mise-en-page.spec.ts`; la dupliquer pour la suite d'espacement l'aurait vue diverger
 * au premier écran ajouté.
 */

export interface Ecran {
  readonly nom: string;
  /*
   * Le type vient du fichier de comptes, plutôt que d'être réénuméré ici.
   *
   * La liste écrite à la main avait pris du retard : « exploitation » et « administration »
   * existaient et n'y figuraient pas, ce qui faisait refuser le projet par `tsc` alors même que
   * les tests passaient. Un type dérivé ne peut pas se désynchroniser.
   */
  readonly compte: NomDeCompte;
  readonly chemin: string;
  readonly pret: string;
  readonly rangees: readonly { conteneur: string; enfants: string }[];
  readonly cibleMinimale?: number;
  /**
   * Geste qui amène l'écran dans l'état éprouvé — dialogue ouvert, saisie entamée.
   *
   * Il était écrit sur huit écrans sans figurer dans l'interface, et la boucle ne l'appelait pas :
   * les « dialogues » étaient éprouvés fermés, c'est-à-dire pas du tout. `tsc` le refusait; les
   * scénarios, eux, passaient.
   */
  readonly ouvrir?: (page: Page) => Promise<void>;
  /** Données propres à l'état éprouvé, passées au double d'API (une file de tâches non vide, par exemple). */
  readonly api?: Parameters<typeof simulerLApi>[1];
}

export const ECRANS: readonly Ecran[] = [
  {
    // Page publique : la première chose qu'un visiteur voit, et la seule qu'il verra si elle est
    // cassée. Elle est donc éprouvée comme les autres, à toutes les largeurs.
    nom: 'Page du produit',
    compte: 'intervenant' as const,
    chemin: '/',
    pret: '.heros',
    rangees: [
      { conteneur: '.heros__actions', enfants: '.ts-bouton' },
      { conteneur: '.entete__nav', enfants: 'a' },
    ],
  },
  {
    nom: 'Dossier de santé',
    compte: 'intervenant' as const,
    chemin: '/usagers/11111111-1111-4111-8111-111111111111/sante',
    // Les onglets de l'espace cèdent la place à une liste de sections sur téléphone (US-569) : on attend le contenu.
    pret: '.contenu-de-l-onglet h2',
    rangees: [
      { conteneur: '.onglets ul', enfants: 'a' },
      { conteneur: '.ligne__actions', enfants: '.ts-bouton' },
    ],
  },
  {
    // Les gestes d'une ligne s'ouvrent dans le flux (ADR-0146) : la saisie du motif est éprouvée ouverte.
    nom: 'Dossier de santé — motif d’une erreur',
    compte: 'intervenant' as const,
    chemin: '/usagers/11111111-1111-4111-8111-111111111111/sante',
    pret: '.contenu-de-l-onglet h2',
    rangees: [{ conteneur: '.saisie__actions', enfants: '.ts-bouton' }],
    ouvrir: async (page) => {
      await page.getByRole('button', { name: 'Signaler une erreur sur « Maladie pulmonaire obstructive chronique »' }).click();
      await expect(page.locator('#erreur-p1-motif')).toBeFocused();
    },
  },
  {
    nom: "Lectures en attente de revue",
    compte: 'intervenant' as const,
    chemin: '/interpretations',
    pret: '.synthese',
    rangees: [{ conteneur: '.actions', enfants: '.ts-bouton' }],
  },
  {
    // Devis 18.5 (ADR-0025) : l'écran d'enrôlement du second facteur imposé.
    nom: 'Second facteur requis',
    compte: 'intervenant' as const,
    chemin: '/second-facteur-requis',
    // « Continuer » n'apparaît qu'une fois le facteur actif (US-624) : l'écran est prêt quand ses étapes le sont.
    pret: '.etapes',
    rangees: [],
  },
  {
    nom: 'Registre des établissements',
    compte: 'exploitation' as const,
    chemin: '/exploitation',
    pret: 'table',
    rangees: [{ conteneur: '.rangee', enfants: '.ts-champ' }],
  },
  {
    // DYN-SA-01, US-548, US-550 (ADR-0148) — fiche d'un établissement ouverte : préparation, nom, contacts.
    nom: 'Registre des établissements — fiche ouverte',
    compte: 'exploitation' as const,
    chemin: '/exploitation',
    pret: 'table',
    rangees: [],
    ouvrir: async (page) => {
      await page.getByRole('button', { name: 'Fiche — SQ-CN' }).click();
      await page.getByRole('button', { name: 'Ajouter un contact' }).click();
      await expect(page.locator('#contact-0-fonction')).toBeVisible();
    },
  },
  {
    // DYN-SA-09, critères 18.3, 18.10 (ADR-0148) — actes de l'exploitation sur les établissements.
    nom: 'Journal de l’exploitation',
    compte: 'exploitation' as const,
    chemin: '/exploitation/journal',
    pret: 'table',
    rangees: [{ conteneur: 'form.ts-formulaire', enfants: ':scope > .ts-champ' }],
  },
  {
    // Devis 13.8, 13.2 (US-587, ADR-0190) — vue d'ensemble des établissements, filtres et export.
    nom: 'Vue d’ensemble des établissements',
    compte: 'exploitation' as const,
    chemin: '/exploitation/vue-d-ensemble',
    pret: 'table',
    rangees: [{ conteneur: 'form.ts-formulaire', enfants: ':scope > .ts-champ' }],
  },
  {
    // US-630 (ADR-0250) — facturation des usagers, totaux du mois par établissement.
    nom: 'Facturation des usagers (exploitation)',
    compte: 'exploitation' as const,
    chemin: '/exploitation/facturation-des-usagers',
    pret: 'tbody tr',
    rangees: [{ conteneur: '.totaux', enfants: 'div' }],
  },
  {
    nom: "Comptes de l'établissement",
    compte: 'administration' as const,
    chemin: '/administration',
    pret: 'table',
    rangees: [{ conteneur: '.rangee', enfants: '.ts-champ' }],
  },
  {
    nom: "Console d'essai",
    compte: 'magasinier' as const,
    chemin: '/console-objets',
    pret: '.ts-carte',
    rangees: [{ conteneur: '.rangee', enfants: '.ts-champ' }],
  },
  {
    nom: 'Connecter un appareil',
    compte: 'magasinier' as const,
    chemin: '/integration',
    pret: '.sommaire',
    rangees: [{ conteneur: '.sommaire', enfants: 'a' }],
  },
  {
    nom: 'Messagerie et appels',
    compte: 'intervenant' as const,
    chemin: '/messagerie',
    pret: '.fil',
    rangees: [{ conteneur: '.fil__tete', enfants: 'span' }],
  },
  {
    nom: 'Horaire des rappels',
    compte: 'pilote' as const,
    chemin: '/horaire-des-rappels',
    pret: '.formulaire',
    rangees: [{ conteneur: '.formulaire__champs', enfants: '.ts-champ' }],
  },
  {
    nom: 'Organisation du réseau',
    compte: 'pilote' as const,
    chemin: '/organisation',
    pret: '.grille',
    rangees: [{ conteneur: '.membres', enfants: '.membre' }],
  },
  {
    // Les gestes sur une équipe s'ouvrent dans le flux (ADR-0146) : la saisie ouverte est éprouvée comme l'écran.
    nom: 'Organisation du réseau — membre à ajouter',
    compte: 'pilote' as const,
    chemin: '/organisation',
    pret: '.grille',
    rangees: [{ conteneur: '.saisie__actions', enfants: '.ts-bouton' }],
    ouvrir: async (page) => {
      await page.getByRole('button', { name: 'Ajouter un membre à « Équipe de télésuivi A »' }).click();
      await expect(page.locator('#ajout-e1-membre')).toBeFocused();
    },
  },
  {
    // Critère 1.3 — rattachements et charge des territoires.
    nom: 'Rattachements',
    compte: 'pilote' as const,
    chemin: '/rattachements',
    pret: '.ligne',
    rangees: [{ conteneur: '.recherche', enfants: '.champ' }],
  },
  {
    // Critère 16.18 — consentements par finalité (ADR-0028).
    nom: 'Consentements par finalité',
    compte: 'intervenant' as const,
    chemin: '/consentements',
    pret: '.ligne',
    rangees: [{ conteneur: '.recherche', enfants: '.champ' }],
  },
  {
    // Critère 15.3 — notes de version publiées avant la mise à jour (ADR-0038).
    nom: 'Notes de version',
    compte: 'exploitation' as const,
    chemin: '/exploitation/notes-de-version',
    pret: '.ligne',
    rangees: [],
  },
  {
    // Devis 14.8, 17.1 (US-586) — fenêtres de maintenance annoncées, exclusions du mois.
    nom: 'Travaux planifiés',
    compte: 'exploitation' as const,
    chemin: '/exploitation/travaux-planifies',
    pret: '.ligne',
    rangees: [{ conteneur: 'form.ts-formulaire', enfants: ':scope > .ts-champ' }],
    cibleMinimale: 44,
  },
  {
    // Critère 16.19 — calendrier de conservation, gels et épurations (ADR-0036).
    nom: 'Conservation et épuration',
    compte: 'administration' as const,
    chemin: '/conservation',
    pret: '.ligne',
    rangees: [],
  },
  {
    // Critère 4.8 — documents à cosigner ou à approuver (ADR-0041).
    nom: 'Documents à cosigner ou à approuver',
    compte: 'pilote' as const,
    chemin: '/signatures',
    pret: '.ligne',
    rangees: [],
  },
  {
    // Critère 4.8 — règles de signature par type de document (ADR-0041).
    nom: 'Règles de signature',
    compte: 'administration' as const,
    chemin: '/signatures/regles',
    pret: '.formulaire',
    rangees: [],
  },
  {
    // ADR-0204 — espace de super-administration de l'établissement : modules, soutien P1 à P4, comptes.
    nom: 'Super-administration de l’établissement',
    compte: 'administration' as const,
    chemin: '/super-administration',
    pret: 'li.module',
    rangees: [{ conteneur: '.espace', enfants: ':scope > .ts-carte:not(.modules-carte)' }],
  },
  {
    // US-630 (ADR-0250) — relevés mensuels de facturation des usagers, détail sous pseudonyme.
    nom: 'Facturation des usagers',
    compte: 'administration' as const,
    chemin: '/facturation-des-usagers',
    pret: 'tbody tr',
    rangees: [{ conteneur: '.totaux', enfants: 'div' }],
  },
  {
    // Critère 16.7 — accès de soutien vus par l'établissement (ADR-0037).
    nom: 'Accès de soutien',
    compte: 'administration' as const,
    chemin: '/soutien',
    pret: '.ligne',
    rangees: [],
  },
  {
    // Critères 3.4 et 3.6 — chronologie unifiée et historique du dossier (ADR-0042).
    nom: 'Chronologie du dossier',
    compte: 'intervenant' as const,
    chemin: '/usagers/11111111-1111-4111-8111-111111111111/chronologie',
    pret: '.element__entete',
    rangees: [],
  },
  {
    // État « erreur affichée » (ADR-0146) : le panneau de filtres déployé, une période inversée refusée.
    nom: 'Chronologie du dossier — filtres, erreur affichée',
    compte: 'intervenant' as const,
    chemin: '/usagers/11111111-1111-4111-8111-111111111111/chronologie',
    pret: '.element__entete',
    ouvrir: async (page) => {
      // Les filtres sont ouverts d'emblée sur grand écran, repliés en deçà : on ne les ouvre que s'ils sont fermés.
      const filtres = page.getByRole('button', { name: /^Filtres/ });
      if ((await filtres.getAttribute('aria-expanded')) !== 'true') {
        await filtres.click();
      }
      await page.getByLabel('Du (jour compris)').fill('2026-11-20');
      await page.getByLabel('Au (jour compris)').fill('2026-11-01');
      await page.getByRole('button', { name: 'Appliquer les filtres' }).click();
      await expect(page.getByLabel('Au (jour compris)')).toHaveAttribute('aria-invalid', 'true');
    },
    rangees: [],
  },
  {
    nom: 'Historique du dossier',
    compte: 'intervenant' as const,
    chemin: '/usagers/11111111-1111-4111-8111-111111111111/historique',
    pret: '.element__titre',
    rangees: [],
  },
  {
    // Critères 4.1 et 4.7 — règles de consignation et champs d'exercice des comptes (ADR-0039).
    nom: 'Règles de consignation',
    compte: 'administration' as const,
    chemin: '/regles-de-consignation',
    pret: '.ligne',
    rangees: [],
  },
  {
    // Critère 16.7 — demander un accès de soutien et lire sous lui (ADR-0037).
    nom: 'Accès de soutien (exploitation)',
    compte: 'exploitation' as const,
    chemin: '/exploitation/soutien',
    pret: '.ligne',
    rangees: [],
  },
  {
    // Critères 4.2 et 4.11 — plans d'intervention, versions et comparaison (ADR-0030).
    nom: 'Plans d’intervention',
    compte: 'intervenant' as const,
    chemin: '/plans-d-intervention',
    pret: '.ligne',
    rangees: [{ conteneur: '.recherche', enfants: '.champ' }],
    cibleMinimale: 44,
  },
  {
    // Critère 1.3 — paramètres par territoire et par unité (ADR-0024).
    nom: 'Paramètres par territoire',
    compte: 'administration' as const,
    chemin: '/parametres-locaux',
    pret: '.ligne',
    rangees: [],
  },
  {
    // Critères 3.2 et 3.5 — fiche synthèse de l'usager et ses consignes de sécurité (ADR-0026).
    nom: "Fiche de l'usager",
    compte: 'intervenant' as const,
    chemin: '/usagers/9629ae7d-c43e-47d5-bb40-74b3af9d01a8/fiche',
    pret: '.proprietes',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critère 2.1 — file de travail des demandes de services, par catégorie (ADR-0029).
    nom: 'Demandes de services',
    compte: 'intervenant' as const,
    chemin: '/demandes',
    // US-574 : la file des demandes est un tableau.
    pret: '.ts-tableau',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critères 2.2 à 2.4 — une demande, ses jalons, ses orientations et son historique.
    nom: 'Demande de services',
    compte: 'intervenant' as const,
    chemin: '/demandes/d0000001-0000-4000-8000-000000000002',
    pret: '.ts-tableau',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critère 2.5 — listes d'attente par service.
    nom: "Listes d'attente",
    compte: 'pilote' as const,
    chemin: '/listes-d-attente',
    pret: '.barre',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critère 5.1 — sa semaine, ses absences et son horaire type (ADR-0033).
    nom: 'Mon horaire',
    compte: 'intervenant' as const,
    chemin: '/mon-horaire',
    pret: '.calendrier__colonne',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critère 5.1 — la semaine d'une équipe, une liste par jour.
    nom: "Disponibilités de l'équipe",
    compte: 'pilote' as const,
    chemin: '/disponibilites-de-l-equipe',
    pret: '.barre',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critères 5.2, 5.3 et 5.8 — agenda unifié de l'intervenante, une liste par jour (ADR-0040).
    nom: 'Agenda',
    compte: 'intervenant' as const,
    chemin: '/agenda',
    // US-575 : la grille de l'agenda remplace la liste par jour.
    pret: 'ts-grille-de-l-agenda',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critères 5.2 et 5.3 — l'agenda du pilotage, d'où l'on planifie et assigne.
    nom: 'Agenda du pilotage',
    compte: 'pilote' as const,
    chemin: '/agenda',
    pret: '.barre',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // US-582 (ADR-0185) — le relevé des échéances des compétences, sous l'agenda d'une équipe.
    nom: 'Agenda — échéances des compétences',
    compte: 'pilote' as const,
    chemin: '/agenda',
    pret: '.barre',
    rangees: [],
    cibleMinimale: 44,
    ouvrir: async (page) => {
      await page.getByLabel('Agenda de').selectOption('equipe');
      await page.getByRole('combobox', { name: 'Équipe', exact: true }).selectOption('e2000000-0000-4000-8000-000000000001');
      await expect(page.locator('ts-echeances-des-competences table')).toBeVisible();
    },
  },
  {
    // US-585 (ADR-0184) — un conflit bloquant offert à la dérogation : motif décrit par son aide, geste exprès.
    nom: 'Agenda — dérogation offerte',
    compte: 'pilote' as const,
    chemin: '/agenda?occurrence=e3100000-0000-4000-8000-000000000002',
    pret: 'ts-occurrence-choisie',
    rangees: [],
    cibleMinimale: 44,
    ouvrir: async (page) => {
      const panneau = page.locator('ts-occurrence-choisie');
      await panneau.getByRole('button', { name: 'Assigner', exact: true }).click();
      await panneau.getByRole('checkbox', { name: 'inf.tremblay' }).check();
      await panneau.getByRole('button', { name: 'Assigner', exact: true }).last().click();
      await expect(panneau.getByRole('button', { name: 'Déroger et assigner' })).toBeVisible();
      // L'annonce du blocage est un message passager : l'état éprouvé est le panneau, une fois le message lu.
      const fermer = page.getByRole('button', { name: 'Fermer le message' });
      for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
        await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
      }
    },
  },
  {
    // Critères 2.7, 5.5, 5.11 et 5.12 — continuité des suivis : remplacer, suspendre, transférer (ADR-0044).
    nom: 'Continuité des suivis',
    compte: 'pilote' as const,
    chemin: '/continuite',
    pret: '.barre',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // US-584 — les absences d'un intervenant et la voie que propose le seuil de leur type (ADR-0186) : l'état ouvert
    // par le lien « Remplacer … » du panneau des absences.
    nom: 'Continuité proposée selon le seuil d’absence',
    compte: 'pilote' as const,
    chemin: '/continuite?intervenant=inf.tremblay',
    pret: '#titre-propositions ~ .liste .ligne',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critères 7.1 à 7.3 et 7.6 — confirmation d'un service par l'intervenante assignée (ADR-0043).
    nom: 'Service rendu d’une occurrence',
    compte: 'intervenant' as const,
    chemin: '/agenda/occurrences/e3100000-0000-4000-8000-000000000001/service-rendu',
    pret: '.formulaire',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critère 11.3 — constructeur de rapports sur les vues analytiques (ADR-0098).
    nom: 'Constructeur de rapports',
    compte: 'pilote' as const,
    chemin: '/constructeur-de-rapports',
    pret: '.ts-carte',
    rangees: [],
  },
  {
    // Critère 11.3 — comptes de lecture analytique, tenus par l'exploitation (ADR-0098).
    nom: 'Lecture analytique',
    compte: 'exploitation' as const,
    chemin: '/exploitation/lecture-analytique',
    pret: '.ts-carte',
    rangees: [],
  },
  {
    // Critère 19.13 — import des dossiers de démarrage (ADR-0128).
    nom: 'Import des dossiers de démarrage',
    compte: 'administration' as const,
    chemin: '/import-de-demarrage',
    pret: '.ts-carte',
    rangees: [],
  },
  {
    // US-650 (ADR-0244) — file des demandes d'accès au portail faites par les usagers.
    nom: "Demandes d'accès au portail",
    compte: 'intervenant' as const,
    chemin: '/demandes-d-acces-au-portail',
    pret: 'tbody tr',
    rangees: [{ conteneur: 'tbody tr:first-child .actions', enfants: '.ts-bouton' }],
  },
  {
    // Critère 1.2 — libellés de l'interface surchargés par l'établissement (ADR-0087).
    nom: 'Libellés de l’interface',
    compte: 'administration' as const,
    chemin: '/libelles-de-l-interface',
    pret: '.ts-carte',
    rangees: [{ conteneur: '.recherche', enfants: '.ts-bouton' }],
  },
  {
    // Critères 8.4 et 19.2 — clients de l'API d'échange externe (ADR-0096).
    nom: 'Clients de l’API externe',
    compte: 'administration' as const,
    chemin: '/clients-externes',
    pret: '.client',
    rangees: [{ conteneur: '.client .actions', enfants: '.ts-bouton' }],
  },
  {
    // Critère 6.9 — réconciliation d'une saisie de terrain en conflit, ouverte depuis sa tâche (ADR-0084).
    nom: 'Réconciliation d’une saisie de terrain',
    compte: 'pilote' as const,
    chemin: '/taches/c0000000-0000-4000-8000-000000000436/reconciliation',
    pret: '.cotes',
    rangees: [{ conteneur: '.actions', enfants: '.ts-bouton' }],
    cibleMinimale: 44,
  },
  {
    // Critères 7.4, 7.5 et 9.1 — file des écarts et corrections à approuver (ADR-0043).
    nom: 'Services rendus du pilotage',
    compte: 'pilote' as const,
    chemin: '/services-rendus',
    // US-577 : la file des écarts et son panneau remplacent les totaux.
    pret: '.file-et-panneau',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critères 5.6 et 3.5 — suivi des interventions, état dérivé, décompte et consignes (ADR-0051).
    nom: 'Suivi des interventions',
    compte: 'pilote' as const,
    chemin: '/suivi-des-interventions',
    pret: '.decompte',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critère 5.9 — charge de travail planifiée et réalisée d'une équipe et de ses intervenants (ADR-0045).
    nom: 'Charge de travail',
    compte: 'pilote' as const,
    chemin: '/charge-de-travail',
    pret: '.ts-tableau',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critères 8.1 et 8.3 — répertoire des partenaires, ententes et comptes (ADR-0047).
    nom: 'Répertoire des partenaires',
    compte: 'pilote' as const,
    chemin: '/partenaires',
    pret: '.ligne__titre',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critère 5.10 — charges de cas, répartition et attributions (ADR-0045).
    nom: 'Charges de cas',
    compte: 'pilote' as const,
    chemin: '/charges-de-cas',
    pret: '.ts-tableau',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critères 8.4 et 8.5 — mandats confiés aux partenaires (ADR-0047).
    nom: 'Mandats des partenaires',
    compte: 'intervenant' as const,
    chemin: '/mandats-partenaires',
    pret: '.ligne__titre',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critères 2.4 et 8.2 à 8.6 — portail du partenaire (ADR-0047).
    nom: 'Portail partenaire',
    compte: 'partenaire' as const,
    chemin: '/portail-partenaire',
    pret: '.ligne__titre',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critère 5.1 — horaire type daté, exceptions et absences des intervenants.
    nom: 'Gestion des horaires',
    compte: 'pilote' as const,
    chemin: '/horaires',
    pret: '.barre',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critères 6.1 à 6.7 — « Équipe et jour » : équipe, jour et motif sur une même ligne, aide comprise.
    nom: "Routes de l'équipe",
    compte: 'pilote' as const,
    chemin: '/routes',
    pret: '#routes-equipe',
    rangees: [],
  },
  {
    // Critère 3.4 — historique de la fiche, champ par champ.
    nom: 'Historique de la fiche',
    compte: 'pilote' as const,
    chemin: '/usagers/9629ae7d-c43e-47d5-bb40-74b3af9d01a8/fiche/historique',
    pret: '.ts-tableau',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    nom: "Mode d'emploi",
    compte: 'intervenant' as const,
    chemin: '/aide',
    pret: '.ts-panneau',
    rangees: [],
  },
  {
    nom: 'Tableau de bord',
    compte: 'intervenant' as const,
    chemin: '/tableau-bord',
    pret: '.ligne',
    rangees: [
      { conteneur: '.indicateurs', enfants: 'ts-tuile-indicateur' },
      { conteneur: '.barre-outils', enfants: '.filtre' },
      { conteneur: '.ligne__tete', enfants: '.ts-badge, ts-badge-niveau, .anciennete' },
    ],
  },
  {
    nom: 'Dossier de télésuivi',
    compte: 'intervenant' as const,
    // US-571 : le dossier de télésuivi est sous l'onglet « Notes et formulaires » de l'espace de l'usager.
    chemin: '/usagers/44444444-4444-4444-8444-444444444444/notes-et-formulaires',
    pret: '.barre',
    rangees: [
      { conteneur: '.indicateurs', enfants: 'ts-tuile-indicateur' },
      { conteneur: '.legende', enfants: 'li' },
    ],
  },
  {
    nom: 'Tâches de suivi',
    compte: 'intervenant' as const,
    chemin: '/taches',
    pret: '.barre-outils',
    rangees: [
      { conteneur: '.indicateurs', enfants: 'ts-tuile-indicateur' },
      { conteneur: '.groupe', enfants: 'button' },
    ],
  },
  {
    nom: "Parc d'appareils",
    compte: 'magasinier' as const,
    chemin: '/parc',
    pret: 'section.ts-formulaire',
    rangees: [{ conteneur: '.indicateurs', enfants: 'ts-tuile-indicateur' }],
  },
  {
    nom: 'Accueil',
    compte: 'proche' as const,
    chemin: '/accueil',
    pret: '.espaces',
    rangees: [],
    /* Le proche aidant est souvent âgé : cibles confortables exigées sur son point d'entrée. */
    cibleMinimale: 44,
  },
  {
    nom: "Espace du proche aidant",
    compte: 'proche' as const,
    chemin: '/mes-acces',
    pret: 'main',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    nom: 'Objets connectés',
    compte: 'magasinier' as const,
    chemin: '/objets-connectes',
    pret: '.modeles',
    rangees: [{ conteneur: '.indicateurs', enfants: 'ts-tuile-indicateur' }],
  },
  {
    // Écran atteint par lien direct : une notification y mène sans passer par la file, et c'est
    // justement la mise en page qu'aucun parcours n'exerçait.
    nom: 'Lecture assistée',
    compte: 'intervenant' as const,
    chemin: '/interpretations/33333333-3333-4333-8333-333333333333',
    pret: '.lecture',
    rangees: [{ conteneur: '.lecture__pied', enfants: '.signature, .ts-bouton' }],
  },
  {
    // Même omission que l'écran d'extraction, et même correction : il porte quatre rangées de
    // tuiles et un tableau, soit les deux formes qui débordent le plus facilement.
    nom: 'Utilisation de la plateforme',
    compte: 'pilote' as const,
    chemin: '/utilisation',
    pret: '.indicateurs',
    rangees: [
      { conteneur: '.periodes', enfants: '.ts-bouton' },
      { conteneur: '.indicateurs', enfants: 'ts-tuile-indicateur' },
    ],
  },
  {
    // L'écran vivait hors de cette liste : ni débordement ni chevauchement n'y étaient contrôlés,
    // alors qu'il porte un tableau large — la forme de contenu qui fait défiler une page
    // latéralement sur téléphone.
    nom: 'Extraction des données',
    compte: 'pilote' as const,
    chemin: '/extraction',
    pret: '.jeux',
    rangees: [
      { conteneur: '.periode__champs', enfants: '.ts-champ' },
      { conteneur: '.jeu__actions', enfants: '.ts-champ, .ts-bouton' },
    ],
  },
  {
    nom: 'Rapports',
    compte: 'pilote' as const,
    chemin: '/rapports',
    pret: '.catalogue',
    rangees: [{ conteneur: '.groupe', enfants: 'button' }],
  },
  {
    // Critère 11.3 — dictionnaire de données consultable et téléchargeable (ADR-0034).
    nom: 'Dictionnaire de données',
    compte: 'pilote' as const,
    chemin: '/dictionnaire-de-donnees',
    pret: '.tables',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    // Critère 11.4 — dictionnaire des interventions et des services (ADR-0034).
    nom: 'Dictionnaire des interventions',
    compte: 'administration' as const,
    chemin: '/dictionnaire-des-interventions',
    pret: '.ligne',
    rangees: [],
    cibleMinimale: 44,
  },
  {
    nom: 'Questionnaires',
    compte: 'pilote' as const,
    chemin: '/questionnaires',
    pret: '.colonnes',
    rangees: [],
  },
  {
    nom: 'Registre des usagers',
    compte: 'intervenant' as const,
    chemin: '/registre-usagers',
    pret: '.ts-panneau',
    rangees: [],
  },
  {
    nom: 'Cohorte suivie',
    compte: 'intervenant' as const,
    chemin: '/cohorte',
    pret: 'main',
    rangees: [],
  },
  {
    // Éprouvé sous son adresse courte, celle du menu et de l'accueil : c'est par là que
    // l'usagère arrive, et une adresse que personne n'emprunte ne mérite pas la vérification.
    nom: "Espace de l'usager",
    compte: 'usager' as const,
    chemin: '/mon-suivi',
    // Le bloc d'assistance porte un champ et un bouton sur la même rangée : la forme qui déborde
    // le plus facilement sur un téléphone.
    pret: '.bloc',
    rangees: [
      { conteneur: '.historique', enfants: 'li' },
      { conteneur: '.assistant__forme', enfants: '.ts-champ, .ts-bouton' },
    ],
    /* Population visée : cibles confortables exigées, au-delà du minimum réglementaire. */
    cibleMinimale: 44,
  },
  {
    /*
     * Le dialogue est un écran à part entière, et le plus exposé au débordement : une boîte
     * centrée de largeur fixe passe mal à 320 px, et son contenu défilerait alors dans la page
     * plutôt que dans la boîte. C'est aussi l'état où le contrôle de chevauchement a le plus à
     * dire, depuis qu'il regarde à l'intérieur des couches flottantes.
     */
    nom: 'Tableau de bord — dialogue d’escalade',
    compte: 'intervenant' as const,
    chemin: '/tableau-bord',
    pret: '.ligne',
    ouvrir: async (page) => {
      await page.getByRole('button', { name: 'Escalader…' }).first().click();
      await expect(page.getByRole('dialog')).toBeVisible();
    },
    rangees: [],
  },
  {
    nom: 'Tableau de bord — dialogue de fermeture',
    compte: 'intervenant' as const,
    chemin: '/tableau-bord',
    pret: '.ligne',
    ouvrir: async (page) => {
      await page.getByRole('button', { name: 'Fermer…' }).first().click();
      await expect(page.getByRole('dialog')).toBeVisible();
    },
    // Le motif (intitulé au-dessus de la liste) et le bouton s'alignent par le bas, comme le
    // formulaire d'escalade : leurs hauts diffèrent par construction. Débordement et chevauchement
    // restent contrôlés.
    rangees: [],
  },
  {
    // Le dialogue le plus chargé : un sélecteur d'usager y tient sur la même rangée qu'un bouton.
    nom: 'Parc — dialogue d’attribution',
    compte: 'magasinier' as const,
    chemin: '/parc',
    pret: 'table',
    ouvrir: async (page) => {
      await page.getByRole('button', { name: 'Attribuer…' }).first().click();
      await expect(page.getByRole('dialog')).toBeVisible();
    },
    rangees: [{ conteneur: '.attribution__forme', enfants: '.ts-champ, .ts-bouton' }],
  },
  {
    // Le motif d'une transition s'ouvre sous la ligne de la tâche, dans le tableau (ADR-0146).
    nom: 'Tâches — motif d’une transition',
    compte: 'intervenant' as const,
    chemin: '/taches',
    pret: '.barre-outils',
    api: { taches: tachesAReassigner },
    ouvrir: async (page) => {
      await page.getByRole('button', { name: /^Annuler…/ }).first().click();
      await expect(page.locator('tr.saisie-du-motif textarea')).toBeFocused();
    },
    rangees: [{ conteneur: '.saisie__actions', enfants: '.ts-bouton' }],
  },
  {
    nom: 'Tâches — dialogue de réassignation',
    compte: 'intervenant' as const,
    chemin: '/taches',
    pret: '.barre-outils',
    /*
     * La file par défaut est vide (l'état « vide » de l'écran « Tâches de suivi ») : le bouton
     * « Réassigner… » n'y paraît jamais, et ce dialogue n'avait de fait jamais été ouvert.
     */
    api: { taches: tachesAReassigner },
    ouvrir: async (page) => {
      await page.getByRole('button', { name: /^Réassigner…/ }).first().click();
      await expect(page.getByRole('dialog')).toBeVisible();
    },
    rangees: [],
  },
  {
    // Devis 4.6, 4.7 : deux champs — texte rectifié et motif — remplacent l'invite du navigateur.
    nom: 'Dossier — dialogue de rectification d’une note',
    compte: 'intervenant' as const,
    // US-571 : le dossier de télésuivi est sous l'onglet « Notes et formulaires » de l'espace de l'usager.
    chemin: '/usagers/44444444-4444-4444-8444-444444444444/notes-et-formulaires',
    pret: '.barre',
    ouvrir: async (page) => {
      await page.getByRole('button', { name: /Rectifier/ }).first().click();
      await expect(page.getByRole('dialog', { name: 'Rectifier la note' })).toBeVisible();
    },
    rangees: [],
  },
  {
    // Devis 4.6 (ADR-0039) : l'addenda complète la note sans la rectifier.
    nom: 'Dossier — dialogue d’addenda d’une note',
    compte: 'intervenant' as const,
    // US-571 : le dossier de télésuivi est sous l'onglet « Notes et formulaires » de l'espace de l'usager.
    chemin: '/usagers/44444444-4444-4444-8444-444444444444/notes-et-formulaires',
    pret: '.barre',
    ouvrir: async (page) => {
      await page.getByRole('button', { name: /Ajouter un addenda/ }).first().click();
      await expect(page.getByRole('dialog', { name: 'Ajouter un addenda' })).toBeVisible();
    },
    rangees: [],
  },
  {
    // Devis 4.3 à 4.5, 4.9 (lot A3, ADR-0032) : saisie progressive préremplie, sections, groupe répétable.
    nom: 'Dossier — saisie progressive d’un formulaire enrichi',
    compte: 'intervenant' as const,
    // US-571 : le dossier de télésuivi est sous l'onglet « Notes et formulaires » de l'espace de l'usager.
    chemin: '/usagers/44444444-4444-4444-8444-444444444444/notes-et-formulaires',
    pret: '.barre',
    ouvrir: async (page) => {
      const section = page.getByRole('region', { name: 'Formulaires cliniques' });
      await section.getByLabel("Contexte d'intervention").selectOption('DOMICILE');
      await section.getByLabel('Formulaire à remplir').selectOption('SUIVI-PLAIES');
      await section.getByRole('button', { name: 'Ouvrir la saisie' }).click();
      await expect(section.getByRole('button', { name: 'Finaliser la fiche' })).toBeVisible();
    },
    rangees: [],
  },
  {
    // Devis 4.3, 4.9, 4.10 (lot A3) : conception enrichie, essai en bac à sable.
    nom: 'Questionnaires — conception enrichie et essai',
    compte: 'pilote' as const,
    chemin: '/questionnaires',
    pret: '.colonnes',
    ouvrir: async (page) => {
      await page.getByRole('button', { name: /Essoufflement quotidien/ }).first().click();
      await page.locator('[id$="-essayer"]').click();
      await expect(page.getByRole('region', { name: 'Essai en bac à sable' }).locator('form')).toBeVisible();
    },
    rangees: [],
  },
  {
    nom: 'Comptes — dialogue de réinitialisation',
    compte: 'administration' as const,
    chemin: '/administration',
    pret: 'table',
    ouvrir: async (page) => {
      await page.getByRole('button', { name: 'Réinitialiser…' }).first().click();
      await expect(page.getByRole('dialog')).toBeVisible();
    },
    rangees: [],
  },
  {
    // Critère 11.3 — tableaux de bord graphiques sur les vues analytiques (ADR-0139).
    nom: 'Tableaux de bord analytiques',
    compte: 'pilote' as const,
    chemin: '/tableaux-de-bord',
    pret: '.ts-carte',
    rangees: [],
  },  {
    // Critère 8.3 — règles et accès propres à chaque type de prestataire (ADR-0141).
    nom: 'Règles par type de prestataire',
    compte: 'administration' as const,
    chemin: '/regles-des-types-de-partenaires',
    pret: '#titre-regles',
    rangees: [{ conteneur: '.jours', enfants: '.case' }],
  },
  /*
   * US-581 (ADR-0182) — échanges entre intervenants. La doublure des échanges se déclare après la doublure commune, qui
   * sert une colonne vide : l'écran est rechargé avec elle. Sous 1024 px, un volet à la fois : la colonne seule, puis
   * le fil seul avec « Retour aux discussions ».
   */
  {
    nom: 'Échanges — discussions',
    compte: 'intervenant' as const,
    chemin: '/echanges',
    pret: '.colonne--discussions',
    ouvrir: async (page) => {
      await simulerLesEchanges(page);
      await page.goto('/echanges');
      await expect(page.getByRole('button', { name: 'SAD Est, 2 message(s) non lu(s)' })).toBeVisible();
    },
    rangees: [{ conteneur: '.colonne--discussions .actions', enfants: '.ts-bouton' }],
  },
  {
    nom: 'Échanges — fil ouvert',
    compte: 'intervenant' as const,
    chemin: '/echanges',
    pret: '.colonne--discussions',
    ouvrir: async (page) => {
      await simulerLesEchanges(page);
      await page.goto('/echanges/00000581-0000-4000-8000-000000000001');
      await expect(page.getByRole('log', { name: 'Messages : SAD Est' })).toBeVisible();
    },
    rangees: [{ conteneur: '.reactions', enfants: '.ts-bouton' }],
  },
];
