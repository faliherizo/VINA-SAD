# Campagne e2e sur OVH — toutes les exigences fonctionnelles, filmées et narrées

- **Objet** : prouver, sur le **vrai déploiement** (`https://telesoin.vinaitsolution.com`, palier de démonstration OVH),
  que chaque critère fonctionnel du Devis (sections 1 à 12, 70 critères) fonctionne de bout en bout : **consulter,
  ajouter, modifier, gérer** (assigner, suspendre, fermer, rouvrir, transférer, signer…) et **refuser** (motif
  manquant, donnée invalide, permission absente).
- **Différence avec la campagne `e2e/exigences`** : celle-ci simule le serveur (réponses JSON fixées). Celle-ci
  n'en simule **rien** : vraie authentification, vraie API, vraie base PostgreSQL, vrais refus du serveur.
- **Film** : chaque cas est filmé à vitesse réelle (1280 × 800), puis **narré en français** (voix « Amélie », fr-CA,
  synthèse vocale locale de macOS, mixée par ffmpeg; aucun service externe). Aucun texte n'est incrusté dans
  l'image : la description écrite accompagne chaque vidéo sur la vitrine (WCAG 1.2.1, 1.2.3). Durée attendue du
  film complet : **plus d'une heure**.
- **Sources** : critères `docs/XX977349-261102/analyse/01_analyse/10_exigences_du_devis.md`; actions inventoriées
  `e2e/exigences/fonctionnelles/parcours-a-z-sections-*.md`; décision ADR-0147 (vidéos), ADR-0201 (cette campagne).

## Règles de la campagne

1. **Comptes réels de la démonstration** (`donnees/comptes-ovh.json`) : `inf.tremblay` (intervenante),
   `dr.gagnon` (pilote clinique), `agent.inscription`, `admin.capitale` (administration),
   `magasin.capitale`, `exploitation`, `rpa.demonstration` (milieu de vie), `louise.tremblay` (usagère),
   `proche.demonstration`. Mot de passe de démonstration publié; aucun secret dans le dépôt.
2. **Une connexion par rôle** : l'API freine l'authentification (Devis 18.14 : 10 tentatives par identifiant en
   15 minutes, réussies comprises); la campagne se connecte une fois par rôle et reprend la session ensuite.
3. **Rejouable** : tout ce que la campagne crée porte le suffixe de l'exécution (`OVH_EXECUTION`, par défaut l'horodatage
   en base 36), et aucun cas ne dépend d'un autre. Une demande, une fiche, une tâche ou une note se **crée dans le cas**
   qui la manipule.
4. **Rien de perdu sur la démonstration** : un libellé, un paramètre ou une valeur de liste modifiés sont **remis
   dans leur état d'origine** à la fin du cas (dans un `finally`). Aucune suppression des données de démonstration;
   les gestes irréversibles (signer, fermer, fusionner) ne portent que sur des données créées par le cas.
5. **Un seul exécutant** (`workers: 1`) : le domaine verrouille un compte après cinq échecs; l'ordre des fichiers est
   celui du film.
