# Formation et transfert de connaissances

> Livrable documentaire du Devis, critères **15.1, 15.2, 15.4, 15.5, 15.6**. Révision 2026-11-20.
> S'appuie sur le matériel **déjà produit et tenu à jour par le dépôt** : le mode d'emploi livré avec
> l'application et le guide du formateur qui en est tiré. Les durées, le calendrier, les effectifs et
> les droits d'utilisation du matériel ne sont pas inscrits : ils sont « à fixer » (§ 6). Le critère
> 15.3 (notes de version préalables) est réalisé par le lot TI 16 (ADR-0038) et n'est que cité.

| Critère | Section | Preuve dans le dépôt |
|---|---|---|
| 15.1 Formation initiale en français, par rôle; guides et outils remis; enregistrement et réutilisation | §§ 1, 2 | `docs/documentation-utilisateur/guide-du-formateur.md` (66 écrans, 13 parcours, rubriques de dépannage), produit de `telesoin-infrastructure/src/main/resources/aide/modules/*.json` (21 modules) et de `ConfigurationNavigation`, vérifié par `GuideDuFormateurTest`; aide contextuelle par écran (`application/assistance/GuideDeLApplication`) |
| 15.2 Formation et documentation lors d'une évolution substantielle | § 3 | Notes de version par rubrique et par public, publiées avant la date d'effet, lues dans « Nouveautés » (ADR-0038); notes de livraison vérifiées contre git; `05_processus_de_changement.md` |
| 15.4 Plan de transfert de connaissances | § 4 | Écrans d'administration de l'établissement (guide du formateur, module `plateforme`, `identite`, `referentiel`); ADR-0007 (rôles), ADR-0009 (modèles), ADR-0037 (accès de soutien) |
| 15.5 Environnement de formation et scénarios SAD | § 5 | Contexte Liquibase `demo` (données fictives, jamais en production); modèles de paramétrage (`GererLesModeles`, `InscrireSelonUnModele`); parcours SAD du guide; `09_deploiement.md` § 9.1 |
| 15.6 Plan de formation remis avant les activités | §§ 2, 6 | Le présent plan-cadre; engagement au § 2.4 |

---

## 1. Matériel existant

| Matériel | Contenu | Tenue à jour |
|---|---|---|
| Mode d'emploi dans l'application | Web : bouton « Mode d'emploi » de l'en-tête, ouvert sur la section de l'écran courant; guide du métier, parcours des autres métiers, questions courantes. Mobile : onglet « Compte » | Livré avec chaque version; ne montre que les modules activés et les écrans que la personne peut ouvrir |
| Guide du formateur | Une partie par module; pour chaque écran : emplacement, rôles qui l'ouvrent, usage, règles, difficultés courantes; 13 parcours métier; dépannage | **Produit, jamais écrit à la main** : `GuideDuFormateurTest` échoue s'il ne correspond plus au mode d'emploi ou à la navigation, et donne la commande qui le régénère |
| Guide de l'application (assistant d'usage) | Répond aux questions d'usage à partir du mode d'emploi, en citant la section | Moteur local par défaut, rien ne sort ([15](15_declaration_de_l_intelligence_artificielle.md)) |
| Notes de version | Nouveautés, modifications, impacts connus, actions attendues, par public | Publiées avant la date d'effet (ADR-0038) |

Le guide du formateur s'adresse au technicien de l'organisme qui forme et soutient les utilisateurs
(Contrat 0.01.08 a), et il est rédigé en français (Contrat 10.03).

---

## 2. Plan-cadre de formation (15.1, 15.6)

### 2.1 Clientèles et contenus

Les rôles du guide du formateur (« Ouvert à ») sont regroupés selon les clientèles du Devis (pilotes,
super-utilisateurs, équipes techniques).

