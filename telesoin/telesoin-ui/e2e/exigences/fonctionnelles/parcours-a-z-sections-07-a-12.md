# Parcours de A à Z — Devis, sections 7 à 12

- **Objet** : pour chaque critère 7.1 à 12.2 de la « Conformité fonctionnelle » du Devis
  (`docs/XX977349-261102/Devis, conformité et bordereau de prix.md`), l'inventaire des **actions visibles** que la
  solution offre réellement — ajouter, modifier, lister, filtrer ou chercher, trier, enregistrer une vue, exporter,
  gérer (approuver, refuser, corriger, confirmer, notifier…), chemins d'erreur et refus de permission —, avec pour
  chacune : la surface, le compte, le résultat attendu et sa **couverture** — déjà éprouvée (essai cité) ou
  **NOUVELLE**.
- **Plan écrit avant le code** : inventaire tiré de `src/app/app.routes.ts`, des composants et de leurs libellés
  `libelles-*.ts` (services rendus, partenaires, facturation, échanges, messagerie, rapports, extraction, tableaux de
  bord, dictionnaires, organisation, rôles, cycles de vie), des écrans de `telesoin-mobile/src/ecrans` (« Ma tournée »,
  « Confirmer avec preuve », « Messages »), puis confronté aux essais existants.
- **Nouveaux cas** : identifiants `AZ-<critère>-<n>`; données `../donnees/parcours-a-z-sections-07-a-12.json` (une
  entrée par cas, mêmes identifiants, étapes déclarées); essais `parcours-a-z-07-a-12.spec.ts` (projet Playwright
  `exigences`, API simulée — `simulerLApi`, les simulations nommées de `fonctionnelles-07-a-12-simulees.ts` et celles
  de `../../librairie/parcours-a-z-07-a-12-simules.ts`), et, pour les cas 📱,
  `e2e/mobile-natif/parcours-a-z-mobile-07-a-12.spec.ts` (`playwright.mobile.config.ts`, rendu web d'Expo).
- **Règle commune** : chaque état atteint passe axe-core (WCAG 2.2 AA / SGQRI 008 3.0, zéro violation) et les
  contrôles de mise en page aux quatre largeurs (390, 768, 1280, 1680 px) : aucun débordement, aucun recouvrement,
  cibles ≥ 24 px sur les écrans du personnel et des partenaires, ≥ 44 px sur le mobile.
- **Légende de couverture** : `EF-x.y-n` = `cas-sections-07-a-12.md`; `sc:<fichier>` =
  `e2e/scenarios/<fichier>.spec.ts`; `ex:<fichier>` = `e2e/exigences/<fichier>.spec.ts`; `mob:<fichier>` =
  `e2e/mobile-natif/<fichier>.spec.ts`; **NOUVEAU** = cas `AZ-…` ajouté par ce plan; **NA** = non applicable, motif
  donné (externe ou absent : voir « Écarts »).

Comptes fictifs (`e2e/donnees/comptes.json`) : `intervenant` (inf.tremblay), `pilote` (pilote.clinique),
`administration` (admin.capitale), `exploitation`, `partenaire` (eesad.julie, EÉSAD de la Côte), `usager`,
`magasinier`. Mobile : `inf.roy` (intervenante, « Ma tournée »), `louise.tremblay` (usagère, « Messages »).
Occurrences de l'agenda simulé : `{visite}` = `e3100000-0000-4000-8000-000000000001` (24 nov., Boucher, Sophie,
assignée, autorisée, à confirmer).

---

## Section 7 — Services rendus

