import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { describe, it } from 'node:test';
import {
  AUDIENCE_FEDEREE, EMETTEUR_GITHUB, ErreurDeConfiguration, SECRETS_PAR_IDENTITE, aReporter, etapesDeConstruction, identifiants,
  nomsDeFederation, planEntra, verifierLaConfiguration,
} from './entra.mjs';
import { executerLesEtapes } from './etapes.mjs';
import { ExecuteurDeSimulation } from './executeur.mjs';

const EXEMPLE = JSON.parse(readFileSync(new URL('./configuration-entra.exemple.json', import.meta.url), 'utf8'));
const VALUES = readFileSync(new URL('../kubernetes/telesoin/values.yaml', import.meta.url), 'utf8');
const REEL = {
  ...EXEMPLE, locataire: 'locataire-essai', abonnement: 'abonnement-essai', hotePublic: 'dev.telesoin.exemple',
  aks: { nom: 'aks-telesoin-dev', emetteurOidc: 'https://oidc.exemple/x/' },
  orchestrateur: { github: { depot: 'vina/soins-virtuel' }, azureDevOps: { organisationId: 'org-id', organisation: 'vina', projet: 'telesoin', connexion: 'telesoin-azure-dev' } },
  signature: { keyVault: 'kv-telesoin-partage', cle: 'telesoin-attestations', groupeDeRessources: 'rg-telesoin-partage' },
  registre: { nom: 'acrtelesoin', groupeDeRessources: 'rg-telesoin-partage' },
};

function simuler(configuration, options = {}) {
  const lignes = [];
  const etapes = planEntra(configuration, { simulation: true, horodatage: '20261128120000', ...options });
  const valeurs = executerLesEtapes(etapes, { executeur: new ExecuteurDeSimulation({ ecrire: (l) => lignes.push(l) }), simulation: true });
  return { lignes, valeurs, etapes };
}

describe('verifierLaConfiguration', () => {
  it('refuse un champ requis manquant, en le nommant', () => {
    assert.throws(() => verifierLaConfiguration({ ...REEL, keyVault: '', aks: {} }, { simulation: true }),
      (e) => e instanceof ErreurDeConfiguration && /keyVault, aks\.nom, aks\.emetteurOidc/.test(e.message));
  });

  it('refuse un palier inconnu, et l\'absence d\'orchestrateur', () => {
    assert.throws(() => verifierLaConfiguration({ ...REEL, palier: 'qa' }, { simulation: true }), /palier inconnu/);
    assert.throws(() => verifierLaConfiguration({ ...REEL, orchestrateur: {} }, { simulation: true }), /orchestrateur\.github ou orchestrateur\.azureDevOps/);
  });

  it('refuse l\'exécution réelle tant que des « <…> » restent, et l\'admet en simulation', () => {
    assert.throws(() => verifierLaConfiguration(EXEMPLE, { simulation: false }), /restent à remplacer/);
    assert.equal(verifierLaConfiguration(EXEMPLE, { simulation: true }), EXEMPLE);
    assert.equal(verifierLaConfiguration(REEL, { simulation: false }), REEL);
    const avecNombres = { ...REEL, aks: { ...REEL.aks, zones: 3, prive: true } };
    assert.equal(verifierLaConfiguration(avecNombres, { simulation: false }), avecNombres, 'nombres et booléens ne sont pas des modèles');
  });
});

