# Cas d'essai — appel vidéo natif de l'usager, sur l'appareil (US-634, ADR-0251)

- **Objet** : répondre et raccrocher sur l'application installée (LiveKit natif), explication avant la demande de
  caméra et de micro, repli audio, reconnexion réseau; et la reprise des parcours d'US-633 sur une construction native.
- **Parcours** : `13-messagerie-avec-l-infirmiere.yaml` (AM-M1, M5, M6, M8) et `14-appel-de-l-infirmiere.yaml`
  (AM-A1, A3, A7; AM-N1 à N4). L'infirmière est jouée par l'API (`scripts/infirmiere.js`, qui résout désormais la
  nature d'appel par son code : la pile locale tire ses identifiants au démarrage).
- **Pile locale** : API en profil `dev` (H2, cohorte de démonstration), serveur média LiveKit 1.9 en conteneur;
  `RACINE=http://localhost:<port>` avec `adb reverse` (le script de l'infirmière s'exécute sur l'hôte, qui ne joint
  pas `10.0.2.2`); serveur média annoncé en `ws://10.0.2.2:7980` (le mode avion le coupe vraiment), port TCP du média
  en `adb reverse`. Construction de débogage x86_64, paquet JavaScript embarqué. **Rien n'est joué contre OVH.**
- **Accessibilité** : `outils/verifier-hierarchie-maestro.mjs` sur la sonnerie, l'explication et la salle en cours :
  0 écart (cibles ≥ 44 points, nom accessible).

## Écarts trouvés et corrigés en jouant

| # | Constat | Correction |
|---|---|---|
| E1 | La voie individuelle s'ouvrait sans rien recevoir : React Native coupe la trame STOMP à l'octet nul | Trames montantes en binaire hors navigateur (`codageDesTrames`, VP-08) |
| E2 | Le module natif s'appelle `LKRNWebRTCModule` dans la bifurcation LiveKit : « Répondre » ne s'offrait pas | Détection corrigée (`mediaNatifPresent`) |
| E3 | Seule la reconnexion complète était annoncée; la reprise de la signalisation passait sous silence | `SignalReconnecting` annoncé aussi |
| E4 | Parcours 14 : nature d'appel figée à l'identifiant de la démonstration | Résolue par son code |
| E5 | Parcours 14 : « Votre équipe vous appelle.* » reconnaissait aussi « … vous appellera. » de l'accueil | Expression ancrée |
| E6 | Parcours 13 : clavier et fil long masquaient les boutons | `hideKeyboard`, `scrollUntilVisible` |

## Résultats

| Cas | Parcours | Attendu | Android (émulateur API 34) | iOS |
|---|---|---|---|---|
| AM-M1 | 13 | message envoyé, « Envoyé — pas encore lu » | ✅ | 🔲 ⛔ |
| AM-M5 | 13 | réponse de l'infirmière : avis et « Messages, 1 en attente » en moins de dix secondes | ✅ | 🔲 ⛔ |
| AM-M6 | 13 | l'avis ouvre le fil, le message est lu | ✅ | 🔲 ⛔ |
| AM-M8 | 13 | second message paru sans quitter le fil | ✅ | 🔲 ⛔ |
| AM-A1 | 14 | l'appel vidéo sonne en moins de dix secondes; « Répondre » et « Refuser l'appel » offerts | ✅ | 🔲 ⛔ |
| AM-A3 | 14 | refusé, il cesse de sonner et ne revient pas | ✅ | 🔲 ⛔ |
| AM-A7 | 14 | raccroché par l'infirmière pendant la sonnerie, il cesse aussitôt | ✅ | 🔲 ⛔ |
| AM-N1 | 14 | « Répondre » ouvre la salle; « Avant de répondre » précède la demande du système | ✅ | 🔲 ⛔ |
| AM-N2 | 14 | caméra refusée, micro accordé : salle jointe, « l'appel continue en audio » | ✅ | 🔲 ⛔ |
| AM-N3 | 14 | mode avion : « Réseau perdu : reconnexion… », puis reprise | ✅ | 🔲 ⛔ |
| AM-N4 | 14 | « Raccrocher » ferme la salle; l'historique dit « Terminé » | ✅ | 🔲 ⛔ |

⛔ iOS : l'installation de Xcode du poste est hors d'usage (`xcodebuild` ne charge plus ses bibliothèques,
`simctl` introuvable) — ni construction ni simulateur possibles ici. PushKit ne livre de toute façon rien à un
simulateur : la sonnerie application fermée exige un appareil réel et la clé VoIP de l'organisme. La poussée FCM
réelle exige le projet Firebase de l'organisme (`google-services.json`) : sur l'émulateur, aucun jeton n'est obtenu, et
l'API consigne « 0 remise » (bac à sable).
