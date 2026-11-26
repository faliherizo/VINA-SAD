# ADR-0116 — TLS vérifié (verify-full) entre l'API et PostgreSQL, clair refusé en production

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigences** : Devis **16.9** (TLS 1.2 ou plus pour les données sensibles en transit)
- **S'appuie sur** : ADR-0107 (image de la base, certificats d'essai, relais TLS), ADR-0114 (comptes de la base)
- **Migration** : aucune
- **Story** : US-473

## Contexte et problème

La connexion JDBC de l'API à PostgreSQL n'avait pas de `sslmode` : en clair sur le réseau de la pile, et rien
n'empêchait une installation de production de partir ainsi.

## Décision

1. **Côté base** (`outils/sauvegarde/base/demarrer-la-base.sh`, `TELESOIN_BD_TLS=actif`) : `ssl=on`,
   `ssl_min_protocol_version=TLSv1.2`, certificat et clé fournis (`TELESOIN_BD_CERTIFICAT`, `TELESOIN_BD_CLE`), copiés
   en privé pour PostgreSQL; un `pg_hba` dédié **rejette toute connexion réseau en clair** (`hostnossl … reject`) et
   n'admet que `scram-sha-256` en TLS; le connecteur local reste ouvert aux outils de la base (sauvegarde, compte
   d'exécution). Sans certificat lisible, la base refuse de démarrer plutôt que de partir en clair.
2. **Côté API** : l'adresse JDBC porte `sslmode=verify-full&sslrootcert=…` (certificat vérifié contre l'autorité,
   nom d'hôte compris). `GardeDuTransportVersLaBase` (`telesoin.base.tls-exige`, vrai en `prod`) refuse le démarrage si
   l'adresse de l'application ou celle des migrations ne demande pas `verify-full`, ou si la connexion ouverte n'est pas
   chiffrée en TLS 1.2 ou 1.3 (`pg_stat_ssl`).
3. **Pile Docker** : TLS actif par défaut; le service `certificats-d-essai` (ADR-0107) n'est plus réservé aux profils
   `sauvegarde` et `tls` — il produit l'autorité et le certificat d'essai, couvrant le nom `base`, une fois, et les
   garde tant qu'ils restent valables un jour encore. En production, le certificat vient de l'hébergeur.

## Autres dépendances réseau

Déjà en TLS ou configurables comme tel : coffre de clés (Azure, `https`), entrepôt de documents, coffre des témoins
(ADR-0115, `https` exigé), VinaSign, OIDC, Expo Push, sauvegardes (pgBackRest, TLS), flux HL7/DCI (`tls`). Restent en
clair, **dans le réseau interne de la pile** : ClamAV (`clamd` n'offre pas TLS; à isoler par le réseau) et le serveur
média LiveKit vu de l'API (API HTTP interne). Non traités ici.

## Options écartées

- **`sslmode=require`** : chiffre sans authentifier le serveur; un intermédiaire du réseau serait accepté.
- **Refus côté client seulement** : un autre client (outil, compte d'analyse) pourrait encore se connecter en clair;
  le `pg_hba` ferme la porte à tous.

## Conséquences

- Preuves : `TlsVersLaBaseTest` (base de la pile en conteneur : verify-full chiffré, clair rejeté par la base, autre
  autorité refusée, TLS 1.1 refusé, garde), `GardeDuTransportVersLaBaseTest`.
- Négatives : une installation existante qui démarre l'API en `prod` sans `sslmode=verify-full` ne démarre plus; la
  pile Docker le fournit. Le service `certificats-d-essai` fait partie de la pile de base. Le certificat de production
  et son renouvellement relèvent de l'hébergeur (E-13).