### 7.1 — Confirmer début, fin, durée, lieu, service et tâches réalisées

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Ouvrir l'occurrence depuis l'agenda; lire le prévu (durée, lieu, service, intervenants) | web `/agenda/occurrences/{visite}/service-rendu` | intervenant | « Ce qui était prévu » | EF-7.1-1; sc:services-rendus |
| Confirmer « Réalisé » : début, fin, tâches cochées, lieu repris du planifié | web | intervenant | « Version 1 — Réalisé », période, lieu, tâches | EF-7.1-1 |
| **Confirmer avec une durée effective plus courte que la période et un autre lieu** | web | intervenant | « · 40 min · <autre lieu> »; la durée et le lieu saisis partent au serveur | **NOUVEAU AZ-7.1-1** |
| Confirmer sans début ni fin | web | intervenant | **Refus** « … quand il a commencé et quand il a fini. » | EF-7.1-2 |
| Confirmer un autre service que le planifié | web | intervenant | Écart « Service rendu différent… » | EF-7.1-3 |
| Relier l'appel vidéo ou la consultation du jour à l'occurrence | web | intervenant | « Appel relié », « Consultation reliée » | sc:services-rendus |
| **Confirmer sur l'appareil : fin avant le début refusée, puis période juste, mise en file, envoyée au retour du réseau** | 📱 « Ma tournée » | intervenant (inf.roy) | **Refus** « Indiquez le début et la fin… »; « Confirmation — En attente d'envoi »; puis « Confirmation — Envoyée » | **NOUVEAU AZ-7.1-2** 📱 |
| Ouvrir l'écran sans droit | web | usager | **Refus** « Écran non accessible » | EF-7.1-4 |
| Saisie hors ligne du constat (file de l'appareil) | 📱 | intervenant | Voir 6.8 | mob:exigences-fonctionnelles-mobiles (EF-6.9-4) |

### 7.2 — Distinguer réalisé, partiellement réalisé, non réalisé, refusé, annulé, reporté, remplacé

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Lire les sept natures offertes, dans l'ordre | web | intervenant | Réalisé … Remplacé | EF-7.2-1 |
| Choisir « Partiellement réalisé », « Remplacé » : champs exigés selon la nature | web | intervenant | Période + motif; motif seul | EF-7.2-2 |
| Confirmer « Reporté » avec motif | web | intervenant | « Version 1 — Reporté » | EF-7.2-3 |
| **Sur l'appareil, « Partiellement réalisé » exige la période et le motif; la saisie complète part** | 📱 « Ma tournée » | intervenant (inf.roy) | **Refus** « Choisissez le motif… »; puis en file, envoyée | **NOUVEAU AZ-7.2-1** 📱 |
| Sur l'appareil, « Non réalisé » : motif et précision exigés | 📱 | intervenant | Refus sur l'appareil | AZ-6.8-1 (branche `e2e-az-1-6`) |

### 7.3 — Justification requise selon des règles configurables

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| « Non réalisé » sans motif | web | intervenant | **Refus** « … le motif qui le justifie. » | EF-7.3-1 |
| Motif « Autre motif » sans, puis avec précision | web | intervenant | **Refus**, puis Version 1 | EF-7.3-2 |
| La règle suit le paramètre de l'établissement (motif facultatif pour « Reporté ») | web | intervenant | « Motif (facultatif) » / « (exigé) » | EF-7.3-3 |
| « Réalisé » ne demande aucun motif | web | intervenant | Aucun champ de motif | EF-7.3-4 |
| Régler la justification par nature (paramètre du module) | web `/parametres` | administration | Voir 1.2 | EF-1.2-3 (campagne 1-4) |

### 7.4 — Comparer autorisé, planifié, rendu et facturé; signaler les écarts

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Lire la file des écarts (autorisé, planifié, rendu, facturé) | web `/services-rendus` | pilote | Écarts nommés, facturé sans occurrence | EF-7.4-1; sc:services-rendus-et-conciliation (CE-577-01 à 04) |
| Filtrer la file par période et par équipe | web | pilote | File relue | sc:services-rendus (« la filtre ») |
| Période inversée ou trop longue | web | pilote | **Refus** « … 31 jours au plus. » | EF-7.4-2 |
| Ouvrir une occurrence de la file (panneau, focus rendu) | web | pilote | Panneau au clavier | sc:services-rendus-et-conciliation (CE-577-05) |
| Lire les écarts d'une occurrence avant et après confirmation | web | intervenant | « Aucun écart… », puis l'écart | EF-7.4-3 |
| Heures autorisées en allocation directe : lire, inscrire, refus d'une saisie vide | web fiche | intervenant | Voir EF-7.4-4 | EF-7.4-4 |
| Suivre les interventions par état et par intervenant | web `/services-rendus/suivi-des-interventions` | pilote | Filtres appliqués | sc:suivi-des-interventions |

### 7.5 — Correction journalisée et soumise à approbation

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Proposer une correction sans, puis avec motif | web | intervenant | **Refus**, puis Version 2 en attente | EF-7.5-1 |
| Refuser une correction sans, puis avec motif | web | pilote | **Refus**, puis « Correction refusée » | EF-7.5-2; sc:services-rendus-et-conciliation (CE-577-06 à 08) |
| Approuver depuis la vue « Corrections à approuver » | web `/services-rendus/corrections` | pilote | Version 2 en vigueur, version 1 conservée | EF-7.5-3 |
| L'auteure n'approuve pas sa propre correction | web | intervenant | Pas de « Approuver la correction » | EF-7.5-1 |
| Lire les avis « Correction de service rendu à approuver » | web `/messages` | pilote | Avis réunis | sc:messages-et-notifications (CE-580-03 à 05) |

### 7.6 — Plusieurs mécanismes de confirmation selon les profils

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Mécanismes offerts à l'intervenant assigné; aucun s'il n'est pas assigné | web | intervenant | Un seul; **refus** sinon | EF-7.6-1, EF-7.6-4 |
| Saisie administrative a posteriori, provenance exigée | web | pilote | **Refus**, puis version citée | EF-7.6-2 |
| Confirmation par le partenaire depuis le portail | web | partenaire | Seul ce mécanisme | EF-7.6-3 |
| Appel de confirmation, signature tapée, position refusée | web | pilote, intervenant | Refus puis preuve à la version | EF-7.6-5 à 7 |
| Signature tracée, nom tapé, position sur l'appareil; refus du serveur; double touche | 📱 « Confirmer avec preuve » | intervenant | CP-01 à CP-28 | mob:confirmer-avec-preuve |
| Essai sur un appareil réel | — | — | NA (appareil réel) | Écart externe |

## Section 8 — Partenaires

### 8.1 — Répertoire : coordonnées, territoires, services, capacités, responsables, statuts

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Lire le répertoire; ouvrir une fiche | web `/partenaires` | pilote | Territoire, capacité, responsable, entente | EF-8.1-1; sc:partenaires |
| Inscrire un partenaire; fiche incomplète refusée | web | pilote | **Refus** « … type-de-partenaire … »; puis inscrit | EF-8.1-2; sc:partenaires |
| Suspendre sans, puis avec motif | web | pilote | **Refus**; « Version 2 » | EF-8.1-3; sc:partenaires |
| **Modifier les coordonnées (capacité, courriel du responsable) : nouvelle version, l'ancienne gardée** | web | pilote | « Nouvelle version de la fiche enregistrée »; versions 2 et 1 listées | **NOUVEAU AZ-8.1-1** |
| **Réactiver un partenaire suspendu** | web | pilote | Fiche « Active », le répertoire ne dit plus « Ne reçoit pas d'orientation » | **NOUVEAU AZ-8.1-2** |
| Ajouter une entente | web | pilote | « Entente inscrite » | sc:partenaires |
| Lire la disponibilité déclarée au répertoire | web | pilote | Disponibilité du jour | EF-8.4-3 |
| Ouvrir le répertoire sans droit | web | usager | **Refus** | EF-8.1-4 |

### 8.2 — Portail sécurisé : demandes, documents et renseignements du mandat

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Lire ses demandes et mandats au portail | web `/portail-partenaire` | partenaire | Usager, service, motif, échéance | EF-8.2-1; sc:partenaires-et-portail (CE-578-04 à 09) |
| Ouvrir une pièce au partenaire; la télécharger; retirer le partage | web | intervenant, partenaire | Listée puis « Aucun document partagé » | EF-8.2-2, EF-8.2-5; sc:partenaires |
| Rattacher un compte au portail, puis retirer un rattachement motivé | web `/partenaires` | administration | « Compte rattaché », « Rattachement retiré » | sc:partenaires |
| Nommer un partenaire au plan, lui ouvrir le plan, retirer l'accès | web onglet « Plans » | intervenant | Accès ouvert puis retiré | sc:plans-partages |
| Lire le plan partagé en lecture seule | web portail | partenaire | « Lecture seule… » | EF-8.2-6; sc:plans-partages |
| Ouvrir le portail sans être partenaire; compte non rattaché | web | intervenant, partenaire | **Refus** | EF-8.2-3, EF-8.2-4 |
| Provisionnement et licences des comptes partenaires | — | — | NA (Q-8.2/8.3, organisme) | Écart externe |

### 8.3 — Types de prestataires, séparation stricte, minimum nécessaire

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Le partenaire n'ouvre ni le registre ni le répertoire | web | partenaire | **Refus** deux fois | EF-8.3-1 |
| Partage retiré par l'usager : objet et motif masqués | web portail | partenaire | Ni objet, ni « Commenter » | EF-8.3-2 |
| Occurrence hors de ses mandats | web | partenaire | **Refus** « Occurrence introuvable » | EF-8.3-3 |
| Lire les types offerts à l'inscription | web | pilote | EÉSAD, RPA… | EF-8.3-4 |
| Régler les fonctions et renseignements d'un type, publier (motif exigé) | web `/regles-des-types-de-partenaires` | administration | Version publiée; **refus** sans motif ou sans changement | sc:regles-des-types-de-partenaires (CE-E1 à CE-E5); EF-8.3-5 |
| Le portail n'offre que ce que le type ouvre | web | partenaire | Sections réduites | EF-8.3-6; sc:regles-des-types-de-partenaires (CE-E6) |
| Heures autorisées en allocation directe remplacées | web fiche | intervenant | **Refus** au-delà de la période | EF-8.3-7 |

### 8.4 — Échanges bidirectionnels : statuts, acceptations, refus, commentaires, pièces, disponibilités

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Commenter, refuser (motif exigé), accepter une demande orientée | web portail | partenaire | Mandat confié | EF-8.4-1; sc:partenaires |
| Orienter une demande vers un partenaire | web demande | intervenant | Lui seul en décide | sc:partenaires |
| Messages entre l'équipe et le partenaire, message vide refusé | web | partenaire, intervenant | **Refus**, puis réponse lue | EF-8.4-2 |
| Déclarer ses disponibilités (période passée refusée) | web portail | partenaire | Période listée | EF-8.4-3; sc:partenaires |
| Déposer une pièce (exécutable refusé), la verser au dossier ou la refuser | web | partenaire, intervenant | Quarantaine; versée ou refusée | EF-8.4-4; sc:partenaires |
| Prendre un signalement en charge; mettre fin au mandat | web `/mandats-partenaires` | intervenant | « Terminé le » | EF-8.4-6; sc:partenaires |
| Inviter le compte d'un partenaire dans un groupe d'échange | web `/echanges` | pilote | Membre invité | sc:echanges (CE-E9, CE-E10) |
| Antivirus de l'organisme, API de système à système | — | — | NA | EF-8.4-5 |

### 8.5 — Le partenaire confirme les services et signale écarts ou événements

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Confirmer la visite d'un mandat | web portail | partenaire | « Confirmation par le partenaire » | EF-8.5-1 |
| Signaler un événement (nature exigée); l'équipe le prend en charge | web | partenaire, intervenant | **Refus**, puis pris en charge | EF-8.5-2; sc:partenaires |
| Déclarer un service hors plan (pas à l'avance); l'équipe le reconnaît ou le conteste | web | partenaire, intervenant | « (reconnu) » / « Service contesté » | EF-8.5-3; sc:partenaires |
| Service déclaré reconnu devenu service rendu | web | partenaire, intervenant | Version 1 saisie a posteriori | EF-8.5-4 |
| Allumer le réglage de facturation des services déclarés | — | — | NA (décision de l'organisme) | EF-8.5-5 |

### 8.6 — Notifier les partenaires : nouvelles demandes, modifications, échéances, actions requises

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Lire ses avis (« action requise ») | web portail | partenaire | Nouvelle demande, échéance | EF-8.6-1; sc:partenaires-et-portail |
| Un avis disparaît une fois l'action faite | web | partenaire | L'échéance reste | EF-8.6-2 |
| Avis d'un signalement pris en charge | web | intervenant, partenaire | Sans action requise | EF-8.6-3 |
| Le lien « Échanges » du portail | web | partenaire | Mène à `/echanges` | sc:messages-et-notifications (CE-580-08) |
| Invitation par courriel (relais SMTP) | — | — | NA | EF-8.6-4 |

## Section 9 — Facturation

### 9.1 — Les services facturés concordent avec les services autorisés et réalisés

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Choisir un prestataire, lire ses tarifs | web `/services-rendus/factures-des-prestataires` | pilote | « 40,00 $ par heure » | EF-9.1-1; sc:factures-des-prestataires |
| **Ajouter un tarif à une entente (unité visite), le bouton attend les champs** | web | pilote | « Ajouter le tarif » désactivé tant que l'entente manque; « Tarif ajouté »; tarif listé; corps envoyé | **NOUVEAU AZ-9.1-1** |
| Importer une facture et lire son rapprochement | web | pilote | « Concorde », « Aucun service réalisé… » | EF-9.1-1 |
| Contester une facture (motif exigé) | web | pilote | « Contestée par… » | EF-9.1-2; sc:factures-des-prestataires |
| **Approuver une facture malgré ses écarts, motif exigé** | web | pilote | **Refus** sans motif; « Approuvée par pilote.clinique — <motif> »; liste « Approuvée. » | **NOUVEAU AZ-9.1-2** |
| Fichier illisible | web | pilote | **Refus** nommant l'en-tête | EF-9.1-3 |
| Décrire, essayer, mettre en vigueur un format; revenir au format hérité | web `/formats-de-factures` | pilote | Version en vigueur; « Format hérité rétabli » | EF-9.1-6, EF-9.1-7; sc:formats-de-factures |
| Grille tarifaire : essai à blanc, refus ligne par ligne, mise en vigueur | web | pilote | Version 1 | EF-9.1-9; sc:factures-des-prestataires |
| Ouvrir sans droit | web | intervenant | **Refus** | EF-9.1-4, EF-9.1-8 |
| Format réel des factures de l'organisme | — | — | NA | EF-9.1-5 |

## Section 10 — Communications

### 10.1 — Communications protégées, limitées aux destinataires autorisés

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Ouvrir la messagerie du dossier, lire un fil, écrire, appeler | web `/messagerie` | intervenant | Fil ouvert | EF-10.1-1; sc:messagerie |
| Lire les fils sans écrire ni appeler | web | pilote | Lecture seule | EF-10.1-2; sc:messagerie |
| Aucune messagerie pour qui n'y a pas droit | web | magasinier | **Refus** | EF-10.1-3; sc:messagerie |
| Discussions par nature, filtrer leur nom, chercher dans les messages | web `/echanges` | intervenant | Fil trouvé | sc:echanges (CE-E1 à E3) |
| Lire un fil, répondre en privé, réagir, modifier puis supprimer son message, pièce jointe | web `/echanges/{fil}` | intervenant | Voir CE-E4 à E8 | sc:echanges |
| Appels du fil (sonne, rejoindre) | web | intervenant | CE-E11 | sc:echanges |
| **Créer un groupe d'échange : nom exigé, collègues choisis** | web `/echanges` | intervenant | « Créer le groupe » désactivé sans nom; groupe ouvert avec ses membres; corps envoyé | **NOUVEAU AZ-10.1-1** |
| **Quitter un groupe transverse** | web `/echanges/{fil}` | intervenant | « Vous avez quitté le groupe. »; le groupe quitte la liste | **NOUVEAU AZ-10.1-2** |
| **Archiver un fil à deux** | web `/echanges/{fil}` | intervenant | Fil archivé, sans zone d'écriture | **NOUVEAU AZ-10.1-3** |
| Le partenaire n'entre que dans les groupes où il est invité | web | partenaire | CE-E10 | sc:echanges |
| L'usagère écrit à son équipe, peut l'appeler | web `/messagerie` | usager | Message envoyé | sc:messagerie; sc:espaces-et-communication |
| **Sur l'appareil, l'usagère lit « Qui vous lit », ne peut envoyer un message vide, envoie à son équipe** | 📱 « Messages » | usager (louise.tremblay) | Correspondants nommés par métier; « Envoyer » inactif; message au fil | **NOUVEAU AZ-10.1-4** 📱 |
| Réseau absent; « Marquer comme lu » nommé | 📱 | usager | MS-01, MS-02 | mob:etats-des-ecrans-mobiles |
| Neutralité des SMS, courriels et appels vocaux; EFVP | — | — | NA | EF-10.1-4 |

## Section 11 — Rapports et analytique

### 11.1 — Extraction de rapports sur les données cliniques

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Produire un rapport et l'exporter en CSV | web `/rapports` | pilote | Lien CSV | EF-11.1-1 |
| Extraire un jeu dans chacun des quatre formats | web `/extraction` | pilote | Point d'entrée du format | EF-11.1-2; sc:extraction |
| Période inversée | web | pilote | **Refus** avant le serveur | EF-11.1-3; sc:extraction |
| Ouvrir sans droit | web | intervenant | **Refus** | EF-11.1-4 |

### 11.2 — Filtrer, trier, enregistrer des vues, accéder au détail d'un indicateur

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Trier par en-tête, dans les deux sens | web `/rapports` | pilote | `aria-sort` | EF-11.2-1; sc:rapports-et-vues |
| Filtrer, cumuler, retirer les filtres | web | pilote | « Aucune ligne… » | EF-11.2-2; sc:rapports-et-vues |
| Enregistrer, partager, retrouver, supprimer une vue; doublon refusé | web | pilote | Vue listée | EF-11.2-3; sc:rapports-et-vues |
| Ouvrir le détail d'une ligne | web | pilote | Liste nominative | EF-11.2-4, EF-11.2-5; sc:rapports-et-vues |
| Déclarer une cible d'indicateur, lire l'écart | web `/rapports/cibles` | pilote | « Cible atteinte » | sc:indicateurs-et-administration (CE-579-01 à 04) |
| **Suivre les cibles à une date passée** | web `/rapports/cibles` | pilote | Rapports relus à cette date; la date suivie est dite | **NOUVEAU AZ-11.2-1** |

### 11.3 — Dictionnaire de données et exploitation autonome

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Lire, chercher le dictionnaire; télécharger | web `/dictionnaire-de-donnees` | pilote | Table et colonnes | EF-11.3-1, EF-11.3-2; sc:rapports-et-vues |
| Composer, afficher, exporter, enregistrer un rapport; doublon refusé | web `/constructeur-de-rapports` | pilote | Rapport listé | EF-11.3-5; sc:exploitation-autonome-des-donnees |
| **Rouvrir un rapport enregistré, le modifier et le mettre à jour** | web | pilote | « Rapport mis à jour »; PUT de la définition modifiée | **NOUVEAU AZ-11.3-1** |
| Composer des graphiques, enregistrer et partager un tableau de bord; tableau d'une collègue | web `/tableaux-de-bord` | pilote | Tableau enregistré | sc:tableaux-de-bord |
| **Rouvrir son tableau, y ajouter une tuile et le mettre à jour** | web | pilote | « Tableau mis à jour » | **NOUVEAU AZ-11.3-2** |
| Ouvrir et révoquer un compte de lecture (OData) | web `/exploitation/lecture-analytique` | exploitation | Mot de passe montré une fois | EF-11.3-6; sc:exploitation-autonome-des-donnees |
| Ouvrir le dictionnaire sans droit | web | usager | **Refus** | EF-11.3-3 |
| Création autonome avec l'outil de BI de l'organisme | — | — | NA | EF-11.3-4 |

### 11.4 — Dictionnaire configurable des interventions et services

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Définir un service (définition exigée) | web `/dictionnaire-des-interventions` | administration | **Refus**, puis définition enregistrée | EF-11.4-1; sc:rapports-et-vues |
| Correspondance I-CLSC; second code en vigueur refusé; fermer la première | web | administration | « hors vigueur » | EF-11.4-2; sc:rapports-et-vues |
| Consulter et télécharger sans modifier | web | pilote | Lecture seule | EF-11.4-3 |
| Ajouter une valeur au référentiel, code externe, import/export CSV | web `/referentiels` | administration | Voir 1.2 | EF-1.2-1 (campagne 1-4); ex:mandat |
| Ouvrir sans droit | web | usager | **Refus** | EF-11.4-4 |

## Section 12 — Évolutivité

### 12.1 — Intégrer progressivement professions, catégories, programmes et territoires par paramètres

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Ajouter un programme; doublon refusé | web `/referentiels` | administration | 4 actives sur 4; **refus** | EF-12.1-1, EF-12.1-2 |
| Rattacher un usager à un territoire et à ses programmes | web `/rattachements` | pilote | « Rattachement … enregistré » | EF-12.1-1; sc:socle-organisationnel |
| Renommer, désactiver un territoire; qualifier une unité | web `/organisation` | pilote | « Désactivé » | EF-12.1-3; sc:socle-organisationnel |
| **Constituer une équipe dans une unité, y ajouter puis retirer un membre, la désactiver** | web `/organisation` | pilote | « Équipe constituée. », « Membre ajouté. », « Membre retiré. », « Équipe désactivée. » | **NOUVEAU AZ-12.1-1** |
| Port d'attache d'un intervenant; paramètres locaux | web | pilote, administration | Voir 1.3 | sc:socle-organisationnel |
| Activer un module pour un établissement | web | exploitation | US-104 | sc:tenants-et-roles |

### 12.2 — Modèle, formulaires, rôles et flux évoluent sans compromettre l'historique

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Créer un rôle, le modifier, lire ses versions | web `/roles` | administration | Versions 1 et 2 signées | EF-12.2-1; ex:configuration-versionnee (FONC-T05) |
| Attribuer un rôle (jamais à soi) | web | administration | Attribution listée | ex:mandat (DYN-04); ex:configuration-versionnee |
| **Retirer un rôle attribué : l'attribution passe à l'historique** | web `/roles` | administration | « Rôle retiré »; « Retiré à … » | **NOUVEAU AZ-12.2-1** |
| **Restreindre la portée d'un rôle aux usagers de ses équipes** | web `/roles` | administration | « Portée modifiée » | **NOUVEAU AZ-12.2-2** |
| Publier un cycle de vie (état sans sortie refusé) | web `/cycles-de-vie` | administration | Version 2 en vigueur | EF-12.2-2; ex:mandat |
| **Abandonner une version en cours de composition : « Repartir de la version en vigueur »** | web `/cycles-de-vie` | administration | L'état ajouté disparaît; rien n'est publié | **NOUVEAU AZ-12.2-3** |
| Désactiver un programme : la valeur reste, n'est plus offerte | web | administration, pilote | « Désactivée » | EF-12.2-3 |
| Formulaires versionnés (publier, nouvelle version) | web `/questionnaires` | pilote | Voir 4.3, 4.10 | campagne 1-4 (EF-4.3-1, EF-4.10) |
| Incompatibilités de séparation des tâches | web | administration | Paire déclarée puis levée | sc:separation-des-taches |
| Ouvrir `/roles` sans droit | web | intervenant | **Refus** | EF-12.2-4 |

---

## Cas nouveaux — table de pilotage

Chaque ligne ci-dessous a son entrée dans `../donnees/parcours-a-z-sections-07-a-12.json`; l'essai de cohérence de
`parcours-a-z-07-a-12.spec.ts` le vérifie dans les deux sens.

| Cas | Critère | Surface | Compte | Résultat attendu (résumé) |
|---|---|---|---|---|
| AZ-7.1-1 | 7.1 | web | intervenant | Durée effective et autre lieu confirmés et envoyés |
| AZ-7.1-2 | 7.1 | 📱 | intervenant | Fin avant le début refusée sur l'appareil; confirmation envoyée au retour du réseau |
| AZ-7.2-1 | 7.2 | 📱 | intervenant | « Partiellement réalisé » : période et motif exigés |
| AZ-8.1-1 | 8.1 | web | pilote | Coordonnées modifiées : nouvelle version, l'ancienne gardée |
| AZ-8.1-2 | 8.1 | web | pilote | Partenaire suspendu réactivé |
| AZ-9.1-1 | 9.1 | web | pilote | Tarif ajouté à une entente |
| AZ-9.1-2 | 9.1 | web | pilote | Facture approuvée malgré ses écarts, motif exigé |
| AZ-10.1-1 | 10.1 | web | intervenant | Groupe d'échange créé avec ses membres |
| AZ-10.1-2 | 10.1 | web | intervenant | Groupe quitté |
| AZ-10.1-3 | 10.1 | web | intervenant | Fil à deux archivé |
| AZ-10.1-4 | 10.1 | 📱 | usager | « Qui vous lit », message vide impossible, message envoyé |
| AZ-11.2-1 | 11.2 | web | pilote | Cibles suivies à une date passée |
| AZ-11.3-1 | 11.3 | web | pilote | Rapport enregistré modifié et mis à jour |
| AZ-11.3-2 | 11.3 | web | pilote | Tableau de bord rouvert et mis à jour |
| AZ-12.1-1 | 12.1 | web | pilote | Équipe constituée, membre ajouté puis retiré, équipe désactivée |
| AZ-12.2-1 | 12.2 | web | administration | Rôle retiré à un compte, gardé à l'historique |
| AZ-12.2-2 | 12.2 | web | administration | Portée d'un rôle restreinte |
| AZ-12.2-3 | 12.2 | web | administration | Composition d'un cycle abandonnée sans rien publier |

---

## BDD manquants

Recensement des fichiers de cas d'essai `telesoin-api/*/src/bdd/cas-d-essai/*.md` (convention ADR-0035,
`SCENARIOS-BDD.md`) qui citent chaque critère. Aucun ne cite : **11.1, 11.4, 12.2**; 12.1 n'est cité qu'une fois
(programmes-services, US-564).

| Critère | Comportement du back-end sans scénario Cucumber | Objet | Suite donnée |
|---|---|---|---|
| 11.4 | Fiche du dictionnaire des interventions : définition exigée, unité et durée normée, correspondances à une nomenclature externe (une seule en vigueur par système), fermeture d'une correspondance | `domain.dictionnaire` (`EntreeDuDictionnaire`, `Correspondance`, `PeriodeDeValidite`) | **Ajouté** : voir ci-dessous |
| 12.2 | Cycle de vie configurable : publication d'une version (état initial, état sans sortie refusé, transitions vers des états connus), versions immuables | `domain.cyclevie` (`DefinitionDeCycleDeVie`) | **Ajouté** : voir ci-dessous |
| 11.1 | Jeux d'extraction pseudonymisés et leurs formats | `application` / infrastructure (aucun objet de domaine) | Reste à écrire au niveau application (l'écran l'éprouve : EF-11.1-1 à 4, sc:extraction) |
| 12.1 | Équipes d'une unité : membres ajoutés et retirés, équipe désactivée | `domain.organisation` | Reste à écrire (l'écran l'éprouve : AZ-12.1-1) |

### BDD ajoutés (module `telesoin-domain`, lanceur `ScenariosDuDomaineBddTest`)

| Critère | Cas d'essai (écrits d'abord) | Fonctionnalité | Étapes |
|---|---|---|---|
| 11.4 | `src/bdd/cas-d-essai/US-413-dictionnaire-des-interventions.md` | `bdd/domaine/dictionnaire/dictionnaire-des-interventions.feature` (11 scénarios, CE-03 en plan à deux exemples) | `domain.bdd.dictionnaire.EtapesDuDictionnaireDesInterventions` |
| 12.2 | `src/bdd/cas-d-essai/US-208-publier-un-cycle-de-vie.md` | `bdd/domaine/cyclevie/publier-un-cycle-de-vie.feature` (9 scénarios) | `domain.bdd.cyclevie.EtapesDeLaPublicationDUnCycleDeVie` |

Résultat : lanceur `ScenariosDuDomaineBddTest` entier, 464 scénarios réussis (dont ces 20), aucune étape ambiguë.

## Écarts

Fonctions exigées par le texte des critères 7.1 à 12.2 et **absentes** de la solution, ou dont la preuve dépend
d'un tiers (rien n'est inventé pour les simuler; chaque écart reprend la colonne « Reste » de la matrice) :

