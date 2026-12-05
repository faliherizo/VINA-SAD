// Essais de la porte de sécurité : node --test outils/securite/
import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import {
  ErreurDeRegistre, compter, constatsDependencyCheck, constatsNpmAudit, constatsTrivy, constatsZap, decider,
  emplacementSarif, executer, lireContexte, lireExceptions, lireRapports, lireReglesZap, rendreMarkdown, rendreSarif,
} from './evaluer.mjs';

const TRIVY = {
  Results: [
    {
      Target: 'Java',
      Vulnerabilities: [
        { VulnerabilityID: 'CVE-1', PkgName: 'tomcat', InstalledVersion: '10.1.55', FixedVersion: '10.1.59', Severity: 'CRITICAL', Title: 'RCE' },
        { VulnerabilityID: 'CVE-2', PkgName: 'musl', InstalledVersion: '1.2', Severity: 'HIGH' },
        { VulnerabilityID: 'CVE-3', PkgName: 'zlib', InstalledVersion: '1.3', FixedVersion: '1.4', Severity: 'MEDIUM' },
        { VulnerabilityID: 'CVE-4', PkgName: 'x', InstalledVersion: '1', FixedVersion: '2', Severity: 'BIZARRE' },
      ],
    },
    { Target: 'alpine' },
  ],
};

const NPM = {
  vulnerabilities: {
    'node-forge': {
      name: 'node-forge', severity: 'high', fixAvailable: true,
      via: [{ source: 1, severity: 'high', title: 'Forge', url: 'https://github.com/advisories/GHSA-aaaa', range: '<=1.4.2' }],
    },
    '@expo/cli': { name: '@expo/cli', severity: 'high', fixAvailable: { name: 'expo', version: '52.0.0', isSemVerMajor: true }, via: ['node-forge'] },
    glob: { name: 'glob', severity: 'moderate', fixAvailable: false, via: [{ source: 7, severity: 'moderate', title: 'DoS', url: '' }] },
    autre: {
      name: 'autre', severity: 'critical', fixAvailable: { name: 'autre', version: '2.0.0', isSemVerMajor: false },
      via: [{ source: 8, severity: 'critical', url: 'https://github.com/advisories/GHSA-cccc' }, { source: 9, severity: 'etrange' }],
    },
  },
};

const DEPENDENCY_CHECK = {
  scanInfo: { engineVersion: '12.1.3', dataSource: [{ name: 'NVD API Last Modified', timestamp: '2026-11-24T20:00:00Z' }] },
  dependencies: [
    { fileName: 'bcprov-1.78.jar', filePath: '/m2/bcprov.jar', vulnerabilities: [{ name: 'CVE-10', cvssv3: { baseScore: 9.1 } }, { name: 'CVE-11', cvssv2: { score: 7.5 } }] },
    { fileName: 'poi.jar', vulnerabilities: [{ name: 'CVE-12', cvssv4: { cvssData: { baseScore: 5.3 } } }, { name: 'CVE-13', cvssv3: { baseScore: 2 } }, { name: 'CVE-14' }] },
    { fileName: 'propre.jar' },
  ],
};

const ZAP = {
  site: [{
    '@name': 'http://ui:8080',
    alerts: [
      { pluginid: '10038', name: 'CSP absente', riskcode: '2', count: '3', instances: [{ uri: 'http://ui:8080/' }] },
      { pluginid: '10096', alert: 'Horodatage', riskcode: '0', instances: [] },
      { pluginid: '10020', name: 'Cadre', riskcode: '2' },
      { pluginid: '90004', name: 'Isolement', riskcode: '1' },
      { pluginid: '40012', name: 'XSS', riskcode: '3', count: '1' },
      { pluginid: '10098', name: 'Inter-domaines', riskcode: '2', count: '1' },
    ],
  }, { '@name': 'vide' }],
};

