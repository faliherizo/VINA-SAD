// Configuration d'Entra ID et des droits Azure d'un palier, idempotente (ADR-0162; doc 07).
//
// Ce que le plan met en place, et seulement cela :
//   1. l'identité de LIVRAISON du palier (inscription d'application sans secret) : informations d'identification
//      fédérées pour GitHub Actions (environnement du palier) et Azure DevOps (connexion de service), droits limités à
//      la grappe du palier — utilisateur de la grappe, écriture dans l'espace de noms « telesoin » — et lecture du
//      registre (attestations du palier inférieur);
//   2. l'identité de CONSTRUCTION (si un registre est donné) : poussée des images et des attestations dans l'ACR;
//   3. les trois identités de CHARGE DE TRAVAIL (API, migration, services; doc 04 § 2.3), fédérées aux comptes de
//      service de la grappe, lecture de LEURS seuls secrets au Key Vault;
//   4. une inscription de FÉDÉRATION par établissement (doc 16) : locataire unique, URI de retour exacte du palier,
//      permission « openid » seule, AUCUN rôle d'application (les rôles vivent dans Télésoin, ADR-0007), affectation
//      requise, secret client versé directement au Key Vault (rotation : --rotation-oidc) — ou, avec
//      « authentification: "certificat" » (US-629, ADR-0249), un CERTIFICAT créé au Key Vault (contenu PEM : clé privée
//      et certificat, que l'API lit comme secret) dont seule la partie publique est inscrite à l'application
//      (private_key_jwt) : aucun secret partagé n'existe alors.
// Aucun identifiant n'a de défaut : le plan refuse un champ manquant, et hors simulation un champ resté « <…> ».

import { Palier } from './paliers.mjs';

export class ErreurDeConfiguration extends Error {}

export const AUDIENCE_FEDEREE = 'api://AzureADTokenExchange';
export const EMETTEUR_GITHUB = 'https://token.actions.githubusercontent.com';
const GRAPH = '00000003-0000-0000-c000-000000000000';
const PERMISSION_OPENID = '37f7f235-527c-4136-accd-4a02d197296e';
const ROLE_LECTEUR_DE_SECRETS = 'Key Vault Secrets User';
// Authentification du client de fédération : secret partagé (client_secret_post, défaut) ou certificat (private_key_jwt).
export const AUTHENTIFICATIONS = Object.freeze(['secret', 'certificat']);
const VALIDITE_DU_CERTIFICAT_MOIS = 12;

// Secrets lus par chaque identité de charge de travail : ceux de secrets.objetsKeyVault (values.yaml), par fonction.
export const SECRETS_PAR_IDENTITE = Object.freeze({
  api: ['telesoin-bd-execution-motdepasse', 'telesoin-media-cle', 'telesoin-media-secret', 'telesoin-relais-secret',
    'telesoin-courtier-motdepasse', 'telesoin-supervision-jeton', 'telesoin-alertmanager-jeton', 'telesoin-autorite-interne'],
  migration: ['telesoin-bd-proprietaire-motdepasse', 'telesoin-bd-execution-motdepasse'],
  services: ['telesoin-media-cle', 'telesoin-media-secret', 'telesoin-courtier-motdepasse',
    'telesoin-courtier-grappe-motdepasse', 'telesoin-autorite-interne', 'telesoin-certificat-interne'],
});

const COMPTES_DE_SERVICE = { api: 'telesoin-api', migration: 'telesoin-migration', services: 'telesoin-services' };
const CHAMPS_REQUIS = ['palier', 'locataire', 'abonnement', 'groupeDeRessources', 'keyVault', 'aks.nom', 'aks.emetteurOidc', 'hotePublic'];

function champ(configuration, chemin) {
  return chemin.split('.').reduce((objet, cle) => objet?.[cle], configuration);
}

function nonRemplis(configuration, chemins) {
  return chemins.filter((c) => {
    const valeur = champ(configuration, c);
    return valeur === undefined || valeur === '';
  });
}

function encoreAModele(valeur) {
  if (typeof valeur === 'string') return valeur.includes('<');
  if (valeur && typeof valeur === 'object') return Object.values(valeur).some(encoreAModele);
  return false;
}

