# Cas e2e — Lecture d'un fil : le décompte des non-lus disparaît de lui-même

- **Exigence** : Devis 10.1 et 10.6 (messagerie avec l'usager); demande du 2026-12-09 : « lorsque le message est lu,
  le décompte disparaît automatiquement ».
- **Écran** : `/messagerie`, compte « intervenant » (Julie Tremblay); l'accès « Messages » de la barre.
- **Données** : `e2e/donnees/lecture-des-messages.json` — un message reçu de l'usager, non lu, et un message de
  l'intervenante elle-même. Le serveur simulé tient l'état : chaque `POST …/messages/{id}/lecture` marque le
  message lu, et `GET /api/communication/mes-conversations` compte ce qui reste. Scénario :
  `scenarios/lecture-des-messages.spec.ts`.
- **Contrôles à chaque état** : axe-core sans violation.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CL-1 | un message reçu non lu | ouvrir `/messagerie` | l'accès se nomme « Messages : 1 non lu. » et porte « 1 » écrit |
| CL-2 | idem | ouvrir le fil de Louise Tremblay | la lecture du message reçu est consignée d'elle-même, sans clic sur « Marquer comme lu »; le message de l'intervenante n'est pas marqué (il ne compte jamais pour son auteure) |
| CL-3 | fil ouvert | — (sans attendre le relevé d'une minute) | l'accès se nomme « Messages : aucun non lu. », la pastille a disparu; le fil ne montre plus de « Marquer comme lu » pour le message reçu |
| CL-4 | pilote clinique (lit sans écrire) | ouvrir le même fil | aucune lecture consignée : parcourir un dossier n'efface pas la pastille de l'équipe |
