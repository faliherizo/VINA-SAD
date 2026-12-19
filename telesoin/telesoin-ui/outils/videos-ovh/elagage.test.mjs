/**
 * Essais de l'élagage des vidéos de la vitrine (US-628) : node --test outils/videos-ovh/elagage.test.mjs
 *
 * Ce qui est éprouvé, c'est ce que la personne voit et entend : une page vide **et** muette disparaît; une page vide
 * pendant laquelle la narration parle, ou une page muette où quelque chose se passe, reste; la voix et l'image sont
 * coupées aux mêmes instants.
 */
import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  chapitresDuCritere,
  dureeRetiree,
  filtreDeConservation,
  imagesVides,
  lireLesSilences,
  plagesAElaguer,
  plagesConservees,
  recompterLesTotaux,
} from './elagage.mjs';

const uniforme = (gris, taille = 16) => new Uint8Array(taille).fill(gris);
const contrastee = (taille = 16) => Uint8Array.from({ length: taille }, (_, rang) => (rang % 2 === 0 ? 255 : 0));

describe('images vides', () => {
  it('une page blanche et uniforme est vide', () => {
    assert.deepEqual(imagesVides([uniforme(250)]), [true]);
  });

  it('une page claire mais contrastée (du texte) ne l’est pas', () => {
    const texte = Uint8Array.from({ length: 16 }, (_, rang) => (rang === 0 ? 200 : 255));
    assert.deepEqual(imagesVides([texte]), [false]);
  });

  it('une page grise ou sombre n’est pas blanche', () => {
    assert.deepEqual(imagesVides([uniforme(245), uniforme(30)]), [false, false]);
  });

  it('la page d’accueil de référence est vide, à un léger écart près', () => {
    const reference = contrastee();
    const bruitee = reference.map((gris) => (gris === 255 ? 250 : 5));
    assert.deepEqual(imagesVides([reference, bruitee], reference), [true, true]);
  });

  it('un écran de l’application, différent de la référence, ne l’est pas', () => {
    assert.deepEqual(imagesVides([uniforme(128)], contrastee()), [false]);
  });

  it('une référence d’une autre taille ne fait rien reconnaître', () => {
    assert.deepEqual(imagesVides([contrastee()], contrastee(8)), [false]);
  });
});

describe('silences de ffmpeg', () => {
  it('lit chaque silence et ferme le dernier à la fin de la vidéo', () => {
    const journal = [
      '[silencedetect @ 0x1] silence_start: -0.01',
      '[silencedetect @ 0x1] silence_end: 4.5 | silence_duration: 4.51',
      '[silencedetect @ 0x1] silence_start: 20.2',
    ].join('\n');
    assert.deepEqual(lireLesSilences(journal, 30), [{ debut: 0, fin: 4.5 }, { debut: 20.2, fin: 30 }]);
  });

  it('aucun silence, aucune plage', () => {
    assert.deepEqual(lireLesSilences('rien', 10), []);
  });
});

describe('plages à élaguer', () => {
  // Dix images par seconde : les images 10 à 49 (1 s à 5 s) sont vides.
  const vides = Array.from({ length: 80 }, (_, rang) => rang >= 10 && rang < 50);

  it('retire une page vide et muette, moins une marge de chaque côté', () => {
    const coupes = plagesAElaguer({ vides, cadence: 10, silences: [{ debut: 0, fin: 8 }] });
    assert.deepEqual(coupes, [{ debut: 1.3, fin: 4.7 }]);
  });

  it('garde la partie vide pendant laquelle la narration parle', () => {
    const coupes = plagesAElaguer({ vides, cadence: 10, silences: [{ debut: 3, fin: 8 }] });
    assert.deepEqual(coupes, [{ debut: 3.3, fin: 4.7 }]);
  });

  it('garde une page vide si elle n’est pas muette', () => {
    assert.deepEqual(plagesAElaguer({ vides, cadence: 10, silences: [] }), []);
  });

  it('garde un silence où quelque chose se passe à l’écran', () => {
    const remplies = Array.from({ length: 80 }, () => false);
    assert.deepEqual(plagesAElaguer({ vides: remplies, cadence: 10, silences: [{ debut: 0, fin: 8 }] }), []);
  });

  it('laisse un passage vide trop court (une transition)', () => {
    const breves = Array.from({ length: 80 }, (_, rang) => rang >= 10 && rang < 20);
    assert.deepEqual(plagesAElaguer({ vides: breves, cadence: 10, silences: [{ debut: 0, fin: 8 }] }), []);
  });

  it('ne coupe rien quand les marges dévorent la plage', () => {
    const coupes = plagesAElaguer({ vides, cadence: 10, silences: [{ debut: 0, fin: 8 }], marge: 2 });
    assert.deepEqual(coupes, []);
  });

  it('trouve plusieurs plages, dans l’ordre, et s’arrête au bout des images', () => {
    const deux = Array.from({ length: 60 }, (_, rang) => (rang >= 5 && rang < 25) || rang >= 35);
    const coupes = plagesAElaguer({
      vides: deux, cadence: 10, silences: [{ debut: 3, fin: 99 }, { debut: 0, fin: 2.6 }], marge: 0,
    });
    assert.deepEqual(coupes, [{ debut: 0.5, fin: 2.5 }, { debut: 3.5, fin: 6 }]);
  });
});

