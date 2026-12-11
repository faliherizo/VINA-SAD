# Cas d'essai — US-620 : plusieurs responsables d'un partenaire à l'écran (interface)

- **Exigence** : Devis 8.1 — « répertoire des partenaires avec leurs coordonnées, territoires, services, capacités,
  responsables et statuts ». Revue finale du 2026-12-10 : le formulaire n'éditait qu'un responsable principal.
- **Décision** : aucune nouvelle; le domaine retient déjà de 1 à 10 responsables par fiche (`FicheDuPartenaire`,
  ADR-0047). L'écran les rend tous éditables.
- **Objet essayé** : `RepertoireDesPartenaires` (`fonctionnalites/partenaires/repertoire-des-partenaires.ts`).
- **Logique serveur** : `points-d-entree-des-partenaires.feature` CE-24 (telesoin-bootstrap, US-424/US-620).
- **Preuves** : Karma `repertoire-des-partenaires.spec.ts`; e2e `scenarios/partenaires.spec.ts` (état « trois
  responsables » contrôlé par axe, débordement et recouvrement).

| Cas | Situation | Résultat attendu |
|---|---|---|
| CE-01 | Inscription d'un partenaire | Une rangée « Responsable 1 » vide; la consigne dit « au plus 10 » |
| CE-02 | Modification d'une fiche à deux responsables | Deux rangées remplies, dans l'ordre de la fiche |
| CE-03 | « Ajouter un responsable » | Une rangée de plus; le focus va à son champ « Nom du responsable » |
| CE-04 | « Retirer ce responsable (responsable n) » | La rangée disparaît, l'annonce le dit (`role="status"`), le focus va au nom de la rangée voisine |
| CE-05 | Une seule rangée | Aucun bouton de retrait (au moins un responsable) |
| CE-06 | Dix rangées | Le bouton d'ajout disparaît; l'appel direct du geste n'ajoute rien |
| CE-07 | Rangée laissée sans nom | Elle n'est pas envoyée; les autres le sont, nettoyées (espaces, champs vides à `null`) |
| CE-08 | Enregistrement | La commande porte tous les responsables saisis, dans l'ordre affiché |
