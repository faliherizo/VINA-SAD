# ADR-0167 — Fonctionnalités retirables par établissement, depuis l'espace super-administrateur

- **Statut** : Accepté, réalisé (US-567, 2026-11-30).
- **Date** : 2026-11-30
- **Exigences** : addenda no 1, réponse 35 (la messagerie avec l'usager ou le proche n'est pas exigée; les
  communications entre intervenants et avec les partenaires le sont), réponse 14 (périmètre réduit), réponse 39
  (chaque établissement a son paramétrage); critère 1.2 (configuration sans développement); Contrat 13.03 d)
  (désactiver à la demande de l'établissement n'est pas retirer une fonctionnalité du produit)
- **S'appuie sur** : ADR-0005 (catalogue de modules, garde par paquet), DYN-SA-05 (réglages d'un module par
  établissement, fixés par l'exploitation), FONC-T05 (configuration versionnée et signée), FONC-T06 (l'interface ne
  montre que ce que l'API offre), ADR-0166 (télésurveillance facultative)
- **Migration** : aucune

## Contexte et problème

L'exploitation active ou désactive des **modules entiers** par établissement (US-104). Or un module porte plusieurs
fonctionnalités, dont certaines ne servent pas le SAD : le module `communication` réunit la messagerie entre
intervenants, exigée, et la messagerie avec l'usager et son proche, que l'addenda dit non exigée. Le module `rapports`
offre six types de rapport, dont l'établissement peut n'en vouloir que quelques-uns. Désactiver le module retirerait
tout; le garder imposait tout.

L'utilisateur a demandé (2026-11-30) que ce dont le SAD n'a pas besoin se gère depuis l'espace super-administrateur
des tenants : désactiver un module, **ou une fonctionnalité**.

## Options considérées

1. **Une fonctionnalité est un réglage booléen du module**, déclaré par lui, vrai par défaut, fixé par l'exploitation
   dans les réglages du module (DYN-SA-05). **Retenue** : le réglage est déjà versionné, signé, journalisé et doté d'un
   écran; rien ne change pour qui ne retire rien.
2. Une table dédiée `fonctionnalite_du_tenant`, datée comme l'activation des modules. **Écartée** : un second
   mécanisme d'activation, une migration, un écran de plus, pour un besoin que les réglages couvrent; les dates d'effet
   n'ont pas été demandées.
3. Découper chaque fonctionnalité en module (`messagerie-usager`, `rapport-adhesion`…). **Écartée** : le catalogue
   gonflerait de modules sans contexte propre — la messagerie avec l'usager et celle de l'équipe partagent le même fil,
   les mêmes dépôts et la même règle d'accès; l'essai d'architecture des contextes n'aurait plus de sens.

## Décision

1. **Déclaration.** Un module déclare ses fonctionnalités (`DescripteurDeModule.avecFonctionnalites`). Chacune devient
   le réglage booléen `fonctionnalite<Nom>`, vrai par défaut; un réglage nommé ainsi qui ne serait pas booléen et vrai
   par défaut est refusé au démarrage. Sa clé publique est `module.nom` (`CleDeFonctionnalite`).
2. **Garde.** `GardeDesFonctionnalites` (port de domaine `OffreDesFonctionnalites`) : offerte si son module est actif
   et si l'exploitation ne l'a pas retirée. Refus : `FonctionnaliteNonOfferte`, un `ModuleInactif` (404) avec sa clé
   `erreur.fonctionnalite-indisponible`. Les données restent intactes.
3. **Interface.** `/api/navigation/modules` liste, après les modules offerts, les fonctionnalités offertes : l'écran
   retire ce que l'API refuserait, au même endroit et par la même règle (FONC-T06). L'écran « Régler un module » de
   l'exploitation présente chaque fonctionnalité par son libellé traduit (`fonctionnalite.<module>.<nom>.libelle`).
4. **Premières fonctionnalités.**
   - `communication.messagerieUsager` — retirée, l'usager et le proche ne lisent ni n'écrivent plus de messages (fil,
     envoi, accusé, boîte de réception), sur le web comme sur mobile; l'équipe et le personnel du milieu de vie, un
     partenaire, échangent toujours sur le fil de l'usager. Les appels audio et vidéo ne sont pas touchés.
   - `rapports.<type>` — chaque type de rapport : retiré, il quitte le catalogue des rapports et ne se produit ni ne
     s'explore plus (production et détail d'un indicateur).

## Conséquences

- Retirer une fonctionnalité est un geste de l'exploitation, signé et versionné comme tout réglage, réversible sans
  perte; il n'exige ni livraison ni migration.
- Ajouter une fonctionnalité retirable, c'est la déclarer au module et exiger son offre au cas d'utilisation qu'elle
  couvre : le reste (écran de l'exploitation, liste des offertes, refus 404) suit.
- Le canal en direct d'un dossier (`SuivreUnDossierEnDirect`) reste ouvert à l'usager : il ne porte qu'un signal de
  rechargement, aucun contenu; l'écran n'en tient plus compte quand la messagerie est retirée.
- Le libellé du module `communication` devient « Communication : messages et appels » : les rappels de mesures ont
  rejoint la télésurveillance (ADR-0166).

## Preuves

- Domaine : `CleDeFonctionnaliteTest` (clés, déclaration, refus d'un réglage déguisé, types de rapport,
  `FonctionnaliteNonOfferte`).
- Application : `GardeDesFonctionnalitesTest`, `ConsulterLesModulesOffertsTest` (fonctionnalité retirée),
  `EchangerDesMessagesTest` et `MaMessagerieTest` (messagerie retirée : usager et proche refusés, équipe et milieu de vie
  servis), `ProduireUnRapportTest` et `VuesEtDetailDesRapportsTest` (rapport retiré).
- PostgreSQL réel : `FonctionnalitesRetirablesSurPostgresTest` — réglage par l'API de l'exploitation, 404 et clé
  d'erreur, établissement voisin intact, remise en service.
- Interface : `reglages-module.spec.ts` (Karma), mobile `messagerie-offerte.test.ts`; e2e EF-1.2-6 (l'exploitation
  retire la fonctionnalité) et EF-1.2-7 (l'usager n'a plus la messagerie), cas écrits dans `cas-sections-01-a-04.md`,
  données JSON.
