# Accès privilégiés, inventaire des comptes et des secrets, avis de vulnérabilité

> Livrable documentaire du Devis, critères **18.10** (procédure de gestion des accès privilégiés),
> **18.11** (inventaire des comptes, changement des mots de passe avant la mise en service) et
> **16.6** (avis de vulnérabilité importante). État des attestations **16.1** (TGV) et **16.2**
> (essai d'intrusion), qu'aucun document ne peut remplacer. Révision 2026-11-20. Fondé sur le code
> et la configuration; ce qui relève de l'hébergeur (coffre, bastion) est marqué « à confirmer par
> l'hébergeur ». Aucun identifiant réel ni aucun secret n'est inscrit ici.

| Critère | Section | Preuve dans le dépôt |
|---|---|---|
| 18.10 Comptes racines, administrateurs, accès d'urgence, double approbation, voûte | § 1 | ADR-0025 (`AccesLocalAutorise`, motifs URGENCE / EXPLOITATION / CONTINUITE, revue au plus dans l'année; second facteur imposé aux comptes privilégiés); ADR-0037 (accès de soutien); `infrastructure/securite/CoffreParVariablesDEnvironnement`; `02_architecture/09_deploiement.md` § 9.2 (bastion proposé) |
| 18.11 Inventaire des comptes, mots de passe changés avant la mise en service | § 2 | `domain/identite/CompteUtilisateur` (`motDePasseAChanger`), `PolitiqueDAuthentification`; `application.yml` (profils, valeurs de repli); `docker-compose.yml`, `.env.exemple`; Liquibase `028` (compte d'exploitation sous le seul contexte `demo`) |
| 16.6 Avis de vulnérabilité importante | § 3 | [03](03_gestion_des_vulnerabilites_et_correctifs.md) §§ 4-7 (classement, délais, rapport à chaque critique), [04](04_registre_des_correctifs.md) |
| 16.1, 16.2 Attestations | § 4 | Aucune |

---

## 1. Procédure de gestion des accès privilégiés (18.10)

### 1.1 Catégories de comptes privilégiés

| Catégorie | Où | Contrôles réalisés | Contrôles à mettre en service |
|---|---|---|---|
| Exploitant de la plateforme (`ROLE_TS_SUPER_ADMIN`) | Application, hors des établissements clients (QR-22) | Second facteur imposé; aucun rôle clinique; actes journalisés au journal plateforme | Inventaire et revue (§ 1.3) |
| Administration d'un établissement (`ROLE_TS_ADMINISTRATION`) | Application, par établissement | Second facteur imposé, ou MFA attestée par le fournisseur d'identités (`amr`); réauthentification avant toute modification d'administration (ADR-0025) | Revue par l'établissement |
| Accès local autorisé (exception à la connexion institutionnelle) | Application | Motif fermé (URGENCE, EXPLOITATION, CONTINUITE), justification écrite, auteur, échéance de revue au plus d'un an; échu, il ne dispense plus de rien; journalisé `ADMINISTRER_LES_ACCES_LOCAUX` | Seconde approbation (§ 1.2) |
| Accès de soutien aux données d'un établissement | Application | Demande motivée avec référence de billet, approuvée par l'établissement, bornée par son plafond, révocable, vérifiée à chaque requête, journalisée (ADR-0037) | — |
| Comptes racines de l'infrastructure (console de l'hébergeur, hôtes, base) | Azure (Entra ID, abonnement; ADR-0133) | — | Rôles permanents supprimés au profit de PIM (juste-à-temps, MFA, double approbation); clés d'accès partagé des comptes de stockage désactivées; à mettre en place à l'ouverture de l'abonnement ⛔ |
| Comptes d'accès d'urgence (« bris de glace ») de l'infrastructure | Hébergeur, coffre | — | Comptes distincts, scellés dans le coffre |
| Accès d'administration de l'infrastructure | Azure Bastion (enregistrement des sessions) et PIM, juste-à-temps, MFA (ADR-0133) | — | À mettre en place sur l'abonnement ⛔; conservation des sessions (Q-16.7b) |

