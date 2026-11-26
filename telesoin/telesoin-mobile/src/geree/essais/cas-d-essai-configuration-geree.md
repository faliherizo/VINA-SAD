# Cas d'essai — US-505 et US-506 : configuration gérée par MDM et effacement sélectif

- **Exigences** : Devis 23.8 (US-505 configuration gérée, US-506 effacement sélectif), 16.11, 23.9 — ADR-0129.
- **Essais** : `configuration-geree.test.ts` (ce répertoire), contre l'adaptateur d'essai `SourceDeConfigurationDEssai`;
  plugin Android `plugins/configuration-geree.js` éprouvé tel qu'Expo le charge (contrat des clés, manifeste, ressource).
- **Non éprouvé ici** : l'adaptateur natif (`source-de-l-appareil.ts`, module `modules/configuration-geree`) sur un
  appareil inscrit à une console MDM réelle; Intune App SDK et App Protection Policies (externes, question 23.8).

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| CG-01 | Console : `racineApi` https, `etablissement`, `ordreDEffacement` numérique, plus une clé inconnue de la console | Lire la configuration | Les trois valeurs retenues (barre finale ôtée, ordre en texte), la clé inconnue ignorée |
| CG-02 | Aucune valeur, ou des valeurs vides | Lire | Rien n'est imposé : la configuration locale vaut |
| CG-03 | `racineApi` en `http://`, établissement à caractères interdits, ordre sur deux lignes, types non texte | Lire | Chaque valeur est écartée, jamais appliquée, et l'écran de connexion dit laquelle et pourquoi |
| CG-04 | `racineApi` imposée | Ouvrir l'écran de connexion | L'adresse imposée prime; le champ « Adresse du serveur » n'est plus offert, l'adresse est dite |
| CG-05 | `etablissement` imposé | Se connecter avec un compte d'un autre établissement | Session fermée au serveur; « Cet appareil est réservé à l'établissement … » |
| CG-06 | Module natif absent ou en panne | Lire | Rien n'est imposé, et le refus « n'a pas pu être lue » est dit |
| CG-07 | Ordre d'effacement nouveau | Lecture (départ ou retour au premier plan) | Tournée, saisies en attente, mesures, clés et session effacées une fois; l'application reste installée |
| CG-08 | Même ordre relu | Lecture | Rien n'est réeffacé |
| CG-09 | Effacement incomplet (trousseau indisponible) | Lecture | L'ordre n'est pas retenu : il sera repris à la lecture suivante |
| CG-10 | Deux poussées rapprochées du même ordre | Lectures | Sérialisées : un seul effacement |
| CG-11 | Plugin Expo à la construction | `expo prebuild` | `res/xml/app_restrictions.xml` aux trois clés, `android.content.APP_RESTRICTIONS` au manifeste |
