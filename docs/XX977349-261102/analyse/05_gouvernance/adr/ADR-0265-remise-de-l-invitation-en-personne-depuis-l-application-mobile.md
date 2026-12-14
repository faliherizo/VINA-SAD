# ADR-0265 — Remise de l'invitation au portail en personne depuis l'application de l'intervenante, et textos simulés sur la démonstration OVH

- **Statut** : Accepté
- **Date** : 2026-12-14
- **Exigences** : Devis **18.13** et **16.15** (le canal de remise journalisé, jamais le secret); Loi 25 / LPRPSP
  (aucun secret conservé sur l'appareil); WCAG 2.2 AA / SGQRI 008 3.0 (écran montré à l'usager : cibles de 44 px et
  plus, symbole nommé pour le lecteur d'écran, avis « une seule fois » écrit et annoncé); exigence US-651 (toute
  dépendance externe simulée)
- **S'appuie sur** : ADR-0244 (invitation à usage unique en deux parts; règle des deux canaux), ADR-0086 (empreinte
  d'environnement : nulle production ne charge le jeu `demo`), ADR-0132 (démonstration sur émulateur, doublure de
  l'API), ADR-0161 (composition du serveur OVH)
- **Migration** : aucune; aucun point d'entrée ajouté (OpenAPI, `fonctions-offertes.txt`, `operations.csv`,
  `telesoin-inventaire.jmx` inchangés)
- **Story** : US-644 (« code QR en personne depuis l'application de l'intervenante »)

## Contexte et problème

US-644 a livré les canaux de remise de l'invitation au portail (courriel, texto, lettre, écran) et, sur l'écran web, le
code de remise et le code QR du lien montrés une seule fois. L'étude du compte de l'usager prévoit aussi le cas **sans
courriel ni téléphone** : « l'intervenante affiche un code QR sur l'application mobile, en visite ». L'application de
l'intervenante n'avait aucune voie pour le faire.

Deux questions : qui peut inviter depuis l'appareil, et comment montrer un secret sur un téléphone sans l'y laisser.
S'y ajoute un écart constaté en vérifiant la doublure du texto : la démonstration OVH tourne sous le profil `prod`,
que le simulateur de textos refusait; elle n'avait pas non plus de boîte de démonstration. Le texto n'y était donc pas
démontrable, contre US-651.

## Décision

1. **Même point d'entrée, mêmes règles que le web.** L'application lit l'état du portail (`GET
   /api/registre-usagers/{usager}/portail`), puis émet (`POST …/invitations`, nature `USAGER`) ou réémet (`POST
   …/invitations/reemission`, US-645) avec lien et code `EN_PERSONNE`. Aucun point d'entrée nouveau.
2. **Autorisation : celle du serveur, refus par défaut.** La permission `usager.comptes.inviter` est déjà tenue par
   les rôles de départ inscription **et intervenant** (`AccesAuPortail`, étude § « Qui déclenche ? »); le consentement
   « portail », l'absence de compte suspendu et la fiche lisible dans l'établissement sont vérifiés par le cas
   d'utilisation. L'application ne décide d'aucun droit : elle affiche le refus du serveur tel qu'il l'explique. Elle
   ne propose aucune invitation de proche (portée du consentement à recueillir : geste de bureau, web seulement).
3. **Le geste suit l'état du portail.** Jamais invité ou invitation échue : invitation. Invitation active ou compte
   ouvert : réémission, dite comme telle (« L'invitation précédente est révoquée »). Compte suspendu : rien n'est émis.
4. **Montré une seule fois, gardé nulle part.** Code (en deux groupes de quatre), lien complet et code QR vivent dans
   l'état du composant seulement : ni coffre, ni stockage, ni journal de l'appareil. Ils s'effacent à « Invitation
   remise », en quittant la fiche, et **dès que l'application quitte le premier plan** (aperçu des applications
   récentes). Un avis encadré, annoncé, le dit avant tout le reste.
5. **Le code QR se calcule sur l'appareil** (`qrcode-generator`, MIT, sans dépendance, correction « M » comme le
   web) : aucun service extérieur ne voit le jeton. Sur l'appareil, il se dessine en vues natives (une par segment de
   rangée, zone de silence de quatre modules), sans bibliothèque de dessin native ni image écrite; sur le rendu web,
   en un seul SVG nommé.
6. **Le lien complet** se forme sur l'origine de la plateforme que l'application joint (l'API et l'interface y sont
   servies ensemble), et n'est montré que s'il mène à `/activation#jeton=` en https (http seulement sur le poste du
   développeur). La page d'activation est celle du web, que l'application ouvre aussi par son lien (US-643).