### 1.2 Utilisation d'un compte racine ou d'accès d'urgence — deux niveaux d'approbation

Le logiciel ne porte pas cette seconde approbation : ADR-0025 la renvoie explicitement à la présente
procédure.

| # | Étape | Qui |
|---:|---|---|
| 1 | Demande écrite : motif, billet ou incident lié, durée, opérations prévues | Demandeur (exploitation) |
| 2 | **Première approbation** | Responsable de l'exploitation du SOUMISSIONNAIRE |
| 3 | **Seconde approbation**, par une personne distincte | RSI-F (ou, si l'organisme l'exige, son représentant : Q-18.10a) |
| 4 | Ouverture : secret retiré du coffre, accès borné dans le temps, session enregistrée | Exploitation |
| 5 | Clôture : secret renouvelé dans le coffre, compte rendu au registre | Exploitation |
| 6 | Information de l'organisme si des données de l'organisme ont pu être lues | Gestionnaire de service |

**Urgence vitale de service** (niveau 1, approbateur injoignable) : l'ouverture avec une seule
approbation, suivie d'une approbation a posteriori, est une **exception à faire accepter** par
l'organisme (Q-18.10b); elle n'est pas présumée.

### 1.3 Inventaire et revue périodique

- Inventaire des comptes privilégiés applicatifs : extrait de l'application (rôles, accès locaux
  autorisés et leur échéance) et inventaire des comptes d'infrastructure tenu par l'exploitation.
- Revue : les accès locaux autorisés portent leur propre échéance (≤ 1 an); la **fréquence de revue
  des autres comptes privilégiés est à fixer** (Q-18.10c).

### 1.4 Voûte des secrets

- La plateforme lit ses secrets dans son environnement, injectés par l'orchestrateur depuis le coffre
  de l'exploitant; elle ne les écrit nulle part; un secret renouvelé prend effet au redémarrage
  (`CoffreParVariablesDEnvironnement`). Les secrets de client OIDC sont désignés par établissement par
  `env:NOM`, jamais saisis en clair (ADR-0025).
