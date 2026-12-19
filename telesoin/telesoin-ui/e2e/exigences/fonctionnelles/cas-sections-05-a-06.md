# Cas d'essai fonctionnels — sections 5 et 6 du Devis

- **Source** : matrice `docs/XX977349-261102/analyse/01_analyse/10_exigences_du_devis.md`, première occurrence de chaque
  critère 5.x (planification, horaires, tâches, charges, continuité) et 6.x (routes, terrain) — **21 critères**.
- **Données** : `../donnees/fonctionnelles-sections-05-a-06.json` (une entrée par cas, mêmes identifiants).
- **Essais** : `sections-05-a-06.spec.ts`, projet Playwright `exigences`, sur l'API simulée
  (`e2e/librairie/api-simulee.ts` et `fonctionnelles-05-a-06-simulees.ts`). Les cas marqués **📱** (`"application":
  "mobile"` dans les données) s'exécutent sur l'**application mobile de l'intervenant**, dans son rendu web d'Expo :
  `e2e/mobile-natif/exigences-fonctionnelles-mobiles.spec.ts`, configuration `playwright.mobile.config.ts`
  (`npm run e2e:mobile-natif`), serveur simulé `e2e/librairie/tournee-mobile-simulee.ts`. Le réseau y est réellement
  coupé (`context.setOffline(true)`) : l'application l'apprend comme sur l'appareil, par l'état du réseau (NetInfo).
  Ce rendu n'a ni trousseau du système, ni carte MapLibre native, ni avis poussé : ce qui en dépend reste à éprouver
  sur appareil réel et figure en cas non applicable.
- **Règle** : chaque cas **exerce le comportement exigé** — saisir, décider, se voir refuser — et non la seule ouverture
  d'un écran. Chaque état atteint passe l'analyse axe-core (WCAG 2.2 AA / SGQRI 008 3.0) et les contrôles de mise en
  page (aucun débordement, aucun recouvrement, cibles ≥ 44 px) aux quatre largeurs de référence. Les écrans de travail
  du personnel que leurs propres scénarios tiennent au seuil de WCAG 2.2 AA (2.5.8) — `/routes`, `/taches`,
  `/changements-de-situation` — le sont ici à 24 px : leurs boutons compacts de ligne font 32 px.
- **Critère 🟡** : seul ce qui est livré est validé; ce qui reste est rappelé et, quand il dépend d'un service ou d'un
  appareil réel, écrit en cas **non applicable** avec son motif. L'essai d'un cas non applicable vérifie que la matrice
  nomme toujours ce reste : le jour où elle le dit livré, l'essai échoue et le cas doit être écrit.
- **Cohérence** : un essai compare la matrice et les données — critère sans cas, statut divergent ou cas sans refus
  quand le critère s'y prête font échouer la suite.

Comptes de la simulation : `intervenant` (inf.tremblay), `pilote` (pilote.clinique), `usager`. Jour de référence des
simulations : semaine du lundi 2026-11-23. Aucune donnée personnelle réelle : noms et adresses sont fictifs.

---

