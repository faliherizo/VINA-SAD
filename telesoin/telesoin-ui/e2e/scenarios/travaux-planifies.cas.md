# Cas e2e — travaux planifiés et avis aux établissements (US-586; Devis 14.8, 17.1, 13.8)

Scénarios de `scenarios/travaux-planifies.spec.ts`; données dans `donnees/travaux-planifies.json`. L'API est simulée
(`librairie/travaux-planifies-simules.ts`, branchée dans `librairie/api-simulee.ts`) selon la forme de
`GET/POST /api/exploitation/travaux-planifies`, `POST …/{identifiant}/annulation`,
`GET …/exclusions?environnement=…&mois=…` et `GET /api/travaux-annonces`. La doublure refuse comme le domaine, à gros
grain : un début trop proche (avis trop tardif) et une fenêtre exclue qui porterait le mois au-delà de 240 minutes.

Chaque état est éprouvé : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement ni recouvrement,
aucun texte recouvert, cibles ≥ 44 px, aucun bouton collé au contenu voisin (`boutonsCollesAuContenu`) ni à son voisin,
aux quatre largeurs (390, 768, 1280, 1680). L'écran « Travaux planifiés » est aussi ajouté à la liste commune des
contrôles de mise en page et d'espacement (`librairie/ecrans-de-la-navigation.ts`).

| Cas | Situation | Geste | Attendu |
|---|---|---|---|
| CE-E1 | Exploitation connectée; une fenêtre de production planifiée (SQ-EST sans contact), une fenêtre de test annulée | Menu Administration → « Travaux planifiés » | URL `/exploitation/travaux-planifies`; titre de niveau 1; règles rappelées (30 et 20 jours ouvrables, 7 jours civils, 240 minutes); la fenêtre planifiée montre « Exclue du calcul », ses avis remis et « Sans contact déclaré, donc non avisés : SQ-EST »; l'annulée n'offre pas « Annuler » |
| CE-E2 | Idem | Saisir une fenêtre de production dans 60 jours, 2 h, établissement SQ-CN choisi, motif fr et en, « Annoncer et aviser les établissements » | `POST` avec `environnement`, instants ISO, `touteLaPlateforme: false`, `etablissements: ["SQ-CN"]`, `exclueDuCalcul: true`; notification « Fenêtre annoncée »; la liste relue compte trois fenêtres |
| CE-E3 | Idem | « Établissements choisis » sans en cocher aucun, annoncer | Avertissement « Choisissez au moins un établissement, ou toute la plateforme. »; aucune requête |
| CE-E4 | Idem | Fenêtre de production dans 5 jours, non urgente | Refus 422 « avis trop tardif » affiché; la saisie demeure |
| CE-E5 | Idem | Fenêtre de production dans 60 jours, 5 h, exclue du calcul | Refus 422 « plafond de 240 min (4 h) par mois » affiché; la saisie demeure |
| CE-E6 | Idem | « Annuler » sur la fenêtre planifiée, puis « Annuler la fenêtre » dans la confirmation sous la ligne | Confirmation dans le flux (aucune fenêtre native); `POST …/annulation`; notification « Fenêtre annulée »; la fenêtre relue est « Annulée » et n'offre plus « Annuler » |
| CE-E7 | Idem | Exclusions : production, mois 2027-03, « Afficher »; puis test et formation | « 2027-03 : 120 min exclues sur 240 permises (Production) » et la fenêtre listée; puis « Aucune fenêtre exclue ce mois-ci. » |
| CE-E8 | Intervenante connectée; une fenêtre annoncée qui touche son établissement | Ouvrir l'accueil | Bandeau `role="status"` « Travaux planifiés du … au … : » avec le motif |
