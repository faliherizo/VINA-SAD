# ADR-0203 — Une tâche ne se confie qu'à une personne de l'établissement qui gère les tâches

- **Statut** : Accepté
- **Date** : 2026-12-09
- **Exigences** : Devis 2.7 et 5.5 (assignation et réassignation des tâches), 5.3 (permissions par rôle);
  WCAG 2.2 AA / SGQRI 008 3.0 (champ à suggestions)
- **S'appuie sur** : ADR-0040 (permissions résolues des comptes), DYN-04 (rôles dynamiques), ADR-0146 (focus et
  limites de composants)

## Contexte et problème

Le champ « Confier à » de la réassignation acceptait n'importe quel texte. Rien n'empêchait donc de confier une
tâche à l'usager suivi (`louise.tremblay`) ou à son proche aidant (`proche.demonstration`) — des comptes réels de
l'établissement, mais qui n'ont ni l'accès à la file des tâches ni la responsabilité du soin. Une tâche ainsi
confiée sort de la file de toute l'équipe : personne ne la voit plus, et le travail n'est pas fait. Le champ
exigeait aussi de connaître par cœur l'identifiant de connexion de la collègue.

## Options envisagées

1. **Exclure les rôles `USAGER` et `PROCHE`** (liste noire) : laisse passer un identifiant inconnu, un compte
   désactivé, et tout rôle personnalisé futur sans rapport avec les tâches; rejetée.
2. **Vérifier seulement à l'écran** : contournable par un appel direct à l'API; contraire au refus par défaut;
   rejetée.
3. **Liste d'admission par permission** : est admissible un compte **actif** de l'établissement qui **détient la
   permission `prise-en-charge.taches.gerer`**, résolue par ses rôles de départ et ses rôles personnalisés
   (`PermissionsConnuesDesComptes`). Vérifiée par le cas d'utilisation à l'ouverture et à la réassignation; la
   même règle répond à la recherche par les premières lettres (retenue).

## Décision

- Port `PorteursDeTaches` (couche application), implémenté par `PorteursConnusDesTaches`; `GererLesTaches` refuse
  un porteur nommé non admissible par une `RegleMetierViolee` (422,
  `refus.application.tache.porteur-non-admissible`). Ne nommer personne reste permis : la tâche revient à son
  équipe, ou à son auteur.
- `GET /api/taches/porteurs?saisie=…` : au moins trois caractères, accents et casse ignorés, sur le nom ou
  l'identifiant; au plus dix propositions, triées par l'ordre alphabétique français; réservé à qui gère les
  tâches.
- Interface : composant partagé `ts-champ-autocompletion` (combobox de l'APG ARIA : flèches, Entrée, Échap, état
  annoncé dans une zone `role="status"`, liste insérée dans le flux, options de 44 px). Il sert au champ
  « Confier à », et servira aux autres recherches par nom.

## Conséquences

- Positives : une tâche ne quitte plus l'équipe soignante; l'écran ne propose que ce que le serveur acceptera.
- Négatives : un compte **fédéré** sans compte local n'est connu que de ses rôles personnalisés; s'il n'en a
  aucun qui accorde la permission, il ne peut pas recevoir de tâche nommément (il la reçoit par son équipe).
  Les essais qui nommaient des personnes inexistantes (`inf.lavoie`) ouvrent désormais leur compte.
- Vérification : `PorteursConnusDesTachesTest`, `GererLesTachesTest`, `MotifsDesCorrectionsSurPostgresTest`
  (usager et proche refusés sur PostgreSQL), `ParcoursHttpCompletTest` (422 et recherche par HTTP),
  `champ-autocompletion.spec.ts`, scénario « Réassignation motivée d'une tâche » (axe-core, liste ouverte).
