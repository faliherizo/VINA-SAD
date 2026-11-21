# ADR-0050 — Tournée hors ligne de l'intervenant : paquet minimisé et chiffré, synchronisation par lot idempotente, conflit qui ouvre une tâche

- **Statut** : Accepté (complète [ADR-0012](ADR-0012-hors-ligne-intervenant.md), qui reste « Proposé » pour la
  partie MDM)
- **Date** : 2026-11-20
- **Stories** : US-406, US-407 — lot F
- **Critères du Devis** : 6.4, 6.8, 6.9; contribue à 16.11, 23.6, 23.8, 23.9

## Contexte et problème

ADR-0012 a posé le principe : une application Expo pour l'intervenant, un paquet de tournée chiffré, une
synchronisation par lot à version optimiste, et un conflit qui n'écrase jamais. Il restait à décider **quoi**
emporter, **comment** rendre la synchronisation sûre quand la réponse se perd, **où** garder une saisie en
conflit, et **comment** protéger le stockage local avec les seules dépendances installées.

Contraintes : la planification (ADR-0040), les services rendus (ADR-0043), les notes (ADR-0039), la fiche et les
consignes (ADR-0026), les plans (ADR-0030) et les tâches existent déjà; un module ne lit jamais les tables d'un
autre; aucun réseau n'est garanti pour ajouter une dépendance mobile.

## Facteurs de décision

- Aucune perte : une saisie hors ligne survit au mode avion, au redémarrage et à une réponse perdue.
- Jamais d'écrasement : ce qu'un autre a confirmé entre-temps prime; la saisie divergente est conservée.
- Minimisation (23.9, 16.11) : un téléphone perdu n'emporte que ce qu'une visite exige.
- Réutiliser les cas d'utilisation existants (droits, portée, journal) plutôt que de les recopier.
- Refus par défaut sur l'appareil : sans trousseau sécurisé, rien n'est écrit en clair.

## Options envisagées

1. **Paquet assemblé par ports de lecture, saisies rejouées par les cas d'utilisation existants, journal
   d'idempotence par identifiant client, conflit conservé et tâche de réconciliation** (retenue).
2. Réplication de tables vers l'appareil (base locale synchronisée) : emporte trop, et chaque table devient une
   surface de conflit.
3. Rejouer les adresses HTTP existantes depuis l'appareil, une à une : pas d'idempotence (une note renvoyée est
   consignée deux fois), pas de vue d'ensemble des conflits.
4. Dernier écrivain gagnant : contraire à 6.9 (« sans perte ») et à l'ajout seul des services rendus.

## Décision

**Serveur — module « terrain » (contexte `tournee`)**, au-dessus de `services-rendus` et `dossier-sante` :

- `GET /api/terrain/tournee` (permission `terrain.tournee.consulter`, acte `TELECHARGER_LA_TOURNEE`, clinique) :
  les occurrences de la personne connectée, du jour et des jours suivants réglés (`tourneeJoursSuivants`, 0 à 2,
  défaut 0), lues sur « Mon agenda »; pour chaque usager d'une visite **non annulée** : nom d'affichage, adresse
  du lieu de prestation, consignes de sécurité en vigueur, plans en vigueur résumés (titre, objectifs actifs et
  moyens). Ni NAM, ni date de naissance, ni téléphone, ni dossier de santé. Le paquet porte `expireA`
  (`tourneeConservationHeures`, 1 à 72, défaut 24 — question 6.8) et les listes de saisie (statuts et motifs
  actifs, types de note permis à la personne). Chaque visite porte la **version de son service rendu**.
- `POST /api/terrain/synchronisations` (permission `terrain.saisies.synchroniser`, acte
  `SYNCHRONISER_LES_SAISIES_DE_TERRAIN`) : un lot de 1 à 100 saisies, chacune sous un **identifiant client** tiré
  par l'appareil. Une saisie déjà reçue n'est pas rejouée (`dejaRecue`); un identifiant réemployé pour une autre
  saisie refuse le lot entier (409) avant tout rejeu. Chaque saisie est rejouée par le cas d'utilisation de son
  module — confirmation `PAR_L_INTERVENANT` (ADR-0043), note datée de la visite (ADR-0039) — dans **une
  transaction** avec son inscription au journal `operation_de_terrain` (Liquibase 094, ajout seul).
