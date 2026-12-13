# Cas d'essai fonctionnels — Devis, sections 1 à 4

- **Source** : matrice `docs/XX977349-261102/analyse/01_analyse/10_exigences_du_devis.md`, première occurrence de chaque
  critère 1.x, 2.x, 3.x et 4.x — **29 critères** (19 ✅, 10 🟡 au moment de l'écriture).
- **Données** : `../donnees/fonctionnelles-sections-01-a-04.json` — une entrée par cas, mêmes identifiants.
- **Essais** : `sections-01-a-04.spec.ts`, projet Playwright `exigences`, sur l'API simulée
  (`e2e/librairie/api-simulee.ts`, complétée par `e2e/librairie/fonctionnelles-01-a-04-simulees.ts`).
- **Portée** : là où `../cas-des-exigences-du-devis.md` se contente d'ouvrir l'écran avec le compte habilité, chaque
  cas ci-dessous **exerce le comportement exigé** : il agit, puis constate le résultat ou le refus.
- **Règle commune** : chaque état atteint (écran ouvert, formulaire ouvert, erreur affichée, résultat) passe par
  axe-core (WCAG 2.2 AA, zéro violation) et par le contrôle de recouvrement (aucun élément n'en recouvre un autre).
  Les messages de la coquille sont fermés avant de mesurer ou de cliquer de nouveau.
- **Critère 🟡** : seul ce qui est livré est validé; la ligne « Reste » rappelle ce qui ne l'est pas.
- **Non applicable (NA)** : une fonction absente ou externe est écrite comme cas « non applicable », avec son motif;
  l'essai correspondant est déclaré et sauté (`test.skip`) avec ce motif — rien n'est simulé pour la faire passer.

Comptes fictifs de la simulation (`e2e/donnees/comptes.json`) : `intervenant` (inf.tremblay), `pilote`
(pilote.clinique), `administration`, `inscription`, `usager`, `proche`. Usagers fictifs : `{fiche}` =
`9629ae7d-c43e-47d5-bb40-74b3af9d01a8` (Boucher, Sophie), `{dossier}` = `44444444-4444-4444-8444-444444444444`, lu à
l'onglet « Notes et formulaires » de son espace (`/usagers/{dossier}/notes-et-formulaires`, US-571),
`{sante}` = `11111111-1111-4111-8111-111111111111`, `{refuse}` = `22222222-2222-4222-8222-222222222222` (export refusé).
Demandes fictives : `{urgente}` = `d0000001-…-000000000001`, `{suivie}` = `d0000001-…-000000000002`.

---

## Section 1 — Exigences générales

### 1.1 — Solution et documentation en français · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-1.1-1 | intervenant | Session ouverte | Ouvrir `/agenda` | Document `lang="fr"`, titre « Agenda », navigation principale en français (« Ma journée »). |
| EF-1.1-2 | intervenant | Écran `/agenda` ouvert | Ouvrir le panneau du compte, activer « Mode d'emploi de cet écran » | L'aide s'ouvre sur la section de l'écran, titrée « Sur l'écran « Agenda et planification des interventions » », en français. |
| EF-1.1-3 | administration | `/libelles-de-l-interface` | Saisir un libellé contenant du HTML et enregistrer | **Refus** : le message du serveur, en français, dit qu'un libellé est du « texte seul ». |
| EF-1.1-4 | — | — | Export PDF du guide | **NA** : non livré, à prévoir seulement si l'organisme l'exige (colonne « Reste »). |

### 1.2 — Libellés, listes, règles, formulaires et paramètres configurables sans développement · 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-1.2-1 | administration | `/referentiels`, type « Types d'intervention » | Ajouter « Visite conjointe » (code saisi en minuscules), puis ajouter un doublon du même code | La valeur apparaît, son code est normalisé en majuscules; **refus** du doublon : « existe déjà ». |
| EF-1.2-2 | administration | `/libelles-de-l-interface` | Renommer l'entrée « Administration » du rail (`coquille.rubrique.administration`) en « Gestion », puis revenir au libellé livré | Le rail affiche « Gestion », puis de nouveau « Administration »; l'historique garde les deux gestes. |
| EF-1.2-3 | administration | `/parametres` | Fixer `motDePasseLongueurMinimale` à 16 maintenant, puis à 20 au 2027-01-01 | « Paramètre fixé », valeur en vigueur 16, valeur à venir 20, « Historique (2) ». |
| EF-1.2-4 | intervenant | — | Ouvrir `/referentiels` | **Refus** : l'écran d'administration ne s'ouvre pas pour un intervenant. |
| EF-1.2-5 | pilote | `/services-rendus` en français | Choisir « English » dans l'en-tête; ouvrir `/demandes` | « Services rendered », page annoncée `lang="en"`, navigation « Main navigation », bouton « Français » annoncé en français; le choix est retenu : « Service requests » sur l'écran suivant. |
| EF-1.2-6 | exploitation | `/exploitation`, établissement SQ-CN, module « Communication : messages et appels » actif (US-567, ADR-0167) | « Modules — SQ-CN », « Régler — Communication : messages et appels »; décocher « Messagerie avec l'usager et le proche »; enregistrer | La fonctionnalité se présente par son nom, cochée (offerte par défaut); « Réglages enregistrés »; rouvert, le réglage reste décoché et l'historique compte une version signée. Le module reste actif. |
| EF-1.2-7 | usager | Messagerie avec l'usager retirée à l'établissement (addenda no 1, réponse 35; US-567); `/mon-espace/{usager}` | Ouvrir son espace | L'espace s'ouvre (« Mes consentements »), **sans** bloc « Messagerie » ni lien « Messages » dans l'en-tête, et sans appel à l'API du fil; le module de communication reste offert à l'équipe. |

Reste : restent en français, annoncés `lang="fr"`, les contenus saisis par des personnes, les descriptions du
dictionnaire de données, les refus du domaine pas encore passés aux clés et les notes de version sans version anglaise
complète (matrice). L'interface anglaise est éprouvée par EF-1.2-5.

### 1.3 — Paramètres distincts par territoire ou unité administrative · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-1.3-1 | administration | `/parametres-locaux` | Lire « Charge de cas cible » | Chaque lieu dit sa valeur et sa provenance : « fixée pour le territoire », « valeur de l'établissement ». |
| EF-1.3-2 | administration | `/parametres-locaux` | Fixer 22 pour « CLSC de Charlesbourg », puis « Revenir à la valeur héritée » | La valeur est « fixée pour l'unité », puis rendue; « Historique de CLSC de Charlesbourg (2) ». |
| EF-1.3-3 | intervenant | — | Ouvrir `/parametres-locaux` | **Refus** : l'écran ne s'ouvre pas. |
| EF-1.3-4 | — | — | Limiter l'**accès** au dossier par territoire | **NA** : non fait, attend la réponse à QR-06 (colonne « Reste »). |

---

## Section 2 — Accueil, demandes et orientation

### 2.1 — File de travail filtrable · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-2.1-1 | intervenant | `/demandes` | Lire la file | « Toutes (2) » sélectionné, « Urgentes (1) », « Échues (1) », « Incomplètes (1) »; l'urgente échue (Boucher, Sophie) en tête. |
| EF-2.1-2 | intervenant | `/demandes` | Filtrer « Assignées (1) », puis « En attente (0) » | Une seule demande (Gagnon, Robert); puis « Aucune demande dans cette catégorie. » |
| EF-2.1-3 | usager | — | Ouvrir `/demandes` | **Refus** : la file ne s'ouvre pas pour un usager. |
| EF-2.1-4 | — | — | Filtrer par territoire | **NA** : non offert, la portée reste l'équipe (QR-06). |

### 2.2 — Prioriser, assigner, suspendre, refuser, fermer, rouvrir avec motif et traçabilité · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-2.2-1 | intervenant | Demande `{urgente}` reçue | « Prendre en charge » sans motif; puis « Suspendre » sans motif, puis avec « Hospitalisation de l'usagère » | Prise en charge enregistrée (motif facultatif); **refus** : « « Suspendre » exige un motif »; suspension inscrite à l'historique avec son motif. |
| EF-2.2-2 | intervenant | Demande `{urgente}` reçue | « Refuser » avec motif « Hors territoire desservi », puis « Rouvrir » avec motif « Adresse corrigée » | Les deux gestes figurent à l'historique, chacun avec son motif. |
| EF-2.2-3 | intervenant | Demande `{urgente}` | « Changer la priorité » sans motif, puis avec motif; « Assigner » à dr.gagnon | **Refus** : « Le changement de priorité exige un motif. »; puis priorité changée; « Assignation enregistrée. », l'assigné est affiché. |
| EF-2.2-4 | inscription | Demande `{urgente}` | Ouvrir la demande | **Refus** : la demande se lit, la section « Traiter la demande » n'est pas offerte. |

### 2.3 — Délais réception → assignation → première intervention → prise en charge · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-2.3-1 | pilote | Demande `{suivie}`, première intervention déjà déclarée | Ouvrir la demande | « Jalons et délais » affiche le délai « 1 j 16 h »; « Première intervention » n'est plus proposée. |
| EF-2.3-2 | pilote | `/rapports` | Produire « Délais des demandes de services », filtrer territoire = CN-EST | Deux lignes, toutes CN-EST; le filtre se retire par son bouton nommé. |
| EF-2.3-3 | usager | — | Ouvrir `/rapports` | **Refus** : l'écran ne s'ouvre pas. |
| EF-2.3-4 | pilote | `/rapports/cibles` (vue « Cibles de Santé Québec », US-579), aucune cible fixée (addenda no 1, réponse 33; ADR-0175) | Lire le suivi à la date; déclarer « Durée de l'attente d'un premier service », statistique « Médiane », 30 jours, pour l'établissement; produire « Durée de l'attente d'un premier service » | Attente écoulée « médiane 20.0 j », « À fixer par l'établissement »; puis cible « 30.0 (Médiane) », écart « 10 jour(s) sous la cible », « Cible atteinte » en toutes lettres; le rapport montre la répartition par tranche (`jusqu_a_30_jours`). |

### 2.4 — Orientation vers une équipe ou un partenaire, avec suivi de la réponse · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-2.4-1 | intervenant | Demande `{urgente}` | « Orienter » vers « Soutien à domicile Est » avec motif; commenter « Visite possible jeudi » | « Proposée — vers Soutien à domicile Est »; le commentaire figure sous l'orientation. |
| EF-2.4-2 | intervenant | Orientation proposée | « Accepter » | « Acceptée — vers Soutien à domicile Est »; la demande est confiée à cette équipe; « Orientation acceptée » à l'historique. |
| EF-2.4-3 | intervenant | Orientation proposée | « Refuser » sans motif, puis avec « Secteur complet » | **Refus** : « Un refus ou un retrait d'orientation exige un motif. »; puis « Refusée — vers Soutien à domicile Est ». |
| EF-2.4-4 | usager | — | Ouvrir `/mandats-partenaires` | **Refus** : l'écran des mandats ne s'ouvre pas. |

### 2.5 — Listes d'attente par service · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-2.5-1 | pilote | `/listes-d-attente` | Choisir « Soins infirmiers » | Gagnon, Robert inscrit, « 12 jour(s) d'attente ». |
| EF-2.5-2 | pilote | Liste « Soins infirmiers » | Changer la priorité en « Urgente » sans motif, puis avec « Proche aidant épuisé »; ouvrir l'historique | **Refus** : « exige un motif »; puis « Urgente »; historique « Inscription à Régulière », « Régulière → Urgente ». |
| EF-2.5-3 | pilote | Liste « Soins infirmiers » | Sortir Gagnon, Robert avec le motif « Prise en charge » | « Aucune demande n'attend pour ce service. » |
| EF-2.5-4 | usager | — | Ouvrir `/listes-d-attente` | **Refus** : l'écran ne s'ouvre pas. |
| EF-2.5-5 | pilote | `/rapports/cibles` (vue « Cibles de Santé Québec », US-579), aucune cible fixée (addenda no 1, réponse 33; ADR-0175) | Déclarer une cible de « -1 » usager, puis de 1 usager en attente pour l'établissement, source « Entente de gestion 2026-2027 » | « 2 usager(s) · 3 demande(s), dont 1 inscrite(s) en liste », « À fixer par l'établissement »; **refus** : « Une cible est un nombre positif ou nul, à une décimale au plus. »; puis « Cible déclarée. », écart « 1 usager(s) au-dessus de la cible », « Cible non atteinte »; la version est « En vigueur ». |

### 2.6 — Transmission à I-CLSC · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-2.6-1 | pilote | `/interfaces` | Lire le tableau de suivi | Le flux `iclsc` est listé, direction « Sortant », source TELESOIN : la transmission est suivie comme les flux entrants. |
| EF-2.6-2 | intervenant | — | Ouvrir `/interfaces` | **Refus** : le suivi des interfaces ne s'ouvre pas. |
| EF-2.6-3 | — | — | Dépôt nocturne des lots TSI1 par SFTP | **NA** : traitement serveur sans écran, prouvé par `TransmissionICLSCSurPostgresTest`; l'essai contre I-CLSC réel est externe (QR-24). |
| EF-2.6-4 | — | — | Mode de réalisation de chaque intervention dans la statistique (addenda 3, Q19, US-623) | **NA** à cet écran : choisi à la confirmation (EF-7.1-5), transmis au champ 5 du segment `ZIC`, prouvé par `TransmissionICLSCSurPostgresTest` et la BDD `mode-de-realisation-iclsc.feature`; codes officiels saisis au code externe à l'implantation. |

Reste : profil HL7 réel et codes officiels des modes de réalisation, fournis à l'implantation (addenda 3 : démonstration simulée recevable; mode de réalisation livré par US-623, ADR-0233).

### 2.7 — Continuité des suivis lors d'un changement d'intervenant · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-2.7-1 | pilote | `/continuite` | Remplacer inf.tremblay le 2026-11-25 à 09:00 par inf.gagnon, sans puis avec motif d'acceptation | Les remplaçants bloqués ne sont pas proposés; **refus** : « acceptez les avertissements »; puis l'intervention passe (1 restante). |
| EF-2.7-2 | pilote | `/continuite` | Transfert en bloc de inf.tremblay à inf.tremblay, puis à inf.gagnon, aperçu, puis transfert | **Refus** : « d'un intervenant à un autre »; aperçu : tâches et plan passent, « 4 élément(s) passent, 1 reste(nt) en place »; transfert inscrit aux transferts récents. |
| EF-2.7-3 | intervenant | — | Ouvrir `/continuite` | **Refus** : renvoyé à l'accueil (« Bonjour »). |
| EF-2.7-4 | intervenant | Établissement sans télésurveillance ni objets connectés (addenda no 1, réponse 14; ADR-0166); `/usagers/{usager}/notes-et-formulaires` | Ouvrir la prise en charge sans équipe, puis avec « Équipe de télésuivi A » | Onglet « Notes et formulaires » de l'espace de l'usager, sans dossier de télésuivi ni appel à son API; « Aucune équipe ne prend encore cet usager en charge. »; **refus** : « Choisissez l'équipe »; puis « Prise en charge ouverte » et « Équipe responsable : Équipe de télésuivi A ». |

---

## Section 3 — Dossier de l'usager

### 3.1 — Création ou rapprochement depuis l'index patient, prévention des doublons · 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-3.1-1 | pilote | `/doublons-d-usagers`, doublon proposé par l'index | Tenter de fusionner sans motif, puis avec « Même personne à l'index » | **Refus** : « Fusionner » reste désactivé sans motif; puis « Aucun doublon à décider. » |
| EF-3.1-2 | pilote | Fusion déjà décidée | Annuler la fusion avec le motif « Deux personnes : jumeaux » | « Fusion annulée ». |
| EF-3.1-3 | intervenant | `/registre-usagers`, onglet « Dossier clinique » | Chercher, puis comparer une fiche déjà au registre | « Déjà au registre »; les écarts sont montrés champ par champ avant tout rapatriement. |
| EF-3.1-4 | intervenant | `/registre-usagers`, « Nouvelle fiche » | Saisir un NAM qui ne passe pas la clé, puis un NAM valide | **Refus** : « ne passe pas la clé de contrôle », création désactivée; puis activée. |
| EF-3.1-5 | pilote | `/faits-iclsc` : une demande (Tremblay, Louise) et un identifiant (Gagnon, Paul) reçus d'I-CLSC | Écarter la demande sans motif, puis avec « Demande déjà saisie »; porter l'identifiant à la fiche | **Refus** : « Écarter » désactivé sans motif; puis « Aucun fait reçu d'I-CLSC à décider. »; parmi les décidés, « Écarté par pilote.clinique … Demande déjà saisie ». |
| EF-3.1-6 | inscription | `/registre-usagers`, onglet « Index patient »; l'index ne répond pas à la première interrogation | Interroger l'index (Tremblay, Louise) deux fois; inscrire la personne proposée | **Refus** dit : l'index « ne répond pas »; puis deux personnes, l'écart « Prénom — index : Lise; registre : Lise-Anne »; « Fiche créée depuis l'index patient. » |
| EF-3.1-7 | intervenant | Établissement qui a retenu la redirection (défaut, US-637, ADR-0243); le dossier de Tremblay, Rita versé dans celui de Tremblay, Rita M. | Ouvrir le dossier versé | L'adresse devient celle du dossier conservé, à la même section; la région « status » annonce « Le dossier de Tremblay, Rita (NAM TREL 4853 1216) a été fusionné dans ce dossier : vous consultez le dossier conservé. » |
| EF-3.1-8 | intervenant | Établissement qui a retenu la vue regroupée (US-637, ADR-0243); même fusion | Ouvrir le dossier versé; lire la vue regroupée à 360, 390, 768, 1280 et 1680 px; la replier | Avis « Ce dossier a été fusionné dans le dossier de Tremblay, Rita M. … »; lien « Ouvrir le dossier conservé »; chaque élément étiqueté de son dossier source, « Identifiants sources : I-CLSC ICLSC-778 », « Lecture seule — dossier versé » ou « Dossier conservé »; axe-core et recouvrement contrôlés à chaque largeur et à chaque état. |

Reste : essai contre l'index régional et contre I-CLSC réels (QR-24 : protocole, autorité, format), externe. La réception d'I-CLSC et l'index patient sont éprouvés par EF-3.1-5 et EF-3.1-6.

### 3.2 — Fiche usager · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-3.2-1 | intervenant | Fiche `{fiche}` | Lire la fiche, « Afficher le NAM » (geste consigné) | Nom, NAM « BOUS-7306-2012 », dossier « D-2026-0173 », langue « Français », personne-ressource « Julie Boucher », identifiant source « ICLSC-0173 »; au bandeau de l'espace, « Allergie : Pénicilline (Potentiellement fatale) ». |
| EF-3.2-2 | intervenant | Fiche `{fiche}` | Modifier la municipalité en « Percé », enregistrer | « Fiche enregistrée. », l'adresse affichée contient Percé. |
| EF-3.2-3 | inscription | Fiche `{fiche}` | Lire la fiche | La fiche se modifie, mais **refus** de lire la santé : ni allergie au bandeau, ni onglet « Santé » dans les sections du dossier. |
| EF-3.2-4 | proche | — | Ouvrir `/registre-usagers` | **Refus** : le registre ne s'ouvre pas. |
| EF-3.2-5 | intervenant | Fiche `{fiche}`, à domicile au 12, rue de la Mer, Gaspé depuis le 2026-01-05 (addenda no 1, réponse 15; ADR-0172) | Déclarer un milieu sans type, puis « Résidence privée pour aînés (RPA) » chez « Résidence des Pins » depuis le 2026-11-02 | « Domicile » et son adresse au milieu de vie; **refus** : « Choisissez le type de milieu »; l'adresse de la ressource est proposée; « Milieu de vie déclaré : Résidence privée pour aînés (RPA) — Résidence des Pins. »; à l'historique, la RPA en vigueur et le domicile clos. |
| EF-3.2-6 | intervenant | Dossier de santé `{sante}` (addenda no 1, réponse 40; ADR-0176) | Consigner un suivi « Refus de la personne » sans intervention; puis réaction « Urticaire au tronc », intervention, réaction versée au volet (Tiotropium, Médicament, Modérée) et tâche « Réévaluer la peau demain » | **Refus** : « … appellent une intervention : dites ce qui a été fait. »; puis « Suivi de la médication consigné. », « Écart », « Réaction versée au volet allergique. », « Tâche de suivi ouverte. » |
| EF-3.2-7 | intervenant | Fiche `{fiche}`, une évaluation du RSIPA versée depuis « export-rsipa-2025-05.csv », ligne 7 (addenda no 1, réponse 13; ADR-0177) | Lire la carte « Évaluations du RSIPA » | « Profil ISO-SMAF 4 », « Plus récente », provenance « RSIPA — fichier « export-rsipa-2025-05.csv », ligne 7, gabarit d’hypothèse du format »; rien ne s'y saisit. |
| EF-3.2-8 | intervenant | Fiche `{fiche}`, aucune invitation (US-642, US-644, ADR-0244) | « Inviter au portail »; garder la remise « À l'écran, maintenant »; « Émettre l'invitation »; lire le code et le code QR; « J'ai remis l'invitation »; « Révoquer l'invitation », confirmer | « Aucune invitation n'a été émise pour l'usager. »; formulaire « Remettre l'invitation à l'usager »; région « status » : « Invitation émise. Ce qui reste à remettre ne sera plus affiché. »; code « K7MQ 3PXW », code QR du lien d'activation et lien montrés une fois, état « Active, en attente de l’activation », « Inviter au portail » retiré; puis « Code retiré de l'écran. », ni code ni image de code QR nulle part; confirmation « Révoquer l'invitation de l'usager ? » dans le flux, puis « Invitation révoquée. », état « Révoquée ». axe-core et recouvrement à chaque état — formulaire ouvert compris —, et le code QR à 360, 390, 768, 1280 et 1680 px. |
| EF-3.2-9 | intervenant | Fiche `{fiche}`, Julie Boucher déjà liée; comptes de proche Marc Boucher et Marie Boulet (US-642, ADR-0244) | Lier sans choisir; saisir « bouc », choisir Marc Boucher, lier; inviter « Hélène Côté »; délier Julie Boucher | **Refus** : « Choisissez un proche parmi les suggestions. »; puis « Marc Boucher est lié au dossier. », sa portée « Peut : consulter le dossier, recevoir les avis »; « Invitation émise pour Hélène Côté » et le code « K7MQ 3PXW » (un proche : remise en main propre seulement), l'invitation listée et révocable; « Julie Boucher n’est plus lié au dossier. ». axe-core et recouvrement à chaque état et à chaque largeur de référence. |
| EF-3.2-10 | intervenant | Fiche `{fiche}`, aucune invitation; démonstration sans fournisseur de textos (US-644, ADR-0244, ⛔ Q-638e) | « Inviter au portail »; lien « Par texto », émettre; puis lien « Par courriel, au courriel inscrit à la fiche », code « Par une lettre imprimée », langue « English », émettre; vue d'impression; « J'ai remis l'invitation » | **Refus** : « L'envoi par texto n'est pas configuré : choisissez la remise en personne ou par lettre. », aucun code montré, formulaire gardé; aucune adresse ne se saisit, le canal du code exclut le courriel (« Le code ne voyage jamais avec le lien, ni par courriel… »); puis « Le lien d’activation est parti par courriel, au courriel inscrit à la fiche. », consigne « Imprimez la lettre… », code « K7MQ 3PXW », aucun code QR (le lien est parti); à l'impression, seule la lettre « Votre invitation au portail VINA Télésoin » paraît, avec « Ouvrez le lien reçu par courriel. » et le code; puis « Code retiré de l'écran. », la lettre quitte le document. axe-core et recouvrement à chaque état, vue d'impression comprise, et à chaque largeur de référence. |

### 3.3 — Recherche multicritère · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-3.3-1 | intervenant | Recherche détaillée ouverte | Rechercher sans critère | **Refus** : « Précisez au moins un critère. » |
| EF-3.3-2 | intervenant | Recherche détaillée ouverte | Numéro de dossier « d-2026-0173 » + adresse « Gaspé » | « 1 usager(s) trouvé(s). »; le lien mène à la fiche. |
| EF-3.3-3 | intervenant | Recherche détaillée ouverte | Nom « zzz » | « Aucun usager ne répond à tous ces critères. » |
| EF-3.3-4 | usager | — | Ouvrir `/registre-usagers` | **Refus** : la recherche ne s'ouvre pas. |

### 3.4 — Historique des modifications (auteur, date, heure) · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-3.4-1 | pilote | Fiche `{fiche}` | Ouvrir l'historique de la fiche | « Version 1 », « par agent.inscription », colonnes « Avant » / « Après ». |
| EF-3.4-2 | intervenant | Fiche `{fiche}` | Modifier la municipalité, puis ouvrir l'historique | Une « Version 2 » porte la nouvelle adresse. |
| EF-3.4-3 | intervenant | Dossier `{sante}` | Ouvrir l'historique du dossier | Rubriques « Coordonnées », « Personne ressource »; « Téléphone modifié » par adm.leblanc. |

### 3.5 — Consignes de sécurité mises en évidence · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-3.5-1 | intervenant | Fiche `{fiche}` | Lire la fiche, puis le dossier de santé | Bandeau « consignes de sécurité en vigueur » (« Intervention à deux », « Chien non attaché ») en tête des deux écrans. |
| EF-3.5-2 | intervenant | Fiche `{fiche}` | Ajouter « Escalier extérieur sans rampe » (Risque au domicile) | « Consigne de sécurité enregistrée. », visible au bandeau. |
| EF-3.5-3 | intervenant | Fiche `{fiche}` | Retirer « Chien non attaché » avec le motif « Chien donné » | « Retirée par inf.tremblay … : Chien donné »; la consigne quitte le bandeau, reste lisible. |
| EF-3.5-4 | inscription | Fiche `{fiche}` | Lire la fiche | **Refus** : « Ajouter une consigne » n'est pas offert. |

### 3.6 — Vue chronologique et filtres · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-3.6-1 | intervenant | Dossier `{sante}` | Ouvrir la chronologie; déplier « Visite à domicile » | Cinq éléments dans l'ordre; « Note tardive » signalée; le détail se déplie sur place. |
| EF-3.6-2 | intervenant | Chronologie | Filtrer par rubrique « Plan d'intervention », puis par texte introuvable | Un seul élément (PTI version 2); puis « Aucun élément ne répond aux filtres. » |
| EF-3.6-3 | intervenant | Chronologie | Filtrer par acte « Bain », puis par service « Soins infirmiers » | « Soins infirmiers — Réalisé » seul, actes « Bain, Pansement »; puis deux éléments. |
| EF-3.6-4 | intervenant | Chronologie | Période du 2026-11-20 au 2026-11-01 | **Refus** : la date de fin est marquée invalide (`aria-invalid`). |

### 3.7 — Pièces jointes selon les droits · 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-3.7-1 | intervenant | Onglet « Documents » de `{sante}`, aucune pièce | Joindre une image JPEG comme « Document clinique » | **Refus** : « n'accepte pas ce format de fichier »; rien n'est joint. |
| EF-3.7-2 | intervenant | Idem | Joindre `resume.pdf` titré « Résumé de sortie », puis le télécharger | La pièce est listée; le téléchargement rend `resume.pdf`. |
| EF-3.7-3 | intervenant | Une pièce jointe | La retirer avec le motif « Mauvais usager » | « Retirée par inf.tremblay »; plus de téléchargement offert. |
| EF-3.7-4 | pilote | Onglet « Documents » de `{sante}` | Lire les pièces | **Refus** : lecture seule, « Joindre au dossier » n'est pas offert. |
| EF-3.7-5 | intervenant | Onglet « Documents » de `{sante}`, antivirus branché (simulé) | Joindre un PDF sain, puis un fichier infecté, puis une pièce que l'antivirus n'a pas pu analyser | « Antivirus : aucune menace détectée »; **refus** « L'antivirus a détecté une menace dans ce fichier », rien n'est joint; la pièce non analysée porte « Non analysée » et « Service antivirus indisponible ». |

Reste : compte de stockage réel (QR-19, externe); durées par catégorie documentaire à fixer par l'établissement (Q-16.19 — mécanisme livré, ADR-0138); antivirus retenu par l'organisme (ClamAV éprouvé en conteneur, D-11, ADR-0094). Le verdict antivirus à l'écran est éprouvé par EF-3.7-5.

### 3.8 — Export complet du dossier · 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-3.8-1 | pilote | Onglet « Documents » de `{fiche}` | « Exporter le dossier » (archive) | Fichier `dossier-{fiche}-2026-11-20.zip`; « Dossier exporté » avec l'empreinte SHA-256 de l'archive. |
| EF-3.8-2 | pilote | Onglet « Documents » de `{fiche}` | Choisir FHIR R4, exporter | Fichier `….fhir.json`; empreinte du Bundle annoncée. |
| EF-3.8-3 | pilote | Onglet « Documents » de `{refuse}` | Exporter | **Refus** en clair : « L'export du dossier a échoué », « Vous n'avez pas la permission d'exporter ce dossier ». |
| EF-3.8-4 | intervenant | Onglet « Documents » de `{fiche}` | Lire l'onglet | **Refus** : « Exporter le dossier » n'est pas offert. |
| EF-3.8-5 | administration | `/conservation`; durée et lieu d'archivage non déclarés (ADR-0138) | Lire les réglages d'archivage; consigner une règle « Archiver » de 120 mois | « Non déclaré », « L'archivage est refusé tant que ces réglages manquent »; **refus** : les réglages d'archivage de l'établissement sont incomplets. |

Reste : format d'archivage à confirmer (question 3.8 : PDF/A, FHIR, CDA); valeurs de durée et de lieu d'archivage à déclarer par l'établissement (Q-16.19 — réglables depuis ADR-0138, refus éprouvé par EF-3.8-5); entrepôt d'archives réel (ADR-0133).

---

## Section 4 — Documentation clinique

### 4.1 — Documentation selon le rôle et le champ d'exercice · 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-4.1-1 | administration | `/regles-de-consignation` | Définir une règle pour un formulaire retiré, puis pour « Grille de risque de chute » | **Refus** : « n'existe pas au catalogue »; puis la règle est listée. |
| EF-4.1-2 | intervenant | Dossier `{dossier}`, un seul type de note permis | Lire la liste « Nature » | Seul « Appel téléphonique » est proposé. |
| EF-4.1-3 | intervenant | Dossier `{dossier}`, aucun type permis | Lire le bloc de consignation | « Aucun type de note ne vous est permis ». |
| EF-4.1-4 | intervenant | — | Ouvrir `/regles-de-consignation` | **Refus** : l'écran ne s'ouvre pas. |
| EF-4.1-5 | intervenant | Dossier de santé `{sante}`; la règle ouvre au champ d'exercice les allergies et les consultations seulement (US-452) | Lire les problèmes, les allergies, la médication | Problèmes et médication lus, sans « Consigner un problème » ni « Consigner un médicament » ni « Arrêter »; « Consigner une allergie » offert. |
| EF-4.1-6 | intervenant | Dossier de santé `{sante}`, Tiotropium prévu au profil (addenda no 1, réponse 40; ADR-0176) | Documenter la prise prévue sans dose, puis donnée « 1 inhalation »; consigner une prise non donnée « Refus : nausées »; corriger la prise donnée par addendum | **Refus** : « Indiquez le médicament et, selon l'issue, l'heure et la dose, ou le motif. »; « Administration consignée. », la prise prévue « Documentée »; la donnée « Corrigée par addendum », l'addendum et son motif lisibles; la carte dit que le circuit pharmaceutique n'est pas tenu ici. |

Reste : confirmation de l'organisme (D-02) — quels éléments sont des « observations » et quel partage des champs d'exercice il retient; rien n'est semé. La règle par champ d'exercice est éprouvée par EF-4.1-1 et EF-4.1-5.

### 4.2 — Plans (PTI, PI, PII, PSI…) · 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-4.2-1 | intervenant | `/plans-d-intervention` | Ouvrir les plans de Boucher, Sophie, lire « PTI — soins de plaie » | « Version 2 — En vigueur », « Version 1 — Remplacée », « 1 ajouté, 1 modifié ». |
| EF-4.2-2 | intervenant | Ouverture d'un plan | PTI avec un partenaire hors établissement, puis PSI | **Refus** : « n'engage pas de partenaire hors de l'établissement »; le PSI s'enregistre en version 1, partenaire nommé. |
| EF-4.2-3 | intervenant | PTI lu | Réviser : élément 1 atteint, élément 2 cessé (motif) | « Version 3 enregistrée. », « 1 atteint, 1 cessé ». |
| EF-4.2-4 | pilote | PTI lu | Lire | **Refus** : ni « Ouvrir un plan » ni « Réviser le plan ». |
| EF-4.2-5 | intervenant | PTI lu (découle de la demande urgente de Boucher, Sophie) | Suivre le lien de la demande, puis celui du plan issu; ouvrir un PI en choisissant la même demande | Le plan nomme « Soins infirmiers — Soins de plaie… »; la demande liste « Plans d’intervention issus de la demande » et le lien ramène au PTI; le PI s'enregistre (« Plan ouvert, version 1 enregistrée. ») et nomme sa demande. |
| EF-4.2-6 | pilote | `/parametrage/types-de-plan` (US-579), aucun gabarit importé | Choisir le gabarit de départ du PTI (`telesoin/gabarits-de-plan/pti-oiiq.json`), lire l'aperçu, importer, l'activer pour le PTI | « Aucun gabarit importé »; l'aperçu dit les rubriques obligatoires et « À confirmer par l'organisme »; « version 1 » importée; « Suit « Plan thérapeutique infirmier (PTI) — structure OIIQ », version 1. » |
| EF-4.2-7 | intervenant | PSI ouvert (Boucher, Sophie), aucun partenaire nommé | Nommer « EÉSAD de la Côte » au plan, rôle « Aide à l’hygiène », puis lui ouvrir le plan en lecture seule jusqu’au 2027-03-01 | « Aucun partenaire externe n’est nommé à ce plan. »; « Rôle au plan : Aide à l’hygiène », « Aucun accès ouvert »; puis l’accès « En vigueur » (addenda 1, Q18; ADR-0178). |
| EF-4.2-8 | intervenant | PTI lu, version 2 en vigueur (addenda no 1, réponse 19; ADR-0179) | « Remettre le plan à l'usager » : choisir « English », produire le PDF | « La version 2 »; le navigateur reçoit « plan-d-intervention-v2.pdf »; « Plan produit : plan-d-intervention-v2.pdf. » |

Reste : confirmation par l'organisme que les gabarits de départ (PTI de l'OIIQ, PII et PSI ministériels) reproduisent ses formats normés (point ambigu 4.2), externe; inscriptions en registre absentes de la lecture mobile hors ligne. L'import et l'activation d'un gabarit sont éprouvés par EF-4.2-6.

### 4.3 — Formulaires configurables (obligatoires, listes, calculs, conditions, validations croisées) · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-4.3-1 | pilote | `/questionnaires`, « Essoufflement quotidien » | Ajouter une section et la validation croisée `somme(SURFACE) <= 30`, enregistrer | « Sections et validations enregistrées. » |
| EF-4.3-2 | intervenant | Dossier `{dossier}`, « Suivi des plaies » ouvert | Deux plaies de 12 et 25 cm², finaliser | Calcul « 37 »; **refus** : « La surface totale dépasse 30 cm² ». |
| EF-4.3-3 | intervenant | Idem | Corriger à 15, cocher « Écoulement », remplir le champ apparu, finaliser | Le champ conditionnel « Avis demandé au médecin (obligatoire) » apparaît; la fiche est finalisée. |
| EF-4.3-4 | usager | — | Ouvrir `/questionnaires` | **Refus** : la conception ne s'ouvre pas. |

### 4.4 — Préremplissage avec provenance · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-4.4-1 | intervenant | Dossier `{dossier}` | Ouvrir « Suivi des plaies » | Date de naissance préremplie « 1940-03-01 », « Prérempli depuis : Date de naissance (fiche de l'usager) », liée au champ; âge calculé « 86 ». |
| EF-4.4-2 | intervenant | Saisie préremplie | Compléter et finaliser | La fiche relue porte « prérempli depuis ». |
| EF-4.4-3 | inscription | `/imports-rsipa`, gabarit d'hypothèse en vigueur; Sophie Boucher et Marc Gagnon au registre (addenda no 1, réponse 13; ADR-0177) | Essayer un fichier sans évaluation, puis l'export fictif « export-rsipa-2026-11.csv » (une ligne sûre, une ambiguë, une au profil 15); trancher la ligne 3 pour Marc Gagnon; verser | **Refus** : « Le fichier ne porte aucune évaluation après son en-tête. »; compte rendu « 3 ligne(s) : 1 à verser, 0 déjà versée(s), 1 ambiguë(s), 1 rejetée(s). », motif « Le profil ISO-SMAF n’est pas un entier de 1 à 14. »; puis « 2 évaluation(s) versée(s) aux dossiers. » |
| EF-4.4-4 | inscription | `/imports-rsipa`, gabarit d'hypothèse en vigueur | « Décrire le format » sans NAM ni identifiant source, enregistrer; puis colonne NAM « No RAMQ », séparateur virgule, motif « Export réel reçu de l'organisme » | **Refus** : « Indiquez le système source, l’en-tête du jour et du profil, celui du NAM ou de l’identifiant source, et le motif. »; puis « Version 1 du format enregistrée. », « Format en vigueur : Version 1 ». |

### 4.5 — Saisie progressive, brouillon, reprise · 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-4.5-1 | intervenant | Dossier `{dossier}` | Écrire une note, attendre, recharger, reprendre le brouillon | « Brouillon enregistré à »; après rechargement, « Brouillon repris » avec le texte. |
| EF-4.5-2 | intervenant | Note non enregistrée | Quitter l'écran | Boîte « Quitter sans perdre votre note ? »; « Rester sur la page » garde la saisie. |
| EF-4.5-3 | intervenant | « Suivi des plaies » ouvert | Saisir, recharger, reprendre, abandonner | « Saisies en cours » après rechargement; valeur reprise; « abandonnée ». |
| EF-4.5-4 | — | — | Brouillon chiffré sur appareil réel (Keychain, Keystore) | **NA** : démonstration sur appareil réel, hors navigateur (colonne « Reste »). |

### 4.6 — Notes tardives, addendas, corrections sans masquer l'original · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-4.6-1 | intervenant | Une note tardive avec addenda | Lire la note; ouvrir « Ajouter un addenda » vide, puis le remplir | « Note tardive », « 2 jours après », addenda listé; bouton désactivé sans texte; l'addenda envoyé est le texte saisi. |
| EF-4.6-2 | intervenant | Note dont la correction exige un motif | « Rectifier » sans motif, puis avec motif | Le texte original reste affiché dans la boîte; **refus** : « Rectifier » désactivé sans motif; puis envoi du texte et du motif. |
| EF-4.6-3 | intervenant | Une note et ses deux rectifications | Lire les notes | L'originale reste listée, sans motif; la rectification dit son motif. |

### 4.7 — Correction associée à son auteur, sa date et son motif · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-4.7-1 | intervenant | Fiche « Grille de risque de chute » remplie | Corriger sans motif, puis avec « Chute rapportée par la fille » | **Refus** : « Le motif de la correction est obligatoire pour ce formulaire. »; puis « Corrigée par une fiche plus récente », l'originale lisible. |
| EF-4.7-2 | intervenant | Rectifications ancienne et motivée | Lire les notes | « Motif : Symptôme omis à la saisie »; « Motif : non consigné (antérieur) ». |
| EF-4.7-3 | intervenant | Note à motif facultatif | Rectifier sans motif | L'envoi porte `motif: null` : la règle configurée l'autorise. |

### 4.8 — Signature, approbation, cosignature · 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-4.8-1 | intervenant | PTI à signer | « Signer le document », confirmer son identité | « Signé — cosignature attendue », signataire et empreinte SHA-256 affichés. |
| EF-4.8-2 | pilote | `/signatures` | Ouvrir « Évaluation de plaie », cosigner | « Cosignature faite par Marc Pilote ». |
| EF-4.8-3 | pilote | Document à cosigner | Refuser sans motif, puis avec « Objectif imprécis » | **Refus** : « Indiquez le motif du refus »; puis « Refusé — à corriger par ajout ». |
| EF-4.8-4 | administration | `/signatures/regles` | Publier une règle sans motif, puis avec motif | **Refus** : « Indiquez le motif du changement »; puis la version publiée est listée. |
| EF-4.8-5 | intervenant | Version 1 du PTI signée et cosignée, scellée par VinaSign (ADR-0093) | Lire la version 1, « Vérifier la signature » | « Contenu intact »; chaque acte : sceau valide (VinaSign), horodaté par une autorité tierce, niveau CAdES-B-T. |
| EF-4.8-6 | intervenant | PTI de Boucher, Sophie, règle exigeant la signature personnelle (ADR-0126); VinaSign simulé | Signer le document, confirmer son identité, signer dans la fenêtre de VinaSign; vérifier la signature | « exige la signature personnelle dans VinaSign (niveau renforce) »; fenêtre « Signer avec VinaSign »; « Signé — cosignature attendue »; la vérification dit « signé en personne dans VinaSign le 2026-11-26 10:00 (enveloppe …) ». |
| EF-4.8-7 | pilote | PSI de Boucher, Sophie, circuit propre au type PSI (US-556, ADR-0173) : 2 cosignatures du pilotage (une donnée par Lise Lavoie), puis approbation par l'équipe de soins à domicile | Ouvrir le PSI depuis la file, cosigner, confirmer son identité | « 1. Cosignature — Pilotage clinique ×2 : 1 signature(s) sur 2 — ouverte, en attente »; après la cosignature, l'étape 1 est « faite » (2 sur 2) et l'étape 2 « ouverte, en attente ». |
| EF-4.8-8 | administration | `/parametres`, VinaSign non configuré sur la plateforme (US-636, ADR-0242) | Lire la voie de « Signature des actes et du manifeste d'export » et les voies proposées | « en vigueur : Selon la configuration de la plateforme »; seules « Selon la configuration de la plateforme » et « Signature interne de Télésoin » sont proposées — VinaSign ne l'est pas. |
| EF-4.8-9 | administration | `/parametres`, VinaSign configuré sur la plateforme (US-636, ADR-0242) | Choisir « VinaSign » pour « Signature des actes et du manifeste d'export », « Fixer » | « Signature des actes et du manifeste d'export vaut VinaSign. »; « en vigueur : VinaSign »; l'historique nomme la valeur fixée. |

Reste : niveau de signature au sens de la LCCJTI non décidé (le sceau VinaSign est un cachet de plateforme horodaté,
non une signature personnelle certifiée); démonstration de l'écran sur la pile réelle.

### 4.9 — Outils selon profession, rôle, service, programme, territoire, contexte · 🟡

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-4.9-1 | intervenant | Ouverture d'un plan | Lire les types non proposés; déclarer le contexte « Visite à domicile » | Le PI n'est pas proposé, avec sa raison; le PII devient proposé. |
| EF-4.9-2 | pilote | `/parametrage/types-de-plan` (US-579), ciblage | Cibler le PTI (infirmière, téléconsultation); puis un code inconnu | Le ciblage est listé; **refus** : « PLOMBIER » nommé dans le message. |
| EF-4.9-3 | intervenant | Dossier `{dossier}` | Lire les gabarits de note, déclarer le contexte « DOMICILE » | 2 gabarits, puis 3 : « Visite à domicile — constat et suite » n'apparaît qu'avec le contexte. |
| EF-4.9-4 | intervenant | Dossier `{dossier}` | Chercher « Suivi des plaies » avant et après le contexte « DOMICILE » | Absent avant, proposé après. |

Reste : validation par l'organisme de la profession déclarée au profil.

### 4.10 — Créer, modifier, tester, publier, versionner, retirer les outils cliniques · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-4.10-1 | pilote | `/questionnaires`, « Essoufflement quotidien » | Essayer en bac à sable avec une date de naissance | « Verdict du serveur » nommant le calcul « AGE ». |
| EF-4.10-2 | pilote | Version 1 publiée | Retirer la version 1 avec le motif « Remplacée par l'échelle validée » | « Version 1 retirée », motif conservé. |
| EF-4.10-3 | pilote | `/questionnaires`, gabarits de notes | Définir « Évaluation du risque de chute », l'essayer sans publier, le publier, puis le retirer avec le motif « Remplacé par la grille validée » | « La version 1 serait publiée », puis « version 1 », puis « version 1) — retiré » et le motif conservé. |

### 4.11 — Évolution des plans dans le temps · ✅

| Cas | Compte | Préconditions | Actions | Résultat attendu |
|---|---|---|---|---|
| EF-4.11-1 | intervenant | PTI lu | « Lire la version 1 » | « Version 1 — Remplacée, en vigueur le … ». |
| EF-4.11-2 | intervenant | PTI lu | Comparer la version 1 à la version 2 | « Modifié : Cicatrisation complète de la plaie », l'avant et l'après de l'objectif, « Ajouté : Prévenir les chutes à domicile ». |
| EF-4.11-3 | intervenant | PTI révisé (version 3) | Comparer la version 2 à la version 3 | « Atteint : … », « Cessé : … », « Motif de cessation — avant : (vide); après : Hébergement en CHSLD ». |

---

## Synthèse — critère → cas → résultat

Résultat : ✅ = essai exécuté et vert; NA = non applicable, essai déclaré et sauté avec son motif. Exécution du
2026-11-28 : `E2E_PORT=4319 npx playwright test --project=exigences e2e/exigences/fonctionnelles/sections-01-a-04.spec.ts`
— **112 essais réussis** : 110 cas verts, l'essai de cohérence (matrice ↔ cas écrits ↔ données) et un essai de plus,
déjà compté ainsi le 2026-11-24. 5 cas non applicables sont sautés.

| Critère | État matrice | Cas | Résultat |
|---|---|---|---|
| 1.1 | ✅ | EF-1.1-1 à 3; EF-1.1-4 (NA) | 3 ✅, 1 NA |
| 1.2 | 🟡 | EF-1.2-1 à 7 | 7 ✅ |
| 1.3 | ✅ | EF-1.3-1 à 3; EF-1.3-4 (NA) | 3 ✅, 1 NA |
| 2.1 | ✅ | EF-2.1-1 à 3; EF-2.1-4 (NA) | 3 ✅, 1 NA |
| 2.2 | ✅ | EF-2.2-1 à 4 | 4 ✅ |
| 2.3 | ✅ | EF-2.3-1 à 4 | 4 ✅ |
| 2.4 | ✅ | EF-2.4-1 à 4 | 4 ✅ |
| 2.5 | ✅ | EF-2.5-1 à 5 | 5 ✅ |
| 2.6 | ✅ | EF-2.6-1, 2; EF-2.6-3, 4 (NA) | 2 ✅, 2 NA |
| 2.7 | ✅ | EF-2.7-1 à 4 | 4 ✅ |
| 3.1 | 🟡 | EF-3.1-1 à 8 | 8 ✅ |
| 3.2 | ✅ | EF-3.2-1 à 9 | 9 ✅ |
| 3.3 | ✅ | EF-3.3-1 à 4 | 4 ✅ |
| 3.4 | ✅ | EF-3.4-1 à 3 | 3 ✅ |
| 3.5 | ✅ | EF-3.5-1 à 4 | 4 ✅ |
| 3.6 | ✅ | EF-3.6-1 à 4 | 4 ✅ |
| 3.7 | 🟡 | EF-3.7-1 à 5 | 5 ✅ |
| 3.8 | 🟡 | EF-3.8-1 à 5 | 5 ✅ |
| 4.1 | 🟡 | EF-4.1-1 à 5 | 5 ✅ |
| 4.2 | 🟡 | EF-4.2-1 à 8 | 8 ✅ |
| 4.3 | ✅ | EF-4.3-1 à 4 | 4 ✅ |
| 4.4 | ✅ | EF-4.4-1 à 4 | 4 ✅ |
| 4.5 | 🟡 | EF-4.5-1 à 3; EF-4.5-4 (NA) | 3 ✅, 1 NA |
| 4.6 | ✅ | EF-4.6-1 à 3 | 3 ✅ |
| 4.7 | ✅ | EF-4.7-1 à 3 | 3 ✅ |
| 4.8 | 🟡 | EF-4.8-1 à 6 | 6 ✅ |
| 4.9 | 🟡 | EF-4.9-1 à 4 | 4 ✅ |
| 4.10 | ✅ | EF-4.10-1 à 3 | 3 ✅ |
| 4.11 | ✅ | EF-4.11-1 à 3 | 3 ✅ |
| **Total** | 20 ✅ · 9 🟡 | **116 cas**, dont 6 NA | **110 ✅ · 6 NA** |