| Clientèle (Devis 15.1) | Rôles de la solution concernés | Contenu (parties du guide du formateur) |
|---|---|---|
| Pilotes de la solution | Administration des comptes, Pilotage clinique | Socle de la plateforme (journal, utilisation, paramètres, gouvernance de l'IA, événements de sécurité, données de l'établissement, accès de soutien, cycles de vie, destruction); Identité et accès; Référentiels; Organisation; Conservation; parcours « Ouvrir et fermer les accès », « Se connecter par le service d'identités » |
| Super-utilisateurs (formateurs internes, soutien de premier niveau) | Intervenant clinique, Pilotage clinique, Inscription au suivi, Gestion du parc | Tous les modules activés de l'établissement, parcours métier, rubriques de dépannage |
| Équipes techniques de l'organisme | Extraction des données; responsables TI et sécurité | Rapports et dictionnaire de données, extraction, export des données, journal et son export, fiche réseau (`11_fiche_reseau`), fédération d'identité (ADR-0025), surveillance des interfaces |
| Utilisateurs finaux (si l'organisme le demande) | Intervenant clinique, Partenaire du réseau, Personnel de milieu de vie, Proche aidant, Personne suivie | Écrans et parcours de leur rôle |

Un établissement qui n'a pas activé un module ne voit ni ses écrans ni leur documentation : chaque
session se prépare avec la **liste des modules activés** de l'établissement (registre des
établissements).

### 2.2 Prérequis

- Compte ouvert dans l'environnement de formation, avec le rôle de la clientèle.
- Poste conforme à la matrice des prérequis ([17](17_architecture_client.md) § 1); caméra et micro
  pour le module de communication.
- Pour les équipes techniques : accès aux documents d'architecture et à la description OpenAPI.

### 2.3 Mode de prestation

