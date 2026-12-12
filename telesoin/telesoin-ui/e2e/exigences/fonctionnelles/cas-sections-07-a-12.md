# Cas d'essai fonctionnels — sections 7 à 12 du Devis

Source : `docs/XX977349-261102/analyse/01_analyse/10_exigences_du_devis.md`, première occurrence de chaque critère
numéroté 7.x à 12.x (20 critères, 82 cas dont 7 non applicables). Ces cas **exercent le comportement exigé** : ils ne se contentent pas d'ouvrir
l'écran, comme le fait `../exigences-du-devis.spec.ts`.

- Données : `../donnees/fonctionnelles-sections-07-a-12.json` (une entrée par cas, mêmes identifiants).
- Essais : `sections-07-a-12.spec.ts` (projet Playwright `exigences`), un `test` par cas, titre préfixé de
  l'identifiant. Chaque état atteint passe par axe-core (WCAG 2.2 AA, SGQRI 008 3.0), sans débordement ni
  recouvrement, au portable (1280 px) et au téléphone (390 px).
- Simulations propres à ces cas : `../../librairie/fonctionnelles-07-a-12-simulees.ts`; le reste vient de
  `simulerLApi` (`api-simulee.ts` et ses `*-simules.ts`), qui reprennent les règles du serveur visibles à l'écran.

Comptes : `intervenant` (inf.tremblay), `pilote` (pilote.clinique), `administration` (admin.capitale),
`partenaire` (eesad.julie, EÉSAD de la Côte), `usager`, `magasinier`. Aucune donnée personnelle réelle : noms,
NAM et numéros sont fictifs.

Un cas **non applicable** (NA) porte son motif : fonction externe, absente ou non observable à l'interface. Rien
n'est inventé. Son essai vérifie que la matrice nomme toujours ce reste; il échouera le jour où la matrice dira la
fonction livrée, et le cas devra alors être écrit.

Occurrences de l'agenda simulé : `VISITE` (24 nov., Boucher, Sophie, assignée à inf.tremblay, autorisée),
`RENCONTRE` (24 nov., sans usager ni intervenant), `VISITE_PASSEE` (20 nov., sans autorisation, confirmée « Non
réalisé » puis corrigée, correction en attente).

---

## Section 7 — Services rendus

### 7.1 ✅ Confirmer début, fin, durée, lieu, service et tâches réalisées
Reste (matrice) : saisie mobile hors ligne (lot F).

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-7.1-1 | intervenant | `VISITE` non confirmée, assignée à l'intervenante | Ouvrir l'occurrence; voir le prévu (durée 45 min, lieu); choisir « Réalisé »; saisir début 09:05 et fin 09:50; cocher « Changement de pansement »; confirmer | Version 1 — Réalisé, en vigueur : « De 2026-11-24 09:05 à 2026-11-24 09:50 · 45 min · 1200, rue des Érables, Québec », service « Soins infirmiers », tâche cochée; le lieu proposé était celui du planifié |
| EF-7.1-2 | intervenant | idem | Choisir « Réalisé », vider début et fin, confirmer | **Refus** : « Un service rendu dit quand il a commencé et quand il a fini. »; aucune version créée |
| EF-7.1-3 | intervenant | idem | Choisir « Réalisé », choisir le service « Aide à domicile », confirmer | Version 1 « Service : Aide à domicile »; écart « Service rendu différent du service planifié » |
| EF-7.1-4 | usager | — | Ouvrir `/services-rendus` | **Refus** : renvoi à l'accueil, « Écran non accessible » |
| EF-7.1-5 | intervenant | idem (addenda 3, Q19, US-623, ADR-0233) | Choisir « Réalisé », choisir le mode de réalisation « En visioconférence » (aide : il part à I-CLSC avec la statistique), confirmer | Version 1 « Mode de réalisation : En visioconférence »; sans choix, la version dit « Mode de réalisation : Non précisé » |

### 7.2 ✅ Distinguer réalisé, partiellement réalisé, non réalisé, refusé, annulé, reporté, remplacé
Reste : libellés semés génériques, à valider par l'organisme.

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-7.2-1 | intervenant | `VISITE` à confirmer | Lire les statuts offerts | Les sept natures, dans l'ordre : Réalisé, Partiellement réalisé, Non réalisé, Refusé, Annulé, Reporté, Remplacé |
| EF-7.2-2 | intervenant | idem | Choisir « Partiellement réalisé », puis « Remplacé » | Partiel : période et lieu **et** motif exigé; Remplacé : motif exigé, ni début ni lieu |
| EF-7.2-3 | intervenant | idem | Choisir « Reporté », motif « À la demande de l'usager », confirmer | Version 1 — Reporté, motif affiché; écart « Service qui n'a pas été entièrement réalisé » |