- **Issues** : `APPLIQUEE`; `EN_CONFLIT` si la version du service n'est plus celle du téléchargement ou si une
  règle métier s'y oppose au retour du réseau — la saisie est **conservée en clair au serveur** et une tâche
  `SYNCHRONISATION` est ouverte pour l'équipe de l'occurrence (`GererLesTaches.ouvrirPourLEquipe`, dédupliquée
  sur l'identifiant client), même si l'usager n'a pas de suivi ouvert; `REFUSEE` sans droit ou hors de la tournée
  (occurrence où la personne n'est pas assignée) — rien n'est gardé. Une note s'ajoute et n'entre jamais en
  conflit de version.

**Mobile — même projet `telesoin-mobile`, espace intervenant** : onglet « Ma tournée » ouvert par le rôle
intervenant (navigation `MOBILE tournee`); coffre chiffré AES-GCM 256 (IV aléatoire par écriture), clé de 32 octets
dans le trousseau; file de saisies persistée dans le coffre, états visibles (en attente, envoyée, en conflit,
refusée), retirée après accusé du serveur; paquet effacé à `expireA` même sans réseau; coffre et clé effacés à la
déconnexion. **Refus par défaut** : sans module de trousseau sécurisé (`expo-secure-store` n'est pas installé) ni
`crypto.subtle` (Hermes n'en a pas), le coffre n'écrit rien sur l'appareil et l'écran l'annonce — tournée et
saisies vivent alors en mémoire seulement.

## Conséquences

**Positives** : aucune saisie perdue ni écrasée; idempotence vérifiée par la base (unicité intervenant ×
identifiant client); droits, portée et journal des modules réutilisés; minimisation vérifiée par essai
(`TourneeSurPostgresTest` : ni NAM, ni naissance, ni téléphone dans le paquet).

**Négatives et écarts assumés** :

- **Écart à ADR-0012, option 1** : l'espace intervenant vit dans `telesoin-mobile` plutôt que dans une seconde
  application. Un second paquet (identifiant de magasin distinct) reste à produire par variante de construction
  — **décision à faire valider**.
- Sur l'appareil réel, le stockage chiffré exige d'installer `expo-secure-store` (~57.0.4, présent dans le cache
  npm) et un module natif exposant `crypto.subtle` (p. ex. `react-native-quick-crypto`); d'ici là, mémoire seule.
- La saisie en conflit se lit au serveur (`operation_de_terrain.contenu`, libellé de la tâche tronqué à 500
  caractères), pas encore dans un écran de réconciliation.
- La route (cartographie) relève du lot H, bloqué; aucune n'est inventée.
- Restent externes : MDM / Intune, configuration gérée, effacement à distance et sélectif (question 23.8); durée
  maximale hors ligne (question 6.8); EFVP.

## Conformité

- Domaine : `TourneeTest` (version optimiste, bornes du lot, règles, issues), BDD `tournee-hors-ligne.feature`.
- Application : `TourneeApplicationTest`, BDD `synchronisation-des-saisies.feature`.
- Démarrage : `TourneeSurPostgresTest` (paquet minimisé, idempotence, conflits avec tâche, ajout seul, 409, 422,
  400, 403), BDD `points-d-entree-de-la-tournee.feature` (200, 400, 403, 404, 409, 422).
- Destruction et export : `DestructionSurPostgresTest`, `DonneesDeLEtablissementSurPostgresTest`.
- Mobile : `npm test` (coffre sans texte en clair, expiration, effacement, mode avion simulé, 409, lots de 100).

## Liens

ADR-0012, ADR-0026, ADR-0030, ADR-0039, ADR-0040, ADR-0043 · US-406, US-407 · Liquibase 094.
