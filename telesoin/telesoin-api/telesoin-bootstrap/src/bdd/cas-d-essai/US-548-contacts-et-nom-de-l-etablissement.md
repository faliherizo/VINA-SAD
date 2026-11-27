# Cas d'essai — US-548 : contacts de l'organisme et nom de l'établissement (points d'entrée)

- **Exigences** : DYN-SA-01 (« inscrire un tenant : code immuable, nom, […] contacts »; « le nom est modifiable »),
  DYN-SA-09 (actes de l'exploitation versés au journal de l'établissement visé), DYN-SA-10 (aucune donnée de santé).
  Grille des besoins de l'espace d'exploitation : `02_architecture/16_espace_d_exploitation_grille_des_besoins.md`
  (besoins T-03, T-04).
- **Décision** : ADR-0148. **Application démarrée, PostgreSQL réel** (profil `test-postgres`, MockMvc à travers les
  chaînes de sécurité), table `contact_etablissement` (Liquibase 198) cloisonnée par la sécurité au niveau des lignes.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/plateforme/contacts-de-l-etablissement.feature`.
- **Autres preuves** : `ContactsDeLEtablissementTest` (domaine, 100 %), `GererLesContactsTest` (application),
  `EspaceDeLExploitationSurPostgresTest` › contactsCloisonnes (RLS : un autre établissement n'en voit rien),
  e2e `espace-d-exploitation.spec.ts` (CE-E1, CE-E2).

| Cas | Point d'entrée | Situation | Résultat attendu |
|---|---|---|---|
| CE-01 | `PUT /api/exploitation/etablissements/{code}/contacts` puis `GET` | L'exploitation déclare deux contacts (contrat, sécurité) | 200; relus dans l'ordre de saisie, nettoyés; l'acte `ADMINISTRER_UN_ETABLISSEMENT` est versé au journal de l'établissement visé, avec provenance |
| CE-02 | idem | Un contact au courriel invalide | 422 (refus `refus.domaine.tenant.contact-courriel`); la liste précédente demeure |
| CE-03 | idem, onze contacts | Au-delà de dix | 400 (validation de la frontière); rien n'est enregistré |
| CE-04 | `GET …/contacts` | L'administration d'un établissement | 403, dès la chaîne de sécurité |
| CE-05 | `POST /api/exploitation/etablissements/{code}/nom` | L'exploitation renomme l'établissement | 204; le registre montre le nouveau nom; le code ne change pas |
