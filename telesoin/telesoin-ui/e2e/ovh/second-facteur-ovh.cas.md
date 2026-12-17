# Cas e2e — second facteur de l'application web, sur un vrai serveur (Devis 18.4, 18.5)

- **Spécification** : `e2e/ovh/second-facteur-ovh.spec.ts` (projet `ovh`, filmé et narré). Les cas se suivent
  (mode `serial`) : la clé activée au cas 1 sert aux cas 2 et 3, les codes de secours au cas 3, les questions du cas 4
  au cas 5.
- **Données** : `e2e/ovh/donnees/second-facteur-ovh.json`. Aucun secret : la clé naît à l'écran et ne vit qu'en
  mémoire pendant l'exécution; les codes à six chiffres sont calculés comme le fait le téléphone (RFC 6238,
  `librairie/totp.ts`). Microsoft Authenticator et Google Authenticator calculent les mêmes codes, selon la même norme.
- **Compte** : `agent.inscription` (compte local du personnel). Il est remis **sans second facteur** avant et après la
  suite, même en cas d'échec (`beforeAll`, `afterAll` : désarmement par l'administration).
- **Freins** : le frein compte chaque étape (mot de passe, code, code de secours). La suite fait neuf tentatives de
  `agent.inscription`, sous la limite de dix par quinze minutes (Devis 18.14) : le cas 4 reprend la session ouverte au
  cas 3. Ne pas la rejouer dans le quart d'heure qui suit une autre exécution.
- **Normes** : à **chaque état** et à 360, 390, 768, 1280 et 1680 px : axe-core sans violation, aucun débordement,
  aucun recouvrement, aucun texte recouvert, cibles ≥ 24 px (écrans du personnel), champs d'une même rangée alignés
  (SGQRI 008 3.0 / WCAG 2.2 AA).

## Lancement

```bash
cd telesoin/telesoin-ui
# Sur la démonstration OVH (défaut) :
E2E_OVH=1 npx playwright test --project=ovh second-facteur-ovh --output e2e/resultats/ovh-mfa-$(date +%Y%m%d%H%M)
# Sur la pile locale de tournage :
OVH_BASE=http://localhost:14400 E2E_OVH=1 npx playwright test --project=ovh second-facteur-ovh
```

## Cas

| Cas | Étapes | Attendu |
|---|---|---|
| OVH-MFA-1 | Connexion par mot de passe; « Mon compte »; « Activer le second facteur » | L'explication (« ne demande aucun réseau »); le code QR et la clé groupée par quatre; Microsoft Authenticator nommé; contrôles à chaque état |
| OVH-MFA-1 | Code faux, « Confirmer » | Refus annoncé (`role=alert`); le facteur n'est pas actif |
| OVH-MFA-1 | Code calculé à partir de la clé, « Confirmer »; « Je les ai notés » | Au moins huit codes de secours, montrés une seule fois puis retirés de l'écran; `GET /api/second-facteur` : actif |
| OVH-MFA-2 | Déconnexion; identifiant et mot de passe | L'écran du code **remplace** le mot de passe; aucune donnée servie avant le code |
| OVH-MFA-2 | Code faux, puis bon code | « Ce code ne correspond pas… »; puis session ouverte au bon compte |
| OVH-MFA-3 | Mot de passe; « Je n'ai pas mon téléphone : utiliser un code de secours »; un code de secours | Session ouverte |
| OVH-MFA-3 | Le même code de secours une seconde fois | Refusé : un code ne sert qu'une fois; on revient au code du téléphone |
| OVH-MFA-3 | « Mon compte » | Un code de secours de moins |
| OVH-MFA-4 | Session du cas 3 reprise; « Questions de récupération » : trois questions et leurs réponses; « Enregistrer mes questions » | L'écran dit qu'elles n'ouvrent aucune session; « 3 questions sont enregistrées »; les réponses ne reviennent jamais du serveur |
| OVH-MFA-5 | Administration : « Vérifier l'identité… » du compte; mauvaises réponses | « Les réponses ne concordent pas : n'ouvrez pas l'accès » |
| OVH-MFA-5 | Bonnes réponses | « Les réponses concordent » (verdict journalisé) |
| OVH-MFA-5 | « Désarmer le second facteur »; reconnexion de l'agent | Le serveur désarme (`DELETE /api/second-facteur/comptes/…` accepté); le mot de passe suffit de nouveau |

## Ce que ces cas ne couvrent pas, et où c'est couvert

- La connexion fédérée à multifacteur (Keycloak de VinaSign, code QR et clé de sécurité WebAuthn) :
  `connexion-federee-ovh.cas.md` (KC-01 à KC-07).
- Le second facteur imposé aux comptes privilégiés et aux partenaires (Devis 18.5, addenda 3 Q16) :
  `e2e/scenarios/second-facteur-des-partenaires.spec.ts`, et l'acte 7 du film.
- Le code de l'application mobile installée (écran « Votre code de sécurité ») : `telesoin-mobile`, essais de
  `Connexion.tsx`.