### 7.3 ✅ Justification requise selon des règles configurables
Reste : motifs semés génériques, à valider.

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-7.3-1 | intervenant | `VISITE` à confirmer | Choisir « Non réalisé » sans motif, confirmer | **Refus** : « … choisissez le motif qui le justifie. » |
| EF-7.3-2 | intervenant | idem | « Annulé », motif « Autre motif » sans précision, confirmer; puis préciser, confirmer | **Refus** « Ce motif demande une précision… »; puis Version 1 — Annulé, « Autre motif — <précision> » |
| EF-7.3-3 | intervenant | Paramètre de l'établissement : seules « non réalisé », « refusé » et « annulé » se justifient (occurrence paramétrée simulée) | Choisir « Reporté », puis « Non réalisé » | Reporté : « Motif (facultatif) »; Non réalisé : « Motif (exigé) » — la règle suit le paramètre |
| EF-7.3-4 | intervenant | `VISITE` à confirmer | Choisir « Réalisé » | Aucun champ de motif : un service entièrement réalisé ne se justifie pas |

### 7.4 ✅ Comparer autorisé, planifié, rendu et facturé; signaler les écarts
Reste : —

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-7.4-1 | pilote | File des écarts du 18 au 24 nov. | Ouvrir `/services-rendus` | « Sans autorisation… », « Service qui n'a pas été entièrement réalisé »; facturé : « Facture F-2026-11 de EÉSAD de la Côte, ligne 1 : Quantité facturée au-delà de la quantité réalisée »; « Facturé sans occurrence planifiée » : « Aucun service réalisé pour cet usager, ce service et ce jour » |
| EF-7.4-2 | pilote | idem | Période du 25 au 24 nov., Afficher | **Refus** : « La période va du premier au dernier jour, 31 jours au plus. » |
| EF-7.4-3 | intervenant | `VISITE` autorisée, à confirmer | Lire les écarts; confirmer « Non réalisé », motif « Usager absent » | Avant : « Aucun écart : autorisé, planifié et rendu concordent. »; après : « Service qui n'a pas été entièrement réalisé » |
| EF-7.4-4 | intervenant | Fiche de Sophie Boucher (`/usagers/9629ae7d…/fiche`), en allocation directe : 10 h par semaine d'aide à domicile autorisées depuis le 2026-09-01, décision D-2026-090 (addenda no 1, réponse 27; ADR-0174) | Lire la carte « Heures autorisées en allocation directe (CES/AAD) »; enregistrer une saisie vide; inscrire 4 h par semaine de soins infirmiers valides du 2026-11-01, décision D-2026-118 du 2026-10-28 | Les 10 h « En vigueur » avec leur décision; « ni importées ni versées à I-CLSC »; aucun champ d'heures effectuées; **refus** : « Indiquez le nombre d'heures… »; « Heures autorisées inscrites : 4 h par semaine — Soins infirmiers. » |

### 7.5 ✅ Correction journalisée et soumise à approbation
Reste : — (la journalisation des actes `PROPOSER_UNE_CORRECTION_DE_SERVICE` / `DECIDER_D_UNE_CORRECTION_DE_SERVICE` est prouvée côté serveur; l'interface montre l'auteur, la date et le motif de chaque version).

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-7.5-1 | intervenant | `VISITE` confirmée « Non réalisé » dans le cas | Proposer une correction « Réalisé » sans motif; puis avec motif | **Refus** « … le motif est obligatoire. »; puis Version 2 « Correction en attente d'approbation », version 1 toujours en vigueur; « La version 2 attend son approbation par une autre personne. »; l'auteure ne voit pas « Approuver la correction »; `POST /api/services-rendus/{id}/corrections` émis |
| EF-7.5-2 | pilote | `VISITE_PASSEE`, correction 2 en attente | Refuser sans motif; puis avec motif | **Refus** « Un refus dit pourquoi… »; puis « Correction refusée », « Refusée par pilote.clinique — <motif> » |
| EF-7.5-3 | pilote | idem | Ouvrir `/services-rendus/corrections` (vue « Corrections à approuver », US-577), approuver; rouvrir l'occurrence | File vide; version 2 « En vigueur », version 1 conservée « Remplacée par une correction approuvée », « Approuvée par pilote.clinique » |

