# Cas d'essai — US-555 : signer une note hors ligne, sur l'appareil de l'intervenant

- **Exigences** : addenda 1, Q24 — note documentée et signée hors ligne, synchronisée avec identification du
  signataire, intégrité et traçabilité; Devis 4.8, 6.8, 6.9 (ADR-0171).
- **Objets essayés** : `SignataireHorsLigne`, `contenuCanonique` (`src/intervenant/signature-hors-ligne.ts`),
  `condenseurWebCrypto` (`chiffrement.ts`), la trace de `FileDeSaisies`, le bouton « Signer et mettre la note en file »
  de « Ma tournée ».
- **Essais** : Node `signature-hors-ligne.test.ts`; e2e `telesoin-ui/e2e/mobile-natif/etats-des-ecrans-mobiles.spec.ts`
  TO-03 (données `donnees/confirmer-avec-preuve.json`, paquet de `inf.roy`); Maestro AP-06 (`03-saisie-hors-ligne.yaml`).
- **Vecteur partagé avec le serveur** (`NoteSigneeHorsLigneTest`) : occurrence `0b0e5a4e-6f43-4c8a-9d4e-1c3b2a7f9e01`,
  type `7c1d2e3f-4a5b-4c6d-8e9f-0a1b2c3d4e5f`, 45 min, intervention `2026-11-20T14:00:00.000Z`, signataire
  `inf.tremblay`, signée `2026-11-20T14:05:30.250Z`, texte « Bain donné, peau intacte.⏎À revoir jeudi. » → empreinte
  `c202c702d808765d68e7450d100abccfb4fa0a7457ca5130decb26c52d0864a6`.
- **Non éprouvé — à démontrer sur appareil physique** : l'empreinte par `expo-crypto` sous Hermes (Android, iOS).

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| SH-01 | Vecteur partagé | Calculer le contenu canonique | Forme `telesoin/note-hors-ligne/v1`, instants en millisecondes, texte en dernier |
| SH-02 | Identifiants en majuscules, instant écrit autrement | Calculer | Même contenu canonique |
| SH-03 | Vecteur partagé | Calculer l'empreinte | `c202c702…64a6`, celle que le serveur recalcule |
| SH-04 | Note construite, heure de l'appareil 14 h 05 min 30,250 s | Signer | Signataire, instant et empreinte ajoutés à la note |
| SH-05 | Un espace ajouté au texte | Signer | Autre empreinte |
| SH-06 | Tournée sans personne nommée | Signer | `SignatureImpossible` : « retéléchargez-la pour signer la note » |
| SH-07 | Note signée, puis note non signée | Mettre en file | La signature part dans le lot, chiffrée au coffre (aucune empreinte en clair); la trace dit `signee` |
| SH-08 | Réseau coupé (TO-03) | « Signer et mettre la note en file » | « 1 saisie attend », « Signée sur l’appareil : la signature part avec la note. » |
