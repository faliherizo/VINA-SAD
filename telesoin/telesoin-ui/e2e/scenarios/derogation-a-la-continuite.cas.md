# Cas e2e — US-585 : dérogation aux conflits bloquants au remplacement et au transfert

- **Exigence** : Devis 2.7, 5.3, 5.5 et 5.12; réponses d'Urgences-santé (26-015-DO, addenda 7, Q4 et Q6) — une règle
  peut être levée par une personne autorisée, avec un motif, au journal. ADR-0184 (note du 2026-12-04).
- **Écran** : `/continuite`, compte « pilote » (rôle de départ ROLE_TS_PILOTAGE, qui porte
  `planification.conflits.deroger`).
- **Données** : `e2e/donnees/derogation-a-la-continuite.json`; la doublure `librairie/continuite-simulee.ts` bloque
  pilote.clinique (« Soins de plaies » requis, non reconnu), offre la dérogation au pilotage (`derogeable: true`) et
  ne l'accepte que demandée **et** motivée. L'aperçu d'un transfert dit si la dérogation est possible, et la
  dérogation demandée y fait passer l'occurrence bloquée.
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px, aux largeurs 390, 768, 1280 et 1680.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-585-E4 | Pilote, remplaçants de inf.tremblay pour le 2026-11-25 | Saisir « pilote.clinique » et choisir sa suggestion, marquée « bloqué » (US-635), un motif, « Remplacer » | alerte « Vous pouvez y déroger en donnant un motif »; le champ s'intitule « Motif de la dérogation », décrit par l'aide « … consignée sur l'assignation et au journal, à votre nom. »; bouton « Déroger et remplacer » |
| CE-585-E5 | CE-585-E4 | « Déroger et remplacer » sans motif | alerte « Donnez le motif de la dérogation avant de déroger. »; rien n'est envoyé |
| CE-585-E6 | CE-585-E5 | motif « Seule infirmière de garde ce jour-là », « Déroger et remplacer » | annonce « pilote.clinique remplace inf.tremblay. »; l'intervention remplacée quitte la liste |
| CE-585-E7 | Pilote, transfert en bloc de inf.tremblay à pilote.clinique dès le 2026-11-24 | « Voir l'aperçu » | les deux visites « Restent en place » (conflit dit); case « Déroger aux conflits bloquants », non cochée, décrite par son aide |
| CE-585-E8 | CE-585-E7 | Cocher la case | annonce « Aperçu par dérogation affiché; rien n'est encore transféré. »; les visites « Passent à pilote.clinique » avec leur conflit; le champ s'intitule « Motif de la dérogation » |
| CE-585-E9 | CE-585-E8 | motif « Départ, seule disponible », « Transférer » | le transfert paraît dans « Transferts récents » (en bloc); l'aperçu est retiré |
