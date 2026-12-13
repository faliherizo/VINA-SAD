# Cas e2e — Facturation des usagers, côté établissement (US-630)

- **Exigence** : bordereau de prix, items 11 et 12 (addenda no 3); ADR-0250 — l'administration de l'établissement lit
  ses relevés mensuels : usagers facturables au court et au long terme, montant, cumul contre le volume du bordereau,
  et le détail **sous pseudonyme**, page par page.
- **Écran** : `/facturation-des-usagers`, rubrique « Administration »; rôle TS_ADMINISTRATION (permission
  `plateforme.facturation-des-usagers.consulter`).
- **Données** : `e2e/donnees/facturation-des-usagers.json` — un relevé provisoire (10 long terme, 3 court terme,
  115.00 $), 13 lignes pseudonymisées, un mois clos. Les prix sont des valeurs d'essai, jamais ceux d'un contrat
  signé. Double : `e2e/librairie/facturation-des-usagers-simulee.ts`.
- **Contrôles à chaque état** : axe-core sans violation; aux largeurs de référence, aucun débordement ni
  recouvrement, cibles d'au moins 24 px.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CF-1 | Relevé provisoire du mois précédent | Ouvrir l'écran | « Provisoire »; montant « 115.00 $ »; types long et court terme; alerte du volume; détail légendé de 10 lignes sous pseudonyme de 16 signes |
| CF-2 | 13 usagers facturables | Page 2 du détail | Le serveur rend la page 2 (`page=1&taille=10`) : 3 lignes |
| CF-3 | Un mois clos à l'historique | « Ouvrir le relevé de 2027-02 », puis « Exporter en CSV » | Le relevé de 2027-02 s'affiche; l'export est demandé au format CSV et annoncé |
