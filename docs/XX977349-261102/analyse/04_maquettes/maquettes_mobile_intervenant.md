# Maquettes mobiles — profil intervenant(e) en tournée

> Révision 2026-11-27 (US-551, US-552, ADR-0149). Rôle `ROLE_TS_INTERVENANT`; onglet « Tournée » ouvert par la
> permission `terrain.tournee.consulter`. **Deux onglets** : Tournée · Compte. Index, conventions et écrans communs :
> [maquettes_mobile.md](maquettes_mobile.md). Traçabilité : [maquettes_mobile_validation.md](maquettes_mobile_validation.md).
> Remplace, pour ce qui est réalisé, la proposition SAD-06 de [maquettes_pages.md](maquettes_pages.md).

**Principe** : la journée se fait **sans réseau**. Le paquet de tournée (visites, nom et adresse de l'usager,
consignes, plans résumés, formulaires, listes de saisie, route du jour — ni NAM, ni date de naissance) est gardé
**chiffré** (AES-GCM 256, clé au trousseau) jusqu'à son échéance réglée par l'établissement (24 h par défaut, 72 h au
plus); chaque saisie entre d'abord dans la file de l'appareil, puis part à l'ouverture, toutes les 30 s, au retour du
réseau et sur demande (ADR-0050, ADR-0078, ADR-0118). Libellés : [`M/src/intervenant/libelles.ts`](../../../../telesoin/telesoin-mobile/src/intervenant/libelles.ts).

Chemin des sources : `M/` = [`telesoin/telesoin-mobile/`](../../../../telesoin/telesoin-mobile/).

---

## MOB-I01 — Ma tournée (onglet « Tournée »)