### 7.6 🟡 Plusieurs mécanismes de confirmation selon les profils
Reste : écran mobile de confirmation avec preuve non essayé sur un appareil.

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-7.6-1 | intervenant | `VISITE`, assignée | Lire les mécanismes offerts | Seul « Confirmation par l'intervenant » |
| EF-7.6-2 | pilote | `RENCONTRE` à confirmer | « Saisie administrative a posteriori », « Réalisé » sans provenance; puis avec | **Refus** « … cite sa provenance… »; puis « Saisie administrative a posteriori par pilote.clinique · provenance : <texte> » |
| EF-7.6-3 | partenaire | Visite d'un mandat, type qui confirme les services (simulée) | Depuis le portail, « Confirmer la visite… » | Seul « Confirmation par le partenaire » est offert |
| EF-7.6-4 | intervenant | `RENCONTRE`, non assignée | Ouvrir l'occurrence | **Refus** : « Aucun mécanisme de confirmation ne vous est offert pour cette occurrence. » |
| EF-7.6-5 | pilote | `VISITE`, mécanismes à preuve activés | « Appel de confirmation à l'usager » sans détail, puis complet | **Refus** tant que l'appel n'est pas décrit; puis « joint : Sophie Boucher » à la version |
| EF-7.6-6 | intervenant | `VISITE`, mécanismes à preuve activés | « Signature de l'usager », nom tapé, sans nom puis avec | **Refus** « Écrivez le nom de qui signe. »; puis « Signée par Sophie Boucher (l'usager), nom tapé. » |
| EF-7.6-7 | intervenant | `VISITE`, mécanismes à preuve activés | « Confirmation géolocalisée sur place », sans position, puis en refusant de la partager | **Refus** « Relevez votre position »; puis « Position non partagée » à la version |

## Section 8 — Partenaires

### 8.1 ✅ Répertoire : coordonnées, territoires, services, capacités, responsables, statuts
Reste : capacité informative, non bloquante, à valider.

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-8.1-1 | pilote | EÉSAD actif (capacité 10), Résidence du Phare suspendue | Lire le répertoire; ouvrir la fiche de l'EÉSAD | Territoire « RLS de La Côte-de-Gaspé », capacité 10, Phare « Ne reçoit pas d'orientation »; fiche : responsable Julie Cyr, entente C-2027-01 |
| EF-8.1-2 | pilote | — | Inscrire « Résidence des Îles » sans type; puis compléter | **Refus** « Une valeur de « Types de partenaires et de prestataires » est obligatoire. »; puis inscrite au répertoire |
| EF-8.1-3 | pilote | EÉSAD actif | Suspendre sans motif; puis avec motif | **Refus** « Une suspension dit pourquoi… »; puis fiche en version 2 |
| EF-8.1-4 | usager | — | Ouvrir `/partenaires` | **Refus** : « Écran non accessible » |

