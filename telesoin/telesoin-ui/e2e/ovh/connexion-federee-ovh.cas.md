# Cas e2e — connexion fédérée à multifacteur sur OVH, Keycloak de VinaSign (US-631, ADR-0235)

- **Spécification** : `e2e/ovh/connexion-federee-ovh.spec.ts` (projet `ovh`, filmé), **ignorée** sauf si
  `OVH_KEYCLOAK_MOT_DE_PASSE` et `OVH_KEYCLOAK_GRAINE_TOTP` sont définies. Les cas qui réinscrivent un facteur
  (KC-02, KC-05) exigent aussi `OVH_KEYCLOAK_HOTE` (ex. `deploy@51.222.86.37`) : ils remettent d'abord leur compte à
  l'état initial par `deploiement/ovh/keycloak/deposer-les-royaumes.sh <hôte> reinitialiser …`.
- **Données** : `e2e/ovh/donnees/connexion-federee-ovh.json` (aucun secret).
- **Secrets** : tirés sur l'hôte à l'importation, dans `~/telesoin/keycloak/secrets-de-demonstration.env` (0600), jamais
  versionnés ni affichés. Les codes TOTP sont calculés par l'essai à partir de la graine (RFC 6238, HMAC-SHA1, 30 s).
- **Fournisseur** : `https://id.vinasign.vinaitsolution.com/realms/telesoin-sq-cn` et `…/telesoin-sq-at` — le Keycloak
  de VinaSign, royaumes Télésoin (`deploiement/ovh/keycloak/royaumes`), thème `vina-telesoin`.
- **Normes** : SGQRI 008 3.0 / WCAG 2.2 AA — à **chaque état** de chaque écran de Keycloak et à 360, 390, 768, 1280 et
  1680 px : axe-core sans violation (`verifierLAccessibilite`), aucun débordement horizontal (`verifierAucunDebordement`),
  aucun recouvrement (`verifierAucunRecouvrementGeneral`), cibles ≥ 44 px (`verifierLesCibles(…, 44)`). Le contraste
  du thème est calculé (en-tête de `vina.css`).

## Lancement

```bash
cd telesoin/telesoin-ui
# Sauvegarde d'abord : une autre exécution de Playwright vide e2e/resultats/.
cp -R e2e/resultats/ovh ~/sauvegardes-e2e/ovh-$(date +%Y%m%d%H%M) 2>/dev/null || true
eval "$(ssh deploy@51.222.86.37 'sed -n "s/^KEYCLOAK_DEMO_MOT_DE_PASSE=/export OVH_KEYCLOAK_MOT_DE_PASSE=/p; s/^KEYCLOAK_DEMO_GRAINE_TOTP=/export OVH_KEYCLOAK_GRAINE_TOTP=/p" ~/telesoin/keycloak/secrets-de-demonstration.env')"
OVH_KEYCLOAK_HOTE=deploy@51.222.86.37 E2E_OVH=1 npx playwright test --project=ovh connexion-federee-ovh \
  --output e2e/resultats/ovh-keycloak-$(date +%Y%m%d%H%M)
```

## Cas

| Cas | Étapes | Attendu |
|---|---|---|
| KC-01 | `/connexion` de Télésoin, à chaque largeur | Un bouton « Se connecter avec … » par établissement (SQ-CN, SQ-AT) au-dessus du compte local; contrôles d'accessibilité et de mise en page |
| KC-02 | Préparation : `inf.cote` remis à l'état initial (aucun second facteur). « Se connecter avec … Capitale-Nationale » | La barre d'adresse montre `id.vinasign.vinaitsolution.com`; page de connexion VINA (sigle, « VINA TÉLÉSOIN », établissement), en français; contrôles à chaque largeur |
| KC-02 | Mot de passe faux | Alerte « Identifiant ou mot de passe incorrect. Vérifiez … »; contrôles |
| KC-02 | Bon mot de passe | Écran « Activer la vérification en deux étapes » : code QR, applications proposées; contrôles |
| KC-02 | « Afficher la clé à saisir » | La clé s'affiche (lue par l'essai, jamais écrite au journal); contrôles |
| KC-02 | Code faux | « Code incorrect ou expiré. Saisissez les 6 chiffres… »; contrôles |
| KC-02 | Code calculé à partir de la clé, nom d'appareil, « Enregistrer » | Retour sur Télésoin connecté comme `Marie Côté, infirmière`, `etablissementFederation` = `SQ-CN`; « Se déconnecter » |
| KC-03 | Seconde connexion de `inf.cote` (mot de passe, puis code de l'application inscrite en KC-02) | Écran du code à 6 chiffres (contrôles), puis Télésoin connecté : **inscription puis saisie** |
| KC-03 | `inf.tremblay` (graine de démonstration préinscrite), après effacement des témoins du navigateur (la déconnexion de Télésoin ne ferme pas la session du fournisseur) : code faux, puis bon code | Erreur de code (contrôles), puis Télésoin connecté comme `Julie Tremblay, infirmière`; rôles du compte Télésoin, jamais du jeton |
| KC-04 | `stagiaire.cn` (dans l'annuaire, sans compte Télésoin), avec mot de passe et code | Retour `/connexion?federation=refus`, alerte « n'a pas abouti »; aucun compte créé |
| KC-04 | « … Abitibi-Témiscamingue », `inf.tremblay` de **ce** royaume (autre personne) | Refusé : le compte `inf.tremblay` est de SQ-CN |
| KC-05 | `demo.cle` (remis à l'état initial), authentificateur virtuel WebAuthn du navigateur : mot de passe, code, puis inscription de la clé | Écran d'inscription de la clé (contrôles); retour vers Télésoin (refusé : aucun compte) |
| KC-05 | Seconde connexion de `demo.cle` : « Utiliser une autre méthode » | Choix du second facteur (contrôles; chaque méthode est un bouton), « Clé de sécurité » choisie **au clavier** (Entrée), puis écran de la clé (contrôles) : la clé virtuelle répond |
| KC-06 | Page d'erreur (adresse de retour inconnue), page expirée (retour arrière après connexion), version anglaise de la connexion | Messages qui disent quoi faire; contrôles |
| KC-07 | Déconnexion auprès du fournisseur : `…/protocol/openid-connect/logout` | Confirmation « Voulez-vous fermer votre session… » (contrôles), puis page de fin de session (contrôles) |

Ce qu'axe-core ne voit pas, vérifié autrement : l'ordre de tabulation suit l'ordre visuel (gabarits de Keycloak,
inchangés); le focus est visible (anneau de 3 px, 7:1, `vina.css`); chaque message d'erreur dit quoi corriger
(`messages_fr.properties`, `messages_en.properties`); la couleur ne porte jamais seule l'information (icône et texte
des alertes de PatternFly).
