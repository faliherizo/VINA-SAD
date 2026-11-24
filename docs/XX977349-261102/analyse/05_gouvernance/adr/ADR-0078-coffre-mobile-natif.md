# ADR-0078 — Coffre mobile : trousseau du système, AES-GCM sans WebCrypto, synchronisation au retour du réseau

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigences** : Devis **4.5**, **6.8**, **6.9**, **16.11**, **23.9**
- **S'appuie sur** : ADR-0050 (tournée hors ligne), ADR-0057 (brouillons de note)

## Contexte et problème

Le coffre de la tournée (ADR-0050) était prêt mais restait en mémoire sur l'appareil : `expo-secure-store` n'était pas
installé (aucun réseau), et le moteur Hermes n'offre pas WebCrypto. Une saisie hors ligne ne survivait pas à la
fermeture de l'application, et la file ne repartait qu'à la minuterie.

## Décision

- **Trousseau** : `expo-secure-store` (Keychain, Keystore), accessible seulement appareil déverrouillé et jamais
  sauvegardé ailleurs (`WHEN_UNLOCKED_THIS_DEVICE_ONLY`); il ne garde que la clé du coffre.
- **Chiffrement** : AES-GCM 256, par WebCrypto quand il existe, sinon par `@noble/ciphers` 2.4.0 (bibliothèque
  auditée, en JavaScript pur), l'aléa venant du système (`expo-crypto`). Même format dans les deux cas : un texte écrit
  par l'un se lit par l'autre.
- **Réseau** : `@react-native-community/netinfo`; chaque retour en ligne déclenche la synchronisation de la file
  (`synchroniserAuRetourDuReseau`).

## Options écartées

- `react-native-quick-crypto` : module natif, incompatible avec Expo Go; à reconsidérer avec une version de
  développement personnalisée.
- Un chiffrement maison : jamais.

## Conséquences

- Positives : saisies et brouillons survivent à la fermeture de l'application, chiffrés; la file part dès le retour du
  réseau (essais Node `appareil-sans-webcrypto.test.ts` : compatibilité des deux chiffrements, texte altéré refusé,
  coffre persistant, déclenchement au retour du réseau).
- Négatives : l'assemblage sur l'appareil (`appareil.ts`) ne s'éprouve pas sous Node; il reste à démontrer sur
  appareil réel. Les vulnérabilités signalées par `npm audit` touchent l'outillage d'Expo (CLI) et préexistaient.