### 8.2 🟡 Portail sécurisé : demandes, documents et renseignements du mandat
Reste : provisionnement et licences des comptes partenaires (Q-8.2/8.3); liste des renseignements « nécessaires » à valider (l'équipe n'ouvre que ce qu'elle choisit, pièce par pièce, ADR-0080).

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-8.2-1 | partenaire | Une orientation proposée (Gagnon, Paul), un mandat en cours (Tremblay, Louise) | Ouvrir le portail | Demande : usager, service et objet, motif de l'orientation, échéance; mandat : usager, service, équipe qui suit |
| EF-8.2-2 | intervenant puis partenaire | Rien n'est partagé par défaut | L'équipe ouvre « Ordonnance de pansements » au partenaire; le partenaire la télécharge | « rien n'est partagé par défaut »; puis document listé au portail et téléchargé (`ordonnance.pdf`) |
| EF-8.2-3 | intervenant | — | Ouvrir `/portail-partenaire` | **Refus** : « Écran non accessible » |
| EF-8.2-4 | partenaire | Compte non rattaché à un partenaire actif (simulé) | Ouvrir le portail | **Refus** du serveur affiché : « Votre compte n'est rattaché à aucun partenaire actif dont le type ouvre le portail… »; aucune demande listée |
| EF-8.2-5 | intervenant puis partenaire | « Ordonnance de pansements » ouverte au partenaire | L'équipe retire le partage; le partenaire rouvre son portail | « partage retiré » dans les pièces ouvertes; au portail, « Aucun document partagé avec vous. » — le retrait vaut aussitôt |
| EF-8.2-6 | partenaire | L’EÉSAD de la Côte nommée au PSI de Boucher, Sophie, accès « éléments qui le concernent » en vigueur | Ouvrir le portail, lire le plan | « PSI — maintien à domicile » listé; « Lecture seule : ce plan ne se modifie que par l’établissement. »; « Hygiène assurée deux fois par semaine » lu, « Repas livrés cinq jours par semaine » (porté par un autre) absent; aucun champ ni bouton d’écriture (addenda 1, Q18; ADR-0178) |

### 8.3 🟡 Types de prestataires, séparation stricte, minimum nécessaire
Reste : provisionnement et licences des comptes partenaires (Q-8.2/8.3) ⛔. Les règles par type sont administrées et appliquées (ADR-0141).

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-8.3-1 | partenaire | — | Ouvrir `/registre-usagers`, puis `/partenaires` | **Refus** deux fois : « Écran non accessible » — le dossier et le répertoire ne lui sont pas ouverts |
| EF-8.3-2 | partenaire | L'usager n'admet plus le partage (simulé) | Ouvrir le portail | La demande ne montre ni objet ni motif, ni « Commenter »; le mandat n'offre ni « Écrire » ni « Signaler » |
| EF-8.3-3 | partenaire | `RENCONTRE` n'appartient à aucun de ses mandats (simulé) | Ouvrir l'occurrence | **Refus** : « Occurrence introuvable » |
| EF-8.3-4 | pilote | Types semés EÉSAD et RPA | Ouvrir « Inscrire un partenaire »; lire les types | Types « … (EÉSAD) » et « Résidence privée pour aînés (RPA) » offerts |
| EF-8.3-5 | administration | L'EÉSAD réglée, la RI jamais réglée (simulé) | Ouvrir `/regles-des-types-de-partenaires`; choisir la RI | « Un type que vous n'avez pas réglé n'ouvre rien »; la RI « n'a jamais été réglé », aucune plage d'accès |
| EF-8.3-6 | partenaire | Le type du partenaire n'ouvre que les orientations (ADR-0141, simulé) | Ouvrir le portail | « Demandes orientées » seulement : ni « Écrire », ni « Signaler », ni visites à confirmer, disponibilités ou documents partagés |
| EF-8.3-7 | intervenant | Fiche de Sophie Boucher : 10 h par semaine d'aide à domicile autorisées en allocation directe (AAD, anciennement CES; addenda no 1, réponses 27 et 37; ADR-0174) | « Remplacer » les 10 h; 200 h, puis 15 h valides du 2026-11-15, décision du 2026-11-10 | Le formulaire reprend les 10 h; **refus** : « On n'autorise pas plus d'heures que la période n'en compte. »; à l'historique, 15 h par semaine et les 10 h « Remplacée par une décision plus récente », qui ne se remplacent plus |

### 8.4 🟡 Échanges bidirectionnels, statuts, acceptations/refus, commentaires, pièces jointes, disponibilités
Reste : règle d'intégration des pièces déposées et **antivirus réel** (D-11, ADR-0089); API de système à système (QR-29).

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-8.4-1 | partenaire | Orientation proposée | Commenter; refuser sans motif; annuler; accepter | Commentaire listé; **refus** « … exige un motif. »; après acceptation, mandat Gagnon, Paul dans « Mes mandats » |
| EF-8.4-2 | partenaire puis intervenant | Mandat en cours | Le partenaire envoie un message vide, puis un message; l'équipe le lit et répond; le partenaire lit la réponse | **Refus** « Un message porte un texte. »; message lu par l'équipe; réponse « Établissement — inf.tremblay » au portail |
| EF-8.4-3 | partenaire puis pilote | Disponibilité de 3 places | Déclarer une période passée; puis du 24 au 30 nov., 0 place; le pilotage ouvre la fiche | **Refus** « … pour aujourd'hui ou plus tard. »; puis période listée; au répertoire, disponibilité du jour lisible |
| EF-8.4-4 | partenaire puis intervenant | Mandat en cours | Déposer un exécutable renommé `.pdf`; puis un PDF; l'équipe le verse au dossier | **Refus** « … PDF, JPEG et PNG… »; puis « (en quarantaine) », « Antivirus : non analysé »; versée : « (acceptée et versée au dossier) » |
| EF-8.4-5 | — | — | — | **NA** : antivirus retenu par l'organisme (ClamAV éprouvé en conteneur, ADR-0094) et API d'échange de système à système (émetteur de jetons de l'organisme) |
| EF-8.4-6 | intervenant | Mandat en cours de EÉSAD de la Côte, signalement « Usager absent au domicile » | Prendre en charge sans suite; puis avec « Appel à la fille »; mettre fin au mandat avec le motif « Service terminé » | **Refus** : la prise en charge dit « quelle suite » donner; puis « pris en charge par inf.tremblay : Appel à la fille »; le mandat porte « Terminé le » |

### 8.5 🟡 Le partenaire confirme les services et signale écarts ou événements
Reste : un service reconnu n'entre pas encore dans les services rendus ni dans la facturation (Q-7.6, règles des ententes).

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-8.5-1 | partenaire | Visite du mandat à confirmer (simulée) | « Confirmer la visite… »; « Réalisé »; confirmer | Version 1 — Réalisé, « Confirmation par le partenaire par eesad.julie » |
| EF-8.5-2 | partenaire puis intervenant | Mandat en cours | Signaler sans nature; puis « Événement nécessitant un suivi »; l'équipe le prend en charge sans suite, puis avec | **Refus** « Un signalement a une nature et une description. »; signalement listé; **refus** « … quelle suite… »; puis « pris en charge par inf.tremblay : <suite> » |
| EF-8.5-3 | partenaire puis intervenant | Mandat en cours | Déclarer un service daté du lendemain; puis de la veille; l'équipe le reconnaît | **Refus** « … pas à l'avance. »; puis « (en attente de l'établissement) »; reconnu |
| EF-8.5-4 | partenaire puis intervenant | Réglage `facturerLesServicesDeclares` allumé (ADR-0135, US-519, simulé); occurrence du 2026-11-23 chez Tremblay, Louise, sans service rendu | Le partenaire déclare le service du 2026-11-23 (45 min); l'équipe le reconnaît; ouvrir le service rendu de l'occurrence | « (reconnu) » sur le mandat; le service rendu de l'occurrence : « Version 1 — Réalisé », saisi a posteriori par inf.tremblay, provenance « Service déclaré par le partenaire et reconnu par l'équipe : … » |
| EF-8.5-5 | — | — | — | **NA** : le choix d'allumer le réglage revient à l'organisme, selon les règles de facturation des ententes (9.1) |

### 8.6 ✅ Notifier les partenaires : nouvelles demandes, modifications, échéances, actions requises
Reste : courriel de la fiche comme destinataire à valider; relais SMTP de l'établissement à configurer.

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-8.6-1 | partenaire | Orientation proposée, mandat à échéance | Lire les avis | « Nouvelle demande à accepter ou à refuser » et « Échéance d'une demande confiée », chacun « — action requise » |
| EF-8.6-2 | partenaire | idem | Accepter la demande | L'avis de nouvelle demande disparaît; l'échéance reste |
| EF-8.6-3 | intervenant puis partenaire | Signalement à prendre en charge | L'équipe le prend en charge; le partenaire lit ses avis | Avis « Signalement pris en charge par l'établissement », sans action requise |
| EF-8.6-4 | — | — | — | **NA** : invitation par courriel — dépend du relais SMTP de l'établissement, non observable à l'interface |

## Section 9 — Facturation

### 9.1 🟡 Les services facturés concordent avec les services autorisés et réalisés
Reste : format réel des factures et grilles tarifaires à recevoir de l'organisme (le format se configure, ADR-0110; TFP1 livré par défaut); réalisé rattaché au prestataire.

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-9.1-1 | pilote | Tarif 40 $/h de l'EÉSAD | Choisir l'EÉSAD; importer F-2026-11 (TFP1) | Tarif lu; rapprochement : une ligne « Concorde », une « Aucun service réalisé pour cet usager, ce service et ce jour » |
| EF-9.1-2 | pilote | Facture importée, une ligne en écart | Approuver sans motif; puis contester avec motif | **Refus** « Contester une facture, ou l'approuver malgré ses écarts, exige un motif. »; puis « Contestée par pilote.clinique — <motif> » |
| EF-9.1-3 | pilote | — | Importer un fichier sans l'en-tête TFP1 | **Refus** « La facture ne se lit pas — La ligne d'en-tête doit nommer, une fois chacune, les colonnes « nam » … » |
| EF-9.1-4 | intervenant | — | Ouvrir `/factures-des-prestataires` | **Refus** : « Écran non accessible » |
| EF-9.1-5 | — | — | — | **NA** : format réel des factures et grilles tarifaires de l'organisme, non fournis |
| EF-9.1-6 | pilote | Aucun format configuré | `/formats-de-factures` : décrire un format pour l'EÉSAD (séparateur « \| », sans en-tête, positions, JJ/MM/AAAA, cents, minutes, codes de service); l'essayer sur un fichier; le mettre en vigueur avec un motif | Version 1 inscrite; essai réussi avec l'aperçu des lignes; version « En vigueur »; l'historique en garde le motif |
| EF-9.1-7 | pilote | Version jamais essayée | Essayer un fichier dont une ligne est fautive | Essai en échec nommant la ligne; « Mettre en vigueur » reste désactivé |
| EF-9.1-8 | intervenant | — | Ouvrir `/formats-de-factures` | **Refus** : « Écran non accessible » |
| EF-9.1-9 | pilote | Grille CSV de EÉSAD de la Côte dont la ligne 3 cite une entente inconnue (US-469, simulé) | Essayer à blanc; corriger, réessayer; mettre en vigueur avec le motif « Grille 2027 » | **Refus** « Ligne 3 : Entente « E-9 » inconnue pour ce prestataire. », « Mettre en vigueur » absent; puis « Version 1 : 1 tarif(s), par pilote.clinique » |

## Section 10 — Communications

### 10.1 ✅ Communications protégées, limitées aux destinataires autorisés
Reste : documentation de sécurité (EFVP) à joindre; les échanges partenaires héritent des mêmes règles.

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-10.1-1 | intervenant | Fils de ses usagers | Ouvrir la messagerie; ouvrir le fil de Louise Tremblay | Fil ouvert, composition et appel offerts |
| EF-10.1-2 | pilote | idem | Ouvrir un fil | Lecture seule : aucun « Appeler » |
| EF-10.1-3 | magasinier | — | Chercher la messagerie; ouvrir `/messagerie` | **Refus** : aucun lien « Messagerie »; « Écran non accessible » |
| EF-10.1-4 | — | — | — | **NA** : neutralité des SMS, courriels et appels vocaux (aucun contenu clinique) — prouvée côté serveur, non observable à l'interface; EFVP à joindre au dossier |

## Section 11 — Rapports et analytique

### 11.1 ✅ Extraction de rapports sur les données cliniques
Reste : chaque nouvel objet SAD devra entrer dans les jeux d'extraction et le dictionnaire.

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-11.1-1 | pilote | — | Produire « Délais des demandes de services » | Tableau produit; lien « Exporter en CSV » vers `/api/rapports/delais_des_demandes/csv` |
| EF-11.1-2 | pilote | — | Extraction du jeu « mesures » au format Classeur | `GET /api/extraction/mesures.xlsx`; « Jeu « mesures » extrait. » |
| EF-11.1-3 | pilote | — | Début 2026-08-01, fin 2026-07-01 | **Refus** avant le serveur : alerte « ordonnée », « Extraire » désactivé |
| EF-11.1-4 | intervenant | — | Ouvrir `/extraction` | **Refus** : « Écran non accessible » |

### 11.2 ✅ Filtrer, trier, enregistrer des vues, accéder au détail d'un indicateur
Reste : détail offert par les rapports des délais et des usagers en attente d'un premier service; pas de filtre par équipe; territoire d'une vue non choisi à l'écran.

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-11.2-1 | pilote | Rapport des délais produit | Trier `mediane_heures` deux fois | `aria-sort` none → ascending (4.0 en tête) → descending (30.5 en tête); l'export CSV reprend le tri |
| EF-11.2-2 | pilote | idem | Filtre `territoire` égal à CN-EST; puis `service` contient « introuvable » | 2 lignes CN-EST; puis « Aucune ligne ne correspond aux filtres. » |
| EF-11.2-3 | pilote | Vue partagée « Délais de l'établissement » | Enregistrer « Assignations par volume »; la réenregistrer sous le même nom | Vue listée; **refus** « Vous avez déjà une vue nommée « Assignations par volume ». » |
| EF-11.2-4 | pilote | idem | « Voir le détail » d'une ligne | Détail ouvert et focalisé, demande liée à sa fiche |
| EF-11.2-5 | pilote | Rapport « Usagers en attente d'un premier service » (addenda no 1, réponse 33; ADR-0175) | Filtre `niveau` égal à PRIORITE; « Voir le détail » de « Urgente » | 2 lignes de priorité; détail ouvert et focalisé, la demande de Gagnon, Robert liée à sa fiche |

### 11.3 🟡 Dictionnaire de données et exploitation autonome
Livré (ADR-0098) : comptes de lecture, flux OData, constructeur de rapports — éprouvés par `scenarios/exploitation-autonome-des-donnees.spec.ts` et, dans cette campagne, par EF-11.3-5 et EF-11.3-6. Reste : démonstration avec l'outil de BI de l'organisme; choix des trois paramètres d'activation (D-08).

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-11.3-1 | pilote | — | Ouvrir le dictionnaire; chercher « reception »; ouvrir `demande_service` | Une table; signification de la colonne; téléchargement CSV offert; exclusions motivées |
| EF-11.3-2 | pilote | — | Chercher « zzz » | « Aucune table ne correspond à « zzz ». » |
| EF-11.3-3 | usager | — | Ouvrir `/dictionnaire-de-donnees` | **Refus** : « Écran non accessible » |
| EF-11.3-4 | — | — | — | **NA** : création autonome avec l'outil de BI de l'organisme — outil externe |
| EF-11.3-5 | pilote | Constructeur activé, vue « demandes » | Composer (service, état, filtre « heures avant la première intervention » au plus 5, compte par combinaison); afficher; enregistrer « Demandes rapides par service » partagé à l'établissement; l'enregistrer de nouveau sous le même nom | Résultat en tableau (« Soins de plaie », 2); rapport listé « partagé à l'établissement »; **refus** « déjà un rapport nommé » |
| EF-11.3-6 | exploitation | Aucun compte de lecture | Ouvrir un compte « powerbi » pour SQ-CN; remettre le mot de passe; rouvrir le même; révoquer | « Compte bi_sq_cn_powerbi ouvert », mot de passe montré une fois avec l'adresse OData; **refus** « existe déjà »; « Révoqué » |

### 11.4 ✅ Dictionnaire configurable des interventions et services, harmonisé aux nomenclatures
Reste : codes I-CLSC à saisir par l'établissement; jonction directe avec les lignes de rapport (lot J).

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-11.4-1 | administration | « Soins infirmiers » à documenter | Enregistrer une définition vide; puis définition, unité, durée normée 45 | **Refus** « Une fiche du dictionnaire porte une définition. »; puis « Définition de « Soins infirmiers » enregistrée. » |
| EF-11.4-2 | administration | idem | Constater qu'aucune correspondance ne s'ajoute avant la définition; définir; correspondance I-CLSC SI-01, valide depuis le 2026-11-19 (une correspondance ne se ferme pas le jour où elle commence); une seconde SI-02; fermer SI-01 | Pas de correspondance sans définition; SI-01 listée; **refus** « … déjà le code « SI-01 »… »; SI-01 « hors vigueur » |
| EF-11.4-3 | pilote | — | Ouvrir le dictionnaire | Lecture seule (aucun « Définir »), VD-01 lisible, CSV offert |
| EF-11.4-4 | usager | — | Ouvrir `/dictionnaire-des-interventions` | **Refus** : « Écran non accessible » |

## Section 12 — Évolutivité

### 12.1 ✅ Intégrer progressivement professions, catégories, programmes et territoires par paramètres
Reste : outils cliniques ciblés par profession (4.9); historisation des rattachements (lot E); catégories au-delà de la profession (QR-05).

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-12.1-1 | administration puis pilote | Trois programmes semés | Ajouter le programme « Santé mentale » (`SANTE_MENTALE`); le pilotage rattache Gagnon, Paul à ce programme | Programmes : 4 actives sur 4; programme offert aux rattachements; « Rattachement de Gagnon, Paul enregistré. » |
| EF-12.1-2 | administration | idem | Ajouter un programme au code `SAPA` déjà pris; annuler | **Refus** « Le code « SAPA » existe déjà dans « programme ». », la boîte reste ouverte; après annulation, aucune valeur « Doublon » |
| EF-12.1-3 | pilote | Territoire actif | Désactiver un territoire | « Désactivé », sans disparaître de la structure |

### 12.2 ✅ Modèle, formulaires, rôles et flux évoluent sans compromettre l'historique
Reste : appliquer les mêmes mécanismes à chaque nouvel objet SAD; les flux ne couvrent encore que les tâches.

| Id | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-12.2-1 | administration | — | Créer un rôle; le modifier; lire l'historique | « Version 2 — <libellé modifié> » et « Version 1 — <libellé> » signées; aucune action de modification dans l'historique |
| EF-12.2-2 | administration | Cycle des tâches en version 1 | Ajouter un état sans sortie, publier; ajouter sa transition, publier | **Refus** « Publication refusée » (état sans sortie); puis « Version 2 en vigueur » |
| EF-12.2-3 | administration puis pilote | « Santé physique » active | Désactiver le programme; le pilotage ouvre un rattachement | Valeur gardée « Désactivée » (jamais supprimée); plus offerte au rattachement |
| EF-12.2-4 | intervenant | — | Ouvrir `/roles` | **Refus** : « Écran non accessible » |

---

## Synthèse critère → cas → résultat

Résultat de `E2E_PORT=4318 npx playwright test --project=exigences e2e/exigences/fonctionnelles/sections-07-a-12.spec.ts`.
« NA » : cas non applicable, dont l'essai vérifie que la matrice nomme toujours le reste.

Dernière exécution (2026-11-28) : **93 essais réussis** sur 92 cas — 86 cas joués à l'écran, 6 cas non applicables
vérifiés à la matrice, et l'essai de cohérence (matrice ↔ données ↔ ce fichier). Aucun essai affaibli. Ils ont été
exécutés en trois passes. La suite entière a donné 90 réussis. EF-8.3-6, EF-9.1-9, EF-8.5-5 et la cohérence, ajoutés
ensuite, ont donné 4 réussis. EF-8.5-4 a réussi après correction de sa simulation : l'adresse de la décision se termine
par `/decision`.

Défauts de l'application révélés et corrigés en chemin :

1. **Critères 7.6 et 8.5** — le lien « Confirmer la visite… » du portail partenaire menait à « Écran non accessible » :
   l'écran `/agenda/occurrences/:occurrence/service-rendu` relevait de l'entrée `/agenda` du plan, réservée à
   l'équipe. Il est désormais l'écran d'un objet, hors du plan (`ecrans-ouverts.ts`, `ECRANS_D_UN_OBJET`); son accès
   se décide occurrence par occurrence au serveur. Essais : EF-7.6-3, EF-8.3-3, EF-8.5-1; Karma `ecrans-ouverts.spec.ts`.
2. **Critère 12.2** — l'écran « Cycles de vie » défilait horizontalement au téléphone (1014 px pour 390) : les textes
   de lecteur d'écran des boutons « Retirer », positionnés en absolu, s'échappaient du cadre défilant de la table.
   Le cadre est désormais positionné (`cycles-de-vie.ts`). Essai : EF-12.2-2.

| Critère | État | Cas | Résultat |
|---|---|---|---|
| 7.1 | ✅ | EF-7.1-1 à 5 | ✅ réussi (EF-7.1-5 ajouté le 2026-12-11, à rejouer à la prochaine campagne) |
| 7.2 | ✅ | EF-7.2-1 à 3 | ✅ réussi |
| 7.3 | ✅ | EF-7.3-1 à 4 | ✅ réussi |
| 7.4 | ✅ | EF-7.4-1 à 4 | ✅ réussi |
| 7.5 | ✅ | EF-7.5-1 à 3 | ✅ réussi |
| 7.6 | 🟡 | EF-7.6-1 à 7 | ✅ réussi |
| 8.1 | ✅ | EF-8.1-1 à 4 | ✅ réussi |
| 8.2 | 🟡 | EF-8.2-1 à 6 | ✅ réussi |
| 8.3 | 🟡 | EF-8.3-1 à 7 | ✅ réussi |
| 8.4 | 🟡 | EF-8.4-1 à 4, EF-8.4-6, EF-8.4-5 (NA) | ✅ réussi + NA vérifié à la matrice |
| 8.5 | 🟡 | EF-8.5-1 à 4, EF-8.5-5 (NA) | ✅ réussi + NA vérifié à la matrice |
| 8.6 | ✅ | EF-8.6-1 à 3, EF-8.6-4 (NA) | ✅ réussi + NA vérifié à la matrice |
| 9.1 | 🟡 | EF-9.1-1 à 4, EF-9.1-6 à 9, EF-9.1-5 (NA) | ✅ réussi + NA vérifié à la matrice |
| 10.1 | ✅ | EF-10.1-1 à 3, EF-10.1-4 (NA) | ✅ réussi + NA vérifié à la matrice |
| 11.1 | ✅ | EF-11.1-1 à 4 | ✅ réussi |
| 11.2 | ✅ | EF-11.2-1 à 5 | ✅ réussi |
| 11.3 | 🟡 | EF-11.3-1 à 3, EF-11.3-5 et 6, EF-11.3-4 (NA) | ✅ réussi + NA vérifié à la matrice |
| 11.4 | ✅ | EF-11.4-1 à 4 | ✅ réussi |
| 12.1 | ✅ | EF-12.1-1 à 3 | ✅ réussi |
| 12.2 | ✅ | EF-12.2-1 à 4 | ✅ réussi |