- **Statut** : existant — [`M/src/ecrans/MaTournee.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/MaTournee.tsx);
  **bandeau hors ligne permanent créé** (US-552, `etatDuReseau`).
- **But** : l'horaire du jour (et des jours suivants réglés), l'état du paquet et de la file, la route du jour.
- **Données** : provenance (« Tournée à jour, téléchargée à l'instant. » / « Hors ligne : tournée téléchargée le … »);
  échéance (« Cette tournée s'effacera de l'appareil le … »); protection (« Tournée gardée chiffrée sur l'appareil;
  la clé est dans le trousseau du système. » ou avertissement « mémoire seulement »); carte; visites groupées par jour
  (heure, usager, mode, service, « Visite annulée »); « Mes saisies » (nature et état en toutes lettres).
- **Actions** : « Synchroniser maintenant »; toucher une visite → MOB-I02 (déplie la fiche).
- **États** :
  - chargement : « Chargement de la tournée… »;
  - vide : « Aucune visite à votre horaire pour cette période. », « Aucune saisie depuis le téléchargement. »;
  - **aucun paquet et pas de réseau** : « Aucune tournée sur l'appareil, et le serveur ne répond pas. Réessayez … »;
  - **paquet expiré** : effacé à la première lecture, réseau ou non → état « aucun paquet »;
  - **hors ligne en cours de route** (créé) : bandeau « Hors ligne : N saisie(s) attend(ent) sur l'appareil; l'envoi
    partira de lui-même au retour du réseau. », annoncé poliment, retiré au retour du réseau;
  - synchronisation : bilan annoncé (« Synchronisation terminée : 1 envoyée(s), 0 en conflit, … », « Pas de réseau :
    … Rien n'est perdu », « Le serveur a refusé l'envoi (422) … »);
  - **conflit** : la saisie s'écrit « En conflit : une tâche de réconciliation est ouverte » — rien n'est écrasé,
    l'équipe tranche sur le web (ADR-0084);
  - refus : « Refusée » avec son motif; trousseau absent : avertissement encadré « mémoire seulement ».
- **Navigation** : premier onglet; l'avis poussé « Votre tournée a changé » (6.5, ADR-0095) ouvre cet onglet.
- **Accessibilité** : provenance et bilan en régions vivantes; chaque visite est un bouton (nom « 09:00–09:45 · Tremblay,
  Louise. Ouvrir la fiche »), état déplié annoncé; la carte a son alternative complète : la liste.
- **Exigences** : 6.4, 6.5, 6.8, 6.9, 16.11, 23.9, 23.12. Essais : `tournee.test.ts` (dont TO-01 à TO-03),
  `synchronisation.test.ts`, `coffre.test.ts`, `appareil-sans-webcrypto.test.ts`, `notifications-poussees.test.ts`;
  Maestro AP-01, AP-03, AP-05 à AP-07 (01 à 04); e2e CP-00, TO-01 à TO-03.

```
Portrait                                  Paysage (téléphone couché)
+--------------------------------------+  +-----------------------------------------------------+-------+
| Ma tournée                           |  |        Ma tournée                                   |▸🧭    |
| Hors ligne : tournée téléchargée le  |  |        Hors ligne : tournée téléchargée le 2026-…   | 👤    |
| 2026-11-20T08:00.                    |  |        ▌Hors ligne : 1 saisie attend sur l'appareil;|       |
| Cette tournée s'effacera de          |  |        ▌l'envoi partira de lui-même …               |       |
| l'appareil le 2026-11-21T08:00 …     |  |        [      Synchroniser maintenant      ]        |       |
|▌Hors ligne : 1 saisie attend sur     |  |        Hors ligne : la carte ne s'affiche pas …     |       |
|▌l'appareil; l'envoi partira de       |  |        2026-11-20                                   |       |
|▌lui-même au retour du réseau.        |  |        [ 09:00–09:45 · Tremblay, Louise       ]     |       |
| Tournée gardée chiffrée sur          |  |        Mes saisies                                  |       |
| l'appareil; la clé est dans le       |  |        Note — En attente d'envoi                    |       |
| trousseau du système.                |  +-----------------------------------------------------+-------+
| [    Synchroniser maintenant       ] |
| Pas de réseau : 0 envoyée(s), 0 en   |
| conflit, 0 refusée(s), 1 en attente. |
| Rien n'est perdu, l'envoi reprendra. |
| Carte de la route du jour            |
| Hors ligne : la carte ne s'affiche   |
| pas sans réseau. La liste … complète.|
| 2026-11-20                           |
| [ 09:00–09:45 · Tremblay, Louise   ] |
| [ Domicile · Soins infirmiers      ] |
| [ 10:30–11:00 · Côté, Anne         ] |
| [ Visite annulée                   ] |
| Mes saisies                          |
|  Confirmation — Envoyée              |
|  Note — En attente d'envoi           |
|  Formulaire — En conflit : une tâche |
|  de réconciliation est ouverte       |
+--------------------------------------+
| ▸🧭 Tournée            👤 Compte     |
+--------------------------------------+
```

## MOB-I02 — Carte de la route du jour (dans « Ma tournée »)

- **Statut** : existant — [`M/src/composants/CarteDeTournee.tsx`](../../../../telesoin/telesoin-mobile/src/composants/CarteDeTournee.tsx),
  `CarteMapLibre.tsx`, logique `M/src/intervenant/carte-de-tournee.ts` (ADR-0104, ADR-0125).
- **But** : le chemin planifié par les rues, départ et visites numérotées dans l'ordre, sur le fond de carte hébergé
  avec la plateforme (PMTiles), noms de rues compris; ni tuile ni service tiers; aucune permission de localisation.
- **États** (« sans carte », en toutes lettres, la liste demeurant) : aucun fond configuré; aucune route aujourd'hui;
  route d'un autre jour; **hors ligne**; échec d'affichage; Expo Go (module natif absent, dit).
- **Accessibilité** : résumé textuel; légende (pastille cerclée = départ, numéros = ordre, trait plein ou tirets);
  attribution OpenStreetMap; la liste est l'alternative complète.
- **Exigences** : 6.3, 6.4. Essais : `carte-de-tournee.test.ts` (CE-01 à CE-09). **Écart** : carte hors ligne (tuiles
  gardées sur l'appareil) non faite; jamais vue sur appareil réel.

```
+--------------------------------------+
| Carte de la route du jour            |
| +----------------------------------+ |
| |   ◯ départ                       | |
| |    ╲___ rue de la Mer            | |
| |        ①────②                    | |
| |              ╲___③               | |
| +----------------------------------+ |
| Pastille blanche cerclée : départ.   |
| Pastilles numérotées : ordre …       |
| © les contributeurs d'OpenStreetMap  |
+--------------------------------------+
```

## MOB-I03 — Fiche de visite dépliée

- **Statut** : existant — `MaTournee.tsx` (`Visite`, `PlanALire`).
- **But** : ce qu'on lit avant de frapper à la porte, puis ce qu'on consigne.
- **Données** : **consignes de sécurité en tête, encadrées** (« ⚠ Chien dans la cour »); adresse du lieu de prestation;
  plan d'intervention en vigueur, élément par élément (problématique, objectif, moyens, échéance, résultat attendu,
  version et date d'entrée en vigueur).
- **Actions** : « Fermer la fiche »; sections MOB-I04, MOB-I05, MOB-I06, MOB-I07 en dessous.
- **États** : aucune consigne (« Aucune consigne de sécurité en vigueur. »); adresse absente (« Adresse non consignée
  à la fiche. »); aucun plan; visite annulée (écrite).
- **Accessibilité** : consignes en `alert`, lues d'abord; plan par blocs lisibles d'un trait.
- **Exigences** : 3.5, 4.2 (volet terrain), 6.4. Essais : `tournee.test.ts`, `formulaires.test.ts`
  (`lignesDeLElement`), Maestro AP-05 (consigne lue hors ligne).

```
+--------------------------------------+
| [ 09:00–09:45 · Tremblay, Louise   ] |  ← bouton, déplié
| ┏━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┓ |
| ┃ Consignes de sécurité            ┃ |
| ┃ ⚠ Chien dans la cour             ┃ |
| ┗━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┛ |
| Adresse                              |
|  12 rue des Érables, Rimouski        |
| Plan d'intervention en vigueur       |
| +----------------------------------+ |
| | PTI — en vigueur depuis le … (v3)| |
| | Problématique : plaie au talon   | |
| | Objectif : cicatrisation         | |
| +----------------------------------+ |
| (confirmation, note, formulaires …)  |
+--------------------------------------+
```

## MOB-I04 — Confirmer le service rendu (dans la fiche)

- **Statut** : existant — `MaTournee.tsx` (`Saisies`), règles `M/src/intervenant/saisie.ts`.
- **But** : statut de réalisation, période, motif de non-réalisation et sa précision; mis en file hors ligne.
- **Données** : listes du paquet (statuts, motifs, types de note) — l'appareil n'invente aucun code.
- **Actions** : radios « Statut de réalisation »; « Début » et « Fin » (si réalisé en tout ou en partie); radios
  « Motif de non-réalisation » + « Précision du motif (exigée) » si non réalisé; « Mettre la confirmation en file ».
- **États** : **paquet sans listes** (serveur plus ancien) → saisie bloquée et dite; erreur de construction (motif
  manquant, précision exigée) en `alert`; succès « Saisie gardée sur l'appareil; elle partira au retour du réseau. »;
  conflit au rejeu → MOB-I01 « En conflit ».
- **Accessibilité** : radios de 56 points, état écrit « ◉ … (choisi) »; champs étiquetés avec leur format.
- **Exigences** : 7.1, 7.2, 7.3, 6.8, 6.9. Essais : `saisie.test.ts`, `synchronisation.test.ts`; e2e CP-07, CP-08.

```
+--------------------------------------+
| Confirmer le service rendu           |
| Statut de réalisation                |
| [ ◉ Réalisé (choisi)               ] |
| [ ○ Partiellement réalisé          ] |
| [ ○ Non réalisé                    ] |
| Début (AAAA-MM-JJTHH:MM)             |
| [ 2026-11-20T09:00                 ] |
| Fin (AAAA-MM-JJTHH:MM)               |
| [ 2026-11-20T09:45                 ] |
| [ Mettre la confirmation en file   ] |
| [ Confirmer en ligne avec une      ] |
| [ preuve                           ] |  → MOB-I05
+--------------------------------------+
```

## MOB-I05 — Confirmer avec preuve (signature de l'usager, géolocalisation)

- **Statut** : existant — [`M/src/ecrans/ConfirmerAvecPreuve.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/ConfirmerAvecPreuve.tsx),
  règles `M/src/intervenant/preuves.ts` (ADR-0103, ADR-0118).
