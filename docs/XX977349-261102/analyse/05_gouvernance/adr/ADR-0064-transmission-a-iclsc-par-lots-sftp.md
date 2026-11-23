# ADR-0064 — Transmission à I-CLSC par lots déposés en SFTP

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigences** : Devis **2.6** (transmettre à I-CLSC les dates d'ouverture, statuts, assignations, interventions et
  dates de fermeture), **19.8** (s'interfacer avec I-CLSC, qui reste système source des redditions), **19.3**
  (transfert sécurisé de fichiers)
- **Story** : US-409 (lot J, partie J2)
- **Migration** : Liquibase 108
- **Questions ouvertes** : QR-24 — spécifications d'I-CLSC (cadre normatif, format, transport, fréquence, nomenclature
  des services, données requises), serveur de dépôt et son interlocuteur

## Contexte et problème

Le Devis demande de transmettre à I-CLSC ce qui se fait dans la plateforme, pour limiter la double saisie. Le format et
le transport d'I-CLSC ne sont pas connus. Le moteur d'interface (ADR-0063) consigne déjà les messages, leurs
traitements, leurs reprises, et les montre au tableau de suivi.

## Facteurs de décision

- Un fait n'est transmis qu'une fois, et jamais sous deux lots; rien n'est perdu si le dépôt échoue.
- I-CLSC reste source des redditions : ne lui envoyer que ce qu'il sait rattacher (l'usager porte son identifiant).
- Le format réel s'adoptera par un nouvel adaptateur de format, sans toucher à la réservation ni au journal.
- Le serveur de dépôt s'authentifie (empreinte de clé d'hôte); aucun secret au dépôt de code.

## Options considérées

1. **Lots datés au format d'hypothèse TSI1, déposés en SFTP** (retenue), consignés au journal d'interface.
2. Messages HL7 v2 unitaires vers I-CLSC : écartée tant qu'I-CLSC ne déclare pas de point d'entrée HL7.
3. Service web I-CLSC : inconnu; un adaptateur `DepotDeFichiers` (ou un port voisin) s'y substituerait.

## Décision

Option 1.

- **Domaine** : `FaitICLSC` (ouverture, statut, assignation, fermeture, intervention, correction; clé de la ligne
  source; identifiant I-CLSC de l'usager; code du service), `LotICLSC` (format **TSI1** : en-tête, une ligne par fait,
  fin avec nombre et empreinte SHA-256; 5000 faits au plus; séparateurs et fins de ligne neutralisés), statut
  `EN_ATTENTE` d'un message sortant; ports `SourcesICLSC`, `DepotDeFichiers`.
- **Application** : `TransmettreAICLSC` — chaque passage redépose d'abord les lots en souffrance (en attente ou en
  erreur), puis constitue un lot des faits nouveaux, le consigne chiffré au journal (flux `iclsc`, direction SORTANT,
  « en attente ») et réserve ses faits **dans la même transaction**, puis le dépose : traité, ou en erreur avec la nature
  de l'échec. Le tableau de suivi montre le flux sortant et reprend un lot par son flux (`RepriseSortante`).
- **Infrastructure** : `SourcesICLSCJdbc` (événements de demande — réception, transition, assignation — et versions des
  services rendus; seuls les usagers qui portent l'identifiant du système source `ICLSC`; code du service : code
  externe, à défaut code), `fait_de_lot_iclsc` (clé primaire : un fait, un lot), `DepotDeFichiersSftp` (Apache MINA
  SSHD : empreinte SHA-256 de la clé d'hôte exigée, clé privée ou mot de passe, écriture provisoire puis renommage).
- **Bootstrap** : `OrdonnanceurDeLaTransmissionICLSC` (chaque nuit, établissements dont le module des interfaces est
  actif, sous verrou), réglages `telesoin.interfaces.iclsc.*` par l'environnement.

### Bac à sable

`DepotDeFichiersSftpTest` et `TransmissionICLSCSurPostgresTest` déposent sur un **serveur SFTP réel** (Apache MINA
SSHD embarqué) : empreinte d'hôte, mot de passe et clé, dépôt atomique et remplacement; une demande réelle part sous
l'identifiant I-CLSC, un usager sans identifiant attend, un second passage ne redépose rien.

## Conséquences

- Positives : 2.6 démontrable sur bac à sable; 19.3 complet (HL7 v2 sur MLLP/TLS, SFTP); la transmission est suivie
  et reprise comme toute interface.
- Négatives : le format TSI1 est une hypothèse; un lot ne dit pas encore les statistiques agrégées d'I-CLSC (les
  interventions unitaires, avec leur durée, les permettent).
- Hors portée : réception depuis I-CLSC des demandes, épisodes et assignations qui y naissent (19.8, sens entrant);
  compteur de supervision propre aux lots sortants (l'alerte passe par le tableau de suivi).

## Décisions à faire valider

1. Format et transport d'I-CLSC (cadre normatif 22-855-01W), fréquence de transmission, nomenclature des services.
2. Code du système source I-CLSC au référentiel `systeme-source` (retenu : `ICLSC`, ou son code externe).
3. Serveur de dépôt, compte, clé et empreinte de la clé d'hôte; répertoire de dépôt.
