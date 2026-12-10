/**
 * Essais du montage des vidéos OVH (ADR-0201) : node --test outils/videos-ovh/
 *
 * Les décisions éprouvées sont celles qui changent ce que voit la personne : quel cas est monté ou exclu (et
 * pourquoi), l'ordre des critères, la durée quand la voix dépasse l'essai, et le manifeste que lit la vitrine.
 */
import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  DECALAGE_DE_LA_VOIX,
  SILENCE_FINAL,
  comparerLesIdentifiants,
  critereDuCas,
  dureeDuMontage,
  etablirLeManifeste,
  manifesteDeLaVitrine,
  planDeLaVoix,
  verifierLaDureeDuFilm,
  DUREE_MINIMALE_DU_FILM,
  estSynchronise,
  formaterDuree,
  regrouperParCritere,
  texteAParler,
  trierLesCas,
} from './montage.mjs';

const cas = (id, statut = 'passed', video = `e2e/resultats/ovh/cas/${id}.webm`) =>
  ({ id, titre: `titre ${id}`, narration: `narration ${id}`, statut, video, dureeMs: 1000, fichierDEssai: 'e2e/ovh/x.spec.ts', erreur: null });

describe('critère d’un cas', () => {
  it('lit le critère numérique et le mobile', () => {
    assert.equal(critereDuCas('OVH-3.4-2'), '3.4');
    assert.equal(critereDuCas('OVH-12.1-10'), '12.1');
    assert.equal(critereDuCas('OVH-M-7'), 'M');
  });

  it('range un cas mobile sous le critère qu’il démontre (table de la section M)', () => {
    assert.equal(critereDuCas('OVH-M-1'), '6.4');
    assert.equal(critereDuCas('OVH-M-2'), '7.1');
    assert.equal(critereDuCas('OVH-M-3'), '4.5');
  });

  it('refuse un identifiant hors campagne', () => {
    assert.throws(() => critereDuCas('EF-1.1-1'), /inattendu : EF-1.1-1/);
  });
});

describe('ordre de la campagne', () => {
  it('suit l’ordre naturel, le mobile en dernier, l’inconnu après tout', () => {
    const ids = ['OVH-M-2', 'OVH-1.10-1', 'OVH-10.1-1', 'OVH-1.2-2', 'OVH-2.1-1', 'OVH-1.2-10', 'OVH-M-1', 'AUTRE'];
    assert.deepEqual([...ids].sort(comparerLesIdentifiants),
      ['OVH-1.2-2', 'OVH-1.2-10', 'OVH-1.10-1', 'OVH-2.1-1', 'OVH-10.1-1', 'OVH-M-1', 'OVH-M-2', 'AUTRE']);
  });
});

describe('tri des cas', () => {
  it('retient les cas réussis et filmés, exclut les autres en disant pourquoi', () => {
    const { retenus, exclus } = trierLesCas([cas('OVH-2.1-1'), cas('OVH-1.1-2', 'failed'), cas('OVH-1.1-1'), cas('OVH-1.1-3', 'passed', null)]);
    assert.deepEqual(retenus.map((un) => un.id), ['OVH-1.1-1', 'OVH-2.1-1']);
    assert.deepEqual(exclus, [
      { id: 'OVH-1.1-2', titre: 'titre OVH-1.1-2', raison: 'essai en échec (failed)' },
      { id: 'OVH-1.1-3', titre: 'titre OVH-1.1-3', raison: 'aucune vidéo enregistrée' },
    ]);
  });
});

describe('texte parlé', () => {
  it('lit la narration, sinon l’identifiant et le titre', () => {
    assert.equal(texteAParler({ id: 'OVH-1.1-1', titre: 't', narration: '  Bonjour.  ' }), 'Bonjour.');
    assert.equal(texteAParler({ id: 'OVH-1.1-1', titre: 'le titre', narration: '' }), 'OVH-1.1-1. le titre.');
    assert.equal(texteAParler({ id: 'OVH-1.1-1', titre: 'le titre' }), 'OVH-1.1-1. le titre.');
  });
});