7. **Hors ligne, rien.** L'action ne s'offre pas, et l'écran dit pourquoi : l'invitation naît sur le serveur, et son
   code ne doit jamais attendre dans une file.
8. **Journal.** Inchangé : `INVITER_AU_PORTAIL` (ou `REEMETTRE_L_INVITATION`) avec la précision « remise : lien
   EN_PERSONNE, code EN_PERSONNE », jamais le jeton ni le code.
9. **Textos simulés sur la démonstration OVH.** Une *production*, pour le simulateur de textos, est désormais le profil
   `prod` **sans** le contexte Liquibase `demo` (`ConfigurationRemiseDesInvitations.estUneProduction`). La
   composition OVH ajoute la boîte Mailpit (`courriel`, boucle locale seulement), ouvre le canal courriel des
   notifications sur elle, règle `TELESOIN_INVITATIONS_TEXTO=simule` et l'adresse publique des liens (à défaut,
   l'origine de l'application). Une production (Helm, sans `demo`) refuse toujours de démarrer avec `simule`.

## Options écartées

- **Nouveau point d'entrée « mobile »** : rien à y ajouter; deux voies pour un même acte divergeraient.
- **Code QR par image (GIF ou PNG en données)** : mise à l'échelle floue sur Android, et une image se copie et se
  partage plus aisément qu'un arbre de vues. **`react-native-svg`** : module natif de plus, reconstruction de l'APK,
  pour un symbole que des vues dessinent aussi nettement.
- **Protection contre la capture d'écran (`FLAG_SECURE`, `expo-screen-capture`)** : l'application n'en a pour aucun
  écran; l'ajouter ici seul exigerait un module natif et ne protège pas contre l'appareil photo d'un tiers. L'effacement
  au départ du premier plan couvre l'aperçu des applications récentes; la protection générale des écrans sensibles
  reste une décision transversale à prendre à part.
- **Autoriser le simulateur sous `prod` par un drapeau dédié** : une variable de plus que la production pourrait
  recevoir par erreur; le contexte `demo` est déjà la marque, vérifiée au démarrage (ADR-0086), d'une instance sans
  vrais usagers.
- **Mailpit de VHP (`vhp-courriel`)** : réseau `donnees` d'un autre projet; Télésoin garderait une dépendance à la
  vague 3 de VHP.

## Conséquences

- Critère 18.13 : le canal « en personne » est journalisé depuis l'appareil comme depuis le web; US-644 est complète,
  sauf l'accès au fournisseur de textos de l'organisme (⛔ Q-638e), simulé partout ailleurs qu'en production.
- La démonstration OVH reçoit un conteneur de plus (96 Mio au plus) et envoie désormais ses courriels de
  démonstration (invitations, notifications) à sa boîte, lisible par tunnel SSH. Le prochain déploiement OVH l'active;
  sans `TELESOIN_INVITATIONS_ADRESSE_PUBLIQUE` ni origine unique dans `TELESOIN_ORIGINES_APPLICATION`, les canaux à
  distance restent indisponibles et le démarrage le dit.
- Essais : unitaires Node (RP-01 à RP-10, 100 % des lignes), Playwright du rendu web (RE-01 à RE-07 : axe-core,
  débordement, recouvrement, cibles de 44 px à 360/390/768/1280/1680 px, fr-CA et en-CA), parcours Maestro 19 et 20
  (doublure : canaux reçus sans secret; stockage de l'appareil sans code ni jeton), essais de configuration Java.
