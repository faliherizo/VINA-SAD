/**
 * Essais du catalogue des vidéos (ADR-0147, US-546) : node --test outils/videos-des-exigences/
 *
 * Les décisions éprouvées ici sont celles que la vitrine affiche : quel cas a une vidéo, lequel est exclu pour
 * échec, lequel est non applicable et pourquoi — et que les trois formes de données de la campagne mènent au même
 * catalogue.
 */
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { describe, it } from 'node:test';

import {
  casFilmes,
  comparerLesIdentifiants,
  compterLesCas,
  etablirLeCatalogue,
  lireLesCriteres,
  lireLesSections,
  resultatDuCas,
} from './catalogue.mjs';

const donnees = {
  unAQuatre: {
    criteres: [{
      id: '1.1', titre: 'Français', statut: 'implementee',
      cas: [
        { id: 'EF-1.1-1', titre: 'servi en français', compte: 'intervenant' },
        { id: 'EF-1.1-4', titre: 'export PDF', nonApplicable: 'non livré' },
      ],
    }],
  },
  cinqASix: {
    criteres: [{ id: '5.1', titre: 'Agenda', statut: 'partielle' }],
    cas: [
      { id: 'EF-5.1-2', critere: '5.1', titre: 'refus', applicable: true, compte: 'pilote' },
      { id: 'EF-5.1-1', critere: '5.1', titre: 'agenda', applicable: true },
      { id: 'EF-5.1-3', critere: '5.1', titre: 'source réelle', applicable: false, motifNonApplicable: 'QR-24' },
    ],
  },
  septADouze: {
    criteres: [{ id: '7.10', titre: 'Dix', statut: 'implementee' }, { id: '7.2', titre: 'Deux', statut: 'implementee' }],
    cas: [
      { id: 'EF-7.2-1', critere: '7.2', titre: 'deux' },
      { id: 'EF-7.10-1', critere: '7.10', titre: 'dix', nonApplicable: { motif: 'antivirus', resteDansLaMatrice: 'x' } },
    ],
  },
};

const resultats = [
  { id: 'EF-1.1-1', statut: 'passed', video: 'e2e/resultats/videos-des-exigences/cas/EF-1.1-1.webm', dureeMs: 4000 },
  { id: 'EF-5.1-1', statut: 'failed', video: 'e2e/resultats/videos-des-exigences/cas/EF-5.1-1.webm', dureeMs: 9000 },
  { id: 'EF-7.2-1', statut: 'passed', video: null, dureeMs: 1000 },
];

describe('catalogue des vidéos des exigences', () => {
  it('ramène les trois formes de données à une seule, rangée numériquement', () => {
    const criteres = lireLesCriteres(donnees);
    assert.deepEqual(criteres.map((critere) => critere.id), ['1.1', '5.1', '7.2', '7.10']);
    assert.equal(criteres[0].cas[1].nonApplicable, 'non livré');
    assert.equal(criteres[1].cas.find((cas) => cas.id === 'EF-5.1-3').nonApplicable, 'QR-24');
    assert.equal(criteres[1].cas.find((cas) => cas.id === 'EF-5.1-1').compte, null);
    assert.equal(criteres[3].cas[0].nonApplicable, 'antivirus');
  });

  it('décide du résultat montré : réussi, en échec, non filmé, non applicable', () => {
    const applicable = { nonApplicable: null };
    assert.equal(resultatDuCas({ nonApplicable: 'motif' }, { statut: 'passed', video: 'v' }), 'non-applicable');
    assert.equal(resultatDuCas(applicable, undefined), 'non-filme');
    assert.equal(resultatDuCas(applicable, { statut: 'failed', video: 'v' }), 'echoue');
    assert.equal(resultatDuCas(applicable, { statut: 'timedOut', video: 'v' }), 'echoue');
    assert.equal(resultatDuCas(applicable, { statut: 'passed', video: null }), 'non-filme');
    assert.equal(resultatDuCas(applicable, { statut: 'passed', video: 'v' }), 'reussi');
  });

  it('établit le catalogue par section, exclut les échecs et compte chaque résultat', () => {
    const sections = new Map([[1, 'Généralité'], [5, 'Planification']]);
    const catalogue = etablirLeCatalogue(lireLesCriteres(donnees), sections, resultats);
    assert.equal(catalogue[0].titreDeLaSection, 'Généralité');
    assert.equal(catalogue[2].titreDeLaSection, '');
    assert.deepEqual(catalogue[1].cas.map((cas) => cas.id), ['EF-5.1-1', 'EF-5.1-2', 'EF-5.1-3']);
    assert.deepEqual(casFilmes(catalogue).map((cas) => cas.id), ['EF-1.1-1']);
    assert.deepEqual(compterLesCas(catalogue), {
      criteres: 4, cas: 7, applicables: 4, reussis: 1, echoues: 1, nonFilmes: 2, nonApplicables: 3,
    });
  });

  it('lit les titres des sections 1 à 12 de la matrice, sans les sections technologiques', () => {
    const sections = lireLesSections('### 1. Généralité\n### 1. Doublon\n### 12. Interopérabilité\n### 13. Gouvernance\n');
    assert.deepEqual([...sections.entries()], [[1, 'Généralité'], [12, 'Interopérabilité']]);
  });

  it('lit les douze sections de la vraie matrice', () => {
    const matrice = readFileSync(join(process.cwd(), '../../docs/XX977349-261102/analyse/01_analyse/10_exigences_du_devis.md'), 'utf8');
    assert.equal(lireLesSections(matrice).size, 12);
  });

  it('range « 7.10 » après « 7.2 »', () => {
    assert.ok(comparerLesIdentifiants('7.10', '7.2') > 0);
  });
});
