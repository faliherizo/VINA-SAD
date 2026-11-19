# Cas d'essai — Lot TI 12 : points d'entrée de l'accès de soutien (démarrage)

- **Exigence** : Devis 16.7 — « Toute prise en charge à distance d'une session ou tout accès de
  soutien aux données est autorisé, signalé à l'utilisateur lorsque pertinent, limité dans le temps et
  journalisé. »
- **Objet essayé** : les dix adresses `/api/exploitation/…/soutien…` et `/api/administration/soutien/…`
  (ADR-0037), application démarrée sur PostgreSQL réel.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/soutien/points-d-entree-du-soutien.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Établissement neuf | Le soutien `POST /api/exploitation/etablissements/{code}/soutien` | 201, « En attente »; demande versée au journal de l'établissement | Demande motivée, bornée, journalisée chez l'établissement |
| CE-02 | Établissement neuf | Même demande sans motif | 400 | Validation à la frontière |
| CE-03 | Établissement neuf | L'administration de l'établissement fait la demande | 403 | Seul le soutien de la plateforme demande |
| CE-04 | — | Demande pour un code inconnu | 404 | Établissement inscrit seulement |
| CE-05 | Établissement neuf, plafond par défaut | Demande au-delà du plafond | 422 | Plafond de l'établissement |
| CE-06 | Un accès demandé | Le soutien `GET /api/exploitation/soutien` | 200, l'accès y figure | Suivi des demandes |
| CE-07 | — | L'administration d'un établissement lit cette liste | 403 | Registre de l'exploitation |
| CE-08 | Accès demandé | `GET /api/administration/soutien/acces` par l'administration | 200, l'accès « En attente » | L'établissement voit les demandes |
| CE-09 | — | Une intervenante lit cette liste | 403 | Permission `plateforme.soutien.consulter` |
| CE-10 | Accès demandé | L'administration approuve (`…/approbation`) | 200, « En cours », échéance | Approbation par l'établissement |
| CE-11 | Accès demandé | Approuver pour 0 h | 400 | Validation à la frontière |
| CE-12 | Accès demandé | Une intervenante approuve | 403 | Permission `plateforme.soutien.decider` |
| CE-13 | Accès demandé | L'administration d'un autre établissement approuve | 404 | Cloisonnement |
| CE-14 | Accès déjà refusé | L'administration l'approuve | 422 | Une demande ne se décide qu'une fois |
| CE-15 | Accès demandé | L'administration refuse avec motif (`…/refus`) | 200, « Refusé » | Refus motivé |
| CE-16 | Accès demandé | Refus sans motif | 400 | Validation |
| CE-17 | Accès demandé | Une intervenante refuse | 403 | Permission |
| CE-18 | Accès demandé | L'administration d'un autre établissement refuse | 404 | Cloisonnement |
| CE-19 | Accès en cours | L'administration révoque avec motif (`…/revocation`) | 200, « Révoqué » | Révocation à tout moment |
| CE-20 | Accès en cours | Révocation sans motif | 400 | Validation |
| CE-21 | Accès en cours | Une intervenante révoque | 403 | Permission |
| CE-22 | Accès en cours | L'administration d'un autre établissement révoque | 404 | Cloisonnement |
| CE-23 | Accès en cours, portée configuration | Le soutien lit `…/soutien/{acces}/configuration` | 200, paramètres; acte au registre et au journal de l'établissement | Acte rattaché à l'accès et journalisé chez l'établissement |
| CE-24 | Accès en attente | Le soutien lit la configuration | 403 | Refus par défaut |
| CE-25 | Accès approuvé il y a 10 h pour 2 h | Le soutien lit la configuration | 403 | Expiration vérifiée à chaque requête |
| CE-26 | — | Le soutien lit sous un accès inconnu | 404 | Accès inexistant |
| CE-27 | Accès en cours | Le soutien lit sous un identifiant d'accès mal formé | 400 | Validation |
| CE-28 | Accès en cours, portée journal | Le soutien lit `…/soutien/{acces}/journal` | 200, entrées sans usager | Minimisation |
| CE-29 | Accès en cours, portée journal | Lecture avec une date mal formée | 400 | Validation |
| CE-30 | Accès en cours, portée configuration seule | Le soutien lit le journal | 403 | Portée de l'accès |
| CE-31 | Accès en cours pour un autre établissement | Le soutien lit le journal sous ce code | 404 | L'accès vaut pour son établissement |
| CE-32 | Accès en cours, un acte fait | `GET /api/administration/soutien/acces/{id}/actes` | 200, un acte | L'établissement voit les actes faits |
| CE-33 | Accès en cours | Une intervenante lit les actes | 403 | Permission |
| CE-34 | Accès en cours | L'administration d'un autre établissement lit les actes | 404 | Cloisonnement |
| CE-35 | Accès en cours | `GET /api/administration/soutien/acces/en-cours` | 200, un accès en cours | Bannière de l'établissement |
| CE-36 | — | Une intervenante lit les accès en cours | 403 | Permission |
