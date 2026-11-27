# Maquettes mobiles — profil proche aidant et personnel d'un milieu de vie

> Révision 2026-11-27 (US-551, US-553, ADR-0149). Tout compte qui ne porte ni `ROLE_TS_USAGER` ni
> `ROLE_TS_INTERVENANT` — en pratique `ROLE_TS_PROCHE` et `ROLE_TS_MILIEU_VIE` — **accompagne** une personne suivie
> (`M/src/local/accompagnement.ts`, `estAccompagnant`). Index, conventions et écrans communs :
> [maquettes_mobile.md](maquettes_mobile.md). Traçabilité : [maquettes_mobile_validation.md](maquettes_mobile_validation.md).

**Principe** : c'est le **consentement** de la personne suivie, non le rôle, qui ouvre son dossier. La liste des
personnes vient du serveur (`/api/espace-usager/mes-acces`); un membre du personnel d'une résidence sans
consentement ne voit rien, et l'application le lui dit à la porte. Ce que le proche consulte et saisit est
enregistré **à son nom** (l'identifiant de l'utilisateur reste le sien; seul l'usager consulté change).

**Onglets** : ceux de l'usager ([maquettes_mobile_usager.md](maquettes_mobile_usager.md), MOB-U01 à MOB-U06), au nom
de la personne choisie; la saisie des mesures n'est possible que si le consentement le permet (« vous pouvez saisir
ses mesures »), sinon le serveur la refuse.

Chemin des sources : `M/` = [`telesoin/telesoin-mobile/`](../../../../telesoin/telesoin-mobile/).

---

## MOB-P01 — Qui accompagnez-vous ?

- **Statut** : existant à la connexion — [`M/src/ecrans/Connexion.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/Connexion.tsx);
  extrait en écran propre et **ouvert aussi depuis « Mon compte »** (créé, US-553) —
  [`M/src/ecrans/ChoisirLaPersonne.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/ChoisirLaPersonne.tsx).
- **But** : choisir la personne suivie dont on ouvre l'espace; en changer sans se déconnecter ni ressaisir le mot de
  passe (un proche qui accompagne son père et sa mère).
- **Données** (par personne) : nom; lien (référentiel `type-de-beneficiaire`); « vous pouvez saisir ses mesures » ou
  « consultation seulement »; « Son suivi est terminé. » le cas échéant; « Affichée en ce moment » pour la personne
  courante.
- **Ordre** : la personne affichée en tête, puis les suivis ouverts, puis les suivis terminés (`personnesAProposer`).
- **Actions** : « Continuer » sur une personne (nom accessible « Continuer avec <personne> », suffixé « , affichée en
  ce moment »); « Revenir » (depuis le compte) ou « Revenir au choix du profil » (à la connexion, liste vide).
- **États** :
  - vide : « Aucune personne ne vous a donné accès à son dossier. C'est elle qui accorde cet accès, depuis son propre
    compte ; personne ne peut le faire à sa place. »;
  - **hors ligne / serveur injoignable** (depuis le compte, créé) : « La liste des personnes que vous accompagnez
    vient du serveur, qui ne répond pas. Réessayez quand le réseau sera revenu. » (`alert`); « Revenir » ramène au
    compte, sur la même personne;
  - changement : l'onglet « Mesures » de la nouvelle personne s'ouvre; pastilles, avis d'appel et de message de la
    précédente sont remis à zéro; les mesures en file de la précédente restent attribuées à **elle**
    (la file porte l'usager de chaque mesure).
- **Navigation** : connexion → MOB-P01 → onglets; « Mon compte » › « Changer de personne accompagnée » → MOB-P01 →
  onglets (ou « Revenir »). Sans onglets pendant le choix : rien ne s'ouvre au nom d'une personne non choisie.
- **Accessibilité** : la personne courante est **écrite** (« Affichée en ce moment ») en plus du trait d'accent;
  boutons de 56 points; titre `header`.
- **Exigences** : 16.18 (consentement qui ouvre et ferme l'accès), 18.6 (actions imputées au proche), 18.8 (accès par
  attribut — consentement), 23.6. Essais : `accompagnement.test.ts` (PA-01 à PA-04), e2e
  `etats-des-ecrans-mobiles.spec.ts` (PA-01 à PA-07).

```
À la connexion                            Depuis « Mon compte » (US-553)
+--------------------------------------+  +--------------------------------------+
| Qui accompagnez-vous ?               |  | Qui accompagnez-vous ?               |
| +----------------------------------+ |  | ┏━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┓ |
| | Tremblay, Louise                 | |  | ┃ Tremblay, Louise                 ┃ |
| | Fils — vous pouvez saisir ses    | |  | ┃ Fils — vous pouvez saisir …      ┃ |
| | mesures            [ Continuer ] | |  | ┃ Affichée en ce moment [Continuer]┃ |
| +----------------------------------+ |  | ┗━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┛ |
| +----------------------------------+ |  | +----------------------------------+ |
| | Gagnon, Roger                    | |  | | Gagnon, Roger                    | |
| | Beau-père — consultation         | |  | | Beau-père — consultation seule.  | |
| | seulement                        | |  | | Son suivi est terminé.           | |
| | Son suivi est terminé.           | |  | |                    [ Continuer ] | |
| |                    [ Continuer ] | |  | +----------------------------------+ |
| +----------------------------------+ |  | [             Revenir              ] |
| [             Revenir              ] |  +--------------------------------------+
+--------------------------------------+   (aucune barre d'onglets pendant le choix)

Serveur injoignable (depuis le compte)
+--------------------------------------+
| Qui accompagnez-vous ?               |
|▌La liste des personnes que vous      |
|▌accompagnez vient du serveur, qui ne |
|▌répond pas. Réessayez quand le réseau|
|▌sera revenu.                         |
| [             Revenir              ] |
+--------------------------------------+
```

Paysage : même contenu, borné à 720 points et centré; les cartes gardent leur bouton à droite.

## MOB-P02 — Onglets au nom de la personne accompagnée

- **Statut** : existant — mêmes écrans que l'usager (MOB-U01 à MOB-U06); « Mon compte » (MOB-C06) ajoute :
  « Vous accompagnez une personne suivie ; ce que vous consultez et saisissez est enregistré à votre nom, non au
  sien. » et le bouton « Changer de personne accompagnée » (créé).
- **Différences avec l'usager** : « Qui a accès à mes données » montre les accès **du proche** (non ceux de la personne
  suivie); le retrait d'un consentement se fait par la personne suivie, depuis son propre compte.
- **États propres** : consentement retiré pendant la session → le serveur refuse les lectures; l'écran en cours dit
  « indisponible » et « Changer de personne accompagnée » rouvre une liste à jour. **Écart** : aucun message dédié
  « votre accès a été retiré » (le refus 403 se lit comme une indisponibilité) — à faire (voir validation).
- **Exigences** : 16.18, 18.6, 23.12.

```
+--------------------------------------+
| Mon compte                           |
| Qui je suis                          |
|  Marc Tremblay                       |
|  Vous accompagnez une personne       |
|  suivie ; ce que vous consultez et   |
|  saisissez est enregistré à votre    |
|  nom, non au sien.                   |
| [ Changer de personne accompagnée  ] |
| …                                    |
+--------------------------------------+
| 📋  📝  💬  🩺  📖  ▸👤              |
+--------------------------------------+
```