## 5.1 Horaires, disponibilités, absences, pauses, quarts, secteurs, ports d'attache — ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-5.1-1 | intervenant | Horaire type en vigueur, absence partielle « Formation » le mardi | Ouvrir `/mon-horaire`; semaine suivante; revenir à cette semaine | Sept jours listés, « Disponible », « Disponible en partie » avec « Absence (Formation) : 13:00 – 15:00 », samedi « Aucun quart prévu »; heures prévues et disponibles; port d'attache « CLSC de Charlesbourg » |
| EF-5.1-2 | intervenant | Idem | Déclarer une absence « Maladie » le 2026-11-25; en déclarer une seconde le même jour; annuler l'absence « Formation » avec un motif | Le mercredi devient « Absent »; **refus** du chevauchement (« couvre déjà une partie de cette période »); « Formation — Annulée », mardi redevenu « Disponible » |
| EF-5.1-3 | pilote | Intervenant inf.tremblay, version 1 en vigueur | `/horaires` : nouvelle version à compter du 2026-11-01; puis du 2026-11-30 avec un quart de nuit dimanche 22:00 → 06:00; prévoir une exception (jour non travaillé) | **Refus** de la rétroactivité (« ne s'applique pas rétroactivement »); « Version 2 — À venir », « dimanche : 22:00 – 06:00 (lendemain) »; exception « Jour non travaillé · Échange de quart », vendredi sans quart |
| EF-5.1-4 | pilote, puis usager | Équipe « Soutien à domicile Est » | `/disponibilites-de-l-equipe` : choisir l'équipe; puis l'usager tente `/horaires` | Une liste par jour, chaque membre avec son statut; samedi « 0 disponible(s) sur 2 »; **refus** : l'usager n'atteint pas « Gestion des horaires » |

Reste (hors critère) : import d'un système de paie, approbation des absences et soldes, adresse géocodée du port
d'attache (lot H).

## 5.2 Planification unique ou récurrente — ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-5.2-1 | pilote | Agenda de l'équipe de planification | Planifier une téléconsultation hebdomadaire (service, priorité, lieu « En ligne », fenêtre, durée, mercredi, 2 occurrences) | Le mercredi 25 porte « Téléconsultation »; la semaine suivante aussi (série matérialisée) |
| EF-5.2-2 | pilote | Idem | Planifier une intervention dont le premier jour est le 2026-11-20 (passé) | **Refus** du serveur dans la zone « Messages » : « se planifie à compter d'aujourd'hui »; rien n'est ajouté au vendredi 20 |
| EF-5.2-3 | intervenant | Son agenda | Ouvrir `/agenda` | Aucune action « Planifier une intervention » : la planification n'est pas offerte à l'intervenante |
| EF-5.2-4 | pilote | Agenda de l'équipe; Boucher, Sophie vit à domicile au 12, rue de la Mer, Gaspé (addenda no 1, réponse 15; ADR-0172) | Planifier une visite à domicile pour « Boucher, Sophie » le 2026-11-25, sans toucher au lieu | Le lieu est proposé « d'après le milieu de vie de l'usager (Domicile… »; la visite part; ouverte depuis l'agenda (panneau de l'occurrence, US-575), son lieu est le 12, rue de la Mer, Gaspé |
| EF-5.2-5 | pilote | Idem | Même visite, lieu proposé remplacé par « CLSC de Gaspé, salle 2 » | Le lieu saisi l'emporte : la visite part; son panneau dit « CLSC de Gaspé, salle 2 » (modifiable au cas par cas) |

Reste (hors critère) : règles RFC 5545 mensuelles ou annuelles, géocodage du lieu (lot H).

## 5.3 Conflits d'horaire, indisponibilités, qualifications — ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-5.3-1 | pilote | Rencontre interprofessionnelle exigeant « Permis de conduire valide »; inf.gagnon ne l'a pas | Ouvrir la rencontre à l'agenda, « Assigner » inf.gagnon dans son panneau | **Bloqué** : « Assignation bloquée par la règle de l'établissement », « Compétence ou qualification manquante »; participants toujours « À assigner » |
| EF-5.3-2 | pilote | Visite du mardi; inf.gagnon hors de sa disponibilité | Ouvrir la visite, assigner inf.gagnon dans son panneau; puis accepter avec le motif « Remplacement de dernière minute » | Avertissement « Hors de sa disponibilité » qui attend un motif; après acceptation, participants « inf.tremblay, inf.gagnon » et le motif consigné |
| EF-5.3-3 | pilote | Idem | Ouvrir la visite puis l'assignation, attendre que le formulaire montre son propre bouton « Assigner », puis le valider sans cocher aucun intervenant | **Refus** dans le panneau de l'occurrence : « Choisissez au moins un intervenant. » |

## 5.4 Changements de situation reçus des systèmes sources — 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-5.4-1 | pilote | Alerte « Hospitalisation — Tremblay, Louise » reçue par ADT | Choisir un motif de suspension, préciser, « Suspendre les services » | L'alerte quitte la liste à décider; dans les changements décidés, « Services suspendus par pilote.clinique » |
| EF-5.4-2 | pilote | Alerte « Retour à domicile — Gagnon, Paul » | Constater l'absence de « Suspendre les services »; tenter d'écarter sans motif; puis avec « Services déjà repris » | **Refus** sans motif : « Écarter l'alerte » reste inactif; puis « Aucun changement de situation à décider. » et « Écarté par pilote.clinique … Services déjà repris » |
| EF-5.4-3 | usager | — | Tenter `/changements-de-situation` | **Refus** : l'écran n'est pas atteint |
| EF-5.4-4 | pilote | Hospitalisation « Roy, Jeanne » déjà décidée (services suspendus), puis **annulée par la source** (ADT^A11 de DCI_CHU, US-465) | Lire le changement annulé; constater « Prendre acte de l'annulation » inactif sans motif; écrire « Services à reprendre », prendre acte; afficher les changements décidés | « Annulé par DCI_CHU … Aucun service n'est suspendu, levé ni repris d'office »; la décision « Services suspendus par pilote.clinique » demeure, « Suspendre les services » n'est plus offert; **refus** sans motif (bouton inactif); après la prise d'acte, « Annulation prise en acte » dans « Messages », le changement quitte la liste à décider et se lit parmi les décidés : « Annulation prise en acte par pilote.clinique … — Services à reprendre » |
| EF-5.4-5 | — | — | **Non applicable** | Motif : essai contre les systèmes sources réels de l'organisme (QR-24 : ADT du CH, registre des décès, codes réels de type de patient et de disposition, PV1-19 dans A11 et A13) |

Reste hors logiciel : l'essai contre les systèmes sources réels de l'organisme — cas EF-5.4-5, nommé par la matrice.
Cas sur la pile réelle : EF-5.4-6 et EF-5.4-7 🐳, banc VINA HL7 en MLLP, section « Cas sur la pile réelle ». La
réception MLLP réelle des A11 et A13 est éprouvée côté serveur (`InterfacesHl7SurPostgresTest` › annulationDeBoutEnBout)
et, de bout en bout réseau, par le banc VINA HL7 (`~/project/vina-banc-hl7`, scénarios `annulation-d-admission` et
`annulation-de-sortie`, VBH-012) sur la pile en conteneurs.

## 5.5 Transférer ou réassigner avec traçabilité — ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-5.5-1 | pilote | inf.tremblay a deux interventions à venir | `/continuite` : afficher ses interventions, voir les remplaçants du 2026-11-25 09:00, choisir inf.gagnon et un motif; remplacer; puis remplacer avec un motif d'acceptation | pilote.clinique « bloqué » : absent des remplaçants proposables, offert seulement parmi ceux qu'une dérogation motivée fait passer (US-585); **refus** tant que l'avertissement n'est pas accepté (« acceptez les avertissements »); après acceptation, une seule intervention reste à remplacer |
| EF-5.5-2 | intervenant | Tâche « Rappeler pour la saturation », motif de réassignation exigé | Réassigner à inf.lavoie sans motif, puis avec « Congé de l'infirmière » | Bouton « Réassigner » inactif sans motif; avec motif, la demande transmet `{ assigneA, motif }` |
| EF-5.5-3 | intervenant | — | Tenter `/continuite` | **Refus** : « Continuité des suivis » n'est pas offerte |

## 5.6 Suivi des tâches et interventions par état — ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-5.6-1 | pilote | Cinq interventions de la semaine | Ouvrir `/suivi-des-interventions` (vue « Suivi des interventions » de la page « Services rendus », US-577) | Décompte par état (Réalisée 1, Non assignée 1, Reportée 0); états en toutes lettres (« Réalisée (constat : Réalisé) », « Refusée », « déplacée »); consignes de sécurité |
| EF-5.6-2 | pilote | Idem | Filtrer « Non assignée »; puis tous les états pour inf.gagnon | Une intervention « Non assignée »; puis deux interventions, « 2 intervention(s). » |
| EF-5.6-3 | pilote | Idem | Période du 2026-11-25 au 2026-11-24 | **Refus** : « La période va du premier au dernier jour » |
| EF-5.6-4 | intervenant | — | Tenter `/suivi-des-interventions` | **Refus** : l'écran n'est pas offert |

## 5.7 Tâche ponctuelle, échéance, réalisation documentée — ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-5.7-1 | intervenant | Cohorte simulée | « Ouvrir une tâche » : choisir l'usager, libellé, échéance 2026-12-01; « Ouvrir la tâche » | La demande part avec l'usager et le libellé; le formulaire se referme |
| EF-5.7-2 | intervenant | Idem | Choisir l'usager et le libellé, **sans échéance**; « Ouvrir la tâche » | **Refus en clair** à côté de la saisie (l'échéance est obligatoire); aucune demande ne part |
| EF-5.7-3 | intervenant | Tâche « Rappeler pour la saturation » à faire | « Terminer… » sans constat; puis durée 1441; puis constat, durée 20 et date | **Refus** « constat est obligatoire », puis « de 1 à 1440 »; enfin la transition part avec la note de réalisation |
| EF-5.7-4 | intervenant | Tâche achevée avec sa note | Ouvrir l'historique de la tâche | « Réalisation le … 10 h 30 », « durée réelle : 20 min », le constat et l'auteur |

Reste (hors critère) : rattacher la réalisation à l'intervention planifiée du même jour.

**Défaut corrigé (révélé par EF-5.7-2)** : « Ouvrir la tâche » sans échéance (ou sans libellé) ne faisait rien — ni
envoi, ni message. La règle `erreurDOuverture` (`src/app/fonctionnalites/taches/saisie-d-ouverture.ts`, Karma
`saisie-d-ouverture.spec.ts`) dit désormais quoi corriger, dans une alerte à côté de la saisie, champs marqués
`aria-invalid`.

## 5.8 Agenda unifié de tous les modes — ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-5.8-1 | intervenant | Visite à domicile le mardi | Ouvrir `/agenda`, ouvrir la visite; passer en vue jour | Mardi : « Visite à domicile », « Boucher, Sophie »; son panneau : « de 09:00 à 09:45 », « Prévue »; vue jour du 2026-11-24 |
| EF-5.8-2 | pilote | Agenda d'équipe | Choisir l'équipe | Mardi : deux interventions de modes différents (visite, « Rencontre interprofessionnelle ») dans une même liste, l'une « Non assignée » |
| EF-5.8-3 | pilote | Idem | Ouvrir la visite; dans son panneau, la déplacer à 10:30, puis l'annuler sans motif, puis avec « Usagère hospitalisée » | « de 10:30 à 11:15 », « Déplacée »; « Annulée : Usagère hospitalisée » |

## 5.9 Charge de travail d'une équipe et de chaque intervenant — ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-5.9-1 | pilote | Semaine planifiée et réalisée | Ouvrir `/charge-de-travail` | inf.gagnon : « 1 h 30 » planifiées, « 1 h 15 » réalisées, « 83 % »; heures directes avec l'usager |
| EF-5.9-2 | pilote | Idem | Filtrer le type d'activité « Appel » | « Aucune activité sur cette période. » |
| EF-5.9-3 | pilote | Idem | Période inversée | **Refus** : « La période va du premier au dernier jour » |
| EF-5.9-4 | intervenant | — | Tenter `/charge-de-travail` | **Refus** : l'écran n'est pas offert |

## 5.10 Charges de cas par programme et territoire — ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-5.10-1 | pilote | Attributions en cours | Ouvrir `/charges-de-cas` | inf.gagnon « Cible atteinte », pilote.clinique « Aucune cible fixée »; par territoire, « 1 avec un intervenant » |
| EF-5.10-2 | pilote | Boucher, Sophie suivie par inf.gagnon | Attribuer inf.tremblay comme intervenant pivot; puis pilote.clinique comme pivot | inf.tremblay « Intervenant pivot (en cours) »; **refus** du second pivot (« un titulaire à la fois ») |
| EF-5.10-3 | pilote | Idem | Terminer l'attribution de inf.gagnon sans motif, puis avec motif | **Refus** (« pourquoi l'attribution prend fin »); puis « (terminée) » et le motif à l'historique |
| EF-5.10-4 | usager | — | Tenter `/charges-de-cas` | **Refus** : l'écran n'est pas atteint |

