# ADR-0071 — Le service facturé rejoint la file des écarts du service rendu

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigence** : Devis **7.4** (rapprocher le service autorisé, planifié, rendu et facturé; signaler les écarts)
- **Story** : US-427 (lot G, partie G3)
- **S'appuie sur** : ADR-0043 (services rendus et file des écarts), ADR-0067 (factures des prestataires)
- **Migration** : aucune

## Contexte et problème

La file des écarts (ADR-0043) rapprochait l'autorisé, le planifié et le rendu; le facturé se rapprochait à part,
facture par facture (ADR-0067). Le critère 7.4 demande les quatre dans un même rapprochement : un pilote doit voir,
sur une occurrence, qu'elle a été facturée et si cette facturation concorde.

## Options considérées

1. **Lire les lignes facturées par un port de la file des écarts, les rattacher aux occurrences (même usager, même
   jour, même service) et faire écart d'une ligne discordante** (retenue).
2. Recalculer le rapprochement de chaque facture dans la file : écartée — les écarts de ligne sont déjà calculés et
   conservés à la réception de la facture, et la décision prise sur la facture en dépend.
3. Copier les lignes facturées dans les services rendus : écartée — une seconde vérité.

## Décision

Option 1.

- **Domaine** (`D/servicerendu/`) : `ServiceFacture` (facture, prestataire, rang, usager et service reconnus,
  jour, code facturé, écarts en clair) et `facture(prevue, service)`; `Rapprochement.facturation` — une ligne
  discordante fait l'écart `FACTURE_EN_ECART`; port `ServicesFactures`.
- **Application** : `RapprocherLesServices` joint à chaque occurrence les lignes qui la facturent (le service rendu
  s'il y en a un, sinon le planifié); les lignes facturées pour un **usager de la file** sans occurrence qu'elles
  facturent sont listées à part. Les autres lignes (usager inconnu, usager hors de la portée) restent à l'écran des
  factures : la file ne montre que des usagers des équipes de sa portée.
- **Infrastructure** : `ServicesFacturesJdbc` lit `ligne_de_facture`, reconnaît l'usager par son NAM et le service
  par son code ou code externe, comme au rapprochement de la facture; écran « Services rendus » (lignes facturées
  sous l'occurrence, « Facturé sans occurrence planifiée »).

## Conséquences

- Positives : autorisé, planifié, rendu et facturé se lisent dans une même file (`RapprochementTest`,
  `ServicesRendusApplicationTest` › facture, `FacturationSurPostgresTest`, BDD US-427, e2e `services-rendus.spec.ts`).
- Négatives : le rattachement se fait au jour; deux visites du même service chez le même usager le même jour sont
  toutes deux rattachées à la ligne; le facturé dépend du format d'import des factures (TFP1 d'hypothèse, critère 9.1).

## Décisions à faire valider

1. La règle de rattachement (usager, jour, service) — un numéro d'occurrence sur la ligne de facture la rendrait
   exacte si le format réel le porte.