export function verifierLaConfiguration(configuration, { simulation }) {
  const manquants = nonRemplis(configuration, CHAMPS_REQUIS);
  if (manquants.length) throw new ErreurDeConfiguration(`configuration incomplète : ${manquants.join(', ')}`);
  Palier.depuis(configuration.palier);
  if (!configuration.orchestrateur?.github && !configuration.orchestrateur?.azureDevOps) {
    throw new ErreurDeConfiguration('orchestrateur.github ou orchestrateur.azureDevOps est requis');
  }
  for (const { code, authentification } of configuration.etablissements ?? []) {
    if (authentification !== undefined && !AUTHENTIFICATIONS.includes(authentification)) {
      throw new ErreurDeConfiguration(`authentification « ${authentification} » de ${code} : ${AUTHENTIFICATIONS.join(' ou ')} attendu`);
    }
  }
  if (!simulation && encoreAModele(configuration)) {
    throw new ErreurDeConfiguration('des valeurs « <…> » restent à remplacer : exécution réelle refusée (essayer --simulation)');
  }
  return configuration;
}

export function identifiants(c) {
  const groupe = `/subscriptions/${c.abonnement}/resourceGroups/${c.groupeDeRessources}`;
  const aks = `${groupe}/providers/Microsoft.ContainerService/managedClusters/${c.aks.nom}`;
  const coffre = `${groupe}/providers/Microsoft.KeyVault/vaults/${c.keyVault}`;
  return { aks, espaceDeNoms: `${aks}/namespaces/telesoin`, coffre };
}

function application(nom, variable, creation) {
  return [
    { titre: `inscription d'application ${nom}`, capturer: variable,
      lire: ['az', 'ad', 'app', 'list', '--display-name', nom, '--query', '[0].appId', '-o', 'tsv'],
      creer: ['az', 'ad', 'app', 'create', '--display-name', nom, '--sign-in-audience', 'AzureADMyOrg', ...creation, '--query', 'appId', '-o', 'tsv'] },
    { titre: `principal de service de ${nom}`, capturer: `${variable}Principal`,
      lire: ['az', 'ad', 'sp', 'show', '--id', `{{${variable}}}`, '--query', 'id', '-o', 'tsv'],
      creer: ['az', 'ad', 'sp', 'create', '--id', `{{${variable}}}`, '--query', 'id', '-o', 'tsv'] },
  ];
}

function federation(variable, { nom, emetteur, sujet }) {
  const parametres = JSON.stringify({ name: nom, issuer: emetteur, subject: sujet, audiences: [AUDIENCE_FEDEREE] });
  return {
    titre: `information d'identification fédérée ${nom} (${sujet})`,
    lire: ['az', 'ad', 'app', 'federated-credential', 'show', '--id', `{{${variable}}}`, '--federated-credential-id', nom, '--query', 'name', '-o', 'tsv'],
    creer: ['az', 'ad', 'app', 'federated-credential', 'create', '--id', `{{${variable}}}`, '--parameters', parametres],
  };
}

function attribution(principal, role, portee) {
  return {
    titre: `rôle « ${role} » sur ${portee.split('/').slice(-2).join('/')}`,
    lire: ['az', 'role', 'assignment', 'list', '--assignee', `{{${principal}}}`, '--role', role, '--scope', portee, '--query', '[0].id', '-o', 'tsv'],
    creer: ['az', 'role', 'assignment', 'create', '--assignee-object-id', `{{${principal}}}`, '--assignee-principal-type', 'ServicePrincipal',
      '--role', role, '--scope', portee, '--query', 'id', '-o', 'tsv'],
  };
}

function federationsDeLOrchestrateur(c, variable) {
  const { github, azureDevOps } = c.orchestrateur;
  return [
    ...(github ? [federation(variable, { nom: `github-${c.palier}`, emetteur: EMETTEUR_GITHUB, sujet: `repo:${github.depot}:environment:${c.palier}` })] : []),
    ...(azureDevOps ? [federation(variable, {
      nom: `azure-devops-${c.palier}`, emetteur: `https://vstoken.dev.azure.com/${azureDevOps.organisationId}`,
      sujet: `sc://${azureDevOps.organisation}/${azureDevOps.projet}/${azureDevOps.connexion}`,
    })] : []),
  ];
}

function porteeDuRegistre(c) {
  return `/subscriptions/${c.abonnement}/resourceGroups/${c.registre.groupeDeRessources}/providers/Microsoft.ContainerRegistry/registries/${c.registre.nom}`;
}

