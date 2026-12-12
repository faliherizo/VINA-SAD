# Modèle de gestion des identités et des accès (IAM)

> Livrable documentaire du Devis, critère **18.6** (identifiant unique par utilisateur; comptes partagés interdits
> sauf exception documentée assortie de mesures d'imputabilité, soumissionnaire compris). Révision 2026-12-12 (US-641).
> **Rédigé à partir du code et des ADR seulement** : ce qui relève d'une décision de l'organisme ou de l'hébergeur est
> marqué « à fixer » ou « à confirmer ». Aucune personne n'est nommée; aucun engagement n'est signé ici.

| Élément | Preuve dans le dépôt |
|---|---|
| Identifiant unique de connexion | `domain/identite/CompteUtilisateur`, `DepotComptes.parIdentifiantDeConnexion`, `identifiantDeConnexionPris` (unicité sur toute la plateforme, contournement `verification-d-unicite`, ADR-0090) |
| Rôles et permissions | `domain/partage/Role`, ADR-0007 (rôles dynamiques sur permissions déclarées par les modules), incompatibilités de permissions (Liquibase 123) |
| Fédération | ADR-0025 (OIDC par établissement, un compte par identité fédérée), `SeConnecterParFederation` |
| Accès locaux d'exception | ADR-0025 (`AccesLocalAutorise` : motif fermé, justification, échéance ≤ 1 an) |
| Exploitation de la plateforme | ADR-0053 (amorçage), `ROLE_TS_SUPER_ADMIN` sans donnée de santé (ADR-0003), accès de soutien (ADR-0037) |
| Imputabilité | Journal d'utilisation chaîné par établissement (ADR-0013), témoins externes (ADR-0115), authentifications (lot 11, ADR-0031) |

## 1. Principe : une personne, un compte, une identité

- Chaque compte porte un **identifiant de connexion unique sur toute la plateforme** (vérifié à la création, tous
  établissements confondus); l'identifiant d'un compte retiré ne se réattribue pas à une autre personne
  (historique de comptes en ajout seul).
- Une identité fédérée (OIDC) est **rapprochée d'un seul compte** de l'établissement de son fournisseur (ADR-0025).
- Chaque acte est journalisé sous l'**identifiant de son auteur**, ses rôles, l'établissement et, pour un acte de la
  plateforme sur un établissement, la provenance (DYN-SA-09).
- **Comptes partagés : aucun mécanisme du logiciel n'en crée.** Il n'existe ni compte générique de service, ni
  connexion « en tant que » un autre compte (l'accès de soutien, ADR-0037, est personnel au demandeur et journalisé).
  Les seuls acteurs non humains sont l'ordonnanceur (auteur « ordonnanceur ») et le système (« systeme:… »), qui ne
  se connectent pas.

## 2. Types de comptes

| Type | Rôle(s) | Création | Authentification | Imputabilité |
|---|---|---|---|---|
| Personnel de l'établissement | `ROLE_TS_INTERVENANT`, `ROLE_TS_INSCRIPTION`, `ROLE_TS_PILOTAGE`, `ROLE_TS_PARC`, `ROLE_TS_EXTRACTION` (et rôles de l'établissement, ADR-0007) | Administration de l'établissement | Fédération OIDC de l'établissement (ADR-0025); local seulement par accès local autorisé | Journal de l'établissement |
| Administration de l'établissement | `ROLE_TS_ADMINISTRATION` | Exploitation (premier administrateur), puis l'établissement | Fédération ou local; second facteur imposé, ou MFA attestée (`amr`); réauthentification avant une action d'administration | Journal de l'établissement |
| Usager | `ROLE_TS_USAGER` | **Uniquement par l'activation d'une invitation à usage unique** émise depuis son dossier par le personnel autorisé (ADR-0244, US-642 et US-643). L'écran d'administration des comptes **refuse** ce rôle (US-641, `CompteDUsagerParInvitation`) : il ne connaît pas la fiche, et le compte se connecterait sans atteindre aucun dossier. Identité métier = UUID de la fiche; un compte par établissement | Local; mot de passe **choisi par l'usager** à l'activation, aucun mot de passe provisoire; second facteur proposé ou imposé selon l'établissement | Journal de l'établissement |
| Proche aidant, milieu de vie | `ROLE_TS_PROCHE`, `ROLE_TS_MILIEU_VIE` | Administration de l'établissement (le compte est l'identité de la personne); accès au dossier par le consentement de l'usager (ADR-0028). Un nouveau proche pourra aussi recevoir l'invitation à usage unique (ADR-0244) | Local; mot de passe provisoire à changer, politique paramétrable | Journal de l'établissement |
| Partenaire du réseau | `ROLE_TS_PARTENAIRE` | Établissement (invitation au portail) | Local ou fédération | Journal de l'établissement |
| Exploitation de la plateforme (soumissionnaire) | `ROLE_TS_SUPER_ADMIN` | Amorcé depuis l'environnement au premier démarrage (ADR-0053), puis par l'exploitation | Local, **second facteur imposé** | Journal de la plateforme; acte sur un établissement versé à son journal |
| Clients de l'API d'échange externe | Jeton OAuth2 lié au certificat client (ADR-0096) | Établissement | mTLS + jeton | Journal d'appels externes |
| Comptes techniques de la base | Propriétaire du schéma, compte d'exécution (ADR-0114), comptes de lecture analytique (ADR-0098) | Script ou fonction d'exploitation | Mot de passe (SCRAM) | Journal du serveur de base (hébergeur) |

## 3. Cycle de vie

| Étape | Mécanisme | Qui |
|---|---|---|
| Arrivée | Création du compte, rôle(s) attribué(s) par l'administration de l'établissement; incompatibilités de permissions refusées | Établissement |
| Changement de fonction | Changement de rôle, journalisé (`changements de privilèges`, 16.13) | Établissement |
| Départ | Retrait du compte; la session ouverte est fermée (`FermetureDeSession`, compte retiré) | Établissement |
| Revue périodique | Accès locaux : échéance propre ≤ 1 an; autres comptes privilégiés : **fréquence à fixer** (Q-18.10c) | Établissement, exploitation |

## 4. Exceptions et mesures d'imputabilité

| Exception | Mesures |
|---|---|
| Accès local à la place de la fédération (urgence, exploitation, continuité) | Motif fermé, justification écrite, auteur, échéance ≤ 1 an, journalisé (`ADMINISTRER_LES_ACCES_LOCAUX`); échu, il ne dispense plus de rien |
| Accès de soutien du soumissionnaire aux données d'un établissement | Demande motivée avec référence de billet, approbation par l'établissement, portée et durée bornées, vérifié à chaque requête, chaque lecture rattachée à l'accès et journalisée (ADR-0037, document 21) |
| Comptes racines et d'urgence de l'infrastructure | Hors logiciel : procédure de gestion des accès privilégiés (document 13 § 1), **à confirmer par l'hébergeur** |

**Comptes partagés du soumissionnaire** : interdits. Toute exception devrait être inscrite ici, avec son motif, sa
durée et ses mesures d'imputabilité, et approuvée selon le document 13 § 1.2; **aucune n'est inscrite**.

## 5. Points à fixer

| Réf. | Point | Qui |
|---|---|---|
| Q-18.6a | Liste des fournisseurs d'identités de l'organisme et attributs transmis (MFA attestée) | Organisme |
| Q-18.10c | Fréquence de revue des comptes privilégiés | Soumissionnaire et organisme |