6. **Dépendances externes** (index patient régional, I-CLSC, flux ADT, magasins d'applications) : non disponibles sur
   OVH (⛔ E-01 à E-04). Le cas montre l'écran réel et son état (« aucune source configurée », file vide), sans rien
   inventer, et la narration le dit.
7. **Contrôles à chaque cas** : axe-core (WCAG 2.2 AA) sur l'état final; aucune erreur 5xx de l'API pendant le cas;
   aucune valeur brute affichée (`NaN`, `undefined`).
8. **Mobile** : l'application de l'intervenant, branchée sur l'API OVH, a sa propre série (section M) — rendu web
   d'Expo (`playwright.mobile.config.ts`), filmée de même.
9. **Une reprise au plus** : la démonstration est jointe par Internet; un cas qui échoue est rejoué une fois, et
   `resultats.json` note la reprise (`reprise: 1`). Un cas qui échoue deux fois est un défaut à corriger, pas un aléa.

## Lancement

```bash
cd telesoin/telesoin-ui
npm run e2e:ovh                      # toute la campagne, filmée (plus d'une heure)
npm run e2e:ovh -- -g "OVH-2\.2-"    # un seul critère
npm run videos:ovh                   # narration (say + ffmpeg), vidéos par cas, par critère, film complet
```

Sortie : `e2e/resultats/ovh/` (vidéos brutes, `resultats.json`), puis `src/assets/videos-ovh/` (MP4 narrés, manifeste).

## Légende

- **État** : ✅ fait (implémenté et réussi sur OVH) · 🔲 à faire · ⛔ dépendance externe (écran montré tel quel).
- **Données** : clé du cas dans `donnees/section-NN.json` (même identifiant), avec les saisies et la narration.

---

## Section 1 — Exigences générales

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-1.1-1 | 1.1 | intervenante | Se connecter; l'accueil, la navigation et les titres sont en français (`lang="fr"`) | ✅ |
| OVH-1.1-2 | 1.1 | intervenante | Ouvrir l'aide de l'écran courant : section du mode d'emploi en français | ✅ |
| OVH-1.1-3 | 1.1 | intervenante | Passer en anglais puis revenir en français : l'interface suit, le choix est retenu | ✅ |
| OVH-1.2-1 | 1.2 | administration | Référentiels : modifier le libellé d'une valeur, libellé vide refusé, puis remettre l'original | ✅ |
| OVH-1.2-2 | 1.2 | administration | Référentiels : ajouter une valeur suffixée, code en double refusé, la désactiver | ✅ |
| OVH-1.2-3 | 1.2 | administration | Libellés de l'interface : renommer un libellé, le voir à l'écran, revenir au livré | ✅ |
| OVH-1.2-4 | 1.2 | administration | Paramètres : lire un paramètre typé, valeur hors bornes refusée par le formulaire, rien n'est envoyé | ✅ |
| OVH-1.2-5 | 1.2 | intervenante | Ouvrir l'administration des listes sans droit : refus dit en français | ✅ |
| OVH-1.3-1 | 1.3 | administration | Paramètres locaux : lire chaque lieu, sa valeur et sa provenance | ✅ |
| OVH-1.3-2 | 1.3 | administration | Fixer une valeur pour une unité, puis revenir à la valeur héritée | ✅ |

## Section 2 — Demandes de services

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-2.1-1 | 2.1 | intervenante | Recevoir une demande pour un usager du registre (urgente, incomplète) | ✅ |
| OVH-2.1-2 | 2.1 | intervenante | File : compteurs par catégorie; filtrer Nouvelles, Urgentes, Incomplètes; la demande créée y paraît | ✅ |
| OVH-2.1-3 | 2.1 | usagère | Ouvrir la file sans droit : refus | ✅ |
| OVH-2.2-1 | 2.2 | intervenante | Changer la priorité sans motif (refus), puis avec motif | ✅ |
| OVH-2.2-2 | 2.2 | intervenante | Prendre en charge; suspendre avec motif; reprendre | ✅ |
| OVH-2.2-3 | 2.2 | intervenante | Fermer sans motif (refus), avec motif; rouvrir; historique déployé | ✅ |
| OVH-2.2-4 | 2.2 | intervenante | Refuser une demande avec motif, puis la rouvrir | ✅ |
| OVH-2.3-1 | 2.3 | intervenante | Déclarer la première intervention; lire les jalons et délais de la demande | ✅ |
| OVH-2.3-2 | 2.3 | pilote | Rapport des délais : produire, filtrer | ✅ |
| OVH-2.4-1 | 2.4 | intervenante | Orienter la demande vers une équipe, commenter | ✅ |
| OVH-2.4-2 | 2.4 | intervenante | Retirer l'orientation sans motif (refus), puis avec motif | ✅ |
| OVH-2.5-1 | 2.5 | intervenante | Inscrire la demande en liste d'attente; seconde inscription refusée | ✅ |
| OVH-2.5-2 | 2.5 | pilote | Liste d'attente : changer la priorité (motif), lire l'historique, sortir de la liste | ✅ |
| OVH-2.6-1 | 2.6 | pilote | Interfaces : suivi des flux montré tel quel (⛔ E-02 : aucun destinataire I-CLSC réel) | ⛔ |
| OVH-2.7-1 | 2.7 | pilote | Continuité : aperçu d'un transfert en bloc entre deux intervenants, même intervenant refusé | ✅ |

## Section 3 — Dossier de l'usager

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-3.1-1 | 3.1 | inscription | Créer une fiche : NAM à clé invalide refusé, puis fiche suffixée créée | ✅ |
| OVH-3.1-2 | 3.1 | inscription | Seconde saisie au même NAM : la fiche existante est reprise, aucun second dossier | ✅ |
| OVH-3.1-3 | 3.1 | pilote | Doublons : la file dit son état réel (index patient non branché, ⛔ E-01); fusion sans motif impossible | ✅ |
| OVH-3.2-1 | 3.2 | intervenante | Lire la fiche; afficher le NAM (geste consigné) | ✅ |
| OVH-3.2-2 | 3.2 | intervenante | Ajouter une personne-ressource puis la retirer (fiche de démonstration rétablie) | ✅ |
| OVH-3.2-3 | 3.2 | intervenante | Modifier l'adresse; l'historique la garde | ✅ |
| OVH-3.2-4 | 3.2 | intervenante | Dossier de santé : problèmes, allergies, médication | ✅ |
| OVH-3.3-1 | 3.3 | intervenante | Rechercher par nom, par NAM, par date de naissance; nom introuvable dit tel | ✅ |
| OVH-3.4-1 | 3.4 | intervenante | Historique de la fiche : auteur, date, heure de la modification du cas | ✅ |
| OVH-3.5-1 | 3.5 | intervenante | Consignes de sécurité : bandeau à la fiche, au dossier et à l'agenda | ✅ |
| OVH-3.6-1 | 3.6 | intervenante | Chronologie : déplier, filtrer par rubrique, par texte, par période | ✅ |
| OVH-3.7-1 | 3.7 | intervenante | Joindre un PDF, le télécharger; format refusé | ✅ |
| OVH-3.8-1 | 3.8 | pilote | Exporter le dossier (archive, FHIR R4) et lire son empreinte | ✅ |

## Section 4 — Documentation clinique

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-4.1-1 | 4.1 | intervenante | Note d'évolution : types limités au champ d'exercice; nature, service, durée; inscrite, elle ne se modifie plus | ✅ |
| OVH-4.2-1 | 4.2 | intervenante | Ouvrir le PTI suffixé de l'exécution; réviser l'objectif (motif); relire la version 1 à la chronologie | ✅ |
| OVH-4.3-1 | 4.3 | pilote | Questionnaire suffixé : code normalisé, doublon refusé à la saisie; 3 questions; validation croisée | ✅ |
| OVH-4.3-2 | 4.3 | intervenante | Remplir le formulaire : réponse obligatoire puis validation croisée refusées; fiche enregistrée | ✅ |
| OVH-4.4-1 | 4.4 | intervenante | Nom prérempli depuis la fiche, provenance indiquée; saisie abandonnée | ✅ |
| OVH-4.5-1 | 4.5 | intervenante | Brouillon de note : enregistré au fil, retrouvé après rechargement dans « Mes brouillons », repris puis supprimé | ✅ |
| OVH-4.6-1 | 4.6 | intervenante | Note de la veille (consignée par l'API, comme la tournée) signalée tardive; addenda, l'original reste lisible | ✅ |
| OVH-4.7-1 | 4.7 | intervenante | Rectifier une note : motif, auteure et date affichés; l'originale reste au dossier | ✅ |
| OVH-4.8-1 | 4.8 | intervenante | Signer la version du plan (identité confirmée au besoin); empreinte, sceau et contenu intact vérifiés | ✅ |
| OVH-4.8-2 | 4.8 | administration, intervenante, pilote | Circuit : cosignature des PTI exigée; plan révisé et signé; le pilote cosigne depuis sa file; règle rétablie | ✅ |
| OVH-4.9-1 | 4.9 | pilote, intervenante | Plan de soins ciblé sur la visite à domicile : absent en téléconsultation, présent à domicile, raison affichée; ciblage rétabli | ✅ |
| OVH-4.10-1 | 4.10 | pilote | Essai en bac à sable (incohérence signalée par le serveur); versions 1 et 2 publiées | ✅ |
| OVH-4.11-1 | 4.11 | intervenante | Révision : élément ajouté, objectif cessé (motif); comparaison de la version 1 à la dernière | ✅ |

Ce qui reste sur la démonstration : les notes, les plans et les fiches remplies entrent au dossier de Boucher et n'en
sortent plus (un dossier clinique ne s'efface pas); un brouillon de questionnaire suffixé par exécution (aucun geste
ne supprime un brouillon). Ce qui est rétabli : brouillons de note et saisies en cours supprimés, versions du
questionnaire retirées (après le dernier cas), ciblage des types de plan et règle de signature des PTI remis à leur
état d'origine (une version de règle s'ajoute à l'historique).

## Section 5 — Planification et horaires

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-5.1-1 | 5.1 | intervenante | Mon horaire en calendrier; déclarer une absence, chevauchement refusé, annuler motivé | ✅ |
| OVH-5.1-2 | 5.1 | pilote | Disponibilités de l'équipe; horaires d'un intervenant | ✅ |
| OVH-5.2-1 | 5.2 | pilote | Planifier une intervention unique (durée hors fenêtre refusée); visible à l'agenda de l'équipe | ✅ |
| OVH-5.2-2 | 5.2 | pilote | Planifier une série hebdomadaire | ✅ |
| OVH-5.3-1 | 5.3 | pilote | Conflit d'horaire ou hors disponibilité : signalé, motif exigé | ✅ |
| OVH-5.4-1 | 5.4 | pilote | Changements de situation : file réelle (⛔ E-03 : aucun flux ADT branché) | ⛔ |
| OVH-5.5-1 | 5.5 | pilote | Remplacer l'intervenante assignée par une collègue, motif et acceptation des avertissements | ✅ |
| OVH-5.6-1 | 5.6 | pilote | Suivi des interventions : décompte par état, filtre | ✅ |
| OVH-5.7-1 | 5.7 | intervenante | Tâche ponctuelle : échéance exigée; créer; terminer; historique | ✅ |
| OVH-5.8-1 | 5.8 | intervenante | Agenda en calendrier : semaine, jour, ouvrir une visite | ✅ |
| OVH-5.8-2 | 5.8 | pilote | Déplacer une intervention du cas, puis l'annuler avec motif | ✅ |
| OVH-5.9-1 | 5.9 | pilote | Charge de travail : planifié contre réalisé; période inversée refusée | ✅ |
| OVH-5.10-1 | 5.10 | pilote | Charges de cas : lire, filtrer par programme et territoire | ✅ |
| OVH-5.11-1 | 5.11 | pilote | Suspendre les services d'un usager (motif), reprendre | ✅ |
| OVH-5.12-1 | 5.12 | pilote | Transfert en bloc : même intervenant refusé, aperçu sans rien transférer | ✅ |

Tout se joue dans une semaine propre à l'exécution, trois à trente-sept semaines devant (tirée du suffixe) : la
semaine en cours appartient aux personnes qui essaient la démonstration. Ce qui reste : les occurrences planifiées,
toutes annulées en fin de cas (motif « Nettoyage de la campagne de démonstration »), l'absence déclarée puis annulée,
la suspension des services de Boucher reprise, la tâche terminée — chaque geste reste à son historique. Le transfert
s'arrête à l'aperçu. 5.2-1 éprouve le refus d'une durée plus longue que la fenêtre horaire; celui d'un premier jour
passé (« Une intervention se planifie à compter d'aujourd'hui ») est vérifié à la section 7.

## Section 6 — Routes et mobilité

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-6.1-1 | 6.1 | pilote | Routes : optimiser la journée; non affectées nommées avec leur raison | ⛔ |
| OVH-6.1-2 | 6.1 | pilote | Sans cartographie : « planification des routes indisponible », la main reste ouverte (503) | ✅ |
| OVH-6.2-1 | 6.2 | pilote | Modifier l'ordre, verrouiller, relancer | ⛔ |
| OVH-6.3-1 | 6.3 | pilote | Carte : séquence, distances, temps; tableau des trajets | ⛔ |
| OVH-6.4-1 | 6.4 | intervenante | Mon agenda et Mon horaire : la journée transmise, consignes | ⛔ |
| OVH-6.5-1 | 6.5 | pilote | Réaffecter une route (motif exigé) | ⛔ |
| OVH-6.6-1 | 6.6 | pilote | Route exécutée contre planifiée, motifs d'écart | ⛔ |
| OVH-6.7-1 | 6.7 | pilote | Anomalies : interventions non assignées ou en chevauchement | ✅ |
| OVH-6.8-1 | M | intervenante | 📱 Hors ligne : bandeau, fiche lue sans réseau, note mise en file | 🔲 |
| OVH-6.9-1 | M | intervenante | 📱 Retour du réseau : la file part seule; « Mes saisies » | 🔲 |

La cartographie auto-hébergée (Nominatim, OSRM, VROOM : profil `cartographie`) n'est pas déployée sur l'hôte partagé
de la démonstration, faute de mémoire (décision du 2026-12-08) : 6.1-1 à 6.6-1 sont ⛔ sur OVH, et s'exécutent avec
`OVH_CARTOGRAPHIE=1` là où elle l'est; la pile réelle locale les éprouve (`e2e/pile-reelle/cartographie-sur-pile-reelle.spec.ts`).
6.4-1 en dépend aussi : l'avis d'affectation naît de l'application d'un plan de routes. 6.1-2 éprouve ce que la
démonstration montre à la place — le refus 503 « Planification des routes indisponible », qui laisse la planification
à la main ouverte (il répondait 500 avant). Les visites de la journée de l'exécution sont annulées en fin de section;
6.7-1 planifie une visite non assignée dans les sept jours, elle aussi annulée. 6.8-1 et 6.9-1 se jouent à la section M.

## Section 7 — Services rendus

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-7.1-1 | 7.1 | intervenante | Confirmer un service rendu : début, fin, durée, lieu, tâches | ✅ |
| OVH-7.2-1 | 7.2 | intervenante | États distingués : partiellement réalisé, non réalisé, refusé | ✅ |
| OVH-7.3-1 | 7.3 | intervenante | Service non réalisé sans justification : refusé | ✅ |
| OVH-7.4-1 | 7.4 | pilote | Rapprochement autorisé, planifié, rendu, facturé; écarts signalés | ✅ |
| OVH-7.5-1 | 7.5 | intervenante | Corriger un service rendu : journalisé, soumis à approbation | ✅ |
| OVH-7.6-1 | 7.6 | pilote | Mécanismes de confirmation par profil | ✅ |

Un service se confirme une fois rendu, et l'API ne planifie qu'à compter d'aujourd'hui : chaque cas reçoit sa visite
d'aujourd'hui, de 00:00 à 00:45, planifiée par l'API et assignée à Julie Tremblay (avant 00:50, la section se reporte).
La démonstration ne sème aucune tâche réalisée — ce sont celles de l'organisme : la section en ajoute une, suffixée, au
référentiel, puis la désactive. Les services confirmés restent à l'historique, comme il se doit. La section a révélé un
défaut, corrigé : l'heure de confirmation, de sceau et d'appel s'affichait en UTC (« le 2026-12-09 11:02 » pour 6 h 02).

## Section 8 — Partenaires

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-8.1-1 | 8.1 | pilote | Répertoire des partenaires : lire, filtrer, fiche (territoires, capacités, statut) | 🔲 |
| OVH-8.2-1 | 8.2 | milieu de vie | Portail du partenaire : demandes et renseignements du mandat seulement | 🔲 |
| OVH-8.3-1 | 8.3 | pilote | Types de prestataires et leurs règles | 🔲 |
| OVH-8.4-1 | 8.4 | intervenante | Orienter vers un partenaire; le partenaire accepte ou commente | 🔲 |
| OVH-8.5-1 | 8.5 | milieu de vie | Le partenaire confirme un service et signale un écart | 🔲 |
| OVH-8.6-1 | 8.6 | milieu de vie | Avis reçus : nouvelle demande, modification, échéance | 🔲 |

## Sections 9 à 12

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-9.1-1 | 9.1 | pilote | Factures des prestataires : concordance, écarts signalés | 🔲 |
| OVH-10.1-1 | 10.1 | intervenante | Messagerie sécurisée : écrire à un destinataire autorisé; destinataire hors équipe refusé | 🔲 |
| OVH-11.1-1 | 11.1 | pilote | Rapports : produire, exporter | 🔲 |
| OVH-11.2-1 | 11.2 | pilote | Filtrer, trier, enregistrer une vue, ouvrir le détail d'un indicateur | 🔲 |
| OVH-11.3-1 | 11.3 | pilote | Dictionnaire de données : lire, chercher | 🔲 |
| OVH-11.4-1 | 11.4 | administration | Dictionnaire des interventions : lire, ajouter une entrée suffixée, la retirer | 🔲 |
| OVH-12.1-1 | 12.1 | administration | Modules et professions activables par paramètre | 🔲 |
| OVH-12.2-1 | 12.2 | administration | Cycle de vie : nouvelle version publiée, l'historique garde l'ancienne | 🔲 |

## Section M — Application mobile sur l'API OVH

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-M-1 | 6.4 | intervenante | 📱 Connexion; « Ma tournée » du jour; fiche de l'usager (consigne, adresse, plan) | 🔲 |
| OVH-M-2 | 7.1 | intervenante | 📱 Confirmer un service rendu depuis la visite | 🔲 |
| OVH-M-3 | 4.5 | intervenante | 📱 Brouillon de note repris | 🔲 |

---

## Bilan

| Section | Cas | ✅ | 🔲 | ⛔ |
|---|---:|---:|---:|---:|
| 1 | 10 | 10 | 0 | 0 |
| 2 | 15 | 14 | 0 | 1 |
| 3 | 13 | 13 | 0 | 0 |
| 4 | 13 | 13 | 0 | 0 |
| 5 | 15 | 14 | 0 | 1 |
| 6 | 10 | 2 | 2 | 6 |
| 7 | 6 | 6 | 0 | 0 |
| 8 | 6 | 0 | 6 | 0 |
| 9 à 12 | 8 | 0 | 8 | 0 |
| M | 3 | 0 | 3 | 0 |
| **Total** | **99** | **72** | **19** | **8** |