describe('plages conservées et durée retirée', () => {
  it('garde le complément des coupes', () => {
    const gardees = plagesConservees([{ debut: 6, fin: 8 }, { debut: 1, fin: 3 }], 10);
    assert.deepEqual(gardees, [{ debut: 0, fin: 1 }, { debut: 3, fin: 6 }, { debut: 8, fin: 10 }]);
  });

  it('une coupe au tout début ou à la toute fin ne laisse pas de plage vide', () => {
    assert.deepEqual(plagesConservees([{ debut: 0, fin: 2 }, { debut: 8, fin: 10 }], 10), [{ debut: 2, fin: 8 }]);
  });

  it('des coupes qui se chevauchent ne font pas reculer', () => {
    assert.deepEqual(plagesConservees([{ debut: 1, fin: 5 }, { debut: 2, fin: 3 }], 6), [{ debut: 0, fin: 1 }, { debut: 5, fin: 6 }]);
  });

  it('additionne la durée retirée', () => {
    assert.equal(dureeRetiree([{ debut: 1, fin: 3.25 }, { debut: 6, fin: 8 }]), 4.25);
    assert.equal(dureeRetiree([]), 0);
  });
});

describe('filtre ffmpeg', () => {
  it('coupe le son et l’image aux mêmes instants', () => {
    const filtre = filtreDeConservation([{ debut: 0, fin: 1 }, { debut: 3, fin: 10 }]);
    const condition = 'between(t,0,1)+between(t,3,10)';
    assert.equal(filtre,
      `[0:v]select='${condition}',setpts=N/FRAME_RATE/TB[v];[0:a]aselect='${condition}',asetpts=N/SR/TB[a]`);
  });

  it('refuse de produire une vidéo vide', () => {
    assert.throws(() => filtreDeConservation([]), /vide/);
  });
});

describe('chapitres du film pour un critère', () => {
  const film = {
    duree: 100,
    actes: [
      { titre: 'B', debut: 50, chapitres: [{ id: 'C3', titre: 't3', description: 'd3', criteres: ['5.4'], debut: 80 }] },
      { titre: 'A', debut: 0, chapitres: [
        { id: 'C1', titre: 't1', description: 'd1', criteres: ['5.4', '5.5'], debut: 10 },
        { id: 'C2', titre: 't2', description: 'd2', criteres: ['1.1'], debut: 30 },
        { id: 'C0', titre: 't0', description: 'd0', debut: 0 },
      ] },
    ],
  };

  it('chaque chapitre qui cite le critère, jusqu’au chapitre suivant ou la fin du film', () => {
    assert.deepEqual(chapitresDuCritere(film, '5.4'), [
      { id: 'C1', titre: 't1', description: 'd1', debut: 10, fin: 30 },
      { id: 'C3', titre: 't3', description: 'd3', debut: 80, fin: 100 },
    ]);
  });

  it('restreint à un acte du film', () => {
    assert.deepEqual(chapitresDuCritere(film, '5.4', 'B'), [{ id: 'C3', titre: 't3', description: 'd3', debut: 80, fin: 100 }]);
  });

  it('un critère absent du film n’a aucun chapitre', () => {
    assert.deepEqual(chapitresDuCritere(film, '9.9'), []);
  });
});

describe('totaux recomptés', () => {
  it('compte les cas selon leur résultat et garde les autres champs', () => {
    const criteres = [
      { cas: [{ resultat: 'reussi' }, { resultat: 'non-filme' }] },
      { cas: [{ resultat: 'echoue' }, { resultat: 'non-applicable' }, { resultat: 'reussi' }] },
      { cas: [] },
    ];
    assert.deepEqual(recompterLesTotaux(criteres, { dureeDuFilm: 42, cas: 0 }), {
      dureeDuFilm: 42, criteres: 3, cas: 5, applicables: 4, reussis: 2, echoues: 1, nonFilmes: 1, nonApplicables: 1,
    });
  });
});