- Le coffre lui-même est **Azure Key Vault Premium**, Canada Central (ADR-0133; adaptateur d'ADR-0060); journal
  d'accès et rotation à régler sur l'abonnement ⛔. Le déploiement sur serveur unique ne fournit qu'un fichier
  `.env` en `chmod 600`, sans rotation tracée (`docs/deploiement/01-ovh-vps.md` § 18).

---

## 2. Inventaire des comptes et des secrets; changement avant la mise en service (18.11)

### 2.1 Comptes de l'application

| Type | Création en production | Mot de passe |
|---|---|---|
| Comptes du personnel (connexion institutionnelle) | Par l'administration de l'établissement | Aucun mot de passe local : géré par le service d'identités de l'établissement (ADR-0025) |
| Comptes locaux (usagers, proches, milieux de vie, accès locaux autorisés) | Par l'administration de l'établissement | Mot de passe provisoire **à changer à la première connexion** (`CompteUtilisateur.motDePasseAChanger`), politique ≥ 12 caractères paramétrable (DYN-05) |
| Exploitant de la plateforme | Amorcé au premier démarrage depuis l'environnement (`TELESOIN_EXPLOITANT_INITIAL`, `TELESOIN_EXPLOITANT_MOT_DE_PASSE_PROVISOIRE`) : idempotent, rôle d'exploitant seul, mot de passe provisoire soumis à la politique, journalisé (ADR-0053). Le compte du contexte `demo` (Liquibase `028-compte-exploitant`) n'existe pas en production | Retirer les variables du `.env` après la première connexion; second facteur à activer |
| Comptes de démonstration | **Jamais en production** : contexte Liquibase `demo` seulement; `TELESOIN_CONTEXTES_BD` vide en production | Mot de passe commun connu (README) : n'existe que hors production |

### 2.2 Comptes techniques et secrets

Tous sont fournis par l'environnement; aucun n'est versionné (`.env` ignoré, `.env.exemple` modèle).

| Secret ou compte technique | Variable | Valeur de repli dans le dépôt | Comportement en production | Action avant la mise en service |
|---|---|---|---|---|
| Compte de base de données | `TELESOIN_BD_UTILISATEUR`, `TELESOIN_BD_MOTDEPASSE` | Utilisateur `telesoin` par défaut; mot de passe **sans repli** (la pile refuse de démarrer) | Profil `prod` : aucun repli | Deux mots de passe générés, uniques par environnement : propriétaire du schéma (migrations) et compte d'exécution de l'API (`TELESOIN_BD_EXECUTION_*`, sans repli), séparés depuis l'ADR-0114 |
| Clé et secret du serveur média | `TELESOIN_MEDIA_CLE`, `TELESOIN_MEDIA_SECRET` | Clé `devkey` dans `.env.exemple` seulement (développement); `docker-compose.yml` exige les deux du `.env` (`:?`) | Profil `prod` : aucun repli dans `application.yml`; démarrage refusé sans eux (`SecretsDeProductionSansRepliTest`) | Clé propre à l'environnement; secret ≥ 32 octets |
| Secret du relais TURN | `TELESOIN_RELAIS_SECRET` | Vide (aucun relais) | Exigé dès qu'une adresse de relais est fournie (ADR-0048) | Générer ≥ 32 octets |
| Sel de pseudonymisation des extractions | Au coffre de clés, un par établissement (ADR-0101); `TELESOIN_SEL_PSEUDONYMISATION` en développement seulement | `sel-de-developpement-non-secret` sans coffre et hors profil `prod` seulement (version 0) | Profil `prod` : sel au coffre, enveloppé par la clé maîtresse; **démarrage refusé si la variable est définie**; la pile Docker ne la passe plus (2026-11-24, `ConfigurationDesClesTest`, `SecretsDeProductionSansRepliTest`) | Rien à fournir : généré à la première extraction; renouvellement motivé à l'écran d'exploitation des clés, consigné au registre |
| Secrets de client OIDC | `env:<NOM>` par établissement | Aucun | Lus au besoin | Un par établissement, depuis le coffre |
| Clés des moteurs d'IA distants | `ANTHROPIC_API_KEY`, `TELESOIN_ASSISTANT_CLE`, `TELESOIN_GUIDE_CLE` | Vides (règles locales) | Moteur distant non démarré sans clé | Seulement si un moteur distant est retenu (ADR-0027) |
| Relais SMTP | `spring.mail.*` | Aucun | Démarrage refusé si le canal courriel est désigné sans relais | Identifiants fournis par l'établissement |
| Clé de chiffrement des sauvegardes (serveur unique) | `TELESOIN_CLE_SAUVEGARDE` | Aucune | Sauvegarde en clair si absente (`01-ovh-vps.md` § 14) | Remplacée par le chiffrement de l'hébergeur (à confirmer) |
| Certificat et clé privée du relais | `TELESOIN_RELAIS_CERTIFICATS` | Répertoire hors dépôt | — | Certificat de l'hébergement |
| Clé d'API NVD de la CI | Coffre de la CI | — | Chaîne de livraison seulement | — |
| Comptes d'infrastructure (abonnement Azure, Flexible Server, AKS) | — | — | À relever à l'ouverture de l'abonnement ⛔ | Inventaire tenu par l'exploitation, signé avant la mise en service ([dossier](24_dossier_a_signer.md), S-17) |

### 2.3 Procédure avant la mise en service (par environnement)

1. Générer chaque secret du tableau 2.2 dans le coffre; aucun repli du dépôt ne subsiste
   (`devkey`, sel de développement, valeurs « changez-moi » de `.env.exemple`).
2. Vérifier le démarrage en profil `prod` (refus attendus sans secret média, sans adresse de retour
   fédérée, avec second facteur levé).
3. Amorcer le compte d'exploitation par l'environnement (ADR-0053; `docs/deploiement/01-ovh-vps.md`), changer le mot de passe provisoire à la première connexion, activer le second facteur, puis retirer les variables d'amorçage.
4. Vérifier qu'aucun compte de démonstration n'existe (contexte `demo` absent).
5. Vérifier que la nature de l'environnement (`TELESOIN_ENVIRONNEMENT` : `production`, `recette`, `formation`)
   était déclarée dès le premier démarrage : elle estampille la base (journal de l'API, « Base estampillée »), et une
   instance hors production refuse ensuite toute base de production (Devis 16.12, ADR-0086, document 19).
6. Consigner l'inventaire (comptes et secrets, date de génération, responsable) et le remettre à
   l'organisme.

---

## 3. Processus d'avis de vulnérabilité importante (16.6)

La politique des vulnérabilités ([03](03_gestion_des_vulnerabilites_et_correctifs.md)) classe, trie
et corrige; elle prévoit un rapport « à chaque critique (dans les 24 h du triage, puis à la
fermeture) ». Le présent processus précise l'**avis sans délai** exigé par 16.6.

| Élément | Contenu |
|---|---|
| Déclencheur | Toute vulnérabilité classée **critique** ou **élevée** au triage (03 § 4) touchant la solution, ses dépendances, ses images ou son infrastructure, ou toute vulnérabilité exploitée activement (KEV, CCCS) |
| Délai | Sans délai après le triage — le triage d'une critique se fait en 24 h au plus (03 § 5) |
| Destinataire | Représentant désigné de l'organisme (Q-16.6) |
| Contenu de l'avis | Composant et version touchés; risque pour l'organisme (exposition, données en cause, exploitation connue); mesures de mitigation immédiates, dont la mesure compensatoire éventuelle (03 § 6); échéancier de correction (au plus 21 jours, Devis 16.5); référence de l'entrée au registre |
| Suivi | Mise à jour à chaque changement d'état et à la fermeture; synthèse au rapport mensuel (03 § 7) |
| Lien avec les événements de sécurité | Si la vulnérabilité a été exploitée et touche des renseignements personnels ou de santé : processus d'événement de sécurité ([12](12_soutien_incidents_et_mco.md) § 4), signalement immédiat |

---

## 4. Attestations 16.1 et 16.2

| Critère | Exigence | État | Prochaine étape |
|---|---|---|---|
| 16.1 | Détenir la certification TGV applicable | **Aucune certification** | Démarche auprès du Bureau de certification du MSSS (Contrat 10.27); QR-28 (au dépôt?) |
| 16.2 | Preuve d'essai d'intrusion de moins d'un an, ou acceptation des essais de l'organisme | **Aucun essai d'intrusion réalisé** (essai annuel prévu, `05_securite` § 5.4) | Faire réaliser l'essai, ou signer l'acceptation des essais de l'organisme (Q-16.2) |

Aucun document du dépôt ne remplace ces attestations : les deux critères restent 📄.

---

## 5. Points à fixer

| Réf. | Point | Qui |
|---|---|---|
| Q-18.10a | La seconde approbation d'un accès d'urgence peut-elle rester interne au soumissionnaire, ou l'organisme veut-il en être? | Organisme |
| Q-18.10b | Ouverture avec approbation a posteriori en cas de niveau 1 sans approbateur joignable : acceptée? | Organisme |
| Q-18.10c | Fréquence de revue des comptes privilégiés | Soumissionnaire (et organisme pour ses administrateurs) |
| Q-18.11a | ~~Procédure d'amorçage du premier compte d'exploitation en production~~ — réglée par ADR-0053 (2026-11-20) | Soumissionnaire |
| Q-18.11b | ~~Séparer le compte propriétaire du schéma et le compte d'exécution de l'application~~ — réglée par ADR-0114 (2026-11-25); reste ouvert : sortir les migrations de l'API | Soumissionnaire |
| Q-16.6 | Destinataire et canal des avis de vulnérabilité chez l'organisme | Organisme |
| Q-16.2 | Essai d'intrusion par un organisme qualifié, ou acceptation des essais de l'organisme | Soumissionnaire |
