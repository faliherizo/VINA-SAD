# ADR-0085 — Application de l'usager : les deux orientations, barre d'onglets sur le côté d'un téléphone couché

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigences** : Devis **23.6**; WCAG 2.2 **1.3.4** (Orientation, niveau AA), SGQRI 008 3.0
- **S'appuie sur** : ADR-0008 (navigation calculée par le serveur), ADR-0050 (tournée de l'intervenant)

## Contexte et problème

L'application mobile (`telesoin-mobile`) était verrouillée en portrait (`app.json` `"orientation": "portrait"`). Le
critère 1.3.4 interdit de restreindre l'affichage à une orientation quand elle n'est pas essentielle, et le Devis 23.6
exige que l'interface s'adapte à l'orientation des tablettes et des téléphones sans perte de fonction. Une tablette
posée sur un support au domicile, ou un téléphone fixé à un fauteuil roulant, est souvent couché, et ne se tourne pas.

Couché, un téléphone n'a que 320 à 430 points de haut. La barre d'onglets en bas (56 points et plus) et les avis
d'appel ou de message laissaient au contenu moins de la moitié de l'écran. Sur une tablette couchée, au contraire, une
colonne de texte de 1 180 points ne se suit plus.

## Décision

- **Les deux orientations** : `"orientation": "default"`. Aucune orientation n'est essentielle à l'application.
- **Disposition calculée** à chaque rendu depuis la fenêtre, zone sûre déduite (`useWindowDimensions`,
  `useSafeAreaInsets`), par une fonction pure (`src/mise-en-page/disposition.ts`) :
  - en paysage sous 500 points de haut, la **barre d'onglets passe sur le côté droit** (112 points de large), après le
    contenu, comme elle venait après lui en bas : l'ordre de lecture et de tabulation ne change pas. Si les onglets ne
    tiennent pas à 56 points chacun (petit téléphone couché), la barre **défile** : aucun onglet n'est retiré;
  - le contenu de chaque écran est **centré et borné** à 720 points (une colonne) ou 1 200 points (deux colonnes);
  - à partir de 960 points de large utile (tablette couchée), **« Ma santé » passe sur deux colonnes** (allergies et
    problèmes, puis médicaments et consultations), allergies toujours en premier.
- Aucune dimension n'est lue une fois au démarrage (`Dimensions.get` proscrit, vérifié par essai).

## Options écartées

- **Garder le portrait** et le déclarer comme exception : contraire à 1.3.4, et le Devis demande d'adapter, non de
  déclarer.
- **Barre en bas dans toutes les orientations** : six onglets et un avis ne laissent qu'environ 150 points de contenu
  sur un téléphone couché.
- **Bibliothèque de navigation** (tiroir ou rail tout fait) : dépendances natives pour six écrans sans imbrication,
  écartée pour la même raison que dans `navigation.tsx`.
- **Deux colonnes sur tous les écrans** : seuls les blocs indépendants s'y prêtent; un formulaire ou un fil de
  messages coupé en deux se lit moins bien.

## Conséquences

- Positives : application conforme à 1.3.4; aucun onglet ni aucun écran perdu en tournant l'appareil. Essais Node
  (`src/mise-en-page/essais/disposition.test.ts` : huit surfaces portrait et paysage, six et deux onglets, cibles de
  44 points, hauteur de contenu; `ecrans-en-paysage.test.ts` : orientation libre, aucun `Dimensions.get`, chaque écran
  défile, aucune taille fixe supérieure à 320 points). Rendu web d'Expo éprouvé à 390 × 844, 844 × 390, 568 × 320 et
  1 180 × 820 (`telesoin-ui/e2e/mobile-natif/orientation-mobile.spec.ts`).
- Négatives : la démonstration sur appareils réels (iPhone, iPad, Android) reste à faire; le rendu web d'Expo calcule
  les boîtes avec le même moteur (Yoga) mais ne reproduit ni les encoches ni le clavier logiciel en paysage.