À distance par Microsoft Teams, ou en direct avec un formateur (exigence 15.1). L'organisme peut
**enregistrer** les sessions et **conserver et réutiliser** le matériel remis (guide du formateur en
Markdown, mode d'emploi), selon les modalités du Contrat; la licence correspondante est à fixer
(Q-15.1).

### 2.4 Engagement (à signer)

Bloc de signature : [dossier prêt à signer](24_dossier_a_signer.md), S-09.

Le SOUMISSIONNAIRE remet, **avant le début des activités de formation**, le plan détaillé précisant
pour chaque clientèle : contenus, prérequis, durée, mode de prestation, matériel fourni et calendrier
(15.6). La durée et le calendrier de chaque session sont à fixer avec l'organisme (Q-15.6).

---

## 3. Évolutions de la solution (15.2)

| Étape | Mécanisme |
|---|---|
| Qualifier le changement | Un changement qui modifie substantiellement les processus de travail est **majeur** ([05](05_processus_de_changement.md) § 1) |
| Documenter avant la mise à jour | Note de version publiée avant la date d'effet, rubrique « actions attendues » par public (ADR-0038) |
| Mettre à jour la documentation | Le mode d'emploi est livré avec la version; le guide du formateur est régénéré **dans le même changement** (porte `GuideDuFormateurTest`) |
| Former ou accompagner | Session ciblée sur les écrans et parcours modifiés, pour les clientèles touchées; sans frais additionnels lorsque prévu au Contrat (engagement à signer — [dossier](24_dossier_a_signer.md), S-08) |

---

## 4. Plan de transfert de connaissances (15.4)

Objet : permettre aux personnes désignées par l'organisme d'assumer **la gouvernance du service, le
paramétrage fonctionnel autorisé, la gestion des accès, le soutien de premier niveau et la
surveillance des interfaces**, sans leur transférer l'exploitation technique ni le maintien en
condition opérationnelle.

| Responsabilité transférée | Ce qu'il faut savoir faire | Support dans la solution | Validation proposée |
|---|---|---|---|
| Gouvernance du service | Lire l'utilisation de la plateforme, les rapports, le journal; décider des modules et des autorisations d'IA; recevoir notes de version et rapports | Écrans `/utilisation`, `/rapports`, `/journal`, `/gouvernance-ia`, `/nouveautes` | Exercice : produire un export du journal et lire l'inventaire de l'IA |
| Paramétrage fonctionnel autorisé | Référentiels (import CSV avec aperçu et simulation), rôles, paramètres, formulaires, cycles de vie, organisation, règles de signature et de consignation, conservation | Écrans `/referentiels`, `/roles`, `/parametres`, `/questionnaires`, `/cycles-de-vie`, `/organisation`, `/signatures/regles`, `/regles-de-consignation`, `/conservation` | Exercice dans Test/Formation : modifier un référentiel et une règle, constater l'historique |
| Gestion des accès | Ouvrir, modifier, fermer les comptes; rôles; connexion institutionnelle; approuver ou refuser un accès de soutien | Écrans `/administration`, `/roles`, `/soutien`; parcours « Ouvrir et fermer les accès » | Exercice : cycle complet d'un compte et d'un accès de soutien |
| Soutien de premier niveau | Répondre aux questions d'usage; reconnaître un refus d'écran, une session fermée, une demande de reconfirmation d'identité; ouvrir un billet au soutien du SOUMISSIONNAIRE | Guide du formateur (dépannage), mode d'emploi, processus de soutien ([12](12_soutien_incidents_et_mco.md) § 1) | Revue de cas fréquents |
| Surveillance des interfaces | Suivre l'état des échanges, reconnaître un rejet et le signaler | Interfaces existantes : [10](10_gouvernance_raci_tiers_et_composantes.md) § 6; écran « Suivi des interfaces » (`/interfaces`, ADR-0063 : succès, erreurs, rejets, reprises, volumes, délais et alertes) | Démonstration de l'écran et d'un rejet repris, au bac à sable HL7 |

Hors transfert (reste au SOUMISSIONNAIRE) : hébergement, déploiements, sauvegardes, correctifs,
supervision technique, secrets ([10](10_gouvernance_raci_tiers_et_composantes.md) § 2).

Déroulement proposé : désignation des personnes par l'organisme → sessions par responsabilité →
exercices dans Test/Formation → période d'accompagnement → attestation de fin de transfert. Les
personnes, durées et critères d'achèvement sont à fixer (Q-15.4).

---

## 5. Environnement de formation (15.5)

- **Environnement** : le Test/Formation exigé par 13.14, séparé de la production (données,
  identités, secrets); aucun environnement hébergé n'existe aujourd'hui (13.14 🏗️).
- **Données** : fictives. La base porte un contexte de démonstration (Liquibase `demo`) qui n'est
  jamais chargé en production; un bandeau d'environnement est affiché hors production
  (`TELESOIN_ENVIRONNEMENT`, `telesoin/README.md` § 5).
- **Paramétrage** : un modèle de paramétrage capturé d'un établissement pilote s'applique à
  l'environnement de formation (idempotent), pour reproduire la configuration de l'organisme.
- **Scénarios SAD** : parcours du guide déjà rédigés — « Recevoir et orienter une demande de
  services », « Tenir l'horaire et les absences d'une équipe », « Confier une demande à un
  partenaire », « Confirmer et corriger un service rendu ». Les
  processus SAD encore à réaliser (routes, mobilité hors ligne de l'intervenant, I-CLSC) n'ont pas de
  scénario; un jeu de données fictives propre au SAD est à constituer (Q-15.5).

---

## 6. Points à fixer

| Réf. | Point | Qui |
|---|---|---|
| Q-15.1 | Licence d'enregistrement et de réutilisation du matériel par l'organisme; plateforme Teams de l'organisme ou du soumissionnaire | Organisme et soumissionnaire |
| Q-15.4 | Personnes désignées pour le transfert, durées, critères d'achèvement | Organisme |
| Q-15.5 | Jeu de données fictives SAD et scénarios représentatifs des processus configurés pour l'organisme | Organisme (processus), soumissionnaire (données) |
| Q-15.6 | Effectifs par clientèle, durée et calendrier des sessions | Organisme, puis soumissionnaire |
