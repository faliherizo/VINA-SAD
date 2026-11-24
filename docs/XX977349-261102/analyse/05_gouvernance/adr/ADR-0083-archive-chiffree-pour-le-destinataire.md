# ADR-0083 — L'archive exportée, chiffrée en OpenPGP pour la clé publique du destinataire

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigence** : Devis **20.2** (extraction sécurisée et exploitable : chiffrement, journalisation décrits), **22.1**
  (stratégie de sortie) et **22.3** (canaux sécurisés)
- **S'appuie sur** : ADR-0013 (journal scellé), ADR-0014 (format du paquet), ADR-0038 (JSON Lines), ADR-0060 (clés
  de l'établissement)
- **Migration** : Liquibase 124
- **Story** : US-435

## Contexte et problème

L'export complet de l'établissement (`ExporterLesDonnees`) et le paquet de fin de contrat (`ConduireLaFinDeContrat`)
écrivent en flux une archive ZIP qui contient tout le dossier de santé de l'établissement. L'archive partait **en
clair** : protégée en transit par TLS, mais lisible par quiconque met la main sur le fichier une fois téléchargé — poste
de l'administrateur, courriel, support amovible, partage réseau de l'organisme. ADR-0014 prévoyait une archive
« chiffrée, remise par canal approuvé »; ce n'était pas fait (matrice 20.2, 22.1, 22.3).

Contraintes : l'export est en flux et peut peser plusieurs gigaoctets — rien ne doit s'accumuler en mémoire ni sur
disque; l'organisme doit pouvoir déchiffrer avec un **outil standard du marché**, sans logiciel du fournisseur; la
construction est hors ligne (`mvn -o`), aucune dépendance absente du dépôt local n'est permise.

## Facteurs de décision

- Seul le destinataire désigné par l'organisme lit l'archive; la plateforme ne détient jamais de quoi la déchiffrer.
- Déchiffrable par un outil répandu, documenté, disponible sur tous les postes de l'organisme.
- Chiffrement en flux, intégrité vérifiée au déchiffrement.
- Une clé trop faible est impossible à enregistrer.
- La traçabilité dit, sans recoupement, pour quelle clé chaque archive a été chiffrée.

## Options envisagées

1. **OpenPGP (RFC 4880) par Bouncy Castle `bcpg`, déchiffrable par GnuPG** (retenue).
2. Enveloppe maison AES-256-GCM, clé de session enveloppée en RSA-OAEP-256, en JCA pur, déchiffrée par une suite de
   commandes `openssl`.
3. Archive ZIP chiffrée par mot de passe (AES de WinZip).
4. Chiffrement par la clé de l'établissement au coffre (ADR-0060).

## Décision

**Option 1.** Inventaire du classpath fait d'abord : aucune bibliothèque OpenPGP ni Bouncy Castle n'y était
(`mvn -o dependency:tree`). Le dépôt local contient `bcpg-jdk18on` **1.78** (seule version disponible hors ligne);
son POM omet `bcutil`, dont il a besoin depuis 1.78 (identifiants de courbes) : `bcutil-jdk18on` et `bcprov-jdk18on`
sont déclarés explicitement à la révision corrective **1.78.1**, la seule de `bcutil` disponible hors ligne.

**Format** : message OpenPGP binaire (`.zip.gpg`), paquet de données chiffrées avec intégrité (SEIPD v1 + MDC, que
GnuPG exige), **AES-256**, clé de session chiffrée pour la sous-clé de chiffrement du destinataire (RSA ou ECDH,
dont X25519), un seul paquet de données littérales nommé `paquet-<identifiant>.zip`, sans recompression (un ZIP l'est
déjà), en longueurs partielles par tampons de 64 Kio. Aléatoire `SecureRandom` injecté.

**Déchiffrement par l'organisme** (vérifié par `DechiffrementParGnuPgTest` avec GnuPG 2.4, clés RSA et Curve25519) :

```sh
gpg --import cle-privee-du-destinataire.asc          # une fois, sur le poste du destinataire
sha256sum donnees-SQ-CN-2026-11-24.zip.gpg           # comparer à l'empreinte du fichier chiffré à l'écran
gpg --output donnees.zip --decrypt donnees-SQ-CN-2026-11-24.zip.gpg
sha256sum donnees.zip                                 # comparer à l'empreinte de l'archive (manifeste, remise)
```

