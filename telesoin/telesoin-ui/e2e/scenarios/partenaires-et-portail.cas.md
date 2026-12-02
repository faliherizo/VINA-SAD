# Cas e2e — US-578 : partenaires côté établissement et portail partenaire (E13)

- **Exigence** : Devis 8.1 à 8.6 (et 2.4, 7.6 par le portail); addenda 1 Q18 (PSI en lecture seule), Q35 (échanges);
  maquette E13 a et E13 b; ADR-0181, note 11.
- **Écrans** : `/partenaires` et `/mandats-partenaires` (rendus par la page « Partenaires », chacun à son adresse),
  compte « pilote »; `/portail-partenaire`, compte « partenaire ». Aucun point d'entrée nouveau.
- **Données** : `e2e/donnees/partenaires-et-portail.json` — la doublure des partenaires (`librairie/partenaires-simules.ts`) :
  « EÉSAD de la Côte », son mandat en cours sur « Tremblay, Louise », la demande orientée de « Gagnon, Paul », les avis
  « Nouvelle demande à accepter ou à refuser » et « Échéance d’une demande confiée ». Données fictives.
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px (portail grand public), aux largeurs 390, 768, 1280 et 1680; la vue active est dite par
  `aria-current`, la graisse et le trait; l'état d'un avis et d'une pièce est écrit en mots.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-578-01 | `/partenaires`, compte « pilote » | — | navigation « Vues de la page Partenaires » : « Répertoire » (`aria-current="page"`), « Mandats en cours »; un seul `h1` « Répertoire des partenaires »; la liste « Partenaires du répertoire » |
| CE-578-02 | Vue « Répertoire » | lien « Mandats en cours » | adresse `/mandats-partenaires`; « Mandats en cours » porte `aria-current="page"`; `h1` « Mandats des partenaires »; le mandat de « Tremblay, Louise » avec « Pièces déposées par le partenaire » et « Services rendus hors plan » |
| CE-578-03 | Vue « Mandats en cours » | « Écrire à EÉSAD de la Côte » | le formulaire s'ouvre sous le mandat, dans le flux (aucun recouvrement); « Annuler » le referme |
| CE-578-04 | `/portail-partenaire`, compte « partenaire » | — | `h1` « Portail partenaire — EÉSAD de la Côte »; phrase « Votre accès ouvre : … »; navigation « Sections du portail » : « Avis », « Demandes orientées », « Mes mandats », « Visites à confirmer », « Plans partagés », « Mes disponibilités », « Documents partagés », « Échanges »; titres `h2` dans l'ordre : avis, demandes, mandats, visites, plans, disponibilités, documents |
| CE-578-05 | Avis | — | « Avis — les actions requises d’abord »; chaque avis dit « Action requise » ou « Information » en mots |
| CE-578-06 | Avis « Nouvelle demande » | « Voir la demande de Gagnon, Paul » | le focus passe à la demande orientée de « Gagnon, Paul » |
| CE-578-07 | Avis « Échéance » | « Voir le mandat de Tremblay, Louise » | le focus passe au mandat de « Tremblay, Louise » |
| CE-578-08 | Navigation du portail | lien « Mes mandats » | adresse `#mandats`; le focus est sur le titre « Mes mandats » |
| CE-578-09 | Navigation du portail | lien « Échanges » | adresse `/echanges` (US-581) |
| CE-578-10 | Type restreint à `ORIENTATIONS` | — | navigation : « Avis », « Demandes orientées », « Mes mandats », « Échanges » seulement; ni visites, ni plans, ni disponibilités, ni documents |
