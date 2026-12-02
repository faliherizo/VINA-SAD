# Cas d'essai — US-586 : travaux planifiés, préavis et plafond mensuel (domaine)

- **Exigences** : Devis 14.8 (« au moins 20 jours ouvrables avant un travail planifié touchant l'environnement de
  Test/Formation et 30 jours ouvrables avant un travail touchant les environnements de Production »); Devis 17.1 (les
  maintenances planifiées ne sont exclues du calcul de disponibilité que si elles ont fait l'objet d'un avis au moins
  sept jours civils à l'avance et ne dépassent pas quatre heures par mois).
- **Décision** : ADR-0187.
- **Objets essayés** : `PolitiqueDesTravaux`, `CalendrierOuvrable`, `PlageDeTravaux`, `PorteeDesTravaux`,
  `FenetreDeTravaux`, `ExclusionsDuMois`.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/travaux/travaux-planifies.feature`.
- **Calendrier** : fuseau de Montréal (`America/Toronto`); l'avis est donné le lundi 4 janvier 2027 à 10 h. Le 20ᵉ jour
  ouvrable qui suit est le lundi 1ᵉʳ février, le 30ᵉ le lundi 15 février : les travaux sont admis le lendemain.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucun jour férié | Annoncer des travaux ordinaires en essai et formation le 2 février | Admis | 20 jours ouvrables entiers entre l'avis et les travaux (14.8) |
| CE-02 | idem | Les annoncer le 1ᵉʳ février | Refus `preavis-insuffisant`; premier début admis le 2 février | Avis trop tardif |
| CE-03 | idem | Annoncer des travaux ordinaires en production le 15 février, puis le 16 | Refus (premier début admis le 16), puis admis | 30 jours ouvrables en production |
| CE-04 | Jour férié le 18 janvier | Annoncer en essai et formation le 2 février | Refus; premier début admis le 3 février | Un jour férié ne compte pas |
| CE-05 | Aucun | Annoncer des travaux urgents exclus du calcul dans 3 jours | Refus `preavis-d-exclusion-insuffisant`; premier début admis le 11 janvier | 7 jours civils pour une fenêtre exclue (17.1) |
| CE-06 | Aucun | Annoncer des travaux urgents non exclus le lendemain | Admis | L'urgence se passe du préavis 14.8, sans exclusion |
| CE-07 | 180 min déjà exclues en production en mars | Annoncer 90 min exclues en mars, puis 60 | Refus `plafond-mensuel-depasse` (270 > 240), puis admis (240) | 4 h par mois et par environnement |
| CE-08 | 180 min exclues en production en mars, annulées; 180 min exclues en essai et formation en mars | Annoncer 4 h exclues en production en mars | Admis | Ni une fenêtre annulée ni un autre environnement ne comptent |
| CE-09 | Fenêtre exclue du 31 mars 23 h au 1ᵉʳ avril 3 h | Lire les exclusions de mars et d'avril | 60 min en mars, 180 en avril | Une fenêtre à cheval compte dans chaque mois pour sa part |
| CE-10 | Fenêtre annoncée qui commence le 2 février | Annuler le 1ᵉʳ février, puis de nouveau | Annulée, puis refus `deja-annulee` | Une fenêtre s'annule une fois |
| CE-11 | idem | Annuler le 2 février à 6 h 30 | Refus `deja-commencee` | Des travaux commencés ne s'annulent plus |
| CE-12 | Aucun | Annoncer des travaux dont le début précède l'avis; une fenêtre de 13 h; une portée sans établissement | Trois refus (`debut-passe`, `duree-maximale`, `portee-vide`) | Une annonce bien formée |
