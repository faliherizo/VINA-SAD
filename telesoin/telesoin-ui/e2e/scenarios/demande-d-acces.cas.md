# Cas e2e — Demande d'accès au portail par l'usager (US-650)

- **Exigence** : Devis 18.13, 16.18 et 7.x; ADR-0244 (avenant « Accord explicite et demande d'accès par l'usager ») —
  l'usager demande lui-même l'accès au portail; la demande n'ouvre aucun compte, et la réponse est toujours la même
  (anti-énumération).
- **Écran** : `/demande-d-acces`, public, sans session; lien « Demander l'accès au portail » depuis `/connexion`.
- **Données** : `e2e/donnees/demande-d-acces.json` — deux établissements, un défi de difficulté 4 (la preuve de
  travail est calculée pour de vrai par le navigateur), la saisie de Rita, la réponse 202 « RECUE », un refus 400.
  Côté serveur, la réponse identique (concordance, aucune fiche, courriel différent, plusieurs fiches), le frein, le
  défi et la file sont éprouvés par les essais d'intégration PostgreSQL et SQL Server et par
  `telesoin-pentest/tests/11-enumeration.test.mjs`.
- **Contrôles à chaque état** : axe-core sans violation; aux largeurs de référence, aucun débordement ni recouvrement,
  cibles d'au moins 44 px (public âgé). Le champ piège, hors de l'écran, inerte et retiré de l'arbre d'accessibilité,
  ne doit déclencher aucun de ces contrôles.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CA-1 | Écran de connexion | « Demander l'accès au portail » | `/demande-d-acces`, titre « Demander l'accès au portail »; aucun établissement présélectionné (deux offerts); la case d'accord est décochée |
| CA-2 | Formulaire vide | « Envoyer ma demande » | Résumé en alerte; chaque champ `aria-invalid` avec son message lié; le focus va à l'établissement; aucune requête au serveur |
| CA-3 | Tout rempli sauf l'accord, courriel incomplet | Envoyer | Messages du courriel et de l'accord seulement; rien ne part |
| CA-4 | `?etablissement=SQ-NORD`, tout rempli, accord coché | Envoyer | Un défi lu, sa preuve calculée (SHA-256, 4 bits nuls) et vérifiée; `POST /api/demandes-d-acces` porte la saisie, `accord: true`, `langue: fr-CA`, `siteWeb` vide; « Demande reçue » et le texte neutre, sans dire si une fiche concorde |
| CA-5 | Tout rempli | Envoyer; le serveur freine (429), puis ne répond pas (503) | « Trop de demandes depuis cet appareil. », puis « Le service ne répond pas… »; la saisie reste en place |
| CA-6 | Langue anglaise | Choisir « English » | « Request access to the portal », « First name », l'accord en anglais; la page annonce l'anglais |
