# ADR-0239 — Tout choix d'un usager ou d'un membre du personnel passe par l'autocomplétion dès trois caractères

- **Statut** : Accepté
- **Date** : 2026-12-12
- **Exigences** : US-635 (c) (« tout sélecteur d'usager ou d'utilisateur propose l'autocomplétion dès trois
  caractères »); Devis 5.3 (permissions par rôle), 5.6 (portée par équipe); WCAG 2.2 AA / SGQRI 008 3.0
- **S'appuie sur** : ADR-0203 (composant `ts-champ-autocompletion`), ADR-0206 (personne connue proposée dès trois
  caractères), ADR-0200 (jetons `--ts-*`)
- **Story** : US-635

## Contexte et problème

Les écrans désignaient une personne de quatre façons différentes :

- un `<select>` chargé de toute la liste (charges de cas, continuité, plans d'intervention);
- une recherche suivie d'un second `<select>` (planification d'une intervention);
- une liste de boutons propre au `SelecteurUsager` (accueil, tâches, objets connectés, parc);
- un identifiant tapé à la main, sans aucune aide (rattachements, règles de consignation).

Un `<select>` de plusieurs centaines d'intervenants ne se parcourt pas au clavier. Un identifiant tapé de tête
produit des fautes que le serveur refuse ensuite. Enfin, chaque variante avait ses propres libellés, ses propres
annonces et ses propres défauts d'accessibilité.

## Options envisagées

1. **Garder les `<select>` et y ajouter un filtre** : le filtre n'existe pas nativement, et la liste entière reste
   chargée, même hors de la portée utile. Rejetée.
2. **Un nouveau composant de sélection de personne** : il aurait été le doublon de `ts-champ-autocompletion`, qui
   applique déjà le motif combobox de WAI-ARIA 1.2. Rejetée.
3. **`ts-champ-autocompletion` partout, avec une source de suggestions par écran** (retenue) :
   - un filtre local quand l'écran a déjà la liste sous les yeux et dans sa portée;
   - un point d'entrée serveur borné quand il ne l'a pas.

## Décision

**Composant**

- Tout sélecteur d'usager ou de membre du personnel est un `ts-champ-autocompletion` :
  - au moins trois caractères, avec un indice qui le dit;
  - pause de frappe de 250 ms, au plus dix suggestions;
  - flèches, Entrée et Échap; l'annonce du nombre de suggestions passe par `role="status"`;
  - cibles d'au moins 44 px.
- Le composant gagne :
  - `aide`, un texte relié par `aria-describedby`;
  - `afficherLeLibelle`, qui affiche le nom choisi plutôt que l'identifiant retenu;
  - un état « erreur », qui annonce un échec de la recherche au lieu de prétendre qu'elle n'a rien trouvé.
- `suggererParmi` filtre une liste déjà chargée sur le libellé, la valeur et les détails, sans tenir compte des
  accents ni de la casse.
- `SelecteurUsager` enveloppe désormais le composant, au lieu de sa propre liste de boutons.

**Points d'entrée serveur.** Chacun rend une liste vide sous trois caractères, au plus dix réponses, et ne lit que
dans la portée de l'appelant.

| Point d'entrée | Cas d'utilisation | Droits | Portée |
|---|---|---|---|
| `GET /api/tableau-bord/cohorte/suggestions` | `ConsulterCohorte.suggerer` | ceux de la cohorte | établissement, puis équipes (`PorteeDesEquipes`); suivis en cours |
| `GET /api/registre-usagers/recherche/suggestions` | `RechercherDesUsagers.suggerer` | `usager.usagers.consulter` | établissement, critère « nom » de la recherche existante |
| `GET /api/organisation/intervenants-connus` | `IntervenantsConnus.chercher` | `organisation.rattachements.gerer` ou `identite.exercice.administrer` | établissement; comptes actifs seulement; usagers, proches, partenaires, milieux de vie et super-administrateurs exclus |

- Les deux suggestions d'usagers sont journalisées comme la lecture qu'elles abrègent (`CONSULTER_COHORTE`, recherche
  d'usagers).
- `IntervenantsConnus` ne rend qu'un nom et un identifiant de membre du personnel, comme `PorteursConnusDesTaches`
  (ADR-0203).

**Écrans convertis**

- Accueil (« Nouvelle tâche »), tâches, objets connectés et parc : `SelecteurUsager`.
- Charges de cas : l'intervenant.
- Continuité : les quatre choix (remplacer, remplaçant, transfert qui part, transfert qui reçoit). Les remplaçants
  bloqués par dérogation restent proposés, marqués « bloqué ».
- Plans d'intervention : le responsable de type intervenant.
- Planification d'une intervention : l'usager.
- Rattachements et règles de consignation : le compte, par `IntervenantsConnus`.

## Conséquences

**Positives**

- Un seul comportement clavier et lecteur d'écran pour désigner une personne.
- Aucune liste nominative n'est chargée en bloc hors de la portée de l'appelant.
- L'identifiant n'est plus tapé de tête.

**Négatives**

- `SelecteurUsager` ne montre plus le début de la cohorte quand on donne le focus à un champ vide. Il faut taper
  trois caractères.
- Les filtres de consultation (agenda, auteur de la chronologie) et quelques écrans d'administration restent des
  `<select>` ou des champs libres. Ils sont nommés dans le rapport d'US-635 et ne choisissent pas une personne pour
  une action.

**Vérification**

- Serveur : `ConsulterCohorteTest`, `FicheUsagerApplicationTest`, `IntervenantsConnusTest` (trois caractères, borne,
  portée par équipe, cloisonnement par établissement, refus) et `ParcoursHttpCompletTest` (403, établissement voisin,
  saisie trop courte).
- Écran : `champ-autocompletion.spec.ts`, `selecteur-usager.spec.ts`, `intervenants-connus.spec.ts`, ainsi que les
  essais de chaque écran converti.
- Bout en bout : `formulaire-et-autocompletion.spec.ts` (états trop court, liste ouverte, aucune suggestion, échec,
  avec axe-core, recouvrement et cibles en thèmes clair et sombre).