## 5.11 Suspendre, annuler, reporter, reprendre — ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-5.11-1 | pilote | Boucher, Sophie sans suspension | Suspendre sans motif; puis avec « Hospitalisation » au 2026-11-20 | **Refus** (« motif-de-suspension »), puis **refus** (« ne commence pas dans le passé ») |
| EF-5.11-2 | pilote | Idem | Suspendre « Soins infirmiers » au 2026-11-25; reprendre le 2026-11-24; puis le 2026-12-01 avec une note | « 2 intervention(s) tenue(s) en attente »; **refus** de la reprise antérieure; « Reprise le 2026-12-01 par pilote.clinique : Retour à domicile » |

Annuler et reporter une occurrence : EF-5.8-3 (même règle, ADR-0040).

## 5.12 Transfert en bloc d'une charge de cas — ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-5.12-1 | pilote | — | Transfert de inf.tremblay à inf.tremblay, aperçu | **Refus** : « d'un intervenant à un autre » |
| EF-5.12-2 | pilote | Charge de inf.tremblay : tâches, plan, interventions | Aperçu vers inf.gagnon | Tâche et « Plan d'intervention — PTI de Mme Tremblay » passent; un élément « Reste en place » avec sa raison; « 4 élément(s) passent, 1 reste(nt) en place, 2 avertissement(s). » |
| EF-5.12-3 | pilote | Aperçu affiché | Transférer avec un motif d'acceptation | « inf.tremblay → inf.gagnon, à compter du 2026-11-24 (en bloc) », « 4 élément(s) transféré(s), 1 laissé(s) en place » |

