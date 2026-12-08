# Cas d'essai — US-600 : accès au dossier limité au territoire, réglable (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 1.3 (paramétrage par territoire) et 18.8 (moindre privilège); QR-06, question 5 de la lettre
  de l'addenda 2 : « l'accès d'un intervenant au dossier doit-il être limité à son territoire, en plus de son
  équipe? ». Réponse de la Solution : un **réglage de l'établissement, éteint par défaut** (ADR-0197).
- **Objet essayé** : le paramètre `usager / accesAuDossierLimiteAuTerritoire`
  (`PUT /api/administration/parametres/{module}/{cle}`) et la lecture du dossier de santé
  `GET /api/usagers/{usager}/sante`, sous un rôle limité à l'équipe, dans l'application démarrée sur PostgreSQL
  (Testcontainers).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/usager/acces-au-dossier-limite-au-territoire.feature`.
- **Prérequis** : un démon Docker (comme les autres essais `*SurPostgresTest`).
- **Situation de départ commune** : un établissement neuf, tous modules actifs; deux territoires (Côte-de-Gaspé,
  Haute-Gaspésie), chacun son CLSC; l'équipe SAD du CLSC de Gaspé, dont Mme Gagnon est membre, suit trois usagers :
  l'un réside en Côte-de-Gaspé, l'autre en Haute-Gaspésie, le troisième n'est rattaché à aucun territoire.
  Mme Gagnon lit le dossier par un rôle personnalisé **limité à l'équipe**.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | `GET /api/administration/parametres` | `accesAuDossierLimiteAuTerritoire` déclaré au module `usager`, valeur `false` | Éteint par défaut (AD-05) |
| CE-02 | Réglage éteint | Mme Gagnon lit les trois dossiers | 200 pour chacun | Éteint, le territoire ne ferme rien |
| CE-03 | Réglage allumé | Mme Gagnon lit le dossier de l'usager de Côte-de-Gaspé | 200 | Le territoire de son équipe s'ouvre |
| CE-04 | Réglage allumé | Mme Gagnon lit le dossier de l'usager de Haute-Gaspésie | 403, « hors de vos territoires » | La borne s'ajoute à l'équipe |
| CE-05 | Réglage allumé | Mme Gagnon lit le dossier de l'usager sans territoire | 200 | L'usager non rattaché reste lisible par son équipe |
| CE-06 | Réglage allumé, port d'attache de Mme Gagnon au CLSC de Haute-Gaspésie | Mme Gagnon lit le dossier de l'usager de Haute-Gaspésie | 200 | Le port d'attache ajoute son territoire |
| CE-07 | Réglage allumé | Une intervenante au rôle de départ (tout l'établissement) lit le dossier de Haute-Gaspésie | 200 | La borne ne touche pas les rôles d'établissement |
| CE-08 | Réglage allumé puis éteint | Mme Gagnon lit le dossier de l'usager de Haute-Gaspésie | 200 | Le réglage se lit à chaque requête |
