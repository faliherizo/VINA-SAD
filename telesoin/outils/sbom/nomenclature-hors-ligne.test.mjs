// Essais du générateur de nomenclature hors ligne : node --test outils/sbom/
import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { describe, it } from 'node:test';
import {
  ErreurDeNomenclature, cheminDansLeDepot, composantsMaven, composantsNpm, dependancesMaven,
  empreinteDepuisIntegrite, executer, nomenclature, purlMaven, purlNpm,
} from './nomenclature-hors-ligne.mjs';

const VERROU = {
  lockfileVersion: 3,
  packages: {
    '': { name: 'telesoin-ui', version: '0.1.0' },
    'node_modules/@angular/core': {
      version: '21.0.0', license: 'MIT', integrity: 'sha512-AAEC', resolved: 'https://registry.npmjs.org/@angular/core/-/core-21.0.0.tgz',
    },
    'node_modules/rxjs': { version: '7.8.2', license: 'Apache-2.0' },
    'node_modules/a/node_modules/rxjs': { version: '7.8.2' },
    'node_modules/fsevents': { version: '2.3.3', optional: true },
    'node_modules/karma': { version: '6.4.4', dev: true },
    'node_modules/lien-local': { link: true, resolved: '../ailleurs' },
  },
};

const LISTE_MAVEN = `
The following files have been resolved:
   org.springframework:spring-core:jar:6.2.1:compile -- module spring.core
   org.postgresql:postgresql:jar:42.7.4:runtime
   io.netty:netty-transport-native-epoll:jar:linux-x86_64:4.1.115.Final:runtime
   org.junit.jupiter:junit-jupiter:jar:5.12.2:test
   jakarta.servlet:jakarta.servlet-api:jar:6.0.0:provided
   ca.vinaitsolution.telesoin:telesoin-domain:jar:0.1.0-SNAPSHOT:compile
   org.springframework:spring-core:jar:6.2.1:compile
`;

describe('identifiants de paquet (purl)', () => {
  it('encode la portée npm et ne touche pas un nom simple', () => {
    assert.equal(purlNpm('@angular/core', '21.0.0'), 'pkg:npm/%40angular/core@21.0.0');
    assert.equal(purlNpm('rxjs', '7.8.2'), 'pkg:npm/rxjs@7.8.2');
  });

  it('porte le type et, s\'il existe, le classifiant Maven', () => {
    assert.equal(purlMaven({ groupe: 'g', artefact: 'a', version: '1', type: 'jar' }), 'pkg:maven/g/a@1?type=jar');
    assert.equal(
      purlMaven({ groupe: 'g', artefact: 'a', version: '1', type: 'jar', classifiant: 'linux' }),
      'pkg:maven/g/a@1?classifier=linux&type=jar',
    );
  });
});

describe('empreinte depuis l\'intégrité npm', () => {
  it('convertit base64 en hexadécimal sous le nom CycloneDX', () => {
    assert.deepEqual(empreinteDepuisIntegrite('sha512-AAEC'), [{ alg: 'SHA-512', content: '000102' }]);
    assert.deepEqual(empreinteDepuisIntegrite('sha1-AAEC sha512-AAEC'), [{ alg: 'SHA-1', content: '000102' }]);
  });

  it('ne rend rien pour une intégrité absente ou d\'algorithme inconnu', () => {
    assert.deepEqual(empreinteDepuisIntegrite(undefined), []);
    assert.deepEqual(empreinteDepuisIntegrite('md5-AAEC'), []);
    assert.deepEqual(empreinteDepuisIntegrite('sha512'), []);
  });
});

describe('composants npm', () => {
  const composants = composantsNpm(VERROU);

  it('retient les paquets livrés, une fois chacun, triés, sans racine, lien ni outil de développement', () => {
    assert.deepEqual(composants.map((c) => c.purl), [
      'pkg:npm/%40angular/core@21.0.0', 'pkg:npm/fsevents@2.3.3', 'pkg:npm/rxjs@7.8.2',
    ]);
  });

  it('sépare la portée du nom et garde licence, empreinte et provenance', () => {
    const [angular] = composants;
    assert.equal(angular.group, '@angular');
    assert.equal(angular.name, 'core');
    assert.deepEqual(angular.licenses, [{ expression: 'MIT' }]);
    assert.equal(angular.hashes[0].alg, 'SHA-512');
    assert.equal(angular.externalReferences[0].type, 'distribution');
  });

  it('déclare facultatif un paquet optionnel, requis les autres, sans champs vides', () => {
    const fsevents = composants.find((c) => c.name === 'fsevents');
    assert.equal(fsevents.scope, 'optional');
    assert.equal(fsevents.group, undefined);
    assert.equal(fsevents.hashes, undefined);
    assert.equal(fsevents.licenses, undefined);
    assert.equal(fsevents.externalReferences, undefined);
    assert.equal(composants.find((c) => c.name === 'rxjs').scope, 'required');
  });

  it('inclut les outils de développement sur demande', () => {
    assert.ok(composantsNpm(VERROU, { avecDeveloppement: true }).some((c) => c.name === 'karma'));
  });

  it('refuse un verrou ancien ou sans paquets', () => {
    assert.throws(() => composantsNpm({ lockfileVersion: 1, packages: {} }), ErreurDeNomenclature);
    assert.throws(() => composantsNpm({ lockfileVersion: 3 }), ErreurDeNomenclature);
  });
});