- **But** : les mécanismes de confirmation offerts par l'établissement et permis au profil (critère 7.6), en ligne ou
  en file avec leur preuve.
- **Actions** : « Confirmer en ligne avec une preuve » → radios « Mécanisme de confirmation »; **signature** :
  récapitulatif, « Qui signe », « Nom de qui signe », « Façon de signer » (tracer / taper son nom), zone de signature,
  « Effacer le tracé »; **position** : avis préalable, « Relever ma position » / « Confirmer sans partager ma
  position »; « Confirmer maintenant »; « Mettre en file avec sa preuve »; « Réessayer ».
- **États** : lecture des mécanismes (annoncée); aucun mécanisme offert; déjà confirmé; serveur injoignable → file;
  tracé vide ou trop court; permission refusée (consignée sans coordonnée); position indisponible; refus du serveur
  rendu, saisie gardée; double toucher → un seul envoi; succès.
- **Accessibilité** : axe-core dans chaque état; tout au clavier; rotation sans perte; cibles de 44 px au moins.
- **Exigences** : 7.6. Essais : `preuves.test.ts`; e2e CP-00 à CP-28 (`confirmer-avec-preuve.spec.ts`), cas
  [`cas-d-essai-confirmer-avec-preuve.md`](../../../../telesoin/telesoin-mobile/src/ecrans/essais/cas-d-essai-confirmer-avec-preuve.md).
  **Écart** : jamais essayé sur appareil (raison du 🟡 de 7.6).