## 6.1 Génération et optimisation des routes — 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-6.1-1 | pilote | Aucun plan pour le jour | « Lire le plan », puis « Optimiser les routes » | « Aucun plan pour cette équipe »; puis « Version 1 — Optimisation », séquence de inf.tremblay avec ses adresses et la consigne de sécurité |
| EF-6.1-2 | pilote | Plan optimisé | Lire les interventions non affectées | L'intervention au lieu introuvable est nommée avec sa raison (« n'a pas pu être localisée ») |
| EF-6.1-3 | usager | — | Tenter `/routes` | **Refus** : l'écran n'est pas atteint |

Cas sur la pile réelle : EF-6.1-4 🐳 et EF-6.1-5 (non applicable), section « Cas sur la pile réelle ».

## 6.2 Modifier une route, verrouiller, relancer — 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-6.2-1 | pilote | Plan optimisé | « Monter » la visite 1 (inactif); « Descendre la visite 1 de inf.tremblay » | « Monter » inactif sur la première visite; « Version 2 — Modification à la main », la première ligne devient « 150, avenue Rouleau » |
| EF-6.2-2 | pilote | Plan optimisé | Verrouiller la visite 1 chez inf.tremblay, relancer sans motif | « Version 2 — Relance après verrouillage » |
| EF-6.2-3 | pilote | Plan optimisé; le serveur refuse l'ordre (fenêtre dépassée) | Descendre la visite 1 | **Refus** dans « Messages » : « Dans cet ordre, la visite 2 arriverait après sa fenêtre »; le plan reste en version 1 |