describe('durée du montage', () => {
  it('garde la durée de l’essai quand la voix y tient', () => {
    assert.deepEqual(dureeDuMontage(20, 10), { total: 20, prolongation: 0 });
  });

  it('prolonge la dernière image quand la voix dépasse', () => {
    const attendu = DECALAGE_DE_LA_VOIX + 12 + SILENCE_FINAL;
    assert.deepEqual(dureeDuMontage(5, 12), { total: attendu, prolongation: Math.round((attendu - 5) * 10) / 10 });
  });

  it('traite une voix absente comme muette, et refuse une vidéo vide', () => {
    assert.deepEqual(dureeDuMontage(4, -1), { total: 4, prolongation: 0 });
    assert.throws(() => dureeDuMontage(0, 3), /vide/);
    assert.throws(() => dureeDuMontage(Number.NaN, 3), /vide/);
  });
});

describe('durée lisible', () => {
  it('écrit les heures seulement quand il y en a', () => {
    assert.equal(formaterDuree(65), '1 min 05 s');
    assert.equal(formaterDuree(3725.4), '1 h 02 min 05 s');
    assert.equal(formaterDuree(0), '0 min 00 s');
  });
});

describe('critères et manifeste', () => {
  const montes = [
    { ...cas('OVH-1.2-1'), duree: 10 },
    { ...cas('OVH-1.1-1'), duree: 12.5 },
    { ...cas('OVH-1.1-2'), duree: 7.25 },
  ];

  it('regroupe par critère, dans l’ordre, avec la durée cumulée', () => {
    assert.deepEqual(regrouperParCritere(montes), [
      { critere: '1.1', cas: ['OVH-1.1-1', 'OVH-1.1-2'], duree: 19.8 },
      { critere: '1.2', cas: ['OVH-1.2-1'], duree: 10 },
    ]);
  });

  it('décrit chaque cas, les critères, le film et les exclus, sous l’adresse de base', () => {
    const manifeste = etablirLeManifeste({
      montes, exclus: [{ id: 'OVH-2.1-1', titre: 't', raison: 'r' }], base: 'https://x/', genereLe: '2026-12-08',
    });
    assert.equal(manifeste.duree, 29.8);
    assert.equal(manifeste.dureeLisible, '0 min 30 s');
    assert.deepEqual(manifeste.film, { video: 'https://x/film/film-complet.mp4', vignette: 'https://x/film/film-complet.jpg' });
    assert.equal(manifeste.criteres[0].video, 'https://x/criteres/1.1.mp4');
    assert.deepEqual(manifeste.cas.map((un) => un.id), ['OVH-1.2-1', 'OVH-1.1-1', 'OVH-1.1-2']);
    assert.equal(manifeste.cas[0].description, 'narration OVH-1.2-1');
    assert.equal(manifeste.cas[0].vignette, 'https://x/cas/OVH-1.2-1.jpg');
    assert.equal(manifeste.cas[0].critere, '1.2');
    assert.equal(manifeste.exclus.length, 1);
    assert.equal(manifeste.genereLe, '2026-12-08');
  });

  it('n’annonce aucun film quand rien n’est monté', () => {
    const manifeste = etablirLeManifeste({ montes: [], exclus: [], genereLe: 'x' });
    assert.equal(manifeste.film, null);
    assert.equal(manifeste.duree, 0);
  });
});

