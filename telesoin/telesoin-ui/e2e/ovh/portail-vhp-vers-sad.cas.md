# Cas e2e — du portail VHP au module SAD, sur OVH (US-639, ADR-0241, ADR-0271)

- **Spécification** : `e2e/ovh/portail-vhp-vers-sad.spec.ts` (projet `ovh`, filmé), **ignorée** sans
  `OVH_VHP_MOT_DE_PASSE` et `OVH_VHP_GRAINE_TOTP`. PV-02 exige aussi `OVH_VHP_HOTE` : il change l'état du module.
- **Données** : `e2e/ovh/donnees/portail-vhp-vers-sad.json` (aucun secret).
- **Secrets** : lus sur l'hôte dans `~/vhp/keycloak/comptes-de-demonstration.env`, jamais versionnés ni affichés.
- **Normes** : SGQRI 008 3.0 / WCAG 2.2 AA, aucun débordement ni recouvrement, cibles ≥ 44 px, à 360, 390, 768, 1280
  et 1680 px, sur l'accueil ouvert depuis VHP et sur la page de refus.

## Lancement

```bash
cd telesoin/telesoin-ui
eval "$(ssh deploy@51.222.86.37 'sed -n "s/^VHP_DEMO_MOT_DE_PASSE=/export OVH_VHP_MOT_DE_PASSE=/p; s/^VHP_TOTP_ADMIN_TENANT=/export OVH_VHP_GRAINE_TOTP=/p" ~/vhp/keycloak/comptes-de-demonstration.env')"
OVH_VHP_HOTE=deploy@51.222.86.37 E2E_OVH=1 npx playwright test --project=ovh portail-vhp-vers-sad \
  --output e2e/resultats/ovh-portail-vhp-$(date +%Y%m%d%H%M)
```

## Cas

| Cas | Étapes | Attendu |
|---|---|---|
| PV-01 | Connexion de `admin-tenant` au portail (mot de passe, code à usage unique) | `moi/modules` contient `SAD` |
| PV-01 | Ouvrir `/sad/` du portail | Arrivée sur Télésoin |
| PV-01 | « Se connecter avec VHP — CISSS de démonstration » | Accueil de Télésoin **sans** page de saisie du fournisseur; compte, nom et établissement `CISSS-DEMO` |
| PV-02 | Module `SAD` désactivé par la console, une minute de cache, puis connexion | Retour à la connexion, alerte qui dit de s'adresser à l'administration de l'établissement; aucune session |
| PV-02 | Module réactivé (toujours, même en cas d'échec) | La connexion aboutit |
| PV-03 | Adresse de service de `plateforme-api`, depuis l'Internet | 403 |

**Non couvert** : la tuile à l'écran du portail (B-03, le portail n'a pas d'interface) et le refus d'un jeton sans
second facteur (aucun compte de démonstration sans facteur dans le royaume `vhp`).