Cas sur la pile réelle : EF-6.2-4 🐳, section « Cas sur la pile réelle ».

## 6.3 Carte des routes, séquence, distances, temps — 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-6.3-1 | pilote | Plan optimisé | Lire le schéma et le tableau | Carte « Carte de … route(s) de l'équipe … » (image nommée, US-576); tableau de séquence avec trajet (min) et distance (km) |
| EF-6.3-2 | pilote | Plan optimisé, téléphone 390 px | Lire le tableau | Le tableau reste lisible sans débordement ni recouvrement (contrôlé à chaque état, quatre largeurs) |

Cas sur la pile réelle : EF-6.3-3 🐳 et EF-6.3-4 (non applicable), section « Cas sur la pile réelle ».

## 6.4 Horaire, route et renseignements transmis à l'intervenant — 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-6.4-1 | intervenant | Horaire et visites de la semaine | Ouvrir `/agenda`, puis la visite | La visite porte son usager et « Consigne de sécurité »; son panneau dit « Attention — consignes de sécurité en vigueur » avec la consigne |
| EF-6.4-2 | intervenant | Horaire type | Ouvrir `/mon-horaire` | Son horaire de la semaine et son port d'attache |
| EF-6.4-3 📱 | intervenant (inf.roy) | Tournée du 2026-11-24 téléchargée : deux visites, la première avec une consigne de sécurité, une adresse et un plan d'intervention en vigueur | Se connecter à l'application; lire « Ma tournée »; ouvrir la fiche de Tremblay, Louise | « Tournée à jour, téléchargée à l'instant. »; le jour et ses visites dans l'ordre, chacune avec ses heures, son usager et son mode; à la fiche, « Consignes de sécurité » en tête avec « ⚠ Chien dans la cour : sonner et attendre. », l'adresse, le plan en vigueur et son objectif |
| EF-6.4-4 | — | — | **Non applicable** | Motif : la **carte** de la route sur l'appareil exige MapLibre natif — le rendu web la retire et le dit — donc une construction native signée et distribuée (E-21), avec un fond hébergé au Canada (E-11) : démonstration sur appareil réel |

## 6.5 Réaffectation rapide — 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-6.5-1 | pilote | Plan optimisé | « Appliquer aux assignations » sans motif (inactif); puis motif « Absence de l'intervenant » et précision | « 2 intervention(s) réaffectée(s), 3 avis envoyé(s) »; conjointe « à réaffecter à la main » |
| EF-6.5-2 | pilote, puis intervenant | Plan appliqué | L'intervenante ouvre `/agenda`, lit son avis, en prend connaissance | « Intervention qui vous est confiée — 2026-11-24 à 10 h 00 », motif lisible; « 2 avis à lire » puis « 1 avis à lire » |
| EF-6.5-3 | pilote | Plan optimisé | Relancer avec le motif « Absence imprévue » | « Version 2 — Réaffectation » |
| EF-6.5-4 | — | — | **Non applicable** | Motif : avis poussé sur l'appareil réel — passerelle mobile éprouvée sur simulateur seulement (E-16, E-21); l'envoi poussé est éprouvé par `scenarios/notifications-poussees.spec.ts` |

## 6.6 Route planifiée, route exécutée, motifs des écarts — 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-6.6-1 | pilote | Plan optimisé, visites confirmées | « Route exécutée » (bascule du plan, US-576), puis « Comparer au réalisé » | « Arrivée en retard », « +40 min », « À motiver », « 1 écart(s) à motiver » |
| EF-6.6-2 | pilote | Route exécutée affichée | Motiver l'écart « Circulation ou conditions routières », « Pont fermé » | Motif inscrit au tableau; « 0 écart(s) à motiver » |
| EF-6.6-3 | pilote | Aucun plan pour le jour; puis plan optimisé, route exécutée affichée | Chercher « Route exécutée » avant toute optimisation; puis, le plan optimisé, choisir la visite sans motif | **Refus** : sans plan, la comparaison n'est pas offerte (la route exécutée se compare à un plan); « Motiver l'écart » reste inactif tant qu'aucun motif n'est choisi |

