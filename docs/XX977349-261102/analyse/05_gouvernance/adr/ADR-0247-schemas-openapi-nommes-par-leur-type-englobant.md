# ADR-0247 — Schémas OpenAPI nommés par leur type englobant, homonymes refusés

- **Statut** : Accepté
- **Date** : 2026-12-12
- **Story** : correctif de la chaîne (porte de sécurité, alerte ZAP 40018 sur `POST /api/activation`)
- **S'appuie sur** : ADR-0106 (description OpenAPI réservée à l'intégration), ADR-0244 (activation du compte de l'usager)
- **Migrations** : aucune
- **Attente externe** : aucune

## Contexte et problème

La porte de sécurité de `a0394e5d` a échoué sur une alerte ZAP 40018 (injection SQL par conditions booléennes) visant
les paramètres `code` et `version` de `POST /api/activation`. Or le corps de cette adresse n'a pas de `version`.

**Cause, mesurée.** springdoc nomme chaque schéma par le nom court de sa classe. Les contrôleurs déclarent leurs corps
en enregistrements imbriqués, et 28 noms courts y sont portés par plusieurs classes (`Demande` ×7, `DemandeMotif` ×7,
`DemandeDActivation` ×3…). Le premier rencontré l'emportait et les autres disparaissaient : 768 schémas publiés au lieu
de 1 033. `POST /api/activation` renvoyait au schéma de `GabaritsDePlanController.DemandeDActivation`
(`code`, `version`); ZAP envoyait ce corps, recevait deux refus 400 de libellés différents et concluait à une injection.
Le même défaut trompait tout intégrateur sur 265 corps.

## Décision

Un résolveur de noms (`NomsDeSchemasQualifies`, inscrit par `ConfigurationOpenApi` comme `ModelResolver` de springdoc,
en mode OpenAPI 3.1 comme celui qu'il remplace) nomme chaque type **imbriqué** de Télésoin par la chaîne de ses types
englobants : `ActivationController.DemandeDActivation`. Les types de premier niveau gardent leur nom court; ceux des
bibliothèques, le nom que leur donne swagger-core. `@Schema(name = …)` garde la préséance.

Deux types de premier niveau homonymes restent possibles (huit paires dans le domaine, aucune exposée aujourd'hui).
Le second qui réclame un nom déjà attribué lève `SchemasHomonymes` en nommant les deux classes : la description ne
s'engendre plus, et `DescriptionOpenApiReserveeTest` échoue avant toute livraison.

Vérification : les 647 adresses sont inchangées; 623 des schémas non confondus sont identiques à l'octet près une fois
les noms de référence normalisés; le seul écart (`ConsulterLaChronologie.Entree`) restitue un champ `titreRedige` que
la confusion masquait.

## Options écartées

- **`springdoc.use-fqn=true`** : noms pleinement qualifiés (`ca.vinaitsolution.telesoin.infrastructure.web.ActivationController$DemandeDActivation`),
  justes mais illisibles pour l'intégrateur.
- **Renommer les ~70 enregistrements** ou les annoter un à un de `@Schema(name)` : correctif local, sans garde; le
  prochain homonyme se confondrait de nouveau en silence.
- **Désactiver la règle 40018 pour cette adresse** : masquerait le défaut de contrat qui la déclenchait.
- **Garde statique sur tous les enregistrements homonymes** : signalerait les huit paires du domaine qui ne sont pas
  exposées; la garde au moment de l'engendrement ne vise que ce qui est publié.

## Conséquences

- Les noms de schémas changent pour tous les types imbriqués. Aucun consommateur ne lit ces noms (l'interface, le
  projet `telesoin-pentest` et les essais lisent les adresses et les exemples, pas les noms de schémas).
- Un intégrateur qui aurait engendré un client depuis l'ancienne description doit le réengendrer : ses types étaient
  faux pour 265 corps.
- Le frein relevé dans `outils/securite/analyser.sh` reste en place, son commentaire corrigé : il évite que la bascule
  403 → 429 fausse les comparaisons de ZAP, sans rapport avec cette alerte.
