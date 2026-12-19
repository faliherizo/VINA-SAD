import assert from 'node:assert/strict';
import { mkdtempSync, mkdirSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join, sep } from 'node:path';
import { describe, it } from 'node:test';
import { fileURLToPath } from 'node:url';
import {
  REGIONS_AUTORISEES, controler, controlerLaStrategie, controlerLesGardeFous, corpsDuBloc, lireLesFichiers,
  regionsHorsCanada, ressources, sansCommentaires,
} from './politique-azure.mjs';

const INFRASTRUCTURE = join(dirname(fileURLToPath(import.meta.url)), '..', 'azure');
const REEL = lireLesFichiers(INFRASTRUCTURE);

const STRATEGIE = `locals {
  regions_autorisees = ["canadacentral", "canadaeast"]
}
resource "azurerm_subscription_policy_assignment" "emplacements" {
  policy_definition_id = "/providers/Microsoft.Authorization/policyDefinitions/e56962a6-4747-49cd-b67b-bf8b01975c4c"
  enforce              = true
  parameters = jsonencode({
    listOfAllowedLocations = { value = local.regions_autorisees }
  })
}`;

describe('infrastructure Azure du dépôt (deploiement/azure)', () => {
  it('se lit : fichiers .tf, valeurs des paliers, sans le dossier .terraform', () => {
    const noms = REEL.map((f) => f.fichier);
    assert.ok(noms.includes('politique.tf'));
    assert.ok(noms.includes(join('paliers', 'production.tfvars')));
    assert.ok(!noms.some((n) => n.startsWith(`.terraform${sep}`)), 'fournisseurs téléchargés exclus');
  });

  it('respecte la politique : aucune région hors Canada, stratégie en refus, garde-fous promis présents', () => {
    assert.deepEqual(controler(REEL), []);
  });

  it('chaque palier promis a ses valeurs : production, test, formation', () => {
    for (const palier of ['production', 'test', 'formation']) {
      const valeurs = REEL.find((f) => f.fichier === join('paliers', `${palier}.tfvars`));
      assert.match(valeurs.contenu, new RegExp(`^palier\\s*=\\s*"${palier}"$`, 'm'));
      assert.doesNotMatch(valeurs.contenu, /^\s*(abonnement_id|locataire_id)\s*=/m, 'aucun identifiant d\'abonnement versionné');
    }
  });

  it('raccorde ses sorties aux variables de la chaîne (TELESOIN_AKS_GROUPE, TELESOIN_AKS_NOM)', () => {
    const sorties = REEL.find((f) => f.fichier === 'sorties.tf').contenu;
    assert.match(sorties, /output "TELESOIN_AKS_GROUPE"/);
    assert.match(sorties, /output "TELESOIN_AKS_NOM"/);
  });
});

describe('regionsHorsCanada', () => {
  it('relève une région hors Canada, avec le fichier et la ligne', () => {
    const ecarts = regionsHorsCanada({ fichier: 'a.tf', contenu: 'x = 1\n  location = "East US"\n  autre = "westeurope"' });
    assert.deepEqual(ecarts, ['a.tf:2 : région hors Canada « eastus »', 'a.tf:3 : région hors Canada « westeurope »']);
  });

  it('admet Canada Central et Canada Est, et ignore les commentaires', () => {
    const contenu = 'location = "canadacentral" # jamais "eastus"\n// "westus2" interdit\nlocation = "Canada East"';
    assert.deepEqual(regionsHorsCanada({ fichier: 'b.tf', contenu }), []);
    assert.deepEqual([...REGIONS_AUTORISEES], ['canadacentral', 'canadaeast']);
  });
});

describe('sansCommentaires', () => {
  it('coupe au # ou au // hors d\'une chaîne, garde un # entre guillemets', () => {
    assert.equal(sansCommentaires('a = "x#y" # note'), 'a = "x#y" ');
    assert.equal(sansCommentaires('a = "http://b" // note'), 'a = "http://b" ');
    assert.equal(sansCommentaires('a = "\\"#" '), 'a = "\\"#" ');
  });
});