describe('manifeste de la vitrine', () => {
  const criteres = [
    { id: '1.1', titre: 'Français', statut: 'implementee', section: 1, titreDeLaSection: 'Généralité' },
    { id: '6.4', titre: 'Horaire transmis', statut: 'partielle', section: 6, titreDeLaSection: 'Mobilité' },
    { id: '5.4', titre: 'ADT', statut: 'partielle', section: 5, titreDeLaSection: 'Planification' },
  ];
  const montage = etablirLeManifeste({
    montes: [{ ...cas('OVH-1.1-1'), duree: 12 }, { ...cas('OVH-6.4-1'), duree: 8 }, { ...cas('OVH-M-1'), duree: 20 }],
    exclus: [{ id: 'OVH-6.4-2', titre: 'sans carte', raison: 'essai en échec (skipped)' }],
    genereLe: '2026-12-10',
  });
  const vitrine = manifesteDeLaVitrine(montage, criteres, 'https://cdn/');

  it('prend la forme « version 1 » que lit la vitrine, avec le film et sa durée', () => {
    assert.equal(vitrine.version, 1);
    assert.equal(vitrine.base, 'https://cdn/');
    assert.deepEqual(vitrine.film, { mp4: 'film/film-complet.mp4', poster: 'film/film-complet.jpg', duree: 40 });
    assert.deepEqual(vitrine.totaux, {
      criteres: 3, cas: 4, applicables: 4, reussis: 3, echoues: 0, nonFilmes: 1, nonApplicables: 0, dureeDuFilm: 40,
    });
  });

  it('écrit la narration de chaque cas à côté de sa vidéo, MP4 seul', () => {
    const [premier] = vitrine.criteres[0].cas;
    assert.deepEqual(premier, {
      id: 'OVH-1.1-1', titre: 'titre OVH-1.1-1', resultat: 'reussi', description: 'narration OVH-1.1-1',
      video: { mp4: 'cas/OVH-1.1-1.mp4', poster: 'cas/OVH-1.1-1.jpg', duree: 12 },
    });
    assert.deepEqual(vitrine.criteres[0].video, { mp4: 'criteres/1.1.mp4', poster: 'cas/OVH-1.1-1.jpg', duree: 12 });
  });

  it('montre le cas mobile sous son critère, et le cas exclu comme non filmé avec sa raison', () => {
    const horaire = vitrine.criteres[1];
    assert.deepEqual(horaire.cas.map((un) => [un.id, un.resultat]),
      [['OVH-6.4-1', 'reussi'], ['OVH-6.4-2', 'non-filme'], ['OVH-M-1', 'reussi']]);
    assert.equal(horaire.cas[1].motif, 'essai en échec (skipped)');
    assert.equal(horaire.video.duree, 28);
    assert.equal(horaire.titreDeLaSection, 'Mobilité');
  });

  it('garde un critère sans cas filmé, sans vidéo', () => {
    assert.deepEqual(vitrine.criteres[2].cas, []);
    assert.equal(vitrine.criteres[2].video, null);
  });

  it('n’annonce aucun film quand rien n’est monté', () => {
    const vide = manifesteDeLaVitrine(etablirLeManifeste({ montes: [], exclus: [], genereLe: 'x' }), criteres);
    assert.equal(vide.film, null);
    assert.equal(vide.base, '');
  });
});

describe('narration synchronisée', () => {
  const etapes = [{ cle: 'a', texte: 'un', debutMs: 1200.4, dureeMs: 2000 }, { cle: 'b', texte: 'deux', debutMs: 6000, dureeMs: 1500 }];

  it('pose chaque phrase à son moment, sans prolonger une vidéo plus longue que la voix', () => {
    assert.deepEqual(planDeLaVoix(etapes, 12), { total: 12, prolongation: 0, retardsMs: [1200, 6000] });
  });

  it('prolonge la dernière image quand la dernière phrase finit après la vidéo', () => {
    assert.deepEqual(planDeLaVoix(etapes, 7), { total: arrondi(7.5 + SILENCE_FINAL), prolongation: arrondi(0.5 + SILENCE_FINAL), retardsMs: [1200, 6000] });
  });

  it('ne pose jamais une phrase avant la première image', () => {
    assert.deepEqual(planDeLaVoix([{ debutMs: -40, dureeMs: 1000 }], 5).retardsMs, [0]);
  });

  it('refuse une vidéo vide ou une narration sans phrase', () => {
    assert.throws(() => planDeLaVoix(etapes, 0), /vide/);
    assert.throws(() => planDeLaVoix([], 5), /Aucune phrase/);
  });

  it('reconnaît un cas synchronisé à ses phrases', () => {
    assert.equal(estSynchronise({ etapes }), true);
    assert.equal(estSynchronise({ etapes: [] }), false);
    assert.equal(estSynchronise({ narration: 'x' }), false);
  });
});

function arrondi(valeur) {
  return Math.round(valeur * 10) / 10;
}

describe('durée minimale du film', () => {
  it('est de 50 minutes', () => {
    assert.equal(DUREE_MINIMALE_DU_FILM, 3000);
  });

  it('refuse un film plus court, en disant les deux durées', () => {
    assert.throws(() => verifierLaDureeDuFilm(2053.3), /Film de 34 min 13 s : la présentation dure au moins 50 min 00 s/);
  });

  it('accepte un film qui atteint le plancher', () => {
    assert.doesNotThrow(() => verifierLaDureeDuFilm(3000));
  });
});