| Critère | Ce qui manque | Source |
|---|---|---|
| 7.6 | Écran mobile de confirmation avec preuve essayé sur un **appareil réel** (le rendu web d'Expo l'éprouve) | Matrice |
| 8.2 / 8.3 | Provisionnement et licences des comptes partenaires (Q-8.2/8.3) | Matrice, organisme |
| 8.4 | Antivirus retenu par l'organisme; API d'échange de système à système (QR-29) | Matrice, EF-8.4-5 |
| 8.5 | Un service déclaré reconnu n'entre dans la facturation que si l'organisme allume le réglage | Matrice, EF-8.5-5 |
| 9.1 | Format réel des factures et grilles tarifaires de l'organisme | Matrice, EF-9.1-5 |
| 10.1 | EFVP à joindre; neutralité des canaux SMS, courriel et voix prouvée côté serveur seulement | Matrice, EF-10.1-4 |
| 11.2 | Filtre par **équipe** dans les rapports; territoire d'une vue non choisi à l'écran | Matrice (« Reste ») |
| 11.3 | Démonstration avec l'outil de BI de l'organisme | Matrice, EF-11.3-4 |
| 12.1 | Catégories d'intervenants au-delà de la profession (QR-05); historisation des rattachements | Matrice |
| 12.2 | Les flux configurables ne couvrent encore que les tâches | Matrice |

