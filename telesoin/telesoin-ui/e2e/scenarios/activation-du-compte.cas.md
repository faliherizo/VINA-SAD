# Cas e2e — Activation du compte du portail par l'usager ou son proche (US-643)

- **Exigence** : Devis 18.13 et 16.18; ADR-0244 — l'usager, ou le proche invité, ouvre lui-même son compte par le lien
  reçu, le code de remise et la date de naissance de l'usager; aucun compte d'usager ne s'ouvre à l'administration.
- **Écran** : `/activation#jeton=…`, public, sans session.
- **Données** : `e2e/donnees/activation-du-compte.json` — un jeton de la forme émise, la saisie de Rita, les deux
  comptes rendus (second facteur proposé, imposé), une amorce et quatre codes de secours. Côté serveur, le refus
  indifférencié, la révocation après cinq essais, l'échue, la révoquée, la consommée et le cloisonnement sont éprouvés
  par `ActivationSurPostgresTest` / `ActivationSurSqlServerTest`, le frein par `ReglesDAuthentificationSurPostgresTest`,
  et les règles par `activation-du-compte-du-portail.feature`.
- **Contrôles à chaque état** : axe-core sans violation; aux largeurs de référence (320 à 1680 px, dont 360, 390,
  768, 1280 et 1680), aucun débordement ni recouvrement, cibles d'au moins 44 px (public âgé).

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CA-1 | Lien sans jeton | Ouvrir `/activation` | « Ce lien d'activation est incomplet… » en alerte; aucun formulaire |
| CA-2 | Lien complet | Ouvrir, puis saisir le mot de passe et sa confirmation | Le jeton disparaît de l'adresse; chaque critère se lit « À faire » puis « Fait »; « Activer mon compte » ne s'ouvre qu'une fois tout rempli |
| CA-3 | Formulaire rempli | Activer; le serveur refuse (403), puis applique sa politique (422), puis freine (429) | Le même refus qui ne nomme ni le code ni la date seuls; la politique en détail (« au moins 14 caractères »); « Trop d'essais depuis cet appareil. » |
| CA-4 | Second facteur proposé | Activer, puis « Plus tard », puis « Aller à la connexion » | `POST /api/activation` porte jeton, code, date et mot de passe, jamais dans l'adresse; l'identifiant attribué « u7kq-3mpx-9w » montré; retour à `/connexion` |
| CA-5 | Second facteur imposé (proche) | Activer; « Activer le second facteur »; code faux, puis bon code; « Je les ai notés » | Pas de « Plus tard »; QR et clé; « Ce code ne correspond pas. »; quatre codes de secours; l'identifiant « h4pd-8rxe-2m » |
| CA-6 | Lien complet, langue anglaise | Choisir « English » | « Activate your account », « Handover code », « Activate my account »; la page annonce l'anglais |