export function etapesDeLivraison(c) {
  const ids = identifiants(c);
  return [
    ...application(`telesoin-livraison-${c.palier}`, 'livraison', []),
    ...federationsDeLOrchestrateur(c, 'livraison'),
    attribution('livraisonPrincipal', 'Azure Kubernetes Service Cluster User Role', ids.aks),
    attribution('livraisonPrincipal', 'Azure Kubernetes Service RBAC Writer', ids.espaceDeNoms),
    // Lecture des attestations du palier inférieur (artefacts OCI du registre). L'écriture de celle du palier est le
    // fait de l'identité de construction, dans un job distinct (gabarit de déploiement, job « attester »).
    ...(c.registre ? [attribution('livraisonPrincipal', 'AcrPull', porteeDuRegistre(c))] : []),
  ];
}

// Clé d'attestation des paliers sur Azure DevOps (cosign --key azurekms://…), partagée par les paliers : seule
// l'identité de construction signe avec elle; la vérification se fait par sa clé PUBLIQUE (cosign public-key), sans
// droit au Key Vault. Sur GitHub, la signature est sans clé (OIDC de GitHub, Fulcio) : rien à créer.
function etapesDeSignature(c) {
  const { keyVault, cle, groupeDeRessources } = c.signature;
  const portee = `/subscriptions/${c.abonnement}/resourceGroups/${groupeDeRessources}/providers/Microsoft.KeyVault/vaults/${keyVault}/keys/${cle}`;
  return [
    { titre: `clé d'attestation ${cle} (${keyVault})`,
      lire: ['az', 'keyvault', 'key', 'show', '--vault-name', keyVault, '--name', cle, '--query', 'key.kid', '-o', 'tsv'],
      creer: ['az', 'keyvault', 'key', 'create', '--vault-name', keyVault, '--name', cle, '--kty', 'EC', '--curve', 'P-256', '--ops', 'sign', 'verify', '--output', 'none'] },
    attribution('constructionPrincipal', 'Key Vault Crypto User', portee),
  ];
}

export function etapesDeConstruction(c) {
  if (!c.registre) return [];
  const portee = porteeDuRegistre(c);
  const variable = 'construction';
  const { github, azureDevOps } = c.orchestrateur;
  return [
    ...application('telesoin-construction', variable, []),
    ...(github ? [federation(variable, { nom: 'github-construction', emetteur: EMETTEUR_GITHUB, sujet: `repo:${github.depot}:environment:construction` })] : []),
    ...(azureDevOps ? [federation(variable, {
      nom: 'azure-devops-construction', emetteur: `https://vstoken.dev.azure.com/${azureDevOps.organisationId}`,
      sujet: `sc://${azureDevOps.organisation}/${azureDevOps.projet}/${azureDevOps.connexionConstruction ?? 'telesoin-construction'}`,
    })] : []),
    attribution('constructionPrincipal', 'AcrPush', portee),
    ...(c.signature ? etapesDeSignature(c) : []),
  ];
}

function identiteDeCharge(c, fonction, ids) {
  const nom = `id-telesoin-${c.palier}-${fonction}`;
  const groupe = ['--resource-group', c.groupeDeRessources];
  const variable = `charge${fonction[0].toUpperCase()}${fonction.slice(1)}`;
  return [
    { titre: `identité gérée ${nom}`, capturer: variable,
      lire: ['az', 'identity', 'show', '--name', nom, ...groupe, '--query', 'principalId', '-o', 'tsv'],
      creer: ['az', 'identity', 'create', '--name', nom, ...groupe, '--query', 'principalId', '-o', 'tsv'] },
    { titre: `fédération de ${nom} au compte de service ${COMPTES_DE_SERVICE[fonction]}`,
      lire: ['az', 'identity', 'federated-credential', 'show', '--name', `aks-${COMPTES_DE_SERVICE[fonction]}`, '--identity-name', nom, ...groupe, '--query', 'name', '-o', 'tsv'],
      creer: ['az', 'identity', 'federated-credential', 'create', '--name', `aks-${COMPTES_DE_SERVICE[fonction]}`, '--identity-name', nom, ...groupe,
        '--issuer', c.aks.emetteurOidc, '--subject', `system:serviceaccount:telesoin:${COMPTES_DE_SERVICE[fonction]}`, '--audiences', AUDIENCE_FEDEREE] },
    ...SECRETS_PAR_IDENTITE[fonction].map((secret) => attribution(variable, ROLE_LECTEUR_DE_SECRETS, `${ids.coffre}/secrets/${secret}`)),
  ];
}