describe('dépendances Maven', () => {
  const dependances = dependancesMaven(LISTE_MAVEN, { groupesExclus: ['ca.vinaitsolution.telesoin'] });

  it('ne garde que les portées livrées, sans doublon ni module du produit', () => {
    assert.deepEqual(dependances.map((d) => d.artefact), ['spring-core', 'postgresql', 'netty-transport-native-epoll']);
  });

  it('lit le classifiant quand la ligne en porte un', () => {
    assert.equal(dependances[2].classifiant, 'linux-x86_64');
    assert.equal(dependances[2].version, '4.1.115.Final');
    assert.equal(dependances[0].classifiant, undefined);
  });

  it('garde les modules du produit quand aucun groupe n\'est exclu', () => {
    assert.ok(dependancesMaven(LISTE_MAVEN).some((d) => d.artefact === 'telesoin-domain'));
  });

  it('situe l\'artefact dans le dépôt local', () => {
    assert.equal(
      cheminDansLeDepot('/m2', dependances[2]),
      '/m2/io/netty/netty-transport-native-epoll/4.1.115.Final/netty-transport-native-epoll-4.1.115.Final-linux-x86_64.jar',
    );
    assert.equal(cheminDansLeDepot('/m2', dependances[1]), '/m2/org/postgresql/postgresql/42.7.4/postgresql-42.7.4.jar');
  });

  it('calcule le SHA-256 de l\'artefact lu et s\'en passe quand il manque', () => {
    const octets = Buffer.from('jar');
    const composants = composantsMaven(dependances, (d) => (d.artefact === 'postgresql' ? octets : null));
    const postgresql = composants.find((c) => c.name === 'postgresql');
    assert.deepEqual(postgresql.hashes, [{ alg: 'SHA-256', content: createHash('sha256').update(octets).digest('hex') }]);
    assert.equal(postgresql.group, 'org.postgresql');
    assert.equal(composants.find((c) => c.name === 'spring-core').hashes, undefined);
    assert.equal(composantsMaven(dependances).every((c) => c.hashes === undefined), true);
  });
});

describe('document CycloneDX', () => {
  it('porte format, version de schéma, numéro de série, outil et application décrite', () => {
    const document = nomenclature({
      nom: 'telesoin-ui', version: '0.1.0', composants: [], horodatage: '2026-11-20T00:00:00.000Z', numeroDeSerie: 'u-1',
    });
    assert.equal(document.bomFormat, 'CycloneDX');
    assert.equal(document.specVersion, '1.6');
    assert.equal(document.serialNumber, 'urn:uuid:u-1');
    assert.equal(document.metadata.timestamp, '2026-11-20T00:00:00.000Z');
    assert.equal(document.metadata.tools.components[0].name, 'nomenclature-hors-ligne');
    assert.deepEqual(document.metadata.component, {
      type: 'application', 'bom-ref': 'telesoin-ui@0.1.0', name: 'telesoin-ui', version: '0.1.0',
    });
  });
});

describe('ligne de commande', () => {
  function executerEnMemoire(argv, environnement, entrees) {
    const ecrits = {};
    const nombre = executer(argv, {
      environnement,
      lire: (chemin) => entrees[chemin],
      ecrire: (chemin, contenu) => { ecrits[chemin] = JSON.parse(contenu); },
    });
    return { nombre, ecrits };
  }

  it('écrit la nomenclature npm datée par SOURCE_DATE_EPOCH', () => {
    const { nombre, ecrits } = executerEnMemoire(
      ['npm', 'verrou.json', 'telesoin-ui', '0.1.0', 'ui.cdx.json'],
      { SOURCE_DATE_EPOCH: '1763596800' },
      { 'verrou.json': JSON.stringify(VERROU) },
    );
    assert.equal(nombre, 3);
    assert.equal(ecrits['ui.cdx.json'].metadata.timestamp, '2025-11-20T00:00:00.000Z');
    assert.match(ecrits['ui.cdx.json'].serialNumber, /^urn:uuid:[0-9a-f-]{36}$/);
  });

  it('écrit la nomenclature Maven sans les modules du produit, datée de maintenant sans époque fixée', () => {
    const avant = Date.now();
    const { nombre, ecrits } = executerEnMemoire(
      ['maven', 'liste.txt', 'telesoin-api', '0.1.0', 'api.cdx.json', '/depot-absent'],
      {},
      { 'liste.txt': LISTE_MAVEN },
    );
    assert.equal(nombre, 3);
    assert.ok(Date.parse(ecrits['api.cdx.json'].metadata.timestamp) >= avant - 1000);
  });

  it('prend le dépôt Maven de l\'utilisateur par défaut', () => {
    const { nombre } = executerEnMemoire(['maven', 'liste.txt', 'a', '1', 's.json'], { SOURCE_DATE_EPOCH: 'x' }, { 'liste.txt': '' });
    assert.equal(nombre, 0);
  });

  it('refuse un écosystème inconnu ou un argument manquant', () => {
    assert.throws(() => executer(['pip', 'a', 'b', 'c', 'd']), ErreurDeNomenclature);
    assert.throws(() => executer(['npm', 'a', 'b', 'c']), ErreurDeNomenclature);
  });
});