describe('corpsDuBloc et ressources', () => {
  it('rend le bloc complet, accolades imbriquées comprises', () => {
    const contenu = 'resource "t" "n" { a { b = 1 } }\nresource "u" "m" { c = 2 }';
    assert.deepEqual(ressources([{ contenu }], 't'), ['{ a { b = 1 } }']);
    assert.equal(corpsDuBloc('{ ouvert', 0), '{ ouvert', 'un bloc non fermé est rendu jusqu\'à la fin');
  });
});

describe('controlerLaStrategie', () => {
  it('admet la stratégie intégrée, en refus, limitée aux deux régions', () => {
    assert.deepEqual(controlerLaStrategie([{ fichier: 'p.tf', contenu: STRATEGIE }]), []);
  });

  it('refuse son absence', () => {
    assert.deepEqual(controlerLaStrategie([{ fichier: 'p.tf', contenu: 'locals { regions_autorisees = ["canadacentral", "canadaeast"] }' }]),
      ['stratégie « emplacements autorisés » absente : aucune affectation à l\'abonnement']);
  });

  it('refuse une stratégie en audit seulement, ou qui ne lit pas la liste commune', () => {
    const audit = STRATEGIE.replace('enforce              = true', 'enforce = false')
      .replace('value = local.regions_autorisees', 'value = ["canadacentral"]');
    assert.deepEqual(controlerLaStrategie([{ fichier: 'p.tf', contenu: audit }]), [
      'stratégie « emplacements autorisés » : listOfAllowedLocations doit valoir local.regions_autorisees',
      'stratégie « emplacements autorisés » non appliquée en refus (enforce = true)',
    ]);
  });

  it('refuse une liste de régions élargie ou absente', () => {
    const elargie = STRATEGIE.replace('"canadaeast"]', '"canadaeast", "eastus"]');
    assert.match(controlerLaStrategie([{ fichier: 'p.tf', contenu: elargie }])[0], /attendu exactement canadacentral, canadaeast/);
    const sansListe = STRATEGIE.replace(/locals \{[^}]*\}/, '');
    assert.match(controlerLaStrategie([{ fichier: 'p.tf', contenu: sansListe }])[0], /régions autorisées «\s+»/);
  });
});

describe('controlerLesGardeFous', () => {
  it('nomme chaque engagement manquant', () => {
    const ecarts = controlerLesGardeFous([{ fichier: 'a.tf', contenu: 'resource "azurerm_kubernetes_cluster" "g" { private_cluster_enabled = false }' }]);
    assert.ok(ecarts.includes('grappe AKS privée (P-04 § 2) : absent (azurerm_kubernetes_cluster)'));
    assert.ok(ecarts.includes('purge du Key Vault protégée : absent (azurerm_key_vault)'));
  });

  it('se satisfait du code réel', () => {
    assert.deepEqual(controlerLesGardeFous(REEL), []);
  });
});

describe('lireLesFichiers', () => {
  it('descend dans les sous-dossiers, ignore les dossiers cachés et les autres fichiers', () => {
    const dossier = mkdtempSync(join(tmpdir(), 'politique-azure-'));
    try {
      mkdirSync(join(dossier, 'paliers'));
      mkdirSync(join(dossier, '.terraform'));
      writeFileSync(join(dossier, 'a.tf'), 'location = "westeurope"');
      writeFileSync(join(dossier, 'paliers', 'p.tfvars'), 'x = 1');
      writeFileSync(join(dossier, '.terraform', 'b.tf'), 'location = "eastus"');
      writeFileSync(join(dossier, 'lisez-moi.md'), '"eastus"');
      writeFileSync(join(dossier, 'paliers', 'refus.tftest.hcl'), 'region = "eastus"');
      const fichiers = lireLesFichiers(dossier);
      assert.deepEqual(fichiers.map((f) => f.fichier).sort(), ['a.tf', join('paliers', 'p.tfvars')]);
      assert.match(controler(fichiers)[0], /^a\.tf:1 : région hors Canada « westeurope »$/);
    } finally {
      rmSync(dossier, { recursive: true, force: true });
    }
  });
});
