# Cas e2e — US-582 : compétences à échéance et relevé des échéances à venir

- **Exigence** : Devis 5.3 et 4.1; réponses d'Urgences-santé (26-015-DO, addenda 8, M-04). ADR-0185.
- **Écran** : `/agenda`, compte « pilote » (permission `planification.competences.gerer`) : « Agenda de » → « Un
  intervenant » → `inf.tremblay` (encart « Compétences reconnues à … »), et carte « Échéances des compétences »
  de l'agenda du pilotage.
- **Données** : `e2e/donnees/competences-a-echeance.json`; la doublure `librairie/planification-simulee.ts` tient les
  compétences avec leur date de validité, le relevé (`GET /api/planification/competences/echeances?jours=`) et
  son export CSV (`…/echeances/csv`), au jour simulé du lundi 23 novembre 2026; une compétence échue de la doublure
  lève l'avertissement « Compétence échue » à l'assignation.
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px, aux largeurs 390, 768, 1280 et 1680; l'état d'une échéance (« Échue », « À échoir »)
  est écrit en toutes lettres, jamais porté par la seule couleur. État aussi éprouvé par la liste des écrans
  (`ecrans-de-la-navigation.ts`, « Agenda — échéances des compétences »).

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-582-E1 | Pilote, « Agenda de » : « Une équipe », Soutien à domicile Est | — | carte « Échéances des compétences » : tableau légendé « Échéances des 60 prochains jours, échues comprises, au 2026-11-23 », colonnes Intervenant, Compétence, Valide jusqu'au, État; trois lignes, par date : pilote.clinique · Permis de conduire valide · « Échue depuis 3 jour(s) »; inf.tremblay · Intervention en anglais · « À échoir dans 17 jour(s) »; pilote.clinique · Intervention en anglais · « À échoir dans 53 jour(s) »; lien « Exporter les échéances en CSV » vers `…/echeances/csv?jours=60` |
| CE-582-E2 | CE-582-E1 | « Horizon » : 30 jours | la légende dit « 30 prochains jours »; la ligne à 53 jours disparaît; le lien CSV vise `jours=30` |
| CE-582-E3 | Panneau de la rencontre du mardi 24 (permis requis) | « Assigner » pilote.clinique | avertissement « pilote.clinique — Avertissement — Compétence échue au jour de l'intervention (Permis de conduire valide) », champ « Motif d'acceptation » (non bloqué par défaut) |
| CE-582-E4 | « Agenda de » : « Un intervenant », inf.tremblay | — | la ligne dit « Reconnue par pilote.clinique · valide jusqu'au 2026-12-10 »; champ « Valide jusqu'au (facultatif) » décrit par son aide |
| CE-582-E5 | CE-582-E4 | « Permis de conduire valide », « Valide jusqu'au » 2027-12-31, « Reconnaître » | « Compétence reconnue. » annoncé; la ligne du permis dit « Reconnue par pilote.clinique · valide jusqu'au 2027-12-31 » |