export function etapesDesIdentitesDeCharge(c) {
  const ids = identifiants(c);
  return [
    ...['api', 'migration', 'services'].flatMap((fonction) => identiteDeCharge(c, fonction, ids)),
    // Clés des établissements (ADR-0060) : créées à l'usage, donc à la portée du coffre et non d'une clé nommée.
    attribution('chargeApi', 'Key Vault Crypto User', ids.coffre),
  ];
}

export function nomsDeFederation(code) {
  if (!/^[A-Z0-9][A-Z0-9-]{0,29}$/.test(code ?? '')) throw new ErreurDeConfiguration(`code d'établissement invalide « ${code ?? ''} »`);
  return { secret: `telesoin-oidc-${code.toLowerCase()}`, variable: `OIDC_${code.replaceAll('-', '_')}` };
}

// Nom du certificat au Key Vault et variable de l'API qui en reçoit le PEM (clé privée + certificat), désignée à
// l'écran Identités par « env:OIDC_<CODE>_CERTIFICAT », méthode CERTIFICAT.
export function nomsDuCertificat(code) {
  const { secret, variable } = nomsDeFederation(code);
  return { certificat: `${secret}-certificat`, variable: `${variable}_CERTIFICAT` };
}

export function politiqueDuCertificat(sujet) {
  return JSON.stringify({
    issuerParameters: { name: 'Self' },
    keyProperties: { exportable: true, keyType: 'RSA', keySize: 2048, reuseKey: false },
    // PEM : le secret du même nom rend la clé privée puis le certificat, la forme que l'API lit (CertificatsDuClient).
    secretProperties: { contentType: 'application/x-pem-file' },
    x509CertificateProperties: { subject: `CN=${sujet}`, validityInMonths: VALIDITE_DU_CERTIFICAT_MOIS },
    // Rappel avant l'échéance; l'écran du fournisseur signale aussi l'expiration prochaine. Le renouvellement passe
    // par --rotation-oidc : nouvelle version, puis inscription de sa partie publique à l'application.
    lifetimeActions: [{ trigger: { daysBeforeExpiry: 30 }, action: { actionType: 'EmailContacts' } }],
  });
}

function etapesDuSecret(c, code, variable, { rotation, horodatage }) {
  const { secret } = nomsDeFederation(code);
  return [
    { titre: `secret client de ${code}, versé au Key Vault sous ${secret}`, toujours: rotation,
      lire: ['az', 'keyvault', 'secret', 'show', '--vault-name', c.keyVault, '--name', secret, '--query', 'id', '-o', 'tsv'],
      creer: ['az', 'ad', 'app', 'credential', 'reset', '--id', `{{${variable}}}`, '--display-name', `telesoin-${c.palier}-${horodatage}`,
        '--years', '1', '--append', '--query', 'password', '-o', 'tsv'],
      versLeCoffre: ['az', 'keyvault', 'secret', 'set', '--vault-name', c.keyVault, '--name', secret, '--file', '/dev/stdin', '--encoding', 'utf-8', '--output', 'none'] },
    secret,
  ];
}

function etapesDuCertificat(c, code, variable, { rotation }) {
  const { certificat } = nomsDuCertificat(code);
  const sujet = `telesoin-${c.palier}-federation-${code}`;
  return [
    { titre: `certificat client de ${code} au Key Vault sous ${certificat} (PEM, ${VALIDITE_DU_CERTIFICAT_MOIS} mois)`, toujours: rotation,
      lire: ['az', 'keyvault', 'certificate', 'show', '--vault-name', c.keyVault, '--name', certificat, '--query', 'id', '-o', 'tsv'],
      creer: ['az', 'keyvault', 'certificate', 'create', '--vault-name', c.keyVault, '--name', certificat,
        '--policy', politiqueDuCertificat(sujet), '--query', 'id', '-o', 'tsv'] },
    // Seule la partie publique quitte le Key Vault, vers l'inscription d'application; la clé privée n'en sort jamais
    // ailleurs que vers l'API, par le pilote CSI du Key Vault.
    // « credential reset --cert » nomme la clé inscrite du sujet du certificat : sa présence dit l'étape déjà faite.
    { titre: `partie publique du certificat ${certificat} inscrite à l'application (${code})`, toujours: rotation,
      lire: ['az', 'ad', 'app', 'show', '--id', `{{${variable}}}`, '--query', `keyCredentials[?displayName=='CN=${sujet}'] | [0].keyId`, '-o', 'tsv'],
      creer: ['az', 'ad', 'app', 'credential', 'reset', '--id', `{{${variable}}}`, '--keyvault', c.keyVault, '--cert', certificat,
        '--append', '--output', 'none'] },
    certificat,
  ];
}

