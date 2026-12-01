# ADR-0168 — Second facteur : code QR à l'enrôlement, suspension datée de l'obligation

- **Statut** : Accepté, réalisé (2026-12-01).
- **Date** : 2026-12-01
- **Exigences** : devis 18.4 et 18.5 (second facteur, imposé aux comptes privilégiés); SGQRI 008 / WCAG 2.2 AA
- **S'appuie sur** : ADR-0025 (identités et accès), ADR-0053 (premier compte d'exploitation)

## Contexte et problème

Le 2026-12-01, le premier enrôlement du compte d'exploitation sur le serveur de démonstration a échoué trois fois
(« Ce code ne correspond pas »). Le serveur avait raison : son calcul est identique, pour la même clé et le même
instant, à l'implémentation de référence de la RFC 6238. La clé de trente-deux caractères, à recopier à la main
dans Microsoft Authenticator, contient les lettres « O » et « I », qui se lisent comme les chiffres zéro et un, et
Microsoft Authenticator ne propose la saisie manuelle que sous « Autre compte ». L'écran refusait le code QR, faute de
pouvoir le relire. Le compte privilégié restait hors de la plateforme : le second facteur lui est imposé, et rien ne
permettait de suspendre cette obligation, le profil « prod » refusant de démarrer sans elle.

L'écran disait aussi « Ce code ne correspond pas » pour toute erreur, panne ou session expirée comprise.

## Décision

1. **Code QR** de l'adresse `otpauth://`, produit dans le navigateur (bibliothèque `qrcode` 1.5.4, aucun service
   extérieur ne voit la clé), à côté de la clé en texte, avec la consigne sur les lettres O et I et le chemin de saisie
   manuelle de Microsoft Authenticator. Un essai Karma **décode** l'image (`jsqr` 1.4.0) et exige l'adresse exacte.
2. **Message d'échec juste** : « ne correspond pas » seulement pour un refus métier (422); toute autre erreur dit que
   l'opération n'a pas abouti.
3. **Suspension datée** de l'enrôlement imposé : `TELESOIN_SECOND_FACTEUR_SUSPENDU_JUSQUA` (date, l'obligation revenant
   à minuit, heure de Québec, au soir de ce jour; ou instant ISO). Au plus **14 jours**, sinon l'API refuse de démarrer;
   l'avertissement est journalisé à chaque démarrage pendant qu'elle court; à l'échéance, l'obligation revient seule.
   Un facteur déjà actif continue de se vérifier à la connexion.

## Options écartées

- **Lever `second-facteur-impose` en production** : sans échéance, c'est un retrait qui ne dit pas son nom; le garde
  du profil « prod » est conservé.
- **Écrire directement en base** pour dispenser le compte : contourne le journal et la règle, et l'autorisation
  d'accès local, loin de dispenser, impose le second facteur.
- **Accepter des confusions de lettres côté serveur** : la clé est saisie dans l'application du téléphone, non chez
  nous; le serveur ne voit jamais la clé mal recopiée.

## Conséquences

- L'enrôlement se fait par un scan; la saisie manuelle reste possible et mieux guidée.
- Une suspension se décide dans le `.env` du serveur, se voit au journal de démarrage, et expire sans intervention.

## Preuves

- `service-second-facteur.spec.ts` : code QR décodé égal à l'adresse d'enrôlement; message d'une erreur autre qu'un
  refus du code.
- `SuspensionDuSecondFacteurTest` (échéance, borne de 14 jours, retour de l'obligation),
  `SuspensionDuSecondFacteurAuDemarrageTest` (lecture de la variable), `ConfigurationFederationTest`.