Cas sur la pile réelle : EF-6.6-4 🐳, section « Cas sur la pile réelle ».

## 6.7 Interventions impossibles, non assignées, chevauchements — 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-6.7-1 | pilote | Semaine de l'équipe | « Relever les anomalies » | « Aucune route n'a pu accueillir l'intervention — L'adresse … n'a pas pu être localisée. »; chevauchement de inf.tremblay; « 2 anomalie(s). » |
| EF-6.7-2 | intervenant | — | Tenter `/routes` | **Refus** : les routes et leurs anomalies ne lui sont pas offertes |
| EF-6.7-3 | pilote | Sur l'agenda, hors de tout calcul de plan; la veille périodique de l'agenda (ADR-0109) a relevé une intervention que personne ne tient et dépose son avis sur la file de la personne (`/user/queue/notifications`, sujet `INTERVENTION_A_PLANIFIER`, texte du domaine `SujetDeNotification`) | Recevoir l'avis en direct; ouvrir la cloche « Notifications, 1 nouvelle » (ADR-0268), puis l'avis; « Relever les anomalies » | Panneau « Notifications » de la cloche : « Une intervention reste à planifier » et « Ouvrez l'écran des routes pour voir les anomalies. », sans nom d'usager; l'avis mène à « Routes de l'équipe », où « Intervention prévue que personne ne tient » est relevée avec l'adresse introuvable et le chevauchement — « 3 anomalie(s) » |