function etapesDUnEtablissement(c, { code, authentification = 'secret' }, { rotation, horodatage, coffre }) {
  const variable = `federation${code.replace(/[^A-Za-z0-9]/g, '')}`;
  const retour = `https://${c.hotePublic}/api/session/federation/retour`;
  const acces = JSON.stringify([{ resourceAppId: GRAPH, resourceAccess: [{ id: PERMISSION_OPENID, type: 'Scope' }] }]);
  const accreditation = authentification === 'certificat'
    ? etapesDuCertificat(c, code, variable, { rotation })
    : etapesDuSecret(c, code, variable, { rotation, horodatage });
  const objet = accreditation.pop();
  return [
    ...application(`telesoin-${c.palier}-federation-${code}`, variable, ['--web-redirect-uris', retour]),
    { titre: `URI de retour, jetons implicites désactivés, permission openid seule (${code})`, toujours: true,
      creer: ['az', 'ad', 'app', 'update', '--id', `{{${variable}}}`, '--web-redirect-uris', retour, '--enable-id-token-issuance', 'false',
        '--enable-access-token-issuance', 'false', '--required-resource-accesses', acces] },
    { titre: `affectation requise pour se connecter (${code})`, toujours: true,
      creer: ['az', 'ad', 'sp', 'update', '--id', `{{${variable}Principal}}`, '--set', 'appRoleAssignmentRequired=true'] },
    { titre: `consentement administrateur à « openid » (${code})`, toujours: true,
      creer: ['az', 'ad', 'app', 'permission', 'admin-consent', '--id', `{{${variable}}}`] },
    ...accreditation,
    // Le PEM d'un certificat du Key Vault se lit par son secret du même nom : même rôle, même portée.
    attribution('chargeApi', ROLE_LECTEUR_DE_SECRETS, `${coffre}/secrets/${objet}`),
  ];
}

export function etapesDeFederation(c, options) {
  const coffre = identifiants(c).coffre;
  return (c.etablissements ?? []).flatMap((e) => etapesDUnEtablissement(c, e, { ...options, coffre }));
}

export function planEntra(configuration, { simulation = false, rotation = false, horodatage }) {
  const c = verifierLaConfiguration(configuration, { simulation });
  return [
    { titre: `abonnement ${c.abonnement}`, toujours: true, creer: ['az', 'account', 'set', '--subscription', c.abonnement] },
    ...etapesDeConstruction(c),
    ...etapesDeLivraison(c),
    ...etapesDesIdentitesDeCharge(c),
    ...etapesDeFederation(c, { rotation, horodatage }),
  ];
}

// Ce que l'exploitation reporte ensuite, à la main, dans l'environnement du palier et ses valeurs Helm.
export function aReporter(c, valeurs) {
  return [
    `Environnement « ${c.palier} » de l'orchestrateur : AZURE_CLIENT_ID=${valeurs.livraison}, AZURE_TENANT_ID=${c.locataire}, AZURE_SUBSCRIPTION_ID=${c.abonnement}.`,
    `Valeurs Helm de l'abonnement : identites.{api,migration,services}.clientId = az identity show --name id-telesoin-${c.palier}-<fonction> --resource-group ${c.groupeDeRessources} --query clientId -o tsv.`,
    ...(c.etablissements ?? []).map(({ code, authentification }) => {
      const client = valeurs[`federation${code.replace(/[^A-Za-z0-9]/g, '')}`];
      const emetteur = `https://login.microsoftonline.com/${c.locataire}/v2.0`;
      if (authentification === 'certificat') {
        const { certificat, variable } = nomsDuCertificat(code);
        return `Établissement ${code} : secrets.objetsKeyVault.api.${variable}: ${certificat}; écran Identités — émetteur ${emetteur}, locataire ${c.locataire}, client ${client}, méthode CERTIFICAT, référence env:${variable}.`;
      }
      const { secret, variable } = nomsDeFederation(code);
      return `Établissement ${code} : secrets.objetsKeyVault.api.${variable}: ${secret}; écran Identités — émetteur ${emetteur}, client ${client}, secret env:${variable}.`;
    }),
  ];
}
