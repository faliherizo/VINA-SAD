# ADR-0012 — Application intervenant hors ligne (Expo)

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-406, US-407

## Contexte et problème

FONC-P06 (PROPOSITION) et écart **G-34** : les visites à domicile en Gaspésie et au Bas-Saint-Laurent
se font souvent sans couverture cellulaire. `telesoin-mobile` (React Native 0.86 / Expo 57) est
destiné à l'**usager** et dispose d'une file d'envoi hors connexion réutilisable. L'ancienne analyse
proposait une « PWA React ».

## Facteurs de décision

- Fiabilité de la saisie sans réseau (aucune perte).
- Stockage local chiffré, effaçable à distance, durée de cache paramétrable (`terrain.duree-cache`).
- Réutilisation de l'actif mobile et du moteur de formulaires (ADR-0010).
- Gestion des appareils (MDM) de l'établissement — À CONFIRMER.

## Options envisagées

1. **Seconde application Expo « intervenant » partageant les bibliothèques de `telesoin-mobile`** (retenue).
2. Même application avec un profil intervenant.
3. PWA Angular avec service worker et IndexedDB.
4. Application en ligne uniquement.

## Décision

Option 1. Paquet de tournée téléchargé (visites du jour, données minimales des usagers, référentiels
et définitions de formulaires/workflows **versionnés** nécessaires), chiffré (clé dans le trousseau
sécurisé de l'appareil), purgé après synchronisation ou expiration. Synchronisation par lot avec
`version` optimiste; un conflit n'écrase jamais : il crée une tâche de réconciliation.

Option 2 écartée : l'usager et l'intervenant n'ont ni les mêmes données ni la même politique d'appareil.
Option 3 : stockage navigateur effaçable par le système, chiffrement et effacement à distance moins
fiables. Option 4 : inadaptée au territoire.

## Conséquences

**Positives** : continuité de saisie; réutilisation du code mobile.
**Négatives** : données de santé sur appareil → EFVP, MDM, effacement à distance; deux applications à
certifier dans le périmètre TGV.

## Conformité

- Test E2E mobile : saisie en mode avion, redémarrage, synchronisation sans perte.
- Test : paquet expiré illisible; aucune donnée en clair dans le stockage (inspection automatisée).
- Test de contrat évaluateur de workflow Java = TypeScript (ADR-0011).

## Liens

ADR-0010, ADR-0011 · US-406, US-407.
