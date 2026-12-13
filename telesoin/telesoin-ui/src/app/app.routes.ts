import { inject } from '@angular/core';
import { Routes } from '@angular/router';

import { ongletDeLEspace, renvoiVersLOngletPlans } from './fonctionnalites/espace-du-dossier/routage-de-l-espace';
import { NavigationOfferte, titreDeLaRubrique } from './noyau/navigation-offerte';

import { gardeAuthentification } from './noyau/garde-authentification';
import { gardeDesSaisiesProtegees } from './noyau/garde-des-saisies-protegees';
import { gardeEcranOuvert } from './noyau/garde-ecran-ouvert';
import { gardePermission, gardeRoles } from './noyau/garde-role';

/** Recopie l'appel {@code exigerPermission} de la consultation du dossier (ConsulterDossierUsager). */
const gardeConsultationDuDossier = gardePermission(
  'dossier-sante.dossier.consulter',
  'ROLE_TS_INTERVENANT',
  'ROLE_TS_PILOTAGE',
);

/** Recopie l'appel {@code exigerPermission} de la consultation de la fiche (GererLaFicheUsager). */
const gardeConsultationDeLaFiche = gardePermission(
  'usager.fiches.consulter',
  'ROLE_TS_INTERVENANT',
  'ROLE_TS_INSCRIPTION',
  'ROLE_TS_PILOTAGE',
);

/** Recopie l'appel {@code exigerPermission} de la chronologie du dossier (ConsulterLeDossierChronologique). */
const gardeChronologieDuDossier = gardePermission(
  'usager.chronologie.consulter',
  'ROLE_TS_INTERVENANT',
  'ROLE_TS_PILOTAGE',
);

/**
 * Routage de l'application.
 *
 * Chargement différé par fonctionnalité : le paquet initial ne contient que la coquille et le
 * tableau de bord. Le socle existant déclarait tous ses composants dans un module unique, ce qui
 * alourdissait le premier affichage.
 */
