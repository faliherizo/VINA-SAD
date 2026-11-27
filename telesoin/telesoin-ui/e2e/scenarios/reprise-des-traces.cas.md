# Cas e2e — reprise des tracés manquants (critère 6.3, ADR-0144)

Scénarios de `scenarios/reprise-des-traces.spec.ts`; données dans `donnees/reprise-des-traces.json`. Chaque état est
éprouvé : axe-core sans violation, aucun débordement ni recouvrement, cibles ≥ 24 px, aux quatre largeurs (390, 768,
1280, 1680).

| Cas | Story | Situation | Geste | Attendu |
|---|---|---|---|---|
| CE-01 | US-539 | Pilote sans la permission `planification.traces.reconstituer`, écran `/routes` | Ouvrir l'écran | Aucune carte « Reprise des tracés manquants » (refus par défaut) |
| CE-02 | US-539 | Personne qui détient la permission; plan du 20 novembre antérieur au tracé (route sans tracé) | Lire le plan | La route n'annonce aucun tracé reconstitué; la carte « Reprise des tracés manquants » est offerte |
| CE-03 | US-539 | CE-02 | « Reprendre les tracés manquants » | Bilan « Lot traité … D'autres routes attendent : relancez la reprise. » |
| CE-04 | US-539 | CE-03 | « Reprendre les tracés manquants » de nouveau | Bilan « Reprise terminée … »; le plan relu montre « Tracé reconstitué le » sous la route |
| CE-05 | US-539 | Aucun service d'itinéraires configuré | « Reprendre les tracés manquants » | « Aucun service d'itinéraires n'est configuré : la reprise n'a rien fait. » |