Le déclenchement de la veille elle-même (ordonnanceur `telesoin.ordonnanceur.veille-planification-cron`, fréquence et
horizon en paramètres de l'établissement) est éprouvé côté serveur : `VeilleDeLaPlanificationSurPostgresTest`,
`RoutesApplicationTest` › veille, BDD US-461 et US-479. Reste hors logiciel : canal mobile sur simulateur (E-16, E-21),
courtier de production en haute disponibilité (ADR-0133).

## 6.8 Mode hors ligne sécurisé — 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-6.8-1 📱 | intervenant (inf.roy) | Tournée téléchargée, puis **réseau coupé** | Lire le bandeau; ouvrir la fiche de Tremblay, Louise; écrire une note « Visite » et la mettre en file | « Hors ligne : la tournée reste lisible et vos saisies se gardent sur l'appareil. »; la fiche se lit sans réseau (consigne, adresse, plan); la note entre en file : « Note — En attente d'envoi », le bandeau devient « Hors ligne : 1 saisie attend sur l'appareil; l'envoi partira de lui-même au retour du réseau. »; **rien ne part** au serveur; la date d'effacement de la tournée est dite |
| EF-6.8-2 📱 | intervenant (inf.roy) | Réseau coupé; formulaire « Évaluation de la douleur » emporté pour Tremblay, Louise (question obligatoire) | Mettre la confirmation en file sans statut; ouvrir le formulaire, le mettre en file sans réponse; répondre « 4 », le mettre en file | **Refus** sur l'appareil, sans réseau : « Choisissez le statut de réalisation. »; puis « Répondez aux questions obligatoires : Douleur ressentie (0 à 10) »; une fois complet, « Formulaire — En attente d'envoi », rien ne part au serveur |
| EF-6.8-3 | — | — | **Non applicable** | Motif : coffre chiffré au trousseau du système (Keychain, Keystore) et mode avion à démontrer **sur appareil réel** — le rendu web n'a pas de trousseau et le dit (« en mémoire seulement »); durée maximale de conservation hors ligne (question 6.8) ouverte, hors du logiciel |

## 6.9 Synchronisation au retour du réseau, conflits sans perte — 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-6.9-1 | pilote | Tâche `SYNCHRONISATION` ouverte par un conflit | Depuis `/taches`, « Réconcilier la saisie »; ouvrir l'écart; appliquer | Saisie hors ligne et état au serveur côte à côte; « Écarter » inactif sans motif; « Saisie appliquée sous la version 1 » |
| EF-6.9-2 | pilote | Le service a changé depuis la lecture | Appliquer la saisie | **Refus** dans « Messages » : « a changé depuis votre lecture »; l'écran se relit |
| EF-6.9-3 | pilote | Saisie en conflit | Écarter avec « Visite annulée par la famille » | « Saisie écartée par pilote.clinique » et le motif; la décision ne se reprend pas |
| EF-6.9-4 📱 | intervenant (inf.roy) | Réseau coupé; une note et une confirmation mises en file; le serveur appliquera la note et mettra la confirmation **en conflit** (service changé depuis le téléchargement) | Rétablir le réseau, **sans aucun geste** | La file part d'elle-même (`POST /api/terrain/synchronisations`, les deux saisies); « Synchronisation terminée : 1 envoyée(s), 1 en conflit, 0 refusée(s), 0 en attente. »; « Note — Envoyée » et « Confirmation — En conflit : une tâche de réconciliation est ouverte » : rien n'est perdu, le bandeau hors ligne disparaît |
| EF-6.9-5 | — | — | **Non applicable** | Motif : mode avion d'un téléphone réel, construction native signée et distribuée (E-21) : démonstration sur appareil réel |

Reste hors logiciel : la démonstration sur appareil réel — cas EF-6.9-5. La réconciliation du conflit par l'équipe est l'objet des cas EF-6.9-1 à EF-6.9-3.

---

## Cas sur la pile réelle — cartographie auto-hébergée et banc VINA HL7

Ces cas se jouent sur la pile en conteneurs, sans aucune simulation. Ils sont écrits dans
`e2e/pile-reelle/cartographie-sur-pile-reelle.spec.ts` et `e2e/pile-reelle/banc-hl7-sur-pile-reelle.spec.ts`, avec
leurs données dans `e2e/pile-reelle/donnees/cartographie-et-banc-hl7.json`.

- **Cartographie (ADR-0164)** : géocodeur Nominatim, moteur d'itinéraires OSRM, optimiseur VROOM et fond de carte
  PMTiles, tous auto-hébergés (profil `cartographie`), sur l'extrait OpenStreetMap de Rimouski.
- **Données** : Liquibase 203 (contexte `demo`) donne le CLSC de Rimouski, au 165, rue des Gouverneurs, et une équipe
  de deux intervenantes avec leur horaire. Les visites du jour sont planifiées par l'essai lui-même, par l'API de
  planification, comme le ferait un répartiteur. Chaque exécution choisit un jour ouvrable distinct.

Commandes :

```sh
cd telesoin && bac-a-sable/preparer-la-cartographie.sh
# .env : TELESOIN_ROUTES_GEOCODEUR=https://geocodeur:8443  TELESOIN_ROUTES_ITINERAIRES=https://itineraires:8443
#        TELESOIN_ROUTES_OPTIMISEUR=https://optimiseur:8443  TELESOIN_ROUTES_AUTORITE=/certificats-cartographie/ca.crt
#        TELESOIN_FOND_DE_CARTE=/tuiles/rimouski.pmtiles   (relais TLS, ADR-0277)
docker compose -f docker-compose.yml -f docker-compose.banc-hl7.yml --profile cartographie up -d --build
cd telesoin-ui && TELESOIN_PILE_CARTOGRAPHIE=1 npx playwright test --project=pile-reelle cartographie-sur-pile-reelle
(cd ~/project/vina-banc-hl7 && mvn -o -q -DskipTests package)
VINA_BANC_HL7_JAR=~/project/vina-banc-hl7/vina-banc-hl7/target/vina-banc-hl7.jar \
  npx playwright test --project=pile-reelle banc-hl7-sur-pile-reelle
```

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-6.1-4 🐳 | pilote (dr.gagnon) | Cinq visites planifiées le jour choisi : quatre aux adresses publiques de Rimouski, une à une adresse qui n'existe pas | `/routes` : choisir l'équipe de Rimouski et le jour; « Optimiser les routes » | « Version 1 — Optimisation ». Les quatre adresses réelles sont géocodées par Nominatim et placées dans les routes. L'adresse inexistante est nommée parmi les interventions non affectées, « n'a pas pu être localisée ». |
| EF-6.2-4 🐳 | pilote | Plan optimisé (EF-6.1-4) | Lire les trajets; descendre la première visite d'une route | Chaque visite porte un trajet en minutes et une distance en km, calculés par la matrice OSRM. Après la descente : « Version 2 — Modification à la main », trajets recalculés. |
| EF-6.3-3 🐳 | pilote | Plan optimisé, fond de carte servi par l'interface | Lire la carte des routes | La carte est prête sur le fond auto-hébergé : l'archive `/tuiles/rimouski.pmtiles` est lue par plages (206). Les tracés des routes suivent les rues (OSRM). |
| EF-6.6-4 🐳 | pilote | Plan optimisé | « Route exécutée » (bascule du plan, US-576), puis « Comparer au réalisé » | La route exécutée de chaque intervenante se compare à la route planifiée produite sur les moteurs réels, visite par visite. |
| EF-6.1-5 | — | — | **Non applicable** | Motif : service cartographique hébergé au Canada et ensemble minimal de critères, à fixer avec l'organisme (question 6.1). |
| EF-6.3-4 | — | — | **Non applicable** | Motif : hébergement au Canada du fond de carte et des moteurs (AKS en Canada Central, ADR-0133), non provisionné (E-11). |
| EF-5.4-6 🐳 | pilote | Flux « adt-banc » ouvert (`docker-compose.banc-hl7.yml`); identifiant source R-77-VBH (autorité ICLSC) à la fiche de Tremblay, Louise (Liquibase 203) | Le banc VINA HL7 émet en MLLP l'hospitalisation (A01), puis son annulation (A11); ouvrir `/changements-de-situation`; prendre acte avec un motif | Le banc juge les accusés conformes (code de sortie 0). « Hospitalisation — Tremblay, Louise » est « Annulé par VINA-BANC-HL7 », sans reprise d'office. La prise d'acte est refusée sans motif, puis consignée. |
| EF-5.4-7 🐳 | pilote | Idem | Le banc émet le retour à domicile (A03), puis l'annulation de la sortie (A13) | Accusés conformes. « Retour à domicile — Tremblay, Louise » est annulé par la source et reste à prendre en acte. |

🐳 : cas joué sur la pile réelle. L'essai de cohérence des données vérifie que chacun nomme sa spécification. Les cas
non applicables EF-6.1-5 et EF-6.3-4 portent ce qui reste hors logiciel.

---

## Synthèse

Résultat de la dernière exécution (2026-11-28) :

- web : ✔ **77 essais réussis** — 63 cas exercés à l'écran, 9 non applicables vérifiés à la matrice, 4 cas 📱 dont les
  étapes sont vérifiées, et l'essai de cohérence (`E2E_PORT=4318 npx playwright test --project=exigences
  e2e/exigences/fonctionnelles/sections-05-a-06.spec.ts`);
- application mobile : ✔ **5 essais réussis** — les 4 cas 📱 joués sur le rendu web d'Expo, réseau coupé puis rétabli,
  et l'essai de présence (`E2E_PORT=4327 npx playwright test --config=playwright.mobile.config.ts
  e2e/mobile-natif/exigences-fonctionnelles-mobiles.spec.ts`).

« n. a. » : cas non applicable, dont l'essai vérifie que la matrice nomme toujours le reste; ✔ 📱 : cas exercé sur
l'application mobile.

| Critère | Statut | Cas | Résultat |
|---|---|---|---|
| 5.1 | ✅ | EF-5.1-1 à EF-5.1-4 | ✔ 4 |
| 5.2 | ✅ | EF-5.2-1 à EF-5.2-5 | ✔ 5 |
| 5.3 | ✅ | EF-5.3-1 à EF-5.3-3 | ✔ 3 |
| 5.4 | 🟡 | EF-5.4-1 à EF-5.4-4; EF-5.4-5 | ✔ 4; n. a. 1 |
| 5.5 | ✅ | EF-5.5-1 à EF-5.5-3 | ✔ 3 |
| 5.6 | ✅ | EF-5.6-1 à EF-5.6-4 | ✔ 4 |
| 5.7 | ✅ | EF-5.7-1 à EF-5.7-4 | ✔ 4 |
| 5.8 | ✅ | EF-5.8-1 à EF-5.8-3 | ✔ 3 |
| 5.9 | ✅ | EF-5.9-1 à EF-5.9-4 | ✔ 4 |
| 5.10 | ✅ | EF-5.10-1 à EF-5.10-4 | ✔ 4 |
| 5.11 | ✅ | EF-5.11-1, EF-5.11-2 | ✔ 2 |
| 5.12 | ✅ | EF-5.12-1 à EF-5.12-3 | ✔ 3 |
| 6.1 | 🟡 | EF-6.1-1 à EF-6.1-3; EF-6.1-4 | ✔ 3; n. a. 1 |
| 6.2 | 🟡 | EF-6.2-1 à EF-6.2-3; EF-6.2-4 | ✔ 3; n. a. 1 |
| 6.3 | 🟡 | EF-6.3-1, EF-6.3-2; EF-6.3-3 | ✔ 2; n. a. 1 |
| 6.4 | 🟡 | EF-6.4-1, EF-6.4-2; EF-6.4-3; EF-6.4-4 | ✔ 2; ✔ 📱 1; n. a. 1 |
| 6.5 | 🟡 | EF-6.5-1 à EF-6.5-3; EF-6.5-4 | ✔ 3; n. a. 1 |
| 6.6 | 🟡 | EF-6.6-1 à EF-6.6-3; EF-6.6-4 | ✔ 3; n. a. 1 |
| 6.7 | 🟡 | EF-6.7-1 à EF-6.7-3 | ✔ 3 |
| 6.8 | 🟡 | EF-6.8-1, EF-6.8-2; EF-6.8-3 | ✔ 📱 2; n. a. 1 |
| 6.9 | 🟡 | EF-6.9-1 à EF-6.9-3; EF-6.9-4; EF-6.9-5 | ✔ 3; ✔ 📱 1; n. a. 1 |
| **21** | 12 ✅, 9 🟡 | **76 cas** | **67 exercés (63 web, 4 📱), 9 non applicables** |
