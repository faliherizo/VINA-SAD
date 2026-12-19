// Contrôle de politique de l'infrastructure Azure en code (US-656, ADR-0277), exécuté avec les essais de la chaîne.
//
// La soumission promet (P-04 § 1, G-16 § 1) qu'aucune ressource n'existe hors de Canada Central et de Canada Est, et
// qu'une stratégie « emplacements autorisés » l'impose en refus. Ce contrôle le vérifie sur le code lui-même, sans
// abonnement : aucune région hors Canada n'est écrite dans deploiement/azure, la stratégie existe et ne nomme que ces
// deux régions, et les garde-fous de sécurité promis (grappe privée, coffre HSM à purge protégée…) sont en place.

import { readdirSync, readFileSync } from 'node:fs';
import { join, relative } from 'node:path';

export const REGIONS_AUTORISEES = Object.freeze(['canadacentral', 'canadaeast']);

// Régions publiques d'Azure (noms programmatiques). Une région absente de cette liste n'échappe pas au contrôle : la
// stratégie intégrée refuse de toute façon, à l'exécution, ce qui n'est pas au Canada.
const REGIONS_AZURE = new Set([
  'eastus', 'eastus2', 'eastus3', 'centralus', 'northcentralus', 'southcentralus', 'westcentralus', 'westus', 'westus2',
  'westus3', 'canadacentral', 'canadaeast', 'brazilsouth', 'brazilsoutheast', 'mexicocentral', 'chilecentral',
  'northeurope', 'westeurope', 'uksouth', 'ukwest', 'francecentral', 'francesouth', 'germanywestcentral',
  'germanynorth', 'switzerlandnorth', 'switzerlandwest', 'norwayeast', 'norwaywest', 'swedencentral', 'swedensouth',
  'polandcentral', 'italynorth', 'spaincentral', 'austriaeast', 'belgiumcentral', 'denmarkeast', 'finlandcentral',
  'greececentral', 'uaenorth', 'uaecentral', 'qatarcentral', 'israelcentral', 'saudiarabiacentral',
  'southafricanorth', 'southafricawest', 'centralindia', 'southindia', 'westindia', 'jioindiawest',
  'jioindiacentral', 'eastasia', 'southeastasia', 'japaneast', 'japanwest', 'koreacentral', 'koreasouth',
  'australiaeast', 'australiasoutheast', 'australiacentral', 'australiacentral2', 'newzealandnorth',
  'indonesiacentral', 'malaysiawest', 'taiwannorth', 'chinaeast', 'chinanorth', 'usgovvirginia', 'usgovarizona',
  'usgovtexas', 'westus2euap', 'centraluseuap', 'eastus2euap',
]);

// « Allowed locations » d'Azure : définition intégrée, identifiant stable.
const STRATEGIE_EMPLACEMENTS = 'e56962a6-4747-49cd-b67b-bf8b01975c4c';

// Garde-fous promis : (type de ressource, attribut = valeur attendue, engagement de la soumission).
const GARDE_FOUS = [
  ['azurerm_kubernetes_cluster', /private_cluster_enabled\s*=\s*true/, 'grappe AKS privée (P-04 § 2)'],
  ['azurerm_kubernetes_cluster', /local_account_disabled\s*=\s*true/, 'comptes locaux AKS désactivés (Entra ID seulement)'],
  ['azurerm_kubernetes_cluster', /azure_rbac_enabled\s*=\s*true/, 'RBAC Azure par Entra ID sur la grappe'],
  ['azurerm_kubernetes_cluster', /network_policy\s*=\s*"cilium"/, 'moteur de politiques réseau (Cilium)'],
  ['azurerm_key_vault', /sku_name\s*=\s*"premium"/, 'Key Vault Premium, clés en HSM (G-11 § 4)'],
  ['azurerm_key_vault', /purge_protection_enabled\s*=\s*true/, 'purge du Key Vault protégée'],
  ['azurerm_key_vault', /public_network_access_enabled\s*=\s*false/, 'Key Vault sans accès public (point privé)'],
  ['azurerm_postgresql_flexible_server', /mode\s*=\s*"ZoneRedundant"/, 'PostgreSQL redondant entre zones (G-13 § 1)'],
  ['azurerm_postgresql_flexible_server', /geo_redundant_backup_enabled\s*=\s*true/, 'sauvegardes géoredondantes vers Canada Est'],
  ['azurerm_postgresql_flexible_server', /public_network_access_enabled\s*=\s*false/, 'PostgreSQL sans accès public'],
  ['azurerm_storage_account', /account_replication_type\s*=\s*"GZRS"/, 'stockage géoredondant (P-04 § 2)'],
  ['azurerm_storage_account', /public_network_access_enabled\s*=\s*false/, 'stockage sans accès public'],
  ['azurerm_storage_container_immutability_policy', /immutability_period_in_days/, 'copies immuables (WORM)'],
  ['azurerm_application_gateway', /tier\s*=\s*"WAF_v2"/, 'Application Gateway avec WAF'],
  ['azurerm_application_gateway', /min_protocol_version\s*=\s*"TLSv1_2"/, 'TLS 1.2 au moins à l\'entrée (G-11 § 3)'],
  ['azurerm_log_analytics_workspace', /retention_in_days/, 'Log Analytics'],
  ['azurerm_security_center_subscription_pricing', /tier\s*=\s*"Standard"/, 'Defender for Cloud'],
  ['azurerm_private_endpoint', /private_service_connection/, 'points de terminaison privés'],
];

