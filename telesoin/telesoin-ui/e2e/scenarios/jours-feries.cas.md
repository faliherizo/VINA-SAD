# Cas e2e — jours fériés du contrat (Devis 14.1, 14.8; US-588, ADR-0192)

Scénarios de `scenarios/jours-feries.spec.ts`; données dans `donnees/jours-feries.json`. L'API est simulée selon la
forme de `GET`/`POST /api/exploitation/jours-feries` et `DELETE /api/exploitation/jours-feries/{jour}`, avec une liste
qui garde ce qu'on y inscrit et retire. Chaque état est éprouvé : axe-core sans violation (SGQRI 008 3.0 /
WCAG 2.2 AA), aucun débordement ni recouvrement, cibles ≥ 24 px (écran d'exploitation, non grand public), aux quatre
largeurs (390, 768, 1280, 1680).

| Cas | Situation | Geste | Attendu |
|---|---|---|---|
| CE-E1 | Exploitation connectée; quatre jours inscrits jusqu'au 25 décembre 2027, dont un passé | Menu Administration → « Jours fériés du contrat » | URL `/exploitation/jours-feries`; titre de niveau 1; « La liste porte jusqu'au 25 décembre 2027. »; quatre lignes; le jour passé marqué « Passé », sans bouton; trois boutons « Retirer » nommés par leur jour; le champ « Jour » n'admet que le lendemain et après |
| CE-E2 | Idem | Saisir le 2027-12-26, « Lendemain de Noël », « Boxing Day », puis « Inscrire » | `POST` du jour et des deux noms; notification « Jour férié inscrit »; cinq lignes; la couverture passe au 26 décembre 2027; la saisie est vidée |
| CE-E3 | Le serveur refuse un jour déjà inscrit (422) | Saisir le 2027-12-25, « Noël », puis « Inscrire » | Le refus est affiché; la saisie reste en place; la liste n'a pas changé |
| CE-E4 | Idem CE-E1 | « Retirer » sur le 1er juillet, puis « Garder », puis « Retirer » et « Retirer le jour » | La confirmation s'ouvre sous la ligne (état éprouvé), « Garder » la referme sans rien envoyer; la confirmation envoie `DELETE …/2027-07-01`; notification « Jour férié retiré »; trois lignes |
| CE-E5 | La liste ne porte que jusqu'au 1er juillet 2027 | Ouvrir l'écran | Avertissement « La liste ne porte que jusqu'au 1 juillet 2027 : prolongez-la… » |
