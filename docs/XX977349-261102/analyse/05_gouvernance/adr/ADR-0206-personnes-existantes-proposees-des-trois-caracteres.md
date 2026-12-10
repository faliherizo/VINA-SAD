# ADR-0206 — Une personne qui existe déjà est proposée dès trois caractères : proche aidant et ouverture d'un compte

- **Statut** : Accepté
- **Date** : 2026-12-09
- **Exigences** : demande du 2026-12-08 (« quand on renseigne les informations de l'utilisateur, ajoute
  l'autocomplétion après 3 caractères »; « comment ajouter une personne aidante pour un patient »); Devis 3.2 (fiche
  synthèse, personnes-ressources), 5.3 (permissions par rôle); WCAG 2.2 AA / SGQRI 008 3.0
- **S'appuie sur** : ADR-0203 (porteurs des tâches et composant `ts-champ-autocompletion`), ADR-0040 (permissions
  résolues des comptes)
- **Story** : US-603

## Contexte et problème

Deux saisies nomment une personne que l'établissement connaît peut-être déjà, sans le lui demander :

1. **La personne-ressource de la fiche de l'usager.** Le proche aidant qui a un compte (rôle `PROCHE`) est
   retapé à la main. Une faute de frappe crée un second « Paul Boucher » sans lien avec le compte qui suit l'usager.
2. **L'ouverture d'un compte.** Rien ne signale à l'administrateur que la personne a déjà un compte, ouvert ou
   fermé. Il en ouvre un second, et le journal d'accès se partage alors entre deux identités.

## Options envisagées

1. **Liste déroulante de tous les proches** : elle expose d'un coup tous les proches de l'établissement à qui
   inscrit une fiche, et ne tient pas à l'échelle. Rejetée.
2. **Recherche au serveur pour les deux saisies** : pour les comptes, l'écran d'administration a déjà la liste
   entière de l'établissement sous les yeux. Une requête de plus ne protégerait rien. Rejetée pour les comptes.
3. **Suggestions dès trois caractères, par le composant d'ADR-0203** (retenue) :
   - pour le proche, une recherche au serveur bornée par la permission de modifier les fiches;
   - pour les comptes, un rapprochement dans la liste déjà chargée, plus un avertissement quand le nom est déjà porté.

## Décision

**Proche aidant**

- Le cas d'utilisation `ProchesConnus` et le point d'entrée `GET /api/registre-usagers/proches-connus?saisie=…`
  répondent ainsi :
  - au moins trois lettres; accents et casse ignorés, sur le nom ou l'identifiant;
  - au plus dix réponses, triées par l'ordre alphabétique français;
  - seulement les comptes **actifs** qui ont le rôle `PROCHE`. Ni l'intervenante ni l'usager n'apparaissent.
- L'accès exige `usager.fiches.modifier` ou l'un des rôles `INTERVENANT` et `INSCRIPTION` : un proche reçoit 403.
- La recherche ne rend aucun renseignement de santé, seulement un nom et un identifiant. Elle n'est donc pas
  journalisée comme une lecture de dossier : c'est une exception nommée, avec son motif, dans
  `LecturesJournaliseesArchitectureTest`, comme la recherche des porteurs de tâches.
- À l'écran, le champ « Nom » de la personne-ressource devient un `ts-champ-autocompletion` :
  - il retient le nom, et l'identifiant distingue deux homonymes;
  - si l'identifiant est une adresse, il remplit le « Courriel » encore vide, sans écraser un courriel saisi;
  - la saisie reste libre, car un proche sans compte reste une personne-ressource valable.

**Ouverture d'un compte**

- Le champ « Nom affiché » propose les comptes déjà ouverts ou fermés dont le nom ou l'identifiant ressemble à la
  saisie (`ServiceComptes.semblables`). Chaque suggestion porte « Compte déjà ouvert : … » ou « Compte fermé : … ».
- Un nom déjà porté, casse et accents mis à part, affiche un avertissement dans une zone `role="status"` présente
  d'avance. L'ouverture reste permise, puisque deux homonymes existent.

**Composant**

- `ts-champ-autocompletion` gagne la sortie `choisie`, qui rend la suggestion entière à l'écran qui l'accueille.
- Ses options sont suivies par rang : deux homonymes portent la même valeur.

## Conséquences

**Positives**

- Le proche choisi porte le nom exact de son compte.
- Un doublon de compte se voit avant d'être créé.
- Aucune liste nominative n'est exposée en bloc.

**Négatives**

- La fiche retient toujours un nom, sans lien formel vers le compte du proche. Ce lien reste celui de l'accès du
  proche à l'espace usager.
- Un proche **fédéré** sans compte local n'est pas proposé.

**Vérification**

- Serveur : `ProchesConnusTest`, le scénario BDD `proches-connus.feature` (CE-01 à 05) et `ParcoursHttpCompletTest`
  (trop court, exclusions, 403 du proche).
- Écran : `champ-autocompletion.spec.ts`, `service-comptes.spec.ts`, `service-fiche-usager.spec.ts` et
  `fiche-usager.spec.ts`.
- Bout en bout : `e2e/scenarios/suggestions-de-personnes.{cas.md,spec.ts}` (axe-core, liste ouverte, largeurs de
  référence).