**Clé du destinataire** : l'administration de l'établissement (permission `plateforme.donnees.exporter`, celle de
l'export) colle la clé publique en armure ASCII à l'écran « Données de l'établissement »
(`PUT /api/administration/donnees/cle-du-destinataire`, `GET` pour la consulter). Validation à la frontière : texte de
64 Kio au plus (Bean Validation et lecteur), une seule clé, clé privée refusée avec un avertissement, clé révoquée ou
expirée refusée, sous-clé de chiffrement en vigueur exigée (drapeaux d'usage respectés), **RSA ≥ 3072 bits, ECDH ≥
256 bits** (NIST SP 800-57 partie 1 rév. 5, 128 bits de sécurité au-delà de 2030), tout autre algorithme (ElGamal,
DSA) refusé. Le refus de force est dans le constructeur du domaine (`CleDuDestinataire`) : une clé faible ne peut
pas exister. La clé se **remplace**; les précédentes restent au registre (`cle_du_destinataire`, ajout seul par le
code), la plus récente est en vigueur.

**Forme annoncée avant le premier octet** : `verifier` / `verifierLaProduction` rendent la `FormeDeLArchive` (en
clair, ou chiffrée pour telle empreinte); le contrôleur en tire le nom et le type du fichier; `executer` / `produire`
refusent d'écrire si la clé a changé entre-temps (« relancez »). Le paquet de **fin de contrat** suit la même règle,
par la même `ProductionPourLeDestinataire`, avec la clé de l'établissement en clôture.

**Preuve et journal** : chaque paquet chiffré garde la clé de son destinataire, l'empreinte SHA-256 et la taille du
**fichier chiffré** remis (`paquet_de_donnees.cle_du_destinataire`, `empreinte_chiffree`, `octets_chiffres`); son
empreinte de **remise** reste celle du ZIP en clair, sur laquelle l'organisme accuse réception après déchiffrement.
L'entrée `EXPORTER_LES_DONNEES` du journal porte une **précision** (« Archive chiffrée OpenPGP pour la clé
<empreinte> », ou « Archive en clair : aucune clé du destinataire enregistrée »), et l'enregistrement d'une clé
(`ENREGISTRER_LA_CLE_DU_DESTINATAIRE`) son empreinte. La précision est un champ nouveau de l'entrée
(`journal_utilisation.precision_de_l_acte`), scellé avec elle (ADR-0013) et ajouté à la forme canonique **seulement
s'il existe** : les entrées déjà scellées gardent leur forme et restent vérifiables. Elle est lue, sur le résultat
d'un acte réussi, par l'aspect de journalisation (`PrecisionAuJournal`), montrée à l'écran du journal et exportée
(colonne `precision`).

**Sans clé, l'archive reste en clair**, comme avant : la base livrable ne retire aucune capacité. C'est une décision
**à confirmer par l'organisme**, qui pourra exiger le refus de tout export en clair (voir Conséquences).

## Options écartées

- **Option 2 (enveloppe AES-GCM + RSA-OAEP, `openssl`)** : faisable en JCA pur, mais c'est un format maison :
  `openssl enc` ne déchiffre pas l'AES-GCM, la procédure demanderait un découpage manuel de l'en-tête et un outil
  d'appoint — exactement l'« outil maison » à éviter. Retenue seulement si Bouncy Castle n'avait pas été disponible
  hors ligne.
- **Option 3 (ZIP par mot de passe)** : secret partagé à transmettre à côté du fichier, force dépendant du mot de
  passe, chiffrement AES de WinZip mal pris en charge par les outils natifs.
- **Option 4 (clé de l'établissement au coffre)** : la plateforme pourrait déchiffrer elle-même, et l'organisme ne le
  pourrait pas sans elle — l'inverse de la réversibilité.
- **Retrait de la clé à l'écran** : revenir à l'archive en clair n'est pas un geste d'administration courant; ce sera
  une décision de l'organisme, à outiller s'il la prend.
- **Signature de l'archive par le fournisseur** : utile pour prouver l'origine, mais exige une clé de signature de la
  plateforme, sa garde et sa publication; laissée à décider avec l'organisme (voir Conséquences).

## Conséquences

- Positives : un fichier volé ou mal adressé est illisible; l'organisme déchiffre avec GnuPG ou tout outil OpenPGP;
  l'intégrité est vérifiée au déchiffrement; le journal dit pour quelle clé chaque archive a été chiffrée. Preuves :
  `CleDuDestinataireTest`, `ChaineDuJournalTest` › précision, BDD US-435, `DonneesDeLEtablissementApplicationTest` ›
  archive chiffrée, `FinDeContratApplicationTest`, `ChiffreurOpenPgpTest` (aller-retour, X25519, altération
  détectée, clés refusées), `DechiffrementParGnuPgTest` (GnuPG 2.4 en conteneur), `AspectJournalisationTest`,
  `DonneesDeLEtablissementSurPostgresTest` › archive chiffrée (API réelle, journal scellé intègre), Karma
  `donnees.spec.ts`, `journal.spec.ts`, e2e `export-des-donnees.spec.ts`.
- Négatives : si la clé privée du destinataire est perdue, les archives chiffrées pour elle sont perdues — la garde
  de cette clé relève de l'organisme. Bouncy Castle 1.78/1.78.1 porte des vulnérabilités connues de gravité moyenne
  (allocations non bornées en ASN.1), sous le seuil de la porte Dependency-Check (CVSS 7) et hors des chemins
  employés ici (lecture de clés OpenPGP de 64 Kio au plus); passer à une version corrigée dès qu'elle est au dépôt.
- **À fixer par l'organisme** : refus de l'export en clair (Q-20.2a); signature de l'archive par le fournisseur
  (Q-20.2b); canal de remise du fichier chiffré (Q-22.3d); coûts (Q-22.3b).
