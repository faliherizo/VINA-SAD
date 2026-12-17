# ADR-0274 — Témoin de session daté pour l'application installée

- **Statut** : Accepté
- **Date** : 2026-12-16
- **Exigences** : Devis 18.14 (durée des sessions), 23.7 (accès mobile), 6.8 (travail sans connectivité)
- **S'appuie sur** : ADR-0025 (sessions encadrées), ADR-0049 (sessions partagées)
- **Story** : US-654 · **Migration** : aucune

## Contexte et problème

Le témoin `JSESSIONID` n'a pas de durée de vie : un navigateur l'efface en se fermant. C'est voulu sur un poste partagé.

L'application installée emploie le même témoin, tenu par la pile réseau du système. Android le conserve. iOS l'efface
quand l'application se ferme, et il la ferme de lui-même pour libérer de la mémoire. Essayée sur un iPhone 17 simulé le
2026-12-16, l'application redemandait l'identifiant et le mot de passe à chaque ouverture.

## Options envisagées

1. **Dater le témoin pour tous.** Écartée : fermer le navigateur d'un poste partagé ne fermerait plus la session.
2. **Garder un jeton dans l'application.** Écartée : un secret lisible par le code, que le témoin `HttpOnly` évite.
3. **Dater le témoin pour la seule application installée (retenue).** Elle se nomme par un en-tête.

## Décision

- L'application installée envoie `X-Telesoin-Client: application-installee`. Un navigateur n'envoie rien, y compris
  pour l'export web d'Expo.
- `TemoinDeSessionSelonLeClient` date alors le témoin de la borne haute de la session (`server.servlet.session.timeout`,
  8 h). `Secure`, `HttpOnly` et `SameSite=Lax` ne changent pas.
- Rien ne change au serveur : l'inactivité et la revalidation fixées par l'établissement ferment la session
  (`FiltreDureeDeSession`), quel que soit l'âge du témoin.

## Conséquences

- **Positives** : sur iPhone, la session reprend après une fermeture, comme sur Android.
- **Négatives** : le témoin se date à l'ouverture. Une session employée sans arrêt plus de huit heures demande une
  nouvelle connexion sur iPhone.
- **Sécurité** : l'en-tête n'est pas une preuve. Qui l'imite prolonge son propre témoin, jamais la session.

## Vérification

`TemoinDeSessionSelonLeClientTest`, `HauteDisponibiliteSurPostgresTest` (serveur et base réels),
`client-installe.test.ts`, et les parcours `.maestro/ovh` sur iPhone simulé, qui relancent l'application sans se reconnecter.
