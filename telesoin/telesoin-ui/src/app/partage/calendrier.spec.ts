import {
  BORNES_PAR_DEFAUT,
  HAUTEUR_MINIMALE,
  PIXELS_PAR_HEURE,
  bornesDe,
  couvreLaJournee,
  enMinutes,
  hauteurDe,
  placer,
  reperesDHeure,
} from './calendrier';

const plage = (cle: string, debut: string, fin: string) => ({ cle, debut, fin });

/** Placement des plages du calendrier à la semaine (ADR-0199). */
describe('Calendrier : placement des plages', () => {
  it('lit les heures en minutes; une heure illisible vaut minuit, « 24:00 » la fin du jour', () => {
    expect(enMinutes('08:30')).toBe(510);
    expect(enMinutes('24:00')).toBe(1440);
    expect(enMinutes('n/d')).toBe(0);
  });

  it('reconnaît une plage de toute la journée, et seulement elle', () => {
    expect(couvreLaJournee(plage('a', '00:00', '24:00'))).toBeTrue();
    expect(couvreLaJournee(plage('a', '00:00', '23:59'))).toBeTrue();
    expect(couvreLaJournee(plage('a', '00:00', '12:00'))).toBeFalse();
  });

  it('borne la grille aux heures entières des plages, jamais en deçà de la journée par défaut', () => {
    expect(bornesDe([])).toEqual(BORNES_PAR_DEFAUT);
    expect(bornesDe([plage('a', '06:45', '09:00'), plage('b', '17:00', '19:10')])).toEqual({ debut: 360, fin: 1200 });
    expect(bornesDe([plage('a', '00:00', '24:00')])).withContext('la journée entière ne s’étire pas').toEqual(BORNES_PAR_DEFAUT);
    expect(bornesDe([plage('a', '22:00', '02:00')]).fin).withContext('qui passe minuit s’arrête à minuit').toBe(1440);
  });

  it('donne la hauteur et les repères d’heure de la gouttière', () => {
    expect(hauteurDe({ debut: 480, fin: 600 })).toBe(2 * PIXELS_PAR_HEURE);
    expect(reperesDHeure({ debut: 480, fin: 600 })).toEqual([
      { libelle: '08:00', haut: 0 }, { libelle: '09:00', haut: PIXELS_PAR_HEURE },
    ]);
  });

  it('place chaque plage à son heure, sur une seule voie quand rien ne se chevauche', () => {
    const placements = placer([plage('a', '09:00', '10:30'), plage('b', '10:30', '12:00')], BORNES_PAR_DEFAUT);
    expect(placements.get('a')).toEqual({ haut: PIXELS_PAR_HEURE, hauteur: 1.5 * PIXELS_PAR_HEURE, voie: 0, voies: 1 });
    expect(placements.get('b')?.voies).toBe(1);
  });

  it('range côte à côte les plages qui se chevauchent, et libère une voie dès qu’elle se termine', () => {
    const placements = placer([
      plage('a', '09:00', '11:00'), plage('b', '09:30', '10:00'), plage('c', '10:15', '10:45'), plage('d', '13:00', '14:00'),
    ], BORNES_PAR_DEFAUT);
    expect(['a', 'b', 'c'].map((cle) => placements.get(cle)?.voie)).toEqual([0, 1, 1]);
    expect(['a', 'b', 'c'].map((cle) => placements.get(cle)?.voies)).toEqual([2, 2, 2]);
    expect(placements.get('d')).toEqual(jasmine.objectContaining({ voie: 0, voies: 1 }));
  });

  it('montre une plage brève à la hauteur minimale, et c’est cette hauteur qui décide des voies', () => {
    const cibles = placer([plage('a', '09:00', '09:15'), plage('b', '09:15', '09:30')], BORNES_PAR_DEFAUT);
    expect(cibles.get('a')?.hauteur).toBeGreaterThanOrEqual(HAUTEUR_MINIMALE);
    expect(cibles.get('b')?.voie).withContext('la première déborde sur la seconde').toBe(1);

    const lecture = placer([plage('a', '12:30', '13:00'), plage('b', '13:00', '15:00')], BORNES_PAR_DEFAUT, 32);
    expect(lecture.get('b')?.voies).withContext('une demi-heure tient en 32 px').toBe(1);
  });

  it('écarte la journée entière et ramène dans les bornes ce qui en déborde', () => {
    const placements = placer([plage('a', '00:00', '24:00'), plage('b', '07:00', '09:00')], BORNES_PAR_DEFAUT);
    expect(placements.has('a')).toBeFalse();
    expect(placements.get('b')).toEqual({ haut: 0, hauteur: PIXELS_PAR_HEURE, voie: 0, voies: 1 });
  });
});
