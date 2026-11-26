# Cas d'essai — US-510 : la voie temps réel servie par plusieurs instances de l'API

- **Exigence** : Devis 6.7 (et toute ligne citant ADR-0022) — « courtier temps réel en mémoire (une seule instance) ».
- **Objets essayés** : `CourtierDesDiffusions`, `CourtierEnMemoire`, `RelaisVersUnCourtierExterne`,
  `ConfigurationDuCourtierTempsReel`, `ConfigurationTempsReel`; relais TLS de service
  (`outils/tls/relais-tls-de-service.*`); profil « courtier » du docker-compose (ActiveMQ Artemis) — ADR-0131.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/plateforme/courtier-temps-reel.feature` (CE-07, CE-08).
- **Autres preuves** : `TempsReelSurPlusieursInstancesTest` (CE-01 à CE-06 : deux applications complètes sur la même
  base PostgreSQL et le même courtier Artemis en conteneur, derrière son relais TLS), `CourtierDesDiffusionsTest`,
  `GardeDesLiensInternesTest`; non-régression de la voie en mémoire : `VoieTempsReelAuthentifieeSurPostgresTest`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Instances A et B sur le même courtier; intervenante connectée à A, abonnée au fil d'un usager de son établissement | B diffuse un message sur ce fil | L'abonnée de A le reçoit | Diffusion entre instances |
| CE-02 | Deux utilisatrices connectées à A, abonnées à leur file `/user/queue/notifications` | B émet une notification à la première | Elle seule la reçoit | Files individuelles entre instances (registre diffusé) |
| CE-03 | Intervenante d'un établissement X connectée à A | Abonnement au fil d'un usager de Y, puis B y diffuse | Abonnement refusé (ERROR), rien reçu; l'abonné légitime de Y reçoit | Cloisonnement par établissement inchangé |
| CE-04 | Relais actif | Poignée de main sans session, sur A et sur B | 401 sur chacune | Authentification des abonnements inchangée |
| CE-05 | Client connecté à B | Envoi direct à `/topic/...` | Refusé; rien ne paraît sur A | Seul `/app` reçoit des envois |
| CE-06 | Courtier derrière son relais TLS | STOMP en clair sur le réseau; TLS avec une autre autorité; TLS avec l'autorité attendue | Fermé; refusé; admis | Lien vers le courtier chiffré et vérifié (Devis 16.9) |
| CE-07 | Aucun hôte de courtier | La voie choisit son courtier | Courtier en mémoire | Poste seul inchangé |
| CE-08 | Hôte de courtier et autorité | La voie choisit son courtier | Relais vers le courtier externe | Multi-instance par configuration |