```
+--------------------------------------+
| Confirmer en ligne, avec preuve      |
| La signature est scellée et la       |
| position comparée au lieu par le     |
| serveur. Sans réseau, … en file.     |
| Mécanisme de confirmation            |
| [ ◉ Signature de l'usager (choisi) ] |
| [ ○ Confirmation géolocalisée …    ] |
| Récapitulatif que l'usager confirme  |
|  Réalisé · 09:00–09:45 · Soins inf.  |
| Qui signe  [ ◉ L'usager ] [ ○ Repr. ]|
| Nom de qui signe [________________]  |
| +----------------------------------+ |
| | Zone de signature : tracez …     | |
| |        ~~~∿∿~~                   | |
| +----------------------------------+ |
| [        Effacer le tracé          ] |
| [       Confirmer maintenant       ] |
| [   Mettre en file avec sa preuve  ] |
+--------------------------------------+
```

## MOB-I06 — Note d'intervention (dans la fiche)

- **Statut** : existant — `MaTournee.tsx`, brouillon `M/src/intervenant/brouillons-de-note.ts` (ADR-0057).
- **But** : rédiger la note hors ligne; le brouillon se garde au coffre après 0,8 s de silence et se reprend après
  fermeture de l'application.
- **Actions** : radios « Type de note »; « Texte de la note »; « Durée en minutes »; « Signer et mettre la note en file ».
- **États** : brouillon repris; « Note en cours gardée chiffrée sur l'appareil … » ou « … en mémoire seulement … »;
  erreur (type manquant, texte vide) en `alert`; note en file → brouillon oublié. Avant le bouton, ce que signer
  engage (« Signer fige le texte … »); la note est **signée sur l'appareil** au moment de la mise en file (addenda 1
  Q24, ADR-0171) et « Mes saisies » dit « Signée sur l'appareil : la signature part avec la note. ».
- **Exigences** : 4.1 (volet terrain), 4.5, 4.8, 6.8, 6.9. Essais : `brouillons-de-note.test.ts`,
  `signature-hors-ligne.test.ts`, Maestro AP-02, AP-03, AP-06, AP-07; e2e TO-03.