Constats d'interface (non corrigés ici, signalés pour décision) :

- à `/organisation`, « Ajouter un membre », « Retirer » et « Désactiver » une équipe passent par `window.prompt` et
  `window.confirm`, boîtes du navigateur que la charte n'habille pas; l'essai AZ-12.1-1 les accepte telles qu'elles
  sont;
- au même écran, « Ajouter un membre » et « Désactiver » portent le même nom accessible pour chaque équipe (« Retirer »,
  lui, nomme le membre et l'équipe); l'essai vise la dernière équipe de la liste. Un nom qui cite l'équipe, comme le
  fait l'écran des rôles (« Attribuer — <rôle> »), lèverait l'ambiguïté pour qui parcourt les boutons au lecteur
  d'écran.

## Défauts de l'application révélés et corrigés

1. **Critère 10.1 — annonces perdues** (WCAG 2.2, 4.1.3 messages d'état) : « Groupe … créé. » et « Vous avez quitté
   le groupe. » n'étaient jamais dits. `/echanges` et `/echanges/:fil` sont deux routes; la navigation qui suit le
   geste recréait l'écran, et l'annonce posée avant elle disparaissait (remplacée par « Fil … ouvert. », ou par rien).
   L'annonce du geste est désormais déposée dans `AnnonceDuGeste` et prise une fois par l'écran d'arrivée
   (`echanges/annonce-du-geste.ts`, `echanges-securises.ts`). Essais : AZ-10.1-1, AZ-10.1-2; Karma
   `annonce-du-geste.spec.ts` et `echanges-securises.spec.ts` (« l'écran d'arrivée dit le geste qui y a mené… »).

Aucun texte d'aide ni de navigation n'a changé.

## Synthèse

Compte des lignes d'action des tableaux ci-dessus. « Non couvertes » : cas non applicables déjà déclarés dans la
campagne 7-12, tous externes (appareil réel, organisme) ou absents (voir « Écarts »).

| Section | Actions inventoriées | Déjà couvertes | Nouvelles (AZ) | Non couvertes (motif) |
|---|---:|---:|---:|---|
| 7 | 37 | 33 | 3 (dont 2 📱) | 1 — appareil réel (7.6) |
| 8 | 40 | 34 | 2 | 4 — provisionnement des comptes (Q-8.2/8.3), EF-8.4-5, EF-8.5-5, EF-8.6-4 (externes) |
| 9 | 10 | 7 | 2 | 1 — EF-9.1-5 (format réel de l'organisme) |
| 10 | 14 | 9 | 4 (dont 1 📱) | 1 — EF-10.1-4 (preuve côté serveur, EFVP) |
| 11 | 23 | 19 | 3 | 1 — EF-11.3-4 (outil de BI de l'organisme) |
| 12 | 16 | 12 | 4 | 0 |
| **Total** | **140** | **114** | **18** | **8** |