// Les essais Terraform (*.tftest.hcl) citent des régions interdites pour prouver qu'elles sont refusées : exclus.
export function lireLesFichiers(dossier, racine = dossier) {
  return readdirSync(dossier, { withFileTypes: true }).flatMap((entree) => {
    const chemin = join(dossier, entree.name);
    if (entree.isDirectory()) return entree.name.startsWith('.') ? [] : lireLesFichiers(chemin, racine);
    if (!/\.(tf|tfvars|hcl)$/.test(entree.name) || entree.name.endsWith('.tftest.hcl')) return [];
    return [{ fichier: relative(racine, chemin), contenu: readFileSync(chemin, 'utf8') }];
  });
}

// Un commentaire peut citer une région pour l'interdire : seul le code compte.
export function sansCommentaires(ligne) {
  let dansUneChaine = false;
  for (let i = 0; i < ligne.length; i += 1) {
    if (ligne[i] === '"' && ligne[i - 1] !== '\\') dansUneChaine = !dansUneChaine;
    if (!dansUneChaine && (ligne[i] === '#' || ligne.startsWith('//', i))) return ligne.slice(0, i);
  }
  return ligne;
}

export function regionsHorsCanada({ fichier, contenu }) {
  return contenu.split('\n').flatMap((ligne, rang) => [...sansCommentaires(ligne).matchAll(/"([^"]*)"/g)]
    .map(([, valeur]) => valeur.toLowerCase().replace(/[\s_-]/g, ''))
    .filter((region) => REGIONS_AZURE.has(region) && !REGIONS_AUTORISEES.includes(region))
    .map((region) => `${fichier}:${rang + 1} : région hors Canada « ${region} »`));
}

// Corps d'un bloc HCL à partir de son accolade ouvrante, accolades imbriquées comprises.
export function corpsDuBloc(contenu, debut) {
  let profondeur = 0;
  for (let i = debut; i < contenu.length; i += 1) {
    if (contenu[i] === '{') profondeur += 1;
    if (contenu[i] === '}') profondeur -= 1;
    if (profondeur === 0) return contenu.slice(debut, i + 1);
  }
  return contenu.slice(debut);
}

export function ressources(fichiers, type) {
  return fichiers.flatMap(({ contenu }) => [...contenu.matchAll(new RegExp(`resource\\s+"${type}"\\s+"[^"]+"\\s*\\{`, 'g'))]
    .map((trouve) => corpsDuBloc(contenu, trouve.index + trouve[0].length - 1)));
}

export function controlerLaStrategie(fichiers) {
  const ecarts = [];
  const affectations = ressources(fichiers, 'azurerm_subscription_policy_assignment')
    .filter((corps) => corps.includes(STRATEGIE_EMPLACEMENTS) || /strategie_emplacements\b/.test(corps));
  const definie = fichiers.some(({ contenu }) => contenu.includes(STRATEGIE_EMPLACEMENTS));
  if (!definie || affectations.length === 0) {
    ecarts.push('stratégie « emplacements autorisés » absente : aucune affectation à l\'abonnement');
  }
  if (affectations.some((corps) => !/listOfAllowedLocations\s*=\s*\{\s*value\s*=\s*local\.regions_autorisees/.test(corps))) {
    ecarts.push('stratégie « emplacements autorisés » : listOfAllowedLocations doit valoir local.regions_autorisees');
  }
  if (affectations.some((corps) => !/enforce\s*=\s*true/.test(corps))) {
    ecarts.push('stratégie « emplacements autorisés » non appliquée en refus (enforce = true)');
  }
  const liste = fichiers.map(({ contenu }) => contenu.match(/regions_autorisees\s*=\s*\[([^\]]*)\]/)).find(Boolean);
  const regions = liste ? [...liste[1].matchAll(/"([^"]+)"/g)].map(([, r]) => r).sort() : [];
  if (regions.join(',') !== [...REGIONS_AUTORISEES].sort().join(',')) {
    ecarts.push(`régions autorisées « ${regions.join(', ')} » : attendu exactement ${REGIONS_AUTORISEES.join(', ')}`);
  }
  return ecarts;
}

export function controlerLesGardeFous(fichiers) {
  return GARDE_FOUS
    .filter(([type, motif]) => !ressources(fichiers, type).some((corps) => motif.test(corps)))
    .map(([type, , engagement]) => `${engagement} : absent (${type})`);
}

export function controler(fichiers) {
  return [
    ...fichiers.flatMap(regionsHorsCanada),
    ...controlerLaStrategie(fichiers),
    ...controlerLesGardeFous(fichiers),
  ];
}
