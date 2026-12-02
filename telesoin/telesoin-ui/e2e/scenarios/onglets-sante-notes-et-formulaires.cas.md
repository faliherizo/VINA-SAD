# Cas e2e — US-571 : onglets Santé et Notes et formulaires de l'espace de l'usager

- **Exigence** : Devis 4.1, 4.3 à 4.5 et 4.9, addenda 1 Q40 (médication en SAD); maquette E07 (Santé, Formulaires
  et notes), question Q-E07-1 (nom de l'onglet : « Notes et formulaires »); ADR-0181, note 4.
- **Écrans** : `/usagers/{usager}/sante`, `/usagers/{usager}/notes-et-formulaires` (et l'ancienne adresse
  `/usagers/{usager}/formulaires`, qui y mène); comptes « intervenant » (consigne) et « pilote » (lit).
- **Données** : `e2e/donnees/onglets-sante-notes-et-formulaires.json` — l'usager fictif « 1111… » des doublures du
  dossier de santé, de la médication en SAD et du suivi clinique (`librairie/api-simulee.ts`,
  `librairie/medication-en-sad-simulee.ts`). Aucun point d'entrée nouveau.
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px pour les liens d'ancrage de l'onglet (24 px pour les écrans hérités qu'il héberge),
  aux largeurs 390, 768, 1280 et 1680.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-571-01 | Santé, compte « intervenant » | — | `h2` « Santé »; navigation « Volets du dossier de santé » : Problèmes, Allergies, Profil médicamenteux, Consultations, Chronologie et mesures, Médication en SAD, dans cet ordre; aucun `tablist`; les cinq volets visibles l'un sous l'autre (problème, criticité écrite « Potentiellement fatale », médicament, consultation); pas de section « Pièces jointes »; le nom est le seul `h1` (bandeau) |
| CE-571-02 | Santé | lien « Allergies » | l'adresse prend `#volet-allergies`; le focus est sur le titre « Allergies et intolérances » |
| CE-571-03 | Santé | lien « Médication en SAD » | le focus est sur le titre de la carte « Médication en SAD : administrations et suivi infirmier » |
| CE-571-04 | Santé, téléphone (390 px) | — | les liens d'ancrage passent à la ligne, aucun défilement horizontal; cibles ≥ 44 px |
| CE-571-05 | Santé, compte « pilote » | — | les volets se lisent; aucun bouton « Consigner un problème », « Consigner une allergie »… |
| CE-571-06 | Espace ouvert | onglet « Notes et formulaires » | adresse `…/notes-et-formulaires`, onglet marqué `aria-current="page"`; la carte « Interventions » (rédaction de la note, brouillons) est la première carte de l'onglet |
| CE-571-07 | Ancienne adresse `…/formulaires` | ouverture directe | redirigée vers `…/notes-et-formulaires`, même contenu |
| CE-571-08 | Bandeau | « Nouvelle note » | ouvre `…/notes-et-formulaires` |
| CE-571-09 | Documents | — | la section « Pièces jointes » y est, seule place des pièces à l'écran |