const REGLES = `# Règles ZAP
# Justification : l'en-tête est posé par le relais.
10020\tIGNORE\t(X-Frame-Options)

90004\tFAIL\t(Isolement)
10038\tWARN\t(CSP)
# Justification : signalée sans bloquer.
10098\tINFO\t(Inter-domaines)
`;

const EXCEPTIONS = `# Registre des exceptions
identifiant\tcomposant\tjustification\tregistre\trevue
CVE-1\ttelesoin-api:tomcat\tNon atteignable\tC-2026-003\t2026-12-31
GHSA-aaaa\t*\tOutil de construction\tC-2026-002\t2026-01-01
CVE-99\tquelquechose\tObsolète\tC-2026-009\t2027-01-01
`;

describe('lecture des rapports', () => {
  it('Trivy : bloque une vulnérabilité critique corrigeable, signale celle sans correctif', () => {
    const constats = constatsTrivy(TRIVY, 'telesoin-api');
    assert.equal(constats.length, 4);
    assert.deepEqual(constats.map((c) => [c.identifiant, c.severite, c.bloquant]), [
      ['CVE-1', 'CRITIQUE', true], ['CVE-2', 'ELEVEE', false], ['CVE-3', 'MOYENNE', false], ['CVE-4', 'INFO', false],
    ]);
    assert.equal(constats[0].correctif, '10.1.59');
    assert.equal(constats[1].titre, '');
    assert.deepEqual(constatsTrivy({}, 'x'), []);
  });

  it('npm audit : un avis par paquet, les renvois ignorés, le correctif majeur nommé', () => {
    const constats = constatsNpmAudit(NPM, 'telesoin-mobile');
    assert.deepEqual(constats.map((c) => [c.identifiant, c.composant, c.severite, c.bloquant]), [
      ['GHSA-aaaa', 'node-forge', 'ELEVEE', true], ['npm-7', 'glob', 'MOYENNE', false],
      ['GHSA-cccc', 'autre', 'CRITIQUE', true], ['npm-9', 'autre', 'INFO', false],
    ]);
    assert.equal(constats[0].correctif, 'npm audit fix');
    assert.equal(constats[1].correctif, '');
    assert.equal(constats[2].correctif, 'autre@2.0.0');
    assert.equal(constats[3].version, '');
    assert.deepEqual(constatsNpmAudit({}, 'x'), []);
    const majeur = constatsNpmAudit({ vulnerabilities: { a: { name: 'a', fixAvailable: { name: 'expo', version: '52.0.0', isSemVerMajor: true }, via: [{ source: 2, severity: 'low', url: 'u/GHSA-b' }] } } }, 'm');
    assert.equal(majeur[0].correctif, 'expo@52.0.0 (majeure)');
  });

  it('npm audit en échec (registre injoignable) est une erreur, jamais un rapport vide', () => {
    assert.throws(() => constatsNpmAudit({ error: { code: 'ENOTFOUND', summary: 'registre injoignable' } }, 'ui'), /registre injoignable/);
    assert.throws(() => constatsNpmAudit({ error: { code: 'ENOTFOUND' } }, 'ui'), /ENOTFOUND/);
  });

  it('Dependency-Check : seuil CVSS 7, version 3 puis 4 puis 2', () => {
    const constats = constatsDependencyCheck(DEPENDENCY_CHECK);
    assert.deepEqual(constats.map((c) => [c.identifiant, c.severite, c.bloquant]), [
      ['CVE-10', 'CRITIQUE', true], ['CVE-11', 'ELEVEE', true], ['CVE-12', 'MOYENNE', false], ['CVE-13', 'FAIBLE', false], ['CVE-14', 'INFO', false],
    ]);
    assert.equal(constats[0].emplacement, '/m2/bcprov.jar');
    assert.equal(constats[2].emplacement, 'poi.jar');
    assert.deepEqual(constatsDependencyCheck({}), []);
  });

  it('ZAP : moyen et élevé bloquent, IGNORE les écarte, FAIL force le blocage', () => {
    const constats = constatsZap(ZAP, 'base', lireReglesZap(REGLES));
    assert.deepEqual(constats.map((c) => [c.identifiant, c.severite, c.bloquant, c.ignore]), [
      ['zap-10038', 'MOYENNE', true, false], ['zap-10096', 'INFO', false, false], ['zap-10020', 'MOYENNE', false, true],
      ['zap-90004', 'FAIBLE', true, false], ['zap-40012', 'ELEVEE', true, false], ['zap-10098', 'MOYENNE', false, false],
    ]);
    assert.match(constats[0].titre, /CSP absente \(3 occurrence/);
    assert.match(constats[1].titre, /Horodatage \(0 occurrence/);
    assert.match(constats[2].titre, /Cadre \(0 occurrence/);
    assert.equal(constats[2].emplacement, 'http://ui:8080');
    assert.deepEqual(constatsZap({}, 'x', new Map()), []);
    assert.equal(constatsZap({ site: [{ '@name': 's', alerts: [{ pluginid: 1, name: 'n', riskcode: '9' }] }] }, 'x', new Map())[0].severite, 'INFO');
  });
});

describe('registres versionnés', () => {
  it('lit les exceptions et refuse une ligne incomplète ou une date invalide', () => {
    const exceptions = lireExceptions(EXCEPTIONS);
    assert.equal(exceptions.length, 3);
    assert.equal(exceptions[0].registre, 'C-2026-003');
    assert.throws(() => lireExceptions('en-tête\nCVE-1\tx\t\tC-1\t2026-01-01\n'), ErreurDeRegistre);
    assert.throws(() => lireExceptions('en-tête\nCVE-1\tx\tj\tC-1\tdemain\n'), /date de revue/);
    assert.throws(() => lireExceptions('en-tête\nCVE-1\n'), ErreurDeRegistre);
    assert.deepEqual(lireExceptions('en-tête\r\n'), []);
  });

  it('lit les règles ZAP et refuse un IGNORE sans justification ou une action inconnue', () => {
    const regles = lireReglesZap(REGLES);
    assert.equal(regles.get('10020').action, 'IGNORE');
    assert.equal(regles.get('90004').nom, '(Isolement)');
    assert.equal(lireReglesZap('#\n1\tWARN\n').get('1').nom, '');
    assert.throws(() => lireReglesZap('10020\tIGNORE\tX\n'), /sans justification/);
    assert.throws(() => lireReglesZap('10020\tINFO\tX\n'), /abaissée \(INFO\) sans justification/);
    assert.throws(() => lireReglesZap('# Hors champ\n10020\tOUTOFSCOPE\t.*\n'), /inconnue/);
    assert.throws(() => lireReglesZap('# Justifiée\n\n10020\tIGNORE\tX\n'), /sans justification/);
    assert.throws(() => lireReglesZap('#\n10020\tIGNORE\tX\n'), /sans justification/);
    assert.throws(() => lireReglesZap('10020\tPEUTETRE\tX\r\n'), /inconnue/);
  });
});

describe('décision', () => {
  const constats = [
    ...constatsTrivy(TRIVY, 'telesoin-api'),
    ...constatsNpmAudit(NPM, 'telesoin-mobile'),
    ...constatsZap(ZAP, 'base', lireReglesZap(REGLES)),
  ];

  it("accepte par exception en vigueur, bloque à l'échéance passée, liste les exceptions sans objet", () => {
    const decision = decider(constats, lireExceptions(EXCEPTIONS), '2026-11-24');
    const parId = Object.fromEntries(decision.constats.map((c) => [`${c.identifiant}/${c.composant}`, c]));
    assert.equal(parId['CVE-1/tomcat'].statut, 'accepte');
    assert.equal(parId['GHSA-aaaa/node-forge'].statut, 'bloquant');
    assert.equal(parId['GHSA-aaaa/node-forge'].echue, true);
    assert.equal(parId['GHSA-cccc/autre'].echue, false);
    assert.equal(parId['CVE-2/musl'].statut, 'signale');
    assert.equal(parId['zap-10020/http://ui:8080'].statut, 'ignore');
    assert.deepEqual(decision.exceptionsInutilisees.map((e) => e.identifiant), ['CVE-99']);
    assert.equal(decision.reussite, false);
    assert.deepEqual(decision.bloquants.map((c) => c.identifiant), ['GHSA-aaaa', 'GHSA-cccc', 'zap-10038', 'zap-90004', 'zap-40012']);
  });

  it('une exception ne couvre que son composant', () => {
    const exceptions = lireExceptions('t\nCVE-1\tautre-paquet\tj\tC-1\t2099-01-01\n');
    const decision = decider(constatsTrivy(TRIVY, 'telesoin-api'), exceptions, '2026-11-24');
    assert.equal(decision.constats[0].statut, 'bloquant');
    const parComposant = decider(constatsTrivy(TRIVY, 'telesoin-api'), lireExceptions('t\nCVE-1\ttomcat\tj\tC-1\t2099-01-01\n'), '2026-11-24');
    assert.equal(parComposant.constats[0].statut, 'accepte');
    assert.equal(parComposant.reussite, true);
  });

  it("une analyse en échec fait échouer la porte même sans vulnérabilité", () => {
    const decision = decider([], [], '2026-11-24', [{ nom: 'zap', etat: 'echec', detail: 'API non démarrée' }, { nom: 'trivy', etat: 'ok' }]);
    assert.equal(decision.reussite, false);
    assert.equal(decision.etapesEnEchec.length, 1);
  });

  it('compte par outil et cible', () => {
    const decision = decider(constats, lireExceptions(EXCEPTIONS), '2026-11-24');
    const decompte = compter(decision.constats);
    assert.equal(decompte.get('trivy — telesoin-api').CRITIQUE, 1);
    assert.equal(decompte.get('trivy — telesoin-api').accepte, 1);
    assert.equal(decompte.get('npm-audit — telesoin-mobile').bloquant, 2);
  });
});

describe('rendus', () => {
  const decision = decider(constatsTrivy(TRIVY, 'telesoin-api'), lireExceptions(EXCEPTIONS), '2026-11-24', [{ nom: 'trivy', etat: 'ok', detail: 'a|b' }, { nom: 'zap', etat: 'omise' }]);

  it('rapport Markdown : décision, outils, décompte, bloquantes, acceptées, exceptions sans objet', () => {
    const texte = rendreMarkdown(decision, { outils: { Trivy: '0.58.1', 'Base Trivy': '2026-11-24' } });
    assert.match(texte, /Décision : RÉUSSITE/);
    assert.match(texte, /\| Trivy \| 0\.58\.1 \|/);
    assert.match(texte, /a\\\|b/);
    assert.match(texte, /\| trivy — telesoin-api \| 1 \| 1 \| 1 \| 0 \| 1 \| 0 \| 1 \|/);
    assert.match(texte, /C-2026-003, revue 2026-12-31/);
    assert.match(texte, /Exceptions sans objet/);
    assert.match(texte, /Signalées, non bloquantes/);
    const resume = rendreMarkdown(decider([], [], '2026-11-24'), {}, { detail: false });
    assert.doesNotMatch(resume, /Signalées|Exceptions sans objet/);
    assert.match(resume, /## Bloquantes\n\nAucun\./);
  });

  it("rapport Markdown d'échec : exception échue nommée", () => {
    const echec = decider(constatsTrivy(TRIVY, 'telesoin-api'), lireExceptions('t\nCVE-1\ttomcat\tj\tC-7\t2020-01-01\n'), '2026-11-24');
    assert.match(rendreMarkdown(echec), /Décision : ÉCHEC/);
    assert.match(rendreMarkdown(echec), /C-7, revue 2020-01-01 \(échue\)/);
  });

  it('SARIF 2.1.0 : un résultat par constat, niveau selon le statut', () => {
    const sarif = rendreSarif(decision);
    assert.equal(sarif.version, '2.1.0');
    assert.equal(sarif.runs[0].results.length, 4);
    assert.deepEqual(sarif.runs[0].results.map((r) => r.level), ['note', 'warning', 'warning', 'warning']);
    assert.match(sarif.runs[0].results[0].message.text, /correctif : 10\.1\.59/);
    assert.doesNotMatch(sarif.runs[0].results[1].message.text, /correctif/);
    assert.equal(sarif.runs[0].tool.driver.rules.length, 4);
    assert.equal(sarif.runs[0].tool.driver.rules[1].shortDescription.text, 'CVE-2');
    const vide = rendreSarif(decider([{ ...constatsTrivy(TRIVY, 'x')[0], emplacement: '' }], [], '2026-11-24'));
    assert.equal(vide.runs[0].results[0].locations[0].physicalLocation.artifactLocation.uri, 'x');
  });

  it('SARIF : une image est rattachée à son Dockerfile, les chemins et adresses web restent', () => {
    const image = 'telesoin-api:analyse (alpine 3.24.4)';
    assert.equal(emplacementSarif({ cible: 'image-api', emplacement: image }), 'telesoin/telesoin-api/Dockerfile');
    assert.equal(emplacementSarif({ cible: 'image-ui', emplacement: 'telesoin-ui:analyse' }), 'telesoin/telesoin-ui/Dockerfile');
    assert.equal(emplacementSarif({ cible: 'autre', emplacement: 'autre:etiquette' }), 'autre');
    // Code scanning refuse un emplacement « http » (le schéma doit être celui du dépôt) : le fichier de ce qui est balayé.
    assert.equal(emplacementSarif({ cible: 'api', emplacement: 'https://telesoin.test/api' }),
      'telesoin/performance/openapi/telesoin-openapi.json');
    assert.equal(emplacementSarif({ cible: 'base', emplacement: 'http://ui:8080' }), 'telesoin/telesoin-ui/nginx.conf');
    assert.equal(emplacementSarif({ cible: 'telesoin-api', emplacement: '/home/runner/.m2/x.jar' }), 'telesoin/telesoin-api/pom.xml');
    assert.equal(emplacementSarif({ cible: 'autre', emplacement: '/ailleurs/x.jar' }), 'telesoin/outils/securite/analyser.sh');
    assert.equal(emplacementSarif({ cible: 'autre', emplacement: 'http://ailleurs' }), 'telesoin/outils/securite/analyser.sh');
    assert.equal(emplacementSarif({ cible: 'depot', emplacement: 'telesoin-ui/package-lock.json' }), 'telesoin-ui/package-lock.json');
  });
});

describe('exécution', () => {
  const fichiers = {
    '/r/trivy-image-api.json': JSON.stringify(TRIVY),
    '/r/npm-audit-telesoin-mobile.json': JSON.stringify(NPM),
    '/r/dependency-check-report.json': JSON.stringify(DEPENDENCY_CHECK),
    '/r/zap-base.json': JSON.stringify(ZAP),
    '/r/notes.txt': 'ignoré',
    '/r/etapes.tsv': 'trivy\tok\tdépôt\nzap\tomise\n',
    '/r/outils.tsv': 'npm\t10.9.4\nRévision\n',
    '/r/trivy-version.json': JSON.stringify({ Version: '0.58.1', VulnerabilityDB: { UpdatedAt: '2026-11-24T01:05:31Z' }, JavaDB: { UpdatedAt: '2026-11-23T00:59:57Z' } }),
    '/r/zap-version.txt': '2.16.1\n',
    '/x/exceptions.tsv': EXCEPTIONS,
    '/x/zap.tsv': REGLES,
  };
  const lire = (chemin) => {
    if (!(chemin in fichiers)) throw new Error(`absent : ${chemin}`);
    return fichiers[chemin];
  };
  const lister = () => Object.keys(fichiers).filter((f) => f.startsWith('/r/')).map((f) => f.slice(3));

  it('lit chaque rapport selon son nom, ignore les autres fichiers', () => {
    const constats = lireRapports('/r', lireReglesZap(REGLES), { lire, lister });
    assert.deepEqual([...new Set(constats.map((c) => c.outil))].sort(), ['dependency-check', 'npm-audit', 'trivy', 'zap']);
    assert.equal(constats.filter((c) => c.outil === 'trivy').length, 4);
    assert.equal(constats.find((c) => c.outil === 'trivy').cible, 'image-api');
  });

  it('écrit rapport, SARIF, décision et résumé; renvoie la décision', () => {
    const ecrits = {};
    const decision = executer(['/r', '/x/exceptions.tsv', '/x/zap.tsv', '2026-11-24', '/docs/resume.md'], {
      lire, lister, existe: (chemin) => chemin in fichiers, ecrire: (chemin, contenu) => { ecrits[chemin] = contenu; },
    });
    assert.equal(decision.reussite, false);
    assert.deepEqual(Object.keys(ecrits).sort(), ['/docs/resume.md', '/r/decision.json', '/r/rapport.md', '/r/rapport.sarif']);
    assert.equal(JSON.parse(ecrits['/r/decision.json']).reussite, false);
    assert.match(ecrits['/r/rapport.md'], /\| Trivy \| 0\.58\.1 \|/);
    assert.match(ecrits['/r/rapport.md'], /Base Trivy \(vulnérabilités\), mise à jour \| 2026-11-24T01:05:31Z/);
    assert.match(ecrits['/r/rapport.md'], /Base Trivy \(Java\), mise à jour \| 2026-11-23/);
    assert.match(ecrits['/r/rapport.md'], /Dependency-Check : NVD API Last Modified \| 2026-11-24T20/);
    assert.match(ecrits['/r/rapport.md'], /\| OWASP ZAP \| 2\.16\.1 \|/);
    assert.match(ecrits['/r/rapport.md'], /\| zap \| omise \| {2}\|/);
    assert.match(ecrits['/r/rapport.md'], /\| Révision \| {2}\|/);
    assert.match(ecrits['/docs/resume.md'], /ne pas éditer à la main/);
    assert.doesNotMatch(ecrits['/r/rapport.md'], /ne pas éditer/);
  });

  it('contexte partiel : base Trivy sans date, Dependency-Check sans information de balayage', () => {
    const partiels = {
      '/p/trivy-version.json': JSON.stringify({ Version: '0.58.1' }),
      '/p/dependency-check-report.json': JSON.stringify({}),
    };
    const contexte = lireContexte('/p', { lire: (c) => partiels[c], existe: (c) => c in partiels });
    assert.equal(contexte.outils['Base Trivy (vulnérabilités), mise à jour'], 'inconnue');
    assert.equal(contexte.outils['Dependency-Check (moteur)'], 'inconnu');
    assert.equal(contexte.outils['Base Trivy (Java), mise à jour'], undefined);
    assert.deepEqual(contexte.etapes, []);
  });

  it('sans contexte ni résumé, et refuse des arguments incomplets', () => {
    const ecrits = {};
    executer(['/r', '/x/exceptions.tsv', '/x/zap.tsv', '2026-11-24'], { lire, lister, existe: () => false, ecrire: (c, t) => { ecrits[c] = t; } });
    assert.equal(Object.keys(ecrits).length, 3);
    assert.throws(() => executer(['/r', '/x/exceptions.tsv', '/x/zap.tsv', '24/11/2026']), /usage/);
    assert.throws(() => executer([]), /usage/);
  });
});