const declarees: Routes = [
  {
    // Page publique du produit : c'est la première chose qu'un visiteur voit, avant toute
    // connexion. Rediriger vers l'accueil renvoyait tout le monde à l'écran de connexion, sans
    // qu'on sache jamais de quoi il s'agissait.
    path: '',
    pathMatch: 'full',
    title: 'VINA TÉLÉSOIN — soins virtuels à domicile',
    loadComponent: () =>
      import('./fonctionnalites/vitrine/vitrine').then((module) => module.Vitrine),
  },
  {
    path: 'connexion',
    title: 'Connexion — VINA TÉLÉSOIN',
    loadComponent: () =>
      import('./fonctionnalites/connexion/connexion').then((module) => module.Connexion),
  },
  {
    // US-643 (ADR-0244) — public, comme la connexion : l'usager ou son proche n'a pas encore de compte. Le lien
    // reçu porte le jeton dans son fragment (#jeton=…), que le navigateur n'envoie jamais au serveur.
    path: 'activation',
    title: 'Activer votre compte — VINA TÉLÉSOIN',
    loadComponent: () =>
      import('./fonctionnalites/activation/activation').then((module) => module.Activation),
  },
  {
    // US-650 (ADR-0244) — public, comme l'activation : l'usager demande lui-même l'accès au portail. La demande
    // n'ouvre aucun compte; la réponse est la même, qu'une fiche concorde ou non.
    path: 'demande-d-acces',
    title: "Demander l'accès au portail — VINA TÉLÉSOIN",
    loadComponent: () =>
      import('./fonctionnalites/demande-d-acces/demande-d-acces').then((module) => module.DemandeDAcces),
  },
  {
    // US-645 (ADR-0244) — public : « Mot de passe oublié » est la demande d'accès elle-même, même point d'entrée et
    // même réponse, qu'un compte existe ou non; seuls les textes changent.
    path: 'mot-de-passe-oublie',
    title: 'Mot de passe oublié — VINA TÉLÉSOIN',
    data: { oubli: true },
    loadComponent: () =>
      import('./fonctionnalites/demande-d-acces/demande-d-acces').then((module) => module.DemandeDAcces),
  },
  {
    // FONC-S05 — public, comme la connexion : l'établissement en clôture n'ouvre plus de sessions, et
    // c'est pourtant lui qui accuse réception de ses données. L'empreinte de l'archive en est la clé.
    path: 'fin-de-contrat',
    title: 'Accusé de réception de fin de contrat — VINA TÉLÉSOIN',
    loadComponent: () =>
      import('./fonctionnalites/fin-de-contrat/accuse-de-reception').then((module) => module.AccuseDeReception),
  },
  {
    // Ouvert à tout compte authentifié : chacun y trouve le mode d'emploi de son métier, et peut
    // lire celui des autres — savoir ce que le magasinier a déjà fait explique bien des attentes.
    path: 'aide',
    title: "Mode d'emploi — VINA TÉLÉSOIN",
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/aide/aide').then((module) => module.Aide),
  },
  {
    // FONC-S12 — version en service et notes de livraison; ouvert à tout compte authentifié.
    path: 'nouveautes',
    title: 'Nouveautés — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/nouveautes/nouveautes').then((module) => module.Nouveautes),
  },
  {
    path: 'mon-compte',
    title: 'Mon compte — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/mon-compte/mon-compte').then((module) => module.MonCompteEcran),
  },
  {
    // Devis 18.5 (ADR-0025) — le second facteur imposé, à activer avant toute autre chose.
    path: 'second-facteur-requis',
    title: 'Second facteur requis — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/mon-compte/second-facteur-requis').then(
        (module) => module.SecondFacteurRequis,
      ),
  },
  {
    path: 'accueil',
    title: 'Accueil — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/accueil/accueil').then((module) => module.Accueil),
  },
  {
    // US-579 (ADR-0181, note 12; maquette E15) — l'espace « Administration » : ses réglages par familles, avec une
    // recherche. Déclarée avant « rubriques/:cle », qu'elle précise; elle aussi ne montre que ce qui est offert.
    path: 'rubriques/administration',
    title: () => titreDeLaRubrique('administration', inject(NavigationOfferte)),
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/administration-et-parametrage/page-de-l-administration').then((module) => module.PageDeLAdministration),
  },
  {
    // US-579 : la configuration des types et des gabarits de plan, sortie de l'écran transversal des plans (US-572).
    // Rattachée à « /plans-d-intervention » (ADRESSES_DEPLACEES) pour la garde et l'aide; l'écran exige en outre la
    // permission de configurer les plans.
    path: 'parametrage/types-de-plan',
    title: 'Types et gabarits de plan — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/administration-et-parametrage/types-de-plan').then((module) => module.TypesDePlan),
  },
  {
    // US-568 (ADR-0181) — page d'atterrissage d'une rubrique du rail : ses destinations offertes, chacune avec
    // sa phrase. Ouverte à toute personne connectée; elle ne montre que ce que la navigation du serveur offre.
    path: 'rubriques/:cle',
    title: (route) => titreDeLaRubrique(route.paramMap.get('cle') ?? '', inject(NavigationOfferte)),
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./coquille/page-de-rubrique').then((module) => module.PageDeRubrique),
  },
  {
    path: 'mes-acces',
    title: "Les personnes que j'accompagne — VINA TÉLÉSOIN",
    /*
     * Réservé à qui accompagne quelqu'un.
     *
     * L'écran s'ouvrait à toute personne connectée, puis appelait une adresse que le domaine
     * réserve au proche aidant et au milieu de vie : un pilote clinique qui l'ouvrait recevait
     * « Accès refusé » et en concluait que l'application était cassée. La règle existait, elle
     * n'était simplement pas redite ici. Elle l'est désormais par la navigation que sert le
     * serveur (gardeEcranOuvert, ajoutée à toute route gardée).
     */
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/mes-acces/mes-acces').then((module) => module.MesAcces),
  },
  {
    path: 'tableau-bord',
    title: 'Tableau de bord — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/tableau-bord/tableau-bord').then((module) => module.TableauBord),
  },
  {
    path: 'registre-usagers',
    title: 'Usagers — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/registre/registre').then((module) => module.Registre),
  },
  {
    // Critère 19.10 (ADR-0066) : appel contextuel depuis le DCI, l'usager désigné par son NAM.
    path: 'lancement-contextuel',
    title: 'Ouverture depuis le DCI — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/registre/lancement-contextuel').then((module) => module.LancementContextuel),
  },
  {
    // Critère 19.7 (ADR-0065) : doublons d'usagers signalés par l'index patient ou un rapprochement.
    path: 'doublons-d-usagers',
    title: 'Doublons d’usagers — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/registre/doublons-d-usagers').then((module) => module.DoublonsDUsagers),
  },
  {
    // US-650 (ADR-0244) : file des demandes d'accès au portail que l'usager a faites lui-même — rapprocher, accepter,
    // rejeter.
    path: 'demandes-d-acces-au-portail',
    title: "Demandes d'accès au portail — VINA TÉLÉSOIN",
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/demandes-d-acces/demandes-d-acces-au-portail').then(
        (module) => module.DemandesDAccesAuPortail,
      ),
  },
  {
    // Addenda 1, Q13 (ADR-0177) : évaluations du RSIPA lues d'un fichier CSV, essayées à blanc puis versées.
    path: 'imports-rsipa',
    title: 'Évaluations du RSIPA — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/registre/imports-rsipa').then((module) => module.ImportsRsipa),
  },
  {
    path: 'cohorte',
    title: 'Cohorte suivie — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/cohorte/cohorte').then((module) => module.Cohorte),
  },
  {
    path: 'protocoles',
    title: 'Protocoles de télésuivi — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/protocoles/protocoles').then((module) => module.Protocoles),
  },
  {
    path: 'horaire-des-rappels',
    title: 'Horaire des rappels — VINA TÉLÉSOIN',
    // Lecture ouverte à qui suit des usagers : c'est l'agent d'inscription ou l'intervenante qui
    // constate le premier qu'un usager ne reçoit rien, et qui doit pouvoir vérifier l'horaire
    // avant de signaler une panne. La modification, elle, est refusée par le serveur.
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/rappels/reglage-rappels').then((module) => module.ReglageRappels),
  },
  {
    path: 'parc',
    title: "Parc d'appareils — VINA TÉLÉSOIN",
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/parc/parc').then((module) => module.Parc),
  },
  {
    path: 'questionnaires',
    title: 'Questionnaires — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/questionnaires/questionnaires').then(
        (module) => module.Questionnaires,
      ),
  },
  {
    path: 'taches',
    title: 'Tâches de suivi — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/taches/taches').then((module) => module.Taches),
  },
  {
    // Critère 6.9 (ADR-0084) : la réconciliation d'une saisie de terrain en conflit, ouverte depuis sa tâche.
    path: 'taches/:tache/reconciliation',
    title: 'Réconcilier une saisie de terrain — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/taches/reconciliation-de-saisie').then((module) => module.ReconciliationDeSaisie),
  },
  {
    // Critères 2.1 à 2.5 (ADR-0029) et US-574 (ADR-0181, note 7; maquette E02) : la page des demandes de services et
    // ses trois vues, chacune à son adresse — la file de travail, les listes d'attente par service, les orientations
    // à traiter —, puis une demande et son traitement (E03). Les vues sont déclarées avant « :identifiant ».
    path: 'demandes',
    title: 'Demandes de services — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'file' },
    loadComponent: () => import('./fonctionnalites/demandes/demandes').then((module) => module.Demandes),
  },
  {
    path: 'demandes/listes-d-attente',
    title: 'Listes d’attente — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'listes-d-attente' },
    loadComponent: () => import('./fonctionnalites/demandes/demandes').then((module) => module.Demandes),
  },
  {
    path: 'demandes/orientations',
    title: 'Orientations à traiter — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'orientations' },
    loadComponent: () => import('./fonctionnalites/demandes/demandes').then((module) => module.Demandes),
  },
  {
    path: 'demandes/:identifiant',
    title: 'Demande de services — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/demandes/demande').then((module) => module.DemandeDeServices),
  },
  {
    // Critère 2.5 : les listes d'attente par service, devenues une vue de la page Demandes (US-574); l'ancienne
    // adresse y mène, et reste celle du plan de navigation jusqu'à la fin de la refonte (ADR-0181, décision 5).
    path: 'listes-d-attente',
    redirectTo: '/demandes/listes-d-attente',
  },
  {
    // US-576 (ADR-0181, note 9; maquette E10) : les sept écrans des horaires, des charges et de la continuité, gardés à
    // leur adresse, sont rendus par la page « Horaires, charges et continuité », qui y ajoute ses onglets et son panneau.
    // Critère 5.1 (ADR-0033) : son horaire, sa semaine et ses absences.
    path: 'mon-horaire',
    title: 'Mon horaire — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'mon-horaire' },
    loadComponent: () =>
      import('./fonctionnalites/horaires-charges-continuite/horaires-charges-et-continuite').then((module) => module.HorairesChargesEtContinuite),
  },
  {
    // Critère 5.1 : la semaine d'une équipe, une liste par jour.
    path: 'disponibilites-de-l-equipe',
    title: 'Disponibilités de l’équipe — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'disponibilites' },
    loadComponent: () =>
      import('./fonctionnalites/horaires-charges-continuite/horaires-charges-et-continuite').then((module) => module.HorairesChargesEtContinuite),
  },
  {
    // Critère 5.1 : horaire type daté, exceptions et absences des intervenants de ses équipes.
    path: 'horaires',
    title: 'Gestion des horaires — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'horaires' },
    loadComponent: () =>
      import('./fonctionnalites/horaires-charges-continuite/horaires-charges-et-continuite').then((module) => module.HorairesChargesEtContinuite),
  },
  {
    // Critères 5.2, 5.3 et 5.8 (ADR-0040) : agenda unifié, planification et assignation contrôlée.
    path: 'agenda',
    title: 'Agenda — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/planification/agenda').then((module) => module.Agenda),
  },
  {
    // Critères 2.7, 5.5, 5.11 et 5.12 (ADR-0044) : remplacement, suspension et reprise, transfert de charge.
    path: 'continuite',
    title: 'Continuité des suivis — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'continuite' },
    loadComponent: () =>
      import('./fonctionnalites/horaires-charges-continuite/horaires-charges-et-continuite').then((module) => module.HorairesChargesEtContinuite),
  },
  {
    // Lot H, critères 6.1, 6.2, 6.3, 6.5, 6.6 et 6.7 (ADR-0062) : routes d'une équipe pour un jour.
    path: 'routes',
    title: 'Routes de l\'équipe — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/planification/routes').then((module) => module.Routes),
  },
  {
    // Critère 9.1 (ADR-0067) : tarifs des ententes et factures des prestataires, rapprochées — devenues une vue de la
    // page Services rendus (US-577); l'ancienne adresse y mène, et reste celle du plan de navigation jusqu'à la fin de
    // la refonte (ADR-0181, décision 5).
    path: 'factures-des-prestataires',
    redirectTo: '/services-rendus/factures-des-prestataires',
  },
  {
    // Critère 9.1 (ADR-0110) : formats d'import des factures, décrits, essayés et mis en vigueur.
    path: 'formats-de-factures',
    title: 'Formats des factures — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/facturation/formats-de-factures').then((module) => module.FormatsDeFactures),
  },
  {
    // Critère 19.12 (ADR-0063) : suivi des interfaces HL7 v2, diagnostic et reprise des messages.
    path: 'interfaces',
    title: 'Suivi des interfaces — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/interfaces/suivi-des-interfaces').then((module) => module.SuiviDesInterfaces),
  },
  {
    // Critère 5.4 (ADR-0063) : changements de situation reçus des systèmes sources, à décider par l'équipe.
    path: 'changements-de-situation',
    title: 'Changements de situation — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'changements-de-situation' },
    loadComponent: () =>
      import('./fonctionnalites/horaires-charges-continuite/horaires-charges-et-continuite').then((module) => module.HorairesChargesEtContinuite),
  },
  {
    // Critère 19.8 (ADR-0112) : faits reçus d'I-CLSC, à décider par l'équipe.
    path: 'faits-iclsc',
    title: 'Reçus d’I-CLSC — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/interfaces/faits-iclsc').then((module) => module.FaitsICLSC),
  },
  {
    // US-578 (ADR-0181, note 11; maquette E13 a) : le répertoire et les mandats, gardés à leur adresse, sont rendus par
    // la page « Partenaires », qui y ajoute ses vues.
    // Critères 8.1 et 8.3 (ADR-0047) : répertoire des partenaires, ententes et comptes du portail.
    path: 'partenaires',
    title: 'Répertoire des partenaires — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'repertoire' },
    loadComponent: () =>
      import('./fonctionnalites/partenaires/partenaires-de-l-etablissement').then(
        (module) => module.PartenairesDeLEtablissement,
      ),
  },
  {
    // Critères 8.4 et 8.5 (ADR-0047) : suivi des mandats confiés aux partenaires.
    path: 'mandats-partenaires',
    title: 'Mandats des partenaires — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'mandats' },
    loadComponent: () =>
      import('./fonctionnalites/partenaires/partenaires-de-l-etablissement').then(
        (module) => module.PartenairesDeLEtablissement,
      ),
  },
  {
    // Critères 2.4 et 8.2 à 8.6 (ADR-0047) : le portail du partenaire.
    path: 'portail-partenaire',
    title: 'Portail partenaire — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/partenaires/portail-partenaire').then((module) => module.PortailPartenaire),
  },
  {
    // Critères 5.6, 7.1 à 7.6 et 9.1 (ADR-0043, ADR-0051, ADR-0067) et US-577 (ADR-0181, note 10; maquette E12) : la
    // page Services rendus et ses quatre vues, chacune à son adresse — la file des écarts et l'occurrence choisie
    // (`?occurrence=`), les corrections à approuver, le suivi des interventions, les factures des prestataires.
    path: 'services-rendus',
    title: 'Services rendus — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'file' },
    loadComponent: () =>
      import('./fonctionnalites/services-rendus/services-rendus').then((module) => module.ServicesRendus),
  },
  {
    path: 'services-rendus/corrections',
    title: 'Corrections à approuver — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'corrections' },
    loadComponent: () =>
      import('./fonctionnalites/services-rendus/services-rendus').then((module) => module.ServicesRendus),
  },
  {
    path: 'services-rendus/suivi-des-interventions',
    title: 'Suivi des interventions — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'suivi' },
    loadComponent: () =>
      import('./fonctionnalites/services-rendus/services-rendus').then((module) => module.ServicesRendus),
  },
  {
    path: 'services-rendus/factures-des-prestataires',
    title: 'Factures des prestataires — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'factures' },
    loadComponent: () =>
      import('./fonctionnalites/services-rendus/services-rendus').then((module) => module.ServicesRendus),
  },
  {
    // Critères 5.6 et 3.5 (ADR-0051) : le suivi des interventions, devenu une vue de la page Services rendus
    // (US-577); l'ancienne adresse y mène et reste celle du plan de navigation (ADR-0181, décision 5).
    path: 'suivi-des-interventions',
    redirectTo: '/services-rendus/suivi-des-interventions',
  },
  {
    // Critère 5.9 (ADR-0045) : charge de travail planifiée et réalisée d'une équipe et de ses intervenants.
    path: 'charge-de-travail',
    title: 'Charge de travail — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'charge-de-travail' },
    loadComponent: () =>
      import('./fonctionnalites/horaires-charges-continuite/horaires-charges-et-continuite').then((module) => module.HorairesChargesEtContinuite),
  },
  {
    // Critère 5.10 (ADR-0045) : charges de cas, attribution des usagers aux intervenants et historique.
    path: 'charges-de-cas',
    title: 'Charges de cas — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'charges-de-cas' },
    loadComponent: () =>
      import('./fonctionnalites/horaires-charges-continuite/horaires-charges-et-continuite').then((module) => module.HorairesChargesEtContinuite),
  },
  {
    // Critères 7.1 à 7.6 (ADR-0043) : le service rendu d'une occurrence, ouvert depuis l'agenda.
    path: 'agenda/occurrences/:occurrence/service-rendu',
    title: 'Service rendu — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/services-rendus/occurrence-a-rendre').then((module) => module.OccurrenceARendreEcran),
  },
  {
    // US-579 (ADR-0181, note 12; maquette E14) : les écrans d'indicateurs, gardés à leur adresse, sont rendus par la page
    // « Indicateurs et rapports », qui y ajoute sa barre de vues; les cibles de Santé Québec ouvrent la rubrique.
    // Addenda 1, Q33 (ADR-0175) : sous la permission des rapports, par leur préfixe.
    path: 'rapports/cibles',
    title: 'Cibles de Santé Québec — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'cibles' },
    loadComponent: () =>
      import('./fonctionnalites/indicateurs-et-rapports/indicateurs-et-rapports').then((module) => module.IndicateursEtRapports),
  },
  {
    path: 'rapports',
    title: 'Rapports — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'rapports' },
    loadComponent: () =>
      import('./fonctionnalites/indicateurs-et-rapports/indicateurs-et-rapports').then((module) => module.IndicateursEtRapports),
  },
  {
    // Critère 11.3 (ADR-0034) : le dictionnaire de données, consultable et téléchargeable.
    path: 'dictionnaire-de-donnees',
    title: 'Dictionnaire de données — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'dictionnaire' },
    loadComponent: () =>
      import('./fonctionnalites/indicateurs-et-rapports/indicateurs-et-rapports').then((module) => module.IndicateursEtRapports),
  },
  {
    // Critère 11.3 (ADR-0098) : composer, enregistrer et exporter des rapports sur les vues analytiques.
    path: 'constructeur-de-rapports',
    title: 'Constructeur de rapports — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'constructeur' },
    loadComponent: () =>
      import('./fonctionnalites/indicateurs-et-rapports/indicateurs-et-rapports').then((module) => module.IndicateursEtRapports),
  },
  {
    // Critère 11.3 (ADR-0139) : composer, partager et rafraîchir des tableaux de bord graphiques.
    path: 'tableaux-de-bord',
    title: 'Tableaux de bord analytiques — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'tableaux-de-bord' },
    loadComponent: () =>
      import('./fonctionnalites/indicateurs-et-rapports/indicateurs-et-rapports').then((module) => module.IndicateursEtRapports),
  },
  {
    // Critère 11.4 (ADR-0034) : le dictionnaire des interventions et des services.
    path: 'dictionnaire-des-interventions',
    title: 'Dictionnaire des interventions et des services — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/dictionnaire-des-interventions/dictionnaire-des-interventions').then(
        (module) => module.DictionnaireDesInterventions,
      ),
  },
  {
    path: 'objets-connectes',
    title: 'Objets connectés — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/objets-connectes/objets-connectes').then(
        (module) => module.ObjetsConnectes,
      ),
  },
  {
    path: 'utilisation',
    title: 'Utilisation de la plateforme — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'utilisation' },
    loadComponent: () =>
      import('./fonctionnalites/indicateurs-et-rapports/indicateurs-et-rapports').then((module) => module.IndicateursEtRapports),
  },
  {
    path: 'extraction',
    title: 'Extraction des données — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'extraction' },
    loadComponent: () =>
      import('./fonctionnalites/indicateurs-et-rapports/indicateurs-et-rapports').then((module) => module.IndicateursEtRapports),
  },
  {
    // US-569 (ADR-0181, maquette E05) : l'espace de l'usager — bandeau d'identité et de consignes, puis un onglet par
    // adresse. Il s'ouvre à qui lit l'identité de l'usager (GererLesUsagers.consulter); chaque onglet garde la garde
    // de l'écran qu'il héberge. Les adresses d'avant (« /usagers/:identifiant/fiche », « /sante »…) sont celles des
    // onglets : liens, signets et fragments (« #interpretation ») restent valides tels quels. L'adresse nue, qui
    // ouvrait le dossier de soutien à domicile, ouvre l'Aperçu; ce dossier est sous l'onglet « Notes et formulaires ».
    path: 'usagers/:identifiant',
    title: 'Espace de l’usager — VINA TÉLÉSOIN',
    canActivate: [
      gardeAuthentification,
      // Recopie l'appel exigerPermission de la consultation d'un usager du registre (GererLesUsagers.consulter).
      gardePermission('usager.usagers.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION', 'ROLE_TS_PILOTAGE'),
    ],
    loadComponent: () =>
      import('./fonctionnalites/espace-du-dossier/espace-du-dossier').then((module) => module.EspaceDuDossier),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'apercu' },
      ongletDeLEspace({
        path: 'apercu',
        title: 'Aperçu du dossier — VINA TÉLÉSOIN',
        loadComponent: () =>
          import('./fonctionnalites/espace-du-dossier/apercu-du-dossier').then((module) => module.ApercuDuDossier),
      }),
      ongletDeLEspace({
        // Critères 3.2 à 3.5 (ADR-0026) : la fiche synthèse, ouverte par la permission de la fiche — l'inscription
        // la lit et la tient sans lire le dossier de soutien à domicile.
        path: 'fiche',
        title: "Fiche de l'usager — VINA TÉLÉSOIN",
        canActivate: [gardeConsultationDeLaFiche],
        loadComponent: () =>
          import('./fonctionnalites/fiche-usager/fiche-usager').then((module) => module.FicheUsager),
      }),
      ongletDeLEspace({
        // Critère 3.4 : l'historique de la fiche, sous la même permission que la fiche.
        path: 'fiche/historique',
        title: 'Historique de la fiche — VINA TÉLÉSOIN',
        canActivate: [gardeConsultationDeLaFiche],
        loadComponent: () =>
          import('./fonctionnalites/fiche-usager/historique-de-la-fiche').then(
            (module) => module.HistoriqueDeLaFiche,
          ),
      }),
      ongletDeLEspace({
        // Critère 3.6 (ADR-0042) : la chronologie unifiée du dossier, chaque rubrique sous ses propres droits.
        path: 'chronologie',
        title: 'Chronologie du dossier — VINA TÉLÉSOIN',
        canActivate: [gardeChronologieDuDossier],
        data: { vue: 'chronologie' },
        loadComponent: () =>
          import('./fonctionnalites/fiche-usager/dossier-chronologique').then((module) => module.DossierChronologique),
      }),
      ongletDeLEspace({
        // US-571 (maquette E07) : le dossier de santé en volets désignés par ancre, la médication en SAD et l'aide à
        // l'interprétation; les pièces jointes sont à l'onglet Documents seulement.
        path: 'sante',
        title: "Santé de l'usager — VINA TÉLÉSOIN",
        canActivate: [gardeConsultationDuDossier],
        loadComponent: () =>
          import('./fonctionnalites/espace-du-dossier/onglet-sante').then((module) => module.OngletSante),
      }),
      ongletDeLEspace({
        // US-572 (maquette E08; critères 4.2, 4.8 et 4.11, ADR-0030) : les plans de l'usager, l'étape de leur circuit
        // de signatures, la remise en PDF et les partenaires au PSI, sans la recherche d'usager de l'écran
        // transversal — on y arrive par l'espace. « ?plan=… » ouvre le plan nommé.
        path: 'plans',
        title: "Plans de l'usager — VINA TÉLÉSOIN",
        canActivate: [gardePermission('dossier-sante.plans.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE')],
        loadComponent: () =>
          import('./fonctionnalites/espace-du-dossier/onglet-plans').then((module) => module.OngletPlans),
      }),
      // US-571 (Q-E07-1) : l'onglet s'appelle « Notes et formulaires »; son ancienne adresse y mène, fragment compris.
      { path: 'formulaires', redirectTo: 'notes-et-formulaires' },
      ongletDeLEspace({
        // US-571 (maquette E07) : les notes d'intervention et les formulaires cliniques d'abord, puis la prise en charge
        // et les échanges du soutien à domicile — ou le dossier de télésuivi si la télésurveillance est offerte
        // (ADR-0166). Devis 4.5 (ADR-0057) : une note en cours de rédaction ne se perd pas en quittant l'onglet.
        path: 'notes-et-formulaires',
        title: 'Notes et formulaires — VINA TÉLÉSOIN',
        canActivate: [gardeConsultationDuDossier],
        canDeactivate: [gardeDesSaisiesProtegees],
        loadComponent: () =>
          import('./fonctionnalites/dossier-usager/dossier-usager').then((module) => module.DossierUsager),
      }),
      ongletDeLEspace({
        path: 'services',
        title: "Services de l'usager — VINA TÉLÉSOIN",
        data: { renvoi: 'services' },
        loadComponent: () =>
          import('./fonctionnalites/espace-du-dossier/onglet-de-renvoi').then((module) => module.OngletDeRenvoi),
      }),
      ongletDeLEspace({
        // Critères 3.7 et 3.8 (ADR-0054, ADR-0061) : pièces jointes et export, chacun sous sa permission.
        path: 'documents',
        title: 'Documents du dossier — VINA TÉLÉSOIN',
        loadComponent: () =>
          import('./fonctionnalites/espace-du-dossier/onglet-documents').then((module) => module.OngletDocuments),
      }),
      ongletDeLEspace({
        path: 'partenaires',
        title: "Partenaires de l'usager — VINA TÉLÉSOIN",
        data: { renvoi: 'partenaires' },
        loadComponent: () =>
          import('./fonctionnalites/espace-du-dossier/onglet-de-renvoi').then((module) => module.OngletDeRenvoi),
      }),
      ongletDeLEspace({
        // Critère 3.4 (ADR-0042) : l'historique des modifications du dossier, toutes rubriques confondues.
        path: 'historique',
        title: 'Historique du dossier — VINA TÉLÉSOIN',
        canActivate: [gardeChronologieDuDossier],
        data: { vue: 'historique' },
        loadComponent: () =>
          import('./fonctionnalites/fiche-usager/dossier-chronologique').then(
            (module) => module.DossierChronologique,
          ),
      }),
    ],
  },
  {
    // ADR-0204 — espace de super-administration de l'établissement : modules, soutien P1 à P4, comptes.
    path: 'super-administration',
    title: 'Super-administration de l’établissement — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/super-administration/super-administration').then(
        (module) => module.SuperAdministration,
      ),
  },
  {
    // US-630 (ADR-0250) — relevés mensuels de facturation des usagers de l'établissement, détail sous pseudonyme.
    path: 'facturation-des-usagers',
    title: 'Facturation des usagers — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/facturation-des-usagers/facturation-des-usagers').then(
        (module) => module.FacturationDesUsagers,
      ),
  },
  {
    // Contrat technique d'intégration : protocoles, formats, adresses, charges utiles.
    // Comptes de son établissement. Le cloisonnement tient au serveur, qui prend l'établissement
    // dans le contexte de session et jamais dans la demande.
    path: 'administration',
    title: "Comptes de l'établissement — VINA TÉLÉSOIN",
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/administration/administration').then(
        (module) => module.Administration,
      ),
  },
  {
    // FONC-S02 — qui a fait quoi, quand, sur quel dossier.
    path: 'journal',
    title: 'Journal des accès — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/journal/journal').then((module) => module.Journal),
  },
  {
    // DYN-05 — paramètres de l'établissement, datés.
    path: 'parametres',
    title: 'Paramètres — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/parametres/parametres').then((module) => module.Parametres),
  },
  {
    // Critère 19.13 (ADR-0128) : l'importation initiale des dossiers de démarrage.
    path: 'import-de-demarrage',
    title: 'Import des dossiers de démarrage — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/import-de-demarrage/import-de-demarrage').then((module) => module.ImportDeDemarrage),
  },
  {
    // Critère 1.2 (ADR-0087) : les libellés des écrans et des menus, surchargés par l'établissement.
    path: 'libelles-de-l-interface',
    title: 'Libellés de l’interface — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/libelles/libelles-de-l-interface').then((module) => module.LibellesDeLInterface),
  },
  {
    // Critères 8.4 et 19.2 (ADR-0096) : les systèmes partenaires admis à l'API d'échange externe.
    path: 'clients-externes',
    title: 'Clients de l’API externe — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/clients-externes/clients-externes').then((module) => module.ClientsExternes),
  },
  {
    // Critère 8.3 (ADR-0141) : les règles et accès propres à chaque type de prestataire.
    path: 'regles-des-types-de-partenaires',
    title: 'Règles par type de prestataire — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/partenaires/regles-des-types-de-partenaires').then(
        (module) => module.ReglesDesTypesDePartenaires,
      ),
  },
  {
    // Critère 1.3 — paramètres distincts par territoire ou unité administrative (ADR-0024).
    path: 'parametres-locaux',
    title: 'Paramètres par territoire — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/parametres-locaux/parametres-locaux').then(
        (module) => module.ParametresLocaux,
      ),
  },
  {
    // Critère 1.3 — territoire et programmes des usagers, port d'attache, charge des territoires.
    path: 'rattachements',
    title: 'Rattachements — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/rattachements/rattachements').then((module) => module.Rattachements),
  },
  {
    // Critère 16.18 — consentements de l'usager par finalité, preuve, révocation et historique (ADR-0028).
    path: 'consentements',
    title: 'Consentements par finalité — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/consentements/consentements').then((module) => module.Consentements),
  },
  {
    // Critères 4.2 et 4.11 — plans d'intervention, leurs versions et leur comparaison (ADR-0030). L'adresse qui
    // nomme un usager (« ?usager=…&plan=… ») renvoie à l'onglet « Plans » de son espace (US-572); sans usager, la
    // recherche et la configuration des types et des gabarits restent ici.
    path: 'plans-d-intervention',
    title: 'Plans d’intervention — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification, renvoiVersLOngletPlans],
    loadComponent: () =>
      import('./fonctionnalites/plans-d-intervention/plans-d-intervention').then(
        (module) => module.PlansDIntervention,
      ),
  },
  {
    // Critère 4.8 — documents à cosigner ou à approuver (ADR-0041).
    path: 'signatures',
    title: 'Documents à cosigner ou à approuver — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/signatures/signatures').then((module) => module.Signatures),
  },
  {
    // Critère 4.8 — règles de signature configurées par type de document (ADR-0041).
    path: 'signatures/regles',
    title: 'Règles de signature — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/signatures/regles-de-signature').then((module) => module.ReglesDeSignature),
  },
  {
    // DYN-08 — cycles de vie configurables, versionnés.
    path: 'cycles-de-vie',
    title: 'Cycles de vie — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/cycles-de-vie/cycles-de-vie').then((module) => module.CyclesDeVie),
  },
  {
    // FONC-S03, FONC-S04, FONC-T07 — export complet, manifeste et demandes de transmission.
    path: 'donnees',
    title: 'Données de l’établissement — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/donnees/donnees').then((module) => module.Donnees),
  },
  {
    // FONC-S06, FONC-S07 — instructions de destruction de l'organisme et attestation, en lecture (Contrat 10.23.06).
    path: 'destructions',
    title: 'Destruction des renseignements — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/destructions/destructions').then((module) => module.Destructions),
  },
  {
    // Critère 16.7 — accès de soutien de la plateforme : approuver, refuser, révoquer, voir les actes (ADR-0037).
    path: 'soutien',
    title: 'Accès de soutien — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/soutien/soutien').then((module) => module.Soutien),
  },
  {
    // Devis 14.1, 14.2 — demandes de soutien numérotées, suivies jusqu'à leur fermeture (ADR-0105).
    path: 'demandes-de-soutien',
    title: 'Demandes de soutien — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/billetterie/demandes-de-soutien').then((module) => module.DemandesDeSoutien),
  },
  {
    // Critère 16.19 — calendrier de conservation, gels et épurations approuvées avec rapport (ADR-0036).
    path: 'conservation',
    title: 'Conservation et épuration — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/conservation/conservation').then((module) => module.Conservation),
  },
  {
    // FONC-S13 — autorisations d'utiliser l'IA et systèmes en service, en lecture (Contrat 10.26).
    path: 'gouvernance-ia',
    title: 'Gouvernance de l’IA — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/gouvernance-ia/gouvernance-ia').then((module) => module.GouvernanceIa),
  },
  {
    // FONC-S08 — événements de sécurité de l'établissement, en lecture et observation (Contrat 10.23.05).
    path: 'evenements-de-securite',
    title: 'Événements de sécurité — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/evenements-de-securite/evenements-de-securite').then(
        (module) => module.EvenementsDeSecurite,
      ),
  },
  {
    // DYN-04 — rôles composés de permissions, attribués aux comptes.
    path: 'roles',
    title: 'Rôles — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/roles/roles').then((module) => module.Roles),
  },
  {
    // Devis 4.1 et 4.7 (ADR-0039) : règles de consignation par champ d'exercice, champs des comptes.
    path: 'regles-de-consignation',
    title: 'Règles de consignation — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/regles-de-consignation/regles-de-consignation').then(
        (module) => module.ReglesDeConsignation,
      ),
  },
  {
    // DYN-03 — listes de valeurs de l'établissement, administrées sans livraison.
    path: 'referentiels',
    title: 'Référentiels — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/referentiels/referentiels').then((module) => module.Referentiels),
  },
  {
    // DYN-06 — capturer le paramétrage d'un établissement et l'appliquer à d'autres.
    path: 'exploitation/modeles-de-parametrage',
    title: 'Modèles de paramétrage — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/modeles/modeles').then((module) => module.Modeles),
  },
  {
    // FONC-S08 — registre des événements de sécurité tenu par l'exploitation (Contrat 10.23.05).
    path: 'exploitation/evenements-de-securite',
    title: 'Événements de sécurité (exploitation) — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/evenements-de-securite/exploitation-securite').then(
        (module) => module.ExploitationSecurite,
      ),
  },
  {
    // Critère 11.3 (ADR-0098) : comptes PostgreSQL de lecture analytique, ouverts et révoqués par l'exploitation.
    path: 'exploitation/lecture-analytique',
    title: 'Lecture analytique (exploitation) — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/exploitation/lecture-analytique').then((module) => module.LectureAnalytique),
  },
  {
    // Devis 13.8, 14.4 — rapport d'exploitation : incidents reçus de la supervision (ADR-0100).
    path: 'exploitation/incidents',
    title: 'Incidents d’exploitation — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/exploitation/incidents-exploitation').then(
        (module) => module.IncidentsExploitation,
      ),
  },
  {
    // Devis 18.13, 16.13 — registre des tentatives sur compte inconnu, en lecture par l'exploitation (ADR-0130).
    path: 'exploitation/tentatives-sur-compte-inconnu',
    title: 'Tentatives sur compte inconnu — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/exploitation/tentatives-compte-inconnu').then(
        (module) => module.TentativesCompteInconnu,
      ),
  },
  {
    // DYN-SA-09, critères 18.3, 18.10 — actes de l'exploitation sur les établissements, en lecture (ADR-0148).
    path: 'exploitation/journal',
    title: 'Journal de l’exploitation — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/exploitation/journal-exploitation').then((module) => module.JournalExploitation),
  },
  {
    // US-630 (ADR-0250) — facturation des usagers court et long terme : totaux par établissement, grille de prix,
    // clôture figée par empreinte, avoirs et exports. Aucun usager, même sous pseudonyme.
    path: 'exploitation/facturation-des-usagers',
    title: 'Facturation des usagers (exploitation) — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/facturation-des-usagers/facturation-des-usagers-exploitation').then(
        (module) => module.FacturationDesUsagersExploitation,
      ),
  },
  {
    // Devis 13.8, 13.2 — vue d'ensemble des établissements pour l'exploitation, filtres et export (ADR-0190).
    path: 'exploitation/vue-d-ensemble',
    title: 'Vue d’ensemble des établissements — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/exploitation/vue-d-ensemble').then((module) => module.VueDEnsemble),
  },
  {
    // Devis 14.2, 13.8 — file du soutien de la plateforme : qualifier, prendre en charge, résoudre (ADR-0105).
    path: 'exploitation/billetterie',
    title: 'Billetterie du soutien — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/billetterie/billetterie-exploitation').then(
        (module) => module.BilletterieExploitation,
      ),
  },
  {
    // Critère 16.7 — demander un accès de soutien et lire sous un accès approuvé (ADR-0037).
    path: 'exploitation/soutien',
    title: 'Accès de soutien (exploitation) — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/soutien/soutien-exploitation').then((module) => module.SoutienExploitation),
  },
  {
    // FONC-S06, FONC-S07 — consigner, exécuter et attester la destruction des renseignements (Contrat 10.23.06).
    path: 'exploitation/destructions',
    title: 'Destruction des renseignements (exploitation) — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/destructions/exploitation-destructions').then(
        (module) => module.ExploitationDestructions,
      ),
  },
  {
    // US-103 — ce que la version déployée sait offrir; en lecture seule.
    path: 'exploitation/modules',
    title: 'Catalogue des modules — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/catalogue-modules/catalogue-modules').then(
        (module) => module.CatalogueModules,
      ),
  },
  {
    // Devis 14.8, 17.1 (US-586) — fenêtres de maintenance annoncées aux établissements, exclusions du mois.
    path: 'exploitation/travaux-planifies',
    title: 'Travaux planifiés — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/exploitation/travaux-planifies').then((module) => module.TravauxPlanifies),
  },
  {
    // Devis 14.1, 14.8 (US-588, ADR-0192) — jours fériés du contrat, que le soutien et le préavis des travaux sautent.
    path: 'exploitation/jours-feries',
    title: 'Jours fériés du contrat — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () => import('./fonctionnalites/exploitation/jours-feries').then((module) => module.JoursFeries),
  },
  {
    // Devis 15.3 — notes de version rédigées et publiées avant la mise à jour (ADR-0038).
    path: 'exploitation/notes-de-version',
    title: 'Notes de version — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/exploitation/notes-de-version').then((module) => module.NotesDeVersion),
  },
  {
    // Le seul écran qui traverse les locataires — et il n'entre dans aucun.
    path: 'exploitation',
    title: 'Registre des établissements — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/exploitation/exploitation').then((module) => module.Exploitation),
  },
  {
    /*
     * Éprouver un appareil sans toucher au dossier de personne.
     *
     * Le banc décode, il n'écrit pas : ni appairage, ni mesure enregistrée. Réservé à qui met en
     * service — le geste final entre l'appareil à l'inventaire.
     */
    path: 'console-objets',
    title: "Console d'essai des objets connectés — VINA TÉLÉSOIN",
    /*
     * L'administration y figure : le banc décode une charge, il n'ouvre aucun dossier et
     * n'enregistre aucune mesure. Rien de clinique n'y transite — c'est ce qui permet de l'ouvrir
     * à un profil qui n'accède à aucune donnée de santé.
     */
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/console-objets/console-objets').then(
        (module) => module.ConsoleObjets,
      ),
  },
  {
    // Ouvert au-delà du parc : une intervenante qui constate qu'aucune mesure n'arrive doit
    // pouvoir lire par où elles passent, sans quoi elle appelle le magasin pour le savoir.
    path: 'integration',
    title: 'Connecter un appareil — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/integration/integration').then((module) => module.Integration),
  },
  {
    path: 'organisation',
    title: 'Organisation du réseau — VINA TÉLÉSOIN',
    // Ouvert au-delà du pilotage : une intervenante a besoin de savoir de quelle équipe elle
    // relève, et l'écran distingue ce qui se consulte de ce qui se règle.
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/organisation/organisation').then((module) => module.Organisation),
  },
  {
    // US-580 (ADR-0181, note 13; maquette E16) : la page « Messages », ouverte depuis l'entrée de la barre. Elle
    // réunit les échanges et la messagerie, gardés à leur adresse, et les avis, à la sienne. Hors du plan de
    // navigation, comme l'accueil : chaque avis y est lu selon ce qui est offert à la personne.
    path: 'messages',
    title: 'Avis à traiter — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'avis' },
    loadComponent: () => import('./fonctionnalites/messages/messages-reunis').then((module) => module.MessagesReunis),
  },
  {
    // Addenda 1, Q35 (ADR-0182; maquette E16) : échanges entre intervenants et avec les partenaires admis. Le fil
    // ouvert est dans l'adresse : un lien, une notification ou le retour du navigateur y reconduisent. Rendus par
    // la page « Messages » (US-580).
    path: 'echanges/:fil',
    title: 'Échanges entre intervenants — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'echanges' },
    loadComponent: () => import('./fonctionnalites/messages/messages-reunis').then((module) => module.MessagesReunis),
  },
  {
    path: 'echanges',
    title: 'Échanges entre intervenants — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'echanges' },
    loadComponent: () => import('./fonctionnalites/messages/messages-reunis').then((module) => module.MessagesReunis),
  },
  {
    // La messagerie est un lieu à part, et non un bloc au bas d'un dossier : c'est là qu'on va
    // pour voir ce qui attend, sans savoir d'avance de quelle personne il s'agit. Rendue par la page « Messages »
    // (US-580).
    path: 'messagerie',
    title: 'Messagerie et appels — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    data: { vue: 'messagerie' },
    loadComponent: () => import('./fonctionnalites/messages/messages-reunis').then((module) => module.MessagesReunis),
  },
  {
    // Route paramétrée déclarée avant la file : une adresse de lecture est plus précise que la
    // liste, et l'ordre de déclaration décide laquelle répond.
    path: 'interpretations/:identifiant',
    title: 'Lecture assistée — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/interpretation/lecture-interpretation').then(
        (module) => module.LectureInterpretation,
      ),
  },
  {
    path: 'interpretations',
    title: "Lectures en attente de revue — VINA TÉLÉSOIN",
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/interpretation/file-interpretation').then(
        (module) => module.FileInterpretation,
      ),
  },
  {
    /*
     * Adresse sans paramètre du suivi de l'usagère.
     *
     * « /mon-espace/{identifiant} » suppose de connaître son propre identifiant technique — un UUID
     * de trente-six caractères. Personne ne le connaît, et il ne s'écrit pas de mémoire : l'écran
     * était donc inatteignable autrement qu'en suivant un lien depuis une autre page. Cette adresse
     * se met en signet, se dicte au téléphone, et figure au menu.
     *
     * Déclarée avant la forme paramétrée : une adresse plus précise doit répondre la première.
     */
    path: 'mon-suivi',
    title: 'Mon suivi — VINA TÉLÉSOIN',
    canActivate: [gardeAuthentification],
    loadComponent: () =>
      import('./fonctionnalites/espace-usager/mon-suivi').then((module) => module.MonSuivi),
  },
  {
    path: 'mon-espace/:identifiant',
    title: 'Mon suivi — VINA TÉLÉSOIN',
    // Réservé au domicile : l'usager, son proche aidant, le personnel de son milieu de vie. Un
    // professionnel qui suivait ce lien atteignait l'écran, dont chaque requête était ensuite
    // refusée — il lit le dossier de télésuivi, à « /usagers/:identifiant », qui lui dit bien
    // davantage. Le refus par l'adresse vaut mieux qu'un écran vide semé de « Accès refusé ».
    canActivate: [
      gardeAuthentification,
      gardeRoles('ROLE_TS_USAGER', 'ROLE_TS_PROCHE', 'ROLE_TS_MILIEU_VIE'),
    ],
    loadComponent: () =>
      import('./fonctionnalites/espace-usager/espace-usager').then((module) => module.EspaceUsager),
  },
  {
    path: '**',
    // Vers l'accueil, non vers le tableau de bord : ce dernier est l'écran d'une intervenante, et
    // un proche aidant qui s'y trouvait projeté voyait une application vide.
    redirectTo: 'accueil',
  },
];

/**
 * Toute route gardée vérifie aussi que son module est offert à l'établissement (US-105).
 *
 * <p>Ajoutée ici, une fois, plutôt qu'à chaque déclaration : un écran ajouté demain est couvert
 * sans qu'on ait à s'en souvenir. La garde ne fait rien pour une adresse absente du plan.
 *
 * <p>DYN-09, incrément 2 : pour les écrans du plan, c'est elle qui décide, d'après la navigation
 * que sert le serveur — rôles, permissions et modules actifs. Les routes ne recopient plus de liste
 * de rôles : elle aurait refusé à un rôle personnalisé l'écran que ses permissions lui ouvrent. Les
 * adresses hors du plan gardent la leur : le dossier d'un usager par permission (FONC-T01), l'espace
 * d'un usager par qualité — l'usager, son proche, son milieu de vie.
 */
export const routes: Routes = declarees.map((route) =>
  route.canActivate ? { ...route, canActivate: [...route.canActivate, gardeEcranOuvert] } : route,
);
