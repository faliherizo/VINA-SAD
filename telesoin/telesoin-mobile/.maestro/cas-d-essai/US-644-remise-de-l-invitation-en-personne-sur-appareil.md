# Cas d'essai — remise de l'invitation au portail en personne, sur l'appareil (US-644)

- **Exigences** : Devis 18.13 et 16.15 (le canal de remise journalisé, jamais le secret); étude
  [`compte-de-l-usager.md`](../../../../docs/XX977349-261102/analyse/compte-de-l-usager.md) (« Sans courriel ni
  téléphone : l'intervenante affiche un code QR sur l'application mobile, en visite »).
- **Décisions** : ADR-0244 (invitation à usage unique, deux parts), ADR-0265 (remise en personne depuis l'application
  de l'intervenante).
- **Parcours** : `.maestro/19-remise-de-l-invitation-en-personne.yaml`, puis `.maestro/20-remise-hors-ligne.yaml`
  (mode avion posé par le script entre les deux), joués par `outils/demontrer-sur-appareils.sh` (`PARCOURS=remise`
  pour eux seuls). Après le parcours 19, le script lit ce que la doublure a reçu (`GET /__controle/etat`, `remises`);
  après le 20, il copie le stockage de l'application et y cherche chaque code et chaque jeton émis.
- **Doublure** : `GET /api/registre-usagers/{u}/portail`, `POST …/portail/invitations` (409 si une invitation est
  active), `POST …/invitations/reemission`; code et jeton tirés au hasard à chaque émission.
- **Non éprouvé ici** : la vraie API (contrat serveur : `RemiseDeLInvitationAuPortailTest`, BDD CE-01 à 08, contrats
  HTTP sur PostgreSQL et SQL Server); la lecture du code QR par un second téléphone (le symbole est vérifié par les
  essais Node : zone de silence, motif de repérage).

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| RP-M-01 | Fiche de la visite de Mme Tremblay, en ligne | Descendre jusqu'à « Accès au portail de l’usager » | L'explication et l'action « Remettre l’invitation au portail en personne » |
| RP-M-02 | RP-M-01 | Toucher l'action, puis « Invitation remise » | « Affiché une seule fois… » en tête, code QR (`code-qr`), code de remise, lien, échéance; puis « Invitation remise : le code et le code QR ne sont plus affichés. », le code QR retiré |
| RP-M-03 | RP-M-02 (invitation active) | Toucher de nouveau l'action | Réémission : « L’invitation précédente est révoquée. », nouveau code QR; la doublure a reçu `INVITER_AU_PORTAIL` puis `REEMETTRE_L_INVITATION`, lien et code `EN_PERSONNE`, sans aucun secret dans ce qu'elle retient |
| RP-M-04 | RP-M-03, mode avion | — | « Sans réseau, l’invitation ne peut pas être émise… »; l'action n'est pas offerte |
| RP-M-05 | Après RP-M-04 | Copie du stockage de l'application | Aucun code ni jeton émis n'y figure |
