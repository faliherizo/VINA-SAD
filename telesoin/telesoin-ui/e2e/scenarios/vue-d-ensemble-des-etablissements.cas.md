# Cas e2e — vue d'ensemble des établissements pour l'exploitation (US-587, ADR-0190)

Scénarios de `scenarios/vue-d-ensemble-des-etablissements.spec.ts`; données dans
`donnees/vue-d-ensemble-des-etablissements.json`. L'API est simulée (`librairie/api-simulee.ts`) selon la forme de
`GET /api/exploitation/vue-d-ensemble` (filtres `etat`, `recherche`, `licencesEnAlerte`, `sansAdministrateurActif`) et
de `GET /api/exploitation/vue-d-ensemble/export` (CSV). Chaque état est éprouvé : axe-core sans violation
(SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement ni recouvrement, aucun texte recouvert, cibles ≥ 44 px, aux quatre
largeurs (390, 768, 1280, 1680). L'écran est aussi ajouté à la liste commune des contrôles de mise en page et
d'espacement (`librairie/ecrans-de-la-navigation.ts`), dont la règle « boutons collés au contenu ».

| Cas | Situation | Geste | Attendu |
|---|---|---|---|
| CE-V1 | Exploitation connectée; 4 établissements | Menu Administration → « Vue d’ensemble des établissements » | URL `/exploitation/vue-d-ensemble`; titre de niveau 1; tableau à légende « Établissements retenus : 4 sur 4 »; pour SQ-CN : « Actif », « 18 / 20 », « En alerte », 2 modules, 2 administrateurs, incident `SOU-2026-000042` « En cours »; pour SQ-NEW : « Sans plafond », « Aucun administrateur actif », « Aucun incident »; la note dit qu'aucun quota par établissement n'existe |
| CE-V2 | Idem | Choisir l'état « Suspendu », cocher « Licences en alerte seulement », « Afficher » | La demande porte `etat=SUSPENDU&licencesEnAlerte=true`; « Établissements retenus : 1 sur 4 »; l'annonce aux lecteurs d'écran le dit |
| CE-V3 | Idem | Saisir « zzz », « Afficher » | « Aucun établissement ne répond à ces filtres. »; le formulaire reste utilisable |
| CE-V4 | Idem | « Exporter en CSV » | La demande d'export porte les mêmes filtres; un fichier `vue-d-ensemble-des-etablissements.csv` est enregistré; notification « Export enregistré » |
| CE-V5 | Recherche de plus de 100 caractères | « Afficher » | Refus 422 affiché; « Afficher » reste utilisable |
