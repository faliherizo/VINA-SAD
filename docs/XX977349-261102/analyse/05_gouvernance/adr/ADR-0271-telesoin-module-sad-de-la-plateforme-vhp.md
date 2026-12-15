# ADR-0271 — Télésoin comme module SAD de la plateforme VHP : accès contrôlé par établissement rattaché

- **Statut** : Accepté
- **Date** : 2026-12-15
- **Exigences** : US-639, vague 4, écarts G-1 (adaptateur), G-2 (manifeste) et G-3 (rattachement); Devis 13.9
  (isolation entre locataires)
- **S'appuie sur** : ADR-0241 (topologie VHP), ADR-0022 (voie temps réel), ADR-0098 (flux OData), ADR-0167
  (fonctionnalités d'un module), ADR-0266 (contrat et doublure de chaque dépendance externe)
- **Migration** : aucune; aucun point d'entrée ajouté

## Contexte et problème

VHP vend des modules à ses tenants et doit pouvoir ouvrir ou fermer Télésoin — son module `SAD` — à un client.
Télésoin sert aussi des établissements qui ne passent pas par VHP, et tourne sans elle. Le client officiel
(`plateforme-client`) exige Java 25 et Spring Boot 4.1 : il ne se charge pas ici.

## Décision

1. **Adaptateur propre, éteint par défaut.** Sans `TELESOIN_VHP_PLATEFORME_URL`, aucun appel, aucun ordonnanceur,
   aucun contrôle. Avec elle, un réglage absent ou mal écrit fait refuser le démarrage en nommant la variable; une
   plateforme injoignable ne l'empêche jamais.
2. **Deux ports étroits** dans le domaine (`EtatDesModulesVhp`, `PublicationDuManifesteVhp`), chacun avec son jeton de
   service à **une seule portée** (`vhp.plateforme.activations`, `vhp.plateforme.manifeste`). HTTPS exigé hors de la
   machine elle-même, aucune redirection suivie, appels bornés à 3 s.
3. **Rattachement déclaré par configuration** : `TELESOIN_VHP_RATTACHEMENTS=CODE=uuid,…`. Un établissement absent de la
   liste n'est pas contrôlé et VHP n'est pas interrogée à son sujet.
4. **Refus par défaut** pour un établissement rattaché : seul un « actif » explicite ouvre. Un état connu vaut une
   minute, une panne dix secondes; un état échu n'est jamais prolongé parce que la relecture échoue.
5. **Point d'application : un filtre dans les deux chaînes de sécurité** (session et API externe), après l'identité.
   Toute adresse, présente ou future, est couverte; seules la connexion, la déconnexion et ce qui y mène restent
   ouvertes. Trois voies que ce filtre ne voit pas appellent la même garde : la connexion elle-même
   (`EtablirLaSessionHttp`), les trames et diffusions STOMP (`IdentiteDeLaSessionStomp`), le flux OData.
6. **Deux refus distincts** : `403` et `erreur.module-vhp-inactif` (s'adresser à son administration); `503`,
   `Retry-After` et `erreur.module-vhp-inverifiable` (réessayer). Jamais `401` : l'application mobile y lit une
   révocation et efface ses données hors ligne. La session n'est pas fermée.
7. **Le compte d'exploitation n'est jamais refusé** (`ROLE_TS_SUPER_ADMIN`), même hébergé dans un établissement
   rattaché : c'est lui qui répare.
8. **Manifeste dérivé du code** : modules facultatifs et leurs fonctionnalités, permissions attribuables, écrans web
   d'administration; version de la construction sans qualificatif. Publié cinq secondes après le démarrage, repris
   chaque minute jusqu'au succès. Un essai applique aux déclarations réelles les règles du catalogue VHP.

## Options écartées

- **Contrôler dans `GardeDesModules`** : cet aspect ne voit que les cas d'utilisation qui reçoivent un contexte
  d'autorisation, hors de `application.plateforme`; le reste y échapperait, et les travaux planifiés s'y heurteraient.
- **Contrôler à la seule connexion** : une désactivation n'atteindrait pas les sessions déjà ouvertes.
- **Servir le dernier état connu pendant une panne** : ouvrirait l'accès à un client désactivé, sans borne de temps.
- **Rattachement en base, avec son écran** : une table, trois SGBD et un écran pour une valeur que seul l'exploitant de
  l'hébergement connaît, à poser une fois. À reprendre si les rattachements se multiplient.
- **Déduire le tenant de l'organisation portée par le jeton de connexion** : ne couvrirait ni les comptes locaux ni
  l'API externe, et l'API de service identifie un tenant par son UUID.
- **Couper aussi les fonctionnalités d'après VHP** : deux sources pour l'activation d'un module de Télésoin.
  Reporté : `fonctionnalites` est lu par VHP, non par Télésoin.

## Conséquences

- Une panne de VHP de plus d'une minute ferme Télésoin aux établissements rattachés, y compris `/api/ingestion` (les
  passerelles d'appareils) et l'API externe. C'est le prix du refus par défaut; l'exploitation peut retirer le
  rattachement et redémarrer pour rendre l'accès.
- Une désactivation prend effet en une minute au plus.
- Un code d'établissement mal écrit dans le rattachement laisse cet établissement hors contrôle : les établissements
  contrôlés se lisent dans le journal au démarrage.
- Les routes publiques sans session (activation d'un compte, demande d'accès, accusé d'un fournisseur de signature) ne
  sont pas contrôlées : elles ne rendent aucun dossier, et la connexion qui suit l'est. Les travaux planifiés non plus.
- VHP connaît les permissions de Télésoin, mais ne les attribue pas : les rôles de Télésoin font foi.
- Tout écran d'administration ou module facultatif ajouté entre au manifeste de lui-même; le catalogue VHP garde une
  version plus récente plutôt qu'un retour en arrière.