describe('planEntra — simulation', () => {
  const { lignes, valeurs } = simuler(REEL);
  const texte = lignes.join('\n');

  it('n\'invente aucun identifiant : chaque valeur produite est un <nom>', () => {
    assert.equal(valeurs.livraison, '<livraison>');
    // Seules constantes publiées par Microsoft admises : Microsoft Graph et sa permission « openid ».
    const connus = ['00000003-0000-0000-c000-000000000000', '37f7f235-527c-4136-accd-4a02d197296e'];
    const guids = [...texte.matchAll(/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/g)].map((m) => m[0]);
    assert.deepEqual([...new Set(guids)].filter((g) => !connus.includes(g)), [], 'aucun identifiant inventé');
    assert.match(lignes[0], /az account set --subscription abonnement-essai$/);
  });

  it('fédère la livraison du palier à GitHub (environnement) et à Azure DevOps (connexion de service), sans secret', () => {
    const github = lignes.find((l) => l.includes('federated-credential create') && l.includes('github-dev'));
    assert.ok(github.includes(EMETTEUR_GITHUB) && github.includes('repo:vina/soins-virtuel:environment:dev') && github.includes(AUDIENCE_FEDEREE));
    assert.ok(lignes.some((l) => l.includes('https://vstoken.dev.azure.com/org-id') && l.includes('sc://vina/telesoin/telesoin-azure-dev')));
    assert.ok(!texte.includes('credential reset --id <livraison>'), 'aucun secret pour l\'identité de livraison');
  });

  it('limite la livraison à la grappe et à l\'espace de noms du palier', () => {
    const { aks, espaceDeNoms } = identifiants(REEL);
    assert.ok(lignes.some((l) => l.includes("'Azure Kubernetes Service Cluster User Role'") && l.includes(`--scope ${aks} `)));
    assert.ok(lignes.some((l) => l.includes("'Azure Kubernetes Service RBAC Writer'") && l.includes(`--scope ${espaceDeNoms} `)));
    assert.ok(!texte.includes("'Owner'") && !texte.includes("'Contributor'"));
  });

  it('crée l\'identité de construction, AcrPush seulement, et la clé d\'attestation partagée', () => {
    assert.ok(lignes.some((l) => l.includes('repo:vina/soins-virtuel:environment:construction')));
    assert.ok(lignes.some((l) => l.includes('sc://vina/telesoin/telesoin-construction')));
    assert.ok(lignes.some((l) => l.includes('--assignee-object-id <constructionPrincipal>') && l.includes('--role AcrPush') && l.includes('/registries/acrtelesoin')));
    assert.ok(lignes.some((l) => l.includes('--assignee-object-id <livraisonPrincipal>') && l.includes('--role AcrPull')), 'lecture des attestations');
    assert.ok(!lignes.some((l) => l.includes('--assignee-object-id <livraisonPrincipal>') && l.includes('--role AcrPush')), 'la livraison ne pousse rien');
    assert.ok(lignes.some((l) => l.includes('keyvault key create') && l.includes('--kty EC')));
    assert.ok(lignes.some((l) => l.includes('<constructionPrincipal>') && l.includes("'Key Vault Crypto User'") && l.includes('/keys/telesoin-attestations')));
    assert.ok(!lignes.some((l) => l.includes('<livraisonPrincipal>') && l.includes('Key Vault')), 'la livraison vérifie par la clé publique, sans droit au coffre');
  });

  it('fédère chaque identité de charge de travail à SON compte de service, lecture de ses seuls secrets', () => {
    for (const compte of ['telesoin-api', 'telesoin-migration', 'telesoin-services']) {
      assert.ok(lignes.some((l) => l.includes(`--subject system:serviceaccount:telesoin:${compte}`) && l.includes('https://oidc.exemple/x/')));
    }
    const migration = lignes.filter((l) => l.includes('assignment create --assignee-object-id <chargeMigration>'));
    assert.deepEqual(migration.map((l) => l.match(/secrets\/([a-z-]+)/)[1]).sort(), [...SECRETS_PAR_IDENTITE.migration].sort());
  });

  it('inscrit la fédération de l\'établissement : locataire unique, URI exacte, openid seul, aucun rôle d\'application', () => {
    assert.ok(lignes.some((l) => l.includes('--display-name telesoin-dev-federation-SQ-CN --sign-in-audience AzureADMyOrg --web-redirect-uris https://dev.telesoin.exemple/api/session/federation/retour')));
    const mise = lignes.find((l) => l.includes('az ad app update'));
    assert.match(mise, /37f7f235-527c-4136-accd-4a02d197296e/);
    assert.match(mise, /--enable-id-token-issuance false --enable-access-token-issuance false/);
    assert.ok(!texte.includes('app-roles') && !texte.includes('appRoles'));
    assert.ok(lignes.some((l) => l.includes('appRoleAssignmentRequired=true')));
    assert.ok(lignes.some((l) => l.includes('permission admin-consent')));
  });

  it('verse le secret client directement au Key Vault, sans l\'afficher', () => {
    const reset = lignes.findIndex((l) => l.includes('credential reset'));
    assert.ok(reset > 0);
    assert.match(lignes[reset + 1], /az keyvault secret set --vault-name kv-telesoin-dev --name telesoin-oidc-sq-cn --file \/dev\/stdin.*# entrée standard fournie, non affichée$/);
    assert.ok(lignes.some((l) => l.includes('<chargeApi>') && l.includes('/secrets/telesoin-oidc-sq-cn')));
  });

  it('rejoue la rotation du secret client sans lecture préalable', () => {
    const rotation = simuler(REEL, { rotation: true }).etapes.find((e) => e.titre.startsWith('secret client'));
    assert.equal(rotation.toujours, true);
  });

  it('se limite à GitHub, sans registre ni signature ni établissement, si la configuration le dit', () => {
    const sobre = { ...REEL, orchestrateur: { github: { depot: 'o/r' } }, registre: undefined, signature: undefined, etablissements: undefined };
    const { lignes: l } = simuler(sobre);
    assert.ok(!l.some((x) => x.includes('vstoken') || x.includes('AcrPush') || x.includes('federation-')));
    assert.deepEqual(etapesDeConstruction(sobre), []);
  });

  it('nomme la connexion de construction d\'Azure DevOps si elle est donnée, et se passe de GitHub', () => {
    const ado = { ...REEL, orchestrateur: { azureDevOps: { ...REEL.orchestrateur.azureDevOps, connexionConstruction: 'acr-push' } } };
    const { lignes: l } = simuler(ado);
    assert.ok(l.some((x) => x.includes('sc://vina/telesoin/acr-push')));
    assert.ok(!l.some((x) => x.includes(EMETTEUR_GITHUB)));
  });
});

describe('cohérence avec le chart', () => {
  it('chaque secret lu par une identité est un objet du Key Vault déclaré dans values.yaml', () => {
    for (const secret of Object.values(SECRETS_PAR_IDENTITE).flat()) assert.ok(VALUES.includes(`: ${secret}`), secret);
  });
});

describe('nomsDeFederation et aReporter', () => {
  it('dérive le nom du secret au Key Vault et la variable env:OIDC_<CODE>', () => {
    assert.deepEqual(nomsDeFederation('SQ-CN'), { secret: 'telesoin-oidc-sq-cn', variable: 'OIDC_SQ_CN' });
    assert.throws(() => nomsDeFederation('sq cn'), /code d'établissement invalide/);
    assert.throws(() => nomsDeFederation(undefined), /«  »/);
  });

  it('dit ce qu\'il faut reporter dans l\'environnement, les valeurs Helm et l\'écran Identités', () => {
    const lignes = aReporter(REEL, { livraison: 'app-livraison', federationSQCN: 'app-federation' });
    assert.match(lignes[0], /AZURE_CLIENT_ID=app-livraison, AZURE_TENANT_ID=locataire-essai, AZURE_SUBSCRIPTION_ID=abonnement-essai/);
    assert.match(lignes[2], /secrets\.objetsKeyVault\.api\.OIDC_SQ_CN: telesoin-oidc-sq-cn/);
    assert.match(lignes[2], /https:\/\/login\.microsoftonline\.com\/locataire-essai\/v2\.0, client app-federation, secret env:OIDC_SQ_CN/);
    assert.equal(aReporter({ ...REEL, etablissements: undefined }, {}).length, 2);
  });
});
