# Cas d'essai — US-454 : sel de pseudonymisation au coffre (application)

- **Exigences** : Devis 16.10 (cycle de vie des clés et secrets), 18.11 (pseudonymisation des extractions).
- **Objet essayé** : `SelsAuCoffre` (génération, lecture, renouvellement), `GererLesCles` (registre, destruction),
  `Pseudonyme.sous`, sur le double en mémoire du service de clés (ADR-0060, ADR-0101).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/cles/sel-de-pseudonymisation-au-coffre.feature`.

Établissement « SQ-CN »; aucun sel ni aucune clé au départ; usager « Rita ».

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| SP-01 | Aucun sel | Première extraction (lecture du sel) | Sel version 1; registre : « Générée » puis « Sel de pseudonymisation généré »; seule l'enveloppe est conservée | Génération au coffre, consignée |
| SP-02 | Sel version 1 | Deux extractions successives | Même pseudonyme pour Rita | Stabilité |
| SP-03 | Sel version 1, pseudonyme de Rita remis | L'exploitation renouvelle le sel, motif « Nouvelle phase » | Version 2; nouveau pseudonyme; l'ancien se recalcule sous la version 1; registre « Sel de pseudonymisation renouvelé » | Rotation tracée, stabilité des pseudonymes remis |
| SP-04 | Sel version 1 | Le pilotage tente le renouvellement | Accès refusé | Réservé à l'exploitation |
| SP-05 | Sel version 1 | Destruction de fin de contrat, puis extraction | Refus : clé détruite | Effacement cryptographique |
