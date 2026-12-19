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
   `proche.demonstration`, `partenaire.demonstration` (prestataire partenaire). Mot de passe de démonstration publié; aucun secret dans le dépôt.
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
npm run e2e:ovh:sondes               # sondes hors film (e2e/ovh/sondes) : recouvrements, accès, agenda, cumuls
```

Les sondes ne font pas partie de la campagne (`testIgnore` du projet `ovh`, sauf `OVH_SONDES=1`); leurs relevés
vont dans `e2e/resultats/sondes/`, jamais versionné.

Sortie : `e2e/resultats/ovh/` (vidéos brutes, `resultats.json`), puis `src/assets/videos-ovh/` : MP4 narrés,
`montage.json` (ce que le montage a produit) et `manifeste.json`, la forme que lit la vitrine — les 70 critères, chaque
cas avec sa narration écrite à côté de la vidéo, les cas mobiles rangés sous leur critère (table de la section M).

Avant publication, l'élagage retire des vidéos de cas les passages à la fois **muets et vides** (page d'accueil
publique ou page blanche filmée pendant qu'un profil se connecte, souvent une quinzaine de secondes), refait les vidéos
des critères touchés, et donne à un critère sans cas filmé l'extrait des chapitres du film complet qui le démontrent
(5.4, changements de situation venant de l'hôpital simulé). Le film complet n'est pas touché : les instants de ses
chapitres, cités dans la grille de conformité, restent exacts.

```bash
npm run videos:elaguer -- --dossier <copie du dossier publié> --essai   # rapport seulement
npm run videos:elaguer -- --dossier <copie du dossier publié>
```

Publication sur la vitrine du serveur, depuis un poste et hors de toute campagne en cours :

```bash
deploiement/ovh/deposer-les-videos.sh deploy@<hôte> telesoin   # depuis telesoin/
```

Le dossier est déposé hors des livraisons (`~/telesoin/videos-des-exigences`), monté en lecture seule par
l'interface sous `assets/videos-des-exigences/` (`docker-compose.production.yml`).

## Légende

- **État** : ✅ fait (implémenté et réussi sur OVH) · 🔲 à faire · ⛔ dépendance externe (écran montré tel quel).
- **Données** : clé du cas dans `donnees/section-NN.json` (même identifiant), avec les saisies et la narration.

---

## Section 1 — Exigences générales

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-1.1-1 | 1.1 | intervenante | Se connecter; l'accueil, la navigation et les titres sont en français (`lang="fr"`) | ✅ |
| OVH-1.1-2 | 1.1 | intervenante | Ouvrir l'aide de l'écran courant : section du mode d'emploi en français | ✅ |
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
| OVH-2.1-2 | 2.1 | intervenante | La file compte et filtre chaque catégorie; la demande reçue s'y ajoute | ✅ |
| OVH-2.1-3 | 2.1 | usagère | Ouvrir la file sans droit : refus | ✅ |
| OVH-2.2-1 | 2.2 | intervenante | Prioriser exige un motif; assigner, puis réassigner à une collègue avec motif | ✅ |
| OVH-2.2-2 | 2.2 | intervenante | Prendre en charge; suspendre avec motif; reprendre | ✅ |
| OVH-2.2-3 | 2.2 | intervenante | Fermer sans motif (refus), avec motif; rouvrir; historique déployé | ✅ |
| OVH-2.2-4 | 2.2 | intervenante | Refuser une demande avec motif, puis la rouvrir | ✅ |
| OVH-2.3-1 | 2.3 | intervenante | Assignation, prise en charge et première intervention : chaque délai se calcule depuis la réception | ✅ |
| OVH-2.3-2 | 2.3 | pilote | Rapport des délais : produire, filtrer | ✅ |
| OVH-2.4-1 | 2.4 | intervenante | La demande s'oriente vers une autre équipe, se commente, et l'équipe destinataire l'accepte | ✅ |
| OVH-2.4-2 | 2.4 | intervenante | Retirer une orientation exige un motif; une nouvelle orientation est refusée, motif à l'appui | ✅ |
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
| OVH-3.3-1 | 3.3 | intervenante | La recherche détaillée trouve par nom, prénom, NAM, date de naissance, et dit quand rien ne répond | ✅ |
| OVH-3.4-1 | 3.4 | intervenante | Historique de la fiche : auteur, date, heure de la modification du cas | ✅ |
| OVH-3.5-1 | 3.5 | intervenante | Consignes de sécurité : bandeau à la fiche, au dossier et à l'agenda | ✅ |
| OVH-3.6-1 | 3.6 | intervenante | La chronologie du dossier se filtre par texte, période, service et auteur, et se déplie | ✅ |
| OVH-3.7-1 | 3.7 | intervenante | Joindre un PDF, le télécharger; format refusé | ✅ |
| OVH-3.8-1 | 3.8 | pilote | Exporter le dossier (archive, FHIR R4) et lire son empreinte | ✅ |

## Section 4 — Documentation clinique

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-4.1-1 | 4.1 | intervenante | Note d'évolution : types limités au champ d'exercice; nature, service, durée; inscrite, elle ne se modifie plus | ✅ |
| OVH-4.2-1 | 4.2 | intervenante | Un plan s'ouvre et se révise : objectif, échéance et résultat attendu; chaque version garde sa date, son auteure et son motif | ✅ |
| OVH-4.3-1 | 4.3 | pilote | Questionnaire suffixé : code normalisé, doublon refusé à la saisie; 3 questions; validation croisée | ✅ |
| OVH-4.3-2 | 4.3 | intervenante | Remplir le formulaire : réponse obligatoire puis validation croisée refusées; fiche enregistrée | ✅ |
| OVH-4.4-1 | 4.4 | intervenante | Nom prérempli depuis la fiche, provenance indiquée; saisie abandonnée | ✅ |
| OVH-4.5-1 | 4.5 | intervenante | Brouillon de note : enregistré au fil, retrouvé après rechargement dans « Mes brouillons », repris puis supprimé | ✅ |
| OVH-4.6-1 | 4.6 | intervenante | Note de la veille (consignée par l'API, comme la tournée) signalée tardive; addenda, l'original reste lisible | ✅ |
| OVH-4.7-1 | 4.7 | intervenante | Rectifier une note : motif, auteure et date affichés; l'originale reste au dossier | ✅ |
| OVH-4.8-1 | 4.8 | intervenante | Signer la version du plan (identité confirmée au besoin); empreinte, sceau et contenu intact vérifiés | ✅ |
| OVH-4.8-2 | 4.8 | administration, intervenante, pilote | Circuit : cosignature des PTI exigée; plan révisé et signé; le pilote cosigne depuis sa file; règle rétablie | ✅ |
| OVH-4.9-1 | 4.9 | pilote, intervenante | Plan de soins ciblé sur la visite à domicile : absent en téléconsultation, présent à domicile, raison affichée; ciblage rétabli | ✅ |
| OVH-4.10-1 | 4.10 | pilote | Un questionnaire s'essaie en bac à sable, se publie, reçoit une nouvelle version, puis la première est retirée | ✅ |
| OVH-4.11-1 | 4.11 | intervenante | Révision : élément ajouté, objectif cessé (motif); comparaison de la version 1 à la dernière | ✅ |

Ce qui reste sur la démonstration : les notes, les plans et les fiches remplies entrent au dossier de Boucher et n'en
sortent plus (un dossier clinique ne s'efface pas); le questionnaire suffixé de chaque exécution qui a publié (ses
versions sont retirées, mais des fiches remplies les référencent). Les brouillons jamais publiés qu'une exécution
interrompue a laissés s'abandonnent au début de 4.3-1 (US-608). Ce qui est rétabli : brouillons de note et saisies en cours supprimés, versions du
questionnaire retirées (après le dernier cas), ciblage des types de plan et règle de signature des PTI remis à leur
état d'origine (une version de règle s'ajoute à l'historique).

Le parcours a relevé deux écrans qui montraient des clés au lieu de mots, corrigés : la règle d'applicabilité
(formulaires et types de plan) offrait les rôles par leur code (« ROLE_TS_INTERVENANT »), et le concepteur de
questionnaire, les référentiels par leur clé (« type-d-intervention »). Les rôles portent désormais le libellé que
l'établissement leur donne, les référentiels leur nom (« Types d'intervention »). Rejoué après livraison, 4.9-1
montrait encore les codes : les libellés étaient rangés sous le code court du rôle (« INTERVENANT ») et non sous le
rôle codé que la règle nomme. La clé est désormais le rôle codé repris, et l'essai sur PostgreSQL passe par le vrai
câblage — l'essai unitaire, qui fournissait ses propres libellés, ne pouvait pas le voir.

La campagne complète a révélé un troisième défaut, corrigé : un addenda (ou une rectification) porté à une note
d'un lot suivant ramenait la liste à son premier lot de 25 — la note qu'on venait de compléter disparaissait derrière
« Charger les suivants ». Le dossier relit désormais toutes les pages déjà chargées (4.6-1 charge les lots jusqu'à
la note, datée de la veille, que les notes du jour repoussent). Depuis ADR-0205, les notes se paginent par dix :
le dossier relit la page montrée, et 4.6-1 avance de page en page jusqu'à la note.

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

5.6 a relevé une ambiguïté, corrigée : filtré par état, le suivi annonçait encore « 12 intervention(s) » — le total de
tous les états, comme le décompte — au-dessus d'une liste qui en montrait trois. Le paragraphe dit désormais « dont 3 à
l'état « Réalisée », affichée(s) ci-dessous ».

## Section 6 — Routes et mobilité

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-6.1-1 | 6.1 | pilote | Routes : optimiser la journée; non affectées nommées avec leur raison | ✅ |
| OVH-6.1-2 | 6.1 | pilote | Sans cartographie : « planification des routes indisponible », la main reste ouverte (503) | ✅ (palier éteint, `OVH_CARTOGRAPHIE=0`) |
| OVH-6.2-1 | 6.2 | pilote | Modifier l'ordre, verrouiller, relancer | ✅ |
| OVH-6.3-1 | 6.3 | pilote | Carte : séquence, distances, temps; tableau des trajets | ✅ |
| OVH-6.4-1 | 6.4 | intervenante | Mon agenda et Mon horaire : la journée transmise, consignes | ✅ |
| OVH-6.5-1 | 6.5 | pilote | Réaffecter une route (motif exigé) | ✅ |
| OVH-6.5-2 | 6.5 | intervenante | La cloche : pastille, ouvrir l'avis « Votre tournée a changé » vers l'agenda, puis le masquer (ADR-0268) | ✅ |
| OVH-6.6-1 | 6.6 | pilote | Route exécutée contre planifiée, motifs d'écart | ✅ |
| OVH-6.7-1 | 6.7 | pilote | Anomalies : interventions non assignées ou en chevauchement | ✅ |
| OVH-6.8-1 | M | intervenante | 📱 Hors ligne : bandeau, fiche lue sans réseau, confirmation mise en file | ✅ |
| OVH-6.9-1 | M | intervenante | 📱 Retour du réseau : la file part seule; « Mes saisies » | ✅ |

La cartographie de démonstration (OpenStreetMap : Nominatim, OSRM, VROOM et fond de carte PMTiles, extrait de Rimouski)
est déployée sur l'hôte depuis le 2026-12-10 (US-612, ADR-0212) : 6.1-1 à 6.6-1 s'y exécutent par défaut, exécution
C612H : 7 cas réussis. `OVH_CARTOGRAPHIE=0` les écarte sur un palier où elle est éteinte; 6.1-2 éprouve alors le refus
503 « Planification des routes indisponible », qui laisse la planification à la main ouverte. Points d'attention :

- **Jour de l'exécution** : l'empreinte du suffixe choisit un rang parmi 2 000 jours ouvrables; deux suffixes
  voisins ne tombent plus sur le même jour (C612F et C612G se retrouvaient sur le même lundi, et le second héritait du
  plan déjà appliqué du premier).
- **Versions du plan** : comparées à la version lue (une reprise rejoue tout le bloc en série), jamais à un numéro fixe.
- **Carte** : avec le fond de carte, c'est la carte MapLibre (région manipulable au clavier), et non le schéma SVG.
- **Retour au point de départ** : ligne propre de chaque séquence, écartée du compte des visites et vérifiée à part.
- **6.5-1** : les contrôles d'assignation lèvent des avertissements selon ce que l'équipe porte déjà; le pilote les
  accepte d'avance, motif à l'appui.
- **6.2-1** verrouille une visite chez Julie Tremblay : l'optimiseur pouvait tout confier à une seule route, et 6.4-1
  (l'avis d'affectation de l'intervenante) n'avait alors rien à montrer.

Les visites de la journée de l'exécution sont annulées en fin de section; 6.7-1 planifie une visite non assignée dans
les sept jours, elle aussi annulée. 6.8-1 et 6.9-1 se jouent à la section M.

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
| OVH-8.1-1 | 8.1 | pilote | Répertoire : inscrire un partenaire, fiche (territoires, services, statut), entente | ✅ |
| OVH-8.2-1 | 8.2 | partenaire | Portail du partenaire : la demande et le mandat seulement; aucun dossier ni liste d'usagers | ✅ |
| OVH-8.3-1 | 8.3 | administration | Types de prestataires et leurs règles : régler ce que le portail ouvre | ✅ |
| OVH-8.4-1 | 8.4 | intervenante | Orienter une demande vers un partenaire; lui seul en décide | ✅ |
| OVH-8.5-1 | 8.5 | partenaire | Le partenaire déclare un service rendu et signale un écart | ✅ |
| OVH-8.6-1 | 8.6 | partenaire | Avis reçus au portail : la nouvelle demande d'abord | ✅ |

La démonstration n'avait aucun compte de partenaire : le portail était inatteignable. La migration 246 ajoute
`partenaire.demonstration` (rôle partenaire, contexte `demo`); la section l'attache au partenaire qu'elle inscrit,
puis l'en détache, met fin aux mandats et suspend le partenaire en fin de section. Les règles du type sont publiées
dans un sens puis dans l'autre, la publication d'une règle identique étant refusée. La section a révélé un défaut,
corrigé : un partenaire sans capacité déclarée affichait « sur une capacité de » suivi de rien.

## Sections 9 à 12

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-9.1-1 | 9.1 | pilote | Factures des prestataires : tarif, rapprochement, écart signalé, contestation motivée | ✅ |
| OVH-10.1-1 | 10.1 | intervenante | Messagerie sécurisée : écrire à un collègue; l'usagère n'est ni proposée ni admise | ✅ |
| OVH-10.1-2 | 10.1 | intervenante | Messagerie avec l'usager : le dernier auteur et chaque auteur du fil se lisent par leur nom | ✅ |
| OVH-11.1-1 | 11.1 | pilote | Rapports : produire, exporter | ✅ |
| OVH-11.2-1 | 11.2 | pilote | Trier, filtrer, enregistrer une vue, ouvrir le détail d'une ligne | ✅ |
| OVH-11.3-1 | 11.3 | pilote | Dictionnaire de données : lire, chercher, télécharger | ✅ |
| OVH-11.4-1 | 11.4 | administration | Dictionnaire des interventions : définir, ajouter une correspondance, la fermer | ✅ |
| OVH-12.1-1 | 12.1 | exploitation, administration | Catalogue des modules; une profession ajoutée puis désactivée; paramètres lisibles | ✅ |
| OVH-12.2-1 | 12.2 | administration | Cycle de vie : nouvelle version publiée, l'ancienne à l'historique | ✅ |

Le cas 9.1 vit dans `section-08.spec.ts` : la facture porte sur l'entente du partenaire que la section 8 inscrit.
Les sections 10 à 12 (`section-10-12.spec.ts`) retirent ce qu'elles ajoutent : la vue est supprimée, la
correspondance fermée, la profession désactivée (l'écran Référentiels masque sur demande les désactivées qui
s'accumulent, US-608), le cycle de vie republié avec son libellé d'origine (il gagne deux
versions par exécution, l'historique les garde). Une correspondance ne se ferme pas le jour où elle commence (le
serveur refuse une période vide) : le cas la fait partir d'hier, sur une entrée où rien ne la chevauche. Saisie
par erreur, une correspondance qui n'a pas encore valu se retire le jour même depuis US-608 (ADR-0211).

Ces sections ont révélé cinq défauts, corrigés :

- **10.1** — l'annuaire des échanges proposait comme « collègues » tous les comptes actifs de l'établissement, l'usagère
  et son proche compris, et un fil à deux avec l'usagère s'ouvrait. Il ne propose plus que les comptes qui détiennent
  la permission d'échanger (`communication.echanges.participer`), résolue comme à la connexion.
- **10.1** — la messagerie avec l'usager nommait ses auteurs par leur identifiant : celui du dossier (« 11111111-… »)
  pour l'usagère, celui de connexion (« inf.tremblay ») pour l'équipe, dans la liste des fils comme dans le fil. L'API
  rend désormais le nom de chaque auteur (`nomAuteur`, `nomDernierAuteur`) : celui de son profil, sinon de son compte,
  sinon de la fiche de l'usager.
- **11.4** — l'écran offrait « Fermer » sur une correspondance ouverte le jour même, geste que le serveur refuse;
  il ne l'offre plus qu'à partir du lendemain.
- Le simulateur des scénarios acceptait cette fermeture : il suit désormais la règle du serveur.
- **12.1** — l'écran Paramètres montrait les clés techniques (« conservation », « archivageDureeMois »), des codes
  (« NON_DECLARE », « false ») et des bornes vides (« De à . »). Chaque module et chaque paramètre y porte son
  libellé (`module.<clé>.libelle`, `parametre.<clé>.libelle`, exigé par un essai pour tout paramètre déclaré); un
  oui-non et un choix se saisissent dans une liste, en mots.

## Section M — Application mobile sur l'API OVH

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-M-1 | 6.4 | intervenante | 📱 Connexion; « Ma tournée » du jour; fiche de l'usager (consigne, adresse, plan) | ✅ |
| OVH-M-2 | 7.1 | intervenante | 📱 Confirmer un service rendu depuis la visite | ✅ |
| OVH-M-3 | 4.5 | intervenante | 📱 Brouillon de note repris | ✅ |

L'application mobile (`section-m.spec.ts`) est son export web d'Expo, servi en local (`localhost:4321`) et rendu au
gabarit 360 × 800, tactile. Chaque appel `/api/**` est relayé par l'exécuteur vers la démonstration
(`librairie/mobile-ovh.ts`, `route.fetch`) : requête, corps et en-têtes de l'application, réponse du serveur; le témoin
de session reste au contexte. Hors ligne, le relais refuse la requête comme un téléphone sans réseau (ADR-0202). La
section planifie ses deux visites par l'API du pilote, à une demi-heure tirée du suffixe de l'exécution (entre 1 h et
7 h 30), et les annule à la fin; elle se saute si l'heure n'est pas encore passée. Le service rendu se vérifie au
serveur : la dernière version de l'occurrence porte la nature `REALISE` (6.9-1, M-2), et rien n'y est tant que le
réseau manque (6.8-1). La session est réutilisée d'un cas à l'autre : le frein des tentatives (10 par identifiant par
15 min) n'est pas consommé par les essais.

`OVH_MOBILE_SANS_EXPORT=1` saute l'export quand `dist-web` est à jour.

Cette section a révélé un défaut, corrigé :

- **M** — un refus 429 (trop de tentatives) s'annonçait « identifiant ou mot de passe incorrect », ce qui pousse à
  réessayer et prolonge le blocage. L'application rend le motif du serveur (« Trop de tentatives… »), et dit d'un 5xx
  que le serveur ne répond pas (`src/local/refus-de-connexion.ts`).

---

## Section A — Accès par profil

Un compte de démonstration par profil (`donnees/comptes-ovh.json`). Pour chacun, le serveur ouvre **exactement** les
écrans attendus (`donnees/acces-par-profil.json` : un écran de plus ou de moins fait échouer le cas — refus par
défaut, Devis 5.3); un écran témoin s'ouvre; l'écran d'un autre profil, tapé à la main, est refusé avec sa raison
(« Écran non accessible »); et l'API refuse d'elle-même (401, 403 ou 404) des lectures qui ne lui appartiennent pas.
Aucun cas n'écrit. L'usager, le proche, le milieu de vie et le partenaire ne voient que leur propre espace.

| Cas | Critère | Compte | Parcours sur OVH | État |
|---|---|---|---|---|
| OVH-A-1 | 5.3 | intervenante | 27 écrans ouverts, exactement; « /taches » s'ouvre; « /administration » refusé à l'adresse tapée; GET /api/administration/comptes, GET /api/exploitation/etablissements, GET /api/etablissement/modules (ADR-0204) refusés par le serveur | ✅ |
| OVH-A-2 | 5.3 | pilote | 50 écrans ouverts, exactement; « /rapports » s'ouvre; « /exploitation » refusé à l'adresse tapée; GET /api/administration/roles, GET /api/exploitation/incidents refusés par le serveur | ✅ |
| OVH-A-3 | 5.3 | inscription | 16 écrans ouverts, exactement; « /registre-usagers » s'ouvre; « /rapports » refusé à l'adresse tapée; GET /api/exploitation/billetterie, GET /api/administration/parametres refusés par le serveur | ✅ |
| OVH-A-4 | 5.3 | administration | 27 écrans ouverts, exactement (dont « /super-administration », ADR-0204); « /roles » s'ouvre; « /taches » refusé à l'adresse tapée; GET /api/taches, GET /api/exploitation/etablissements refusés par le serveur | ✅ |
| OVH-A-5 | 5.3 | magasinier | 6 écrans ouverts, exactement; « /parc » s'ouvre; « /registre-usagers » refusé à l'adresse tapée; GET /api/tableau-bord/cohorte, GET /api/administration/comptes refusés par le serveur | ✅ |
| OVH-A-6 | 5.3 | exploitation | 16 écrans ouverts, exactement; « /exploitation/billetterie » s'ouvre; « /taches » refusé à l'adresse tapée; GET /api/taches, GET /api/tableau-bord/cohorte refusés par le serveur | ✅ |
| OVH-A-7 | 5.3 | milieuDeVie | 3 écrans ouverts, exactement; « /mes-acces » s'ouvre; « /cohorte » refusé à l'adresse tapée; GET /api/taches, GET /api/tableau-bord/cohorte refusés par le serveur | ✅ |
| OVH-A-8 | 5.3 | usagere | 3 écrans ouverts, exactement; « /mon-suivi » s'ouvre; « /taches » refusé à l'adresse tapée; GET /api/taches, GET /api/tableau-bord/cohorte, GET /api/administration/comptes refusés par le serveur | ✅ |
| OVH-A-9 | 5.3 | proche | 3 écrans ouverts, exactement; « /mes-acces » s'ouvre; « /registre-usagers » refusé à l'adresse tapée; GET /api/taches, GET /api/tableau-bord/cohorte refusés par le serveur | ✅ |
| OVH-A-10 | 5.3 | partenaire | 2 écrans ouverts, exactement; « /portail-partenaire » s'ouvre; « /taches » refusé à l'adresse tapée; GET /api/taches, GET /api/tableau-bord/cohorte refusés par le serveur | ✅ |

## Campagne complète

Jouée d'un trait (plus d'une demi-heure, toutes sections), la campagne a révélé ce que chaque section jouée seule
ne montrait pas — des défauts des essais, non de l'application :

- **Fenêtre de réauthentification** : une action sensible (export, écriture d'administration, publication d'une
  règle) exige une preuve d'identité de moins de 15 minutes; le serveur répond 403 `reauthentification-exigee`
  au-delà. La session reprise d'un cas à l'autre vieillissait au fil de la campagne : elle est refaite après
  12 minutes (`librairie/ovh.ts`).
- **Confirmation d'identité tardive** : la boîte ne s'ouvre qu'au refus du serveur, parfois plusieurs secondes
  après le clic; l'essai attend la boîte ou une écriture acceptée, la première des deux.
- **Courses avec le premier chargement** : un filtre saisi avant que la page ait posé ses valeurs par défaut
  (7.4-1), ou un décompte lu avant le rechargement de l'équipe (5.6-1); l'essai attend désormais la réponse.
- **Libellés trop larges** : `getByLabel('Fin')` trouvait aussi une tâche suffixée « FIN… »; les champs se
  cherchent par leur libellé exact. Le paramètre de 1.2-4 se nomme par son libellé depuis la correction de 12.1.
- **Retrait des rangées de la fiche** (3.2-2, 3.2-3) : les valeurs se lisent d'un coup et le retrait se rejoue
  jusqu'à ce que la fiche ne montre plus la rangée.

- **Tableau paginé** (7.4-1) : les campagnes précédentes du même jour repoussaient les lignes de l'exécution
  au-delà de la première page des écarts (ADR-0198); l'essai parcourt les pages, et attend la relecture avant de
  saisir une nouvelle période.

Exécution finale : ZQ7 (toutes sections), section 7 rejouée en QV4; 93 cas réussis, 6 exclus (6.1 à 6.6);
`npm run videos:ovh` en a monté le film complet (34 min 32 s). OVH-2.6-1 se joue, mais reste ⛔ : il montre le
suivi des flux sans destinataire I-CLSC réel (E-02).

- **Pagination serveur** (ADR-0205; 2.1-2, 2.5-2, 4.5-1, 4.6-1) : la file des demandes, la liste d'attente et
  les notes viennent page par page du serveur. `trouverDansLesPages` (`librairie/ovh.ts`) attend le réseau, puis
  avance en attendant que le décompte « Lignes x à y » change — sans cette attente, la boucle dépassait la note
  cherchée. La liste d'attente se rouvre après un changement de priorité, qui peut changer l'inscription de page;
  l'état du brouillon se distingue du décompte, qui est lui aussi un `p.etat` à rôle `status`.
- **Nom d'une personne-ressource** (3.2-2) : devenu un champ à suggestions (`combobox`), il se cherche par son
  libellé.

Exécution US-611 (2026-12-10, révision `ad069a51` déployée) : F611A (toutes sections, 49 min), puis les cinq cas
corrigés rejoués en F611B et F611E; **98 cas filmés réussis**, plus les 10 cas d'accès (section A, hors film);
OVH-6.1-2 non joué (palier de cartographie allumé : il se joue avec `OVH_CARTOGRAPHIE=0`). `npm run videos:ovh`
en a monté le film complet (34 min 13 s, 98 cas, 70 critères, narration en français).

Exécution du film synchronisé (2026-12-11, révision `c48108a1` déployée) : chaque phrase se dit avant le geste
qu'elle annonce, à vitesse réelle, et chaque fonctionnalité se joue en entier (création, modification,
assignation par recherche d'un collègue, retrait, listes). N613E (toutes sections, 2 h environ), puis OVH-1.1-1
(premier cas, connexion lente) rejoué en N613F et OVH-3.6-1 corrigé en N613I; **98 cas filmés réussis**, plus
les 10 cas d'accès; OVH-6.1-2 non joué (cartographie allumée). `npm run videos:ovh` en a monté le film complet :
**1 h 29 min 24 s**, au-delà du minimum de 50 minutes.

- **Tâche terminée hors de la première page** (5.7-1) : la file se trie par échéance croissante, dix lignes par
  page; la tâche du jour se cherche sous « Faites », en feuilletant.
- **Chronologie vide sur la période** (3.6-1) : le texte et la journée réunis ne retenaient rien; l'élément se
  déplie après le filtre de texte, et la période vide est une réponse lisible. Le filtre de service se cherche
  par son rôle (`combobox`), son libellé n'étant pas relié par `for`.

Un cas ne se rejoue jamais sous le suffixe d'une exécution déjà faite : ce qu'elle a créé (plan, signatures) le
ferait échouer.

## Bilan

| Section | Cas | ✅ | 🔲 | ⛔ |
|---|---:|---:|---:|---:|
| 1 | 10 | 10 | 0 | 0 |
| 2 | 15 | 14 | 0 | 1 |
| 3 | 13 | 13 | 0 | 0 |
| 4 | 13 | 13 | 0 | 0 |
| 5 | 15 | 14 | 0 | 1 |
| 6 | 10 | 10 | 0 | 0 |
| 7 | 6 | 6 | 0 | 0 |
| 8 | 6 | 6 | 0 | 0 |
| 9 à 12 | 9 | 9 | 0 | 0 |
| M | 3 | 3 | 0 | 0 |
| A | 10 | 10 | 0 | 0 |
| **Total** | **110** | **108** | **0** | **2** |