```
+--------------------------------------+
| Note d'intervention                  |
| Type de note                         |
| [ ◉ Visite (choisi)                ] |
| Texte de la note                     |
| [ Pansement refait au talon       ]  |
| [                                 ]  |
| Durée en minutes [ 45 ]              |
| Signer fige le texte : votre         |
| identité, l'heure de l'appareil et   |
| l'empreinte du contenu partent avec  |
| la note …                            |
| [ Signer et mettre la note en file ] |
| Note en cours gardée chiffrée sur    |
| l'appareil : elle se reprend après   |
| fermeture.                           |
+--------------------------------------+
```

## MOB-I07 — Formulaires de la visite (dans la fiche)

- **Statut** : existant — [`M/src/ecrans/FormulairesDeVisite.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/FormulairesDeVisite.tsx),
  `M/src/intervenant/formulaires.ts`, langage d'expressions `M/src/intervenant/langage/` (ADR-0118, ADR-0129,
  ADR-0140, ADR-0143).
- **But** : remplir hors ligne les formulaires de l'usager visité : dates, choix multiples, calculs affichés en direct,
  sections répétées, conditions, validations croisées; valeurs du dossier préremplies avec leur provenance.
- **Actions** : choisir le formulaire; répondre; « Ajouter une ligne » / « Retirer la dernière ligne »;
  « Mettre le formulaire en file ».
- **États** : aucun formulaire; formulaire « à remplir en ligne » (exige une version plus récente : « mettez
  l'application à jour »); questions obligatoires manquantes; date inexistante; choix non offert; calcul « pas encore
  calculé »; « Valeur du dossier au <jour> — <source> »; conflit au rejeu si le serveur calcule autrement (conservé).
- **Exigences** : 4.3, 4.4, 4.9, 6.8. Essais : `formulaires.test.ts`, `langage-d-expressions.test.ts` (vecteurs de
  conformité communs avec le serveur).

```
+--------------------------------------+
| Formulaires                          |
| Formulaire à remplir                 |
| [ ◉ Évaluation de la plaie (choisi)] |
| Date de l'évaluation                 |
| [ 2026-11-20 ] Date au format …      |
| Longueur (cm) [ 3 ]  Largeur [ 2 ]   |
| Surface : 6 cm² — Calculé sur        |
| l'appareil, recalculé par le serveur |
| Pansements (section répétée)         |
|  Ligne 1  [ Type ▢ ] [ Qté ]         |
| [        Ajouter une ligne         ] |
| [   Retirer la dernière ligne      ] |
| Valeur du dossier au 2026-11-18 —    |
| Évaluation initiale                  |
| [   Mettre le formulaire en file   ] |
+--------------------------------------+
```

## MOB-I08 — Mon compte (onglet « Compte »)

Voir [MOB-C06](maquettes_mobile.md#mob-c06--mon-compte). La déconnexion tente un dernier envoi de la file, puis efface
le coffre et sa clé (16.11).

## À faire pour ce profil (écarts sans écran ou sans preuve)

| Besoin | Exigence | État | Suite |
|---|---|---|---|
| Carte hors ligne (tuiles gardées sur l'appareil) | 6.3, 6.8 | Non fait : la carte se retire hors ligne, la liste demeure | Paquet hors ligne de MapLibre natif, à éprouver sur appareil |
| Démonstration sur appareil réel (Keychain, Keystore, carte, signature, position) | 6.4, 6.8, 6.9, 7.6, 16.11, 23.8 | ⛔ appareil signé et distribué (E-21), MDM retenu (Q-23.8) | Démonstration Maestro sur émulateur faite pour AP et MG; appareil réel à faire |
| Messagerie avec l'équipe depuis la tournée | — (non exigé sur mobile) | Absent : la messagerie du dossier est sur le web pour l'intervenant | Décision produit |
| Liste des brouillons de toutes les visites | 4.5 | Brouillon repris visite par visite | Non requis; à reconsidérer à l'usage |
