# ADR-0155 — Preuve d'inscription de l'usager exigée par toute écriture au dossier (C-2026-006)

- **Statut** : Proposé
- **Date** : 2026-11-27
- **Exigences** : Devis **16.2** (correctifs des tests d'intrusion), **18.8** et **18.9** (cloisonnement entre
  établissements), FONC-T01 (portée du dossier)
- **Origine** : écart C-2026-006 du registre des correctifs, relevé par la matrice d'autorisation
  (`BalayageDesPointsDEntreeSurPostgresTest`, ADR-0145)
- **Précise** : ADR-0007 (portée d'équipe), ADR-0090 (appairage cloisonné), ADR-0145 (tests d'intrusion automatisés)

## Contexte et problème

La portée du dossier (`PorteeDuDossier`, port `PorteeDAccesAuDossier`) décidait une écriture par la seule équipe : à
la portée de l'établissement (rôles de départ), elle ne lisait rien. Un compte de l'établissement B passait donc la
portée sur l'identifiant d'un usager de A, et l'écriture créait une ligne **de B** rattachée à cet usager — un problème
de santé (`POST /api/usagers/{id}/sante/problemes`), un brouillon de note
(`POST /api/interventions/usagers/{usager}/brouillons`). La sécurité au niveau des lignes empêchait toute lecture de A,
mais la ligne restait orpheline : une atteinte à l'intégrité que la matrice rapportait à chaque exécution.

Les cas d'utilisation des plans et des signatures vérifiaient déjà l'usager au registre avant d'écrire; les autres
s'en remettaient à la portée. La règle ne pouvait pas rester une vérification que chaque cas d'utilisation pense à
faire.

## Décisions

1. **Preuve typée, impossible à fabriquer.** `UsagerInscrit` (domaine, `partage`) n'a qu'un constructeur privé et une
   fabrique, `UsagerInscrit.exiger(contexte, usager, inscriptions)`, qui interroge le registre. Elle porte l'usager et
   **l'établissement de la session** : l'écriture rattache sa ligne à ce qu'elle lit sur la preuve, non à ce que dit la
   commande.
2. **Port étroit.** `InscriptionsDesUsagers.estInscrit(contexte, usager)` : la portée n'a besoin que de cette réponse.
   `DepotUsagers` l'étend par défaut (`parIdentifiant(contexte, usager).isPresent()`, lecture déjà cloisonnée par
   établissement); la configuration le passe à la portée, sans nouvel adaptateur.
3. **Côté écriture du port.** `PorteeDAccesAuDossier.exigerLEcriture(contexte, permission, usager)` juge la portée
   d'équipe, puis rend la preuve. Les écritures qui rattachent une ligne à un usager reçu de la requête l'emploient et
   construisent leur agrégat depuis la preuve : problèmes, allergies (et « aucune allergie connue »), médication,
   consultations, notes d'intervention (et l'inscription d'un brouillon), ouverture d'un brouillon, remise d'une fiche
   éducative.
4. **Actes de soin.** `exigerLAcces` exige aussi l'inscription pour tout acte qui n'est pas une **lecture déclarée**
   (`CONSULTER`, `LIRE_UNE_SYNTHESE`) : écrire un message, participer à un appel, saisir une mesure pour autrui,
   demander une synthèse. Un acte ajouté sans être déclaré lecture est une écriture : refus par défaut.
5. **Refus : introuvable.** `UsagerHorsDeLEtablissement` (sous-classe de `RessourceIntrouvable`, clé
   `refus.domaine.partage.usager-hors-de-l-etablissement`) → 404, le même pour un usager d'un autre établissement et
   pour un identifiant inconnu : le refus ne révèle pas qu'un usager existe ailleurs.
6. **Lectures inchangées** : la sécurité au niveau des lignes les cloisonne déjà; elles ne paient aucune lecture de plus.

## Options écartées

- **Vérifier l'inscription dans chaque cas d'utilisation** (comme `AccesAuxPlans`) : c'est l'état qui a produit
  l'écart; la règle reste à la mémoire de chacun.
- **Vérifier l'inscription dans `exiger` (lecture et écriture confondues)** : une lecture de plus sur chaque lecture du
  dossier, pour une protection que la sécurité au niveau des lignes donne déjà.
- **Contrainte de clé étrangère `usager` → `usager.etablissement`** en base : empêcherait la ligne, mais par une
  violation de contrainte (409 ou 500) qui confirme l'existence de l'usager, et seulement pour les tables qui la
  portent.
- **Exiger la preuve dans les fabriques des agrégats du domaine** (`ProblemeDeSante.Description`, etc.) : la forme la
  plus forte, mais 22 constructions et leurs essais à reprendre dans ce lot; laissée à un lot suivant, la preuve étant
  déjà la seule source de l'usager et de l'établissement dans les cas d'utilisation modifiés.

## Conséquences

- La matrice d'autorisation n'a plus d'écart connu (`ECARTS_CONNUS` vide) : toute écriture de B acceptée sur un usager
  de A la fait échouer. **À rejouer avec conteneurs** (balayage PostgreSQL) pour clore C-2026-006.
- Les écritures qui partent d'un objet déjà chargé (révision d'un problème, d'une allergie, statut d'une synthèse…)
  restent jugées par `exigerMemeEtablissement` sur l'objet chargé : l'usager de l'objet est celui de l'établissement.
- Les doubles d'essai : `PorteesDEssai.duDossier(consentements, horloge)` tient tout usager pour inscrit (l'essai ne
  porte pas sur l'établissement); les essais qui éprouvent le refus passent leurs inscriptions
  (`ConsignationDEssai` lit son propre registre). Les doubles anonymes du port gagnent `exigerLEcriture`.
- L'essai d'architecture des refus reconnaît la clé passée par `super(…)` d'un refus typé.
