import { enInstantDuJour, instantEnClair, jourCivil } from './dates';

/**
 * La conversion d'un jour saisi en instant.
 *
 * <p>Ces essais existent à cause d'un défaut réel : la saisie d'un problème de santé était refusée
 * par le serveur — « la date de constatation ne peut pas être dans le futur » — pour toute
 * personne qui la faisait avant huit heures du matin. Il a fallu qu'un scénario de démonstration
 * s'exécute un matin pour qu'il apparaisse.
 *
 * <p>L'instant de référence est passé en paramètre. C'est ce qui rend la règle vérifiable : une
 * horloge lue directement à l'intérieur rendrait ces essais concluants l'après-midi et muets le
 * matin, c'est-à-dire exactement aveugles au défaut qu'ils doivent attraper.
 */
describe('Conversion d’un jour saisi en instant', () => {
  it('vise midi UTC pour une date passée', () => {
    // Midi laisse douze heures de marge de chaque côté : le jour affiché reste le bon, quel que
    // soit le fuseau du lecteur.
    const instant = enInstantDuJour('2026-08-20', new Date('2026-08-27T11:25:00Z'));

    expect(instant).toBe('2026-08-20T12:00:00.000Z');
  });

  it('ne dépasse jamais l’instant présent, même à six heures du matin', () => {
    /*
     * Le cœur du défaut.
     *
     * Midi UTC, c'est huit heures au Québec. À six heures, la relève de nuit consignait un
     * problème daté de deux heures plus tard, et le serveur le refusait — à juste titre. L'écran
     * affichait « Une erreur est survenue » sans dire quoi corriger, puisqu'il n'y avait rien à
     * corriger dans la saisie.
     */
    const matin = new Date('2026-08-27T10:00:00Z');

    expect(enInstantDuJour('2026-08-27', matin)).toBe('2026-08-27T10:00:00.000Z');
  });

  it('vise bien midi lorsque midi est passé', () => {
    const apresMidi = new Date('2026-08-27T18:30:00Z');

    expect(enInstantDuJour('2026-08-27', apresMidi)).toBe('2026-08-27T12:00:00.000Z');
  });

  it('ne ramène pas une date future à aujourd’hui en silence', () => {
    /*
     * Une date à venir est ramenée à l'instant présent, et non conservée telle quelle.
     *
     * C'est un choix, et il mérite d'être dit : le serveur refuse de toute façon une date future,
     * et le refus qu'il rendrait ne dirait pas grand-chose à qui a simplement mal tapé l'année.
     * Ce qui est écarté ici, c'est l'autre option — laisser passer la date future et laisser le
     * serveur trancher — parce qu'elle produisait précisément le message inutile ci-dessus.
     */
    const maintenant = new Date('2026-08-27T18:30:00Z');

    expect(enInstantDuJour('2027-01-15', maintenant)).toBe('2026-08-27T18:30:00.000Z');
  });

  it('reste juste au changement de jour', () => {
    // Une minute après minuit UTC, il est encore la veille au Québec : l'instant rendu doit être
    // celui-là, non un midi qui n'est pas arrivé.
    const justeApresMinuit = new Date('2026-08-27T00:01:00Z');

    expect(enInstantDuJour('2026-08-27', justeApresMinuit)).toBe('2026-08-27T00:01:00.000Z');
  });
});

/**
 * Le jour civil d'un instant.
 *
 * <p>Ces essais existent à cause d'un défaut réel : « aujourd'hui » se calculait par
 * `toISOString().slice(0, 10)`, c'est-à-dire en UTC. Dès 19 h au Québec, la date proposée par
 * défaut et la borne `max` des champs de date valaient déjà le lendemain.
 */
describe('Jour civil d’un instant', () => {
  /** 23 h 30 le 18 novembre à Montréal : 4 h 30 le 19 en UTC. */
  const SOIR_A_MONTREAL = new Date('2026-11-19T04:30:00Z');

  it('rend le jour de Montréal à 23 h 30, et non le lendemain UTC', () => {
    expect(jourCivil(SOIR_A_MONTREAL, 0, 'America/Toronto')).toBe('2026-11-18');
    // L'ancien calcul, pour mémoire : il rendait le lendemain.
    expect(SOIR_A_MONTREAL.toISOString().slice(0, 10)).toBe('2026-11-19');
  });

  it('rend le même instant au jour d’un autre fuseau', () => {
    expect(jourCivil(SOIR_A_MONTREAL, 0, 'Europe/Paris')).toBe('2026-11-19');
  });

  it('décale sur le calendrier : 90 jours avant, de part et d’autre d’un changement d’heure', () => {
    // Le 1er novembre 2026, l'Est repasse à l'heure normale : un décalage compté en heures
    // tomberait sur la veille ou le lendemain selon le sens.
    expect(jourCivil(SOIR_A_MONTREAL, -90, 'America/Toronto')).toBe('2026-08-20');
    expect(jourCivil(SOIR_A_MONTREAL, 13, 'America/Toronto')).toBe('2026-12-01');
  });

  it('franchit les fins de mois et d’année', () => {
    const reveillon = new Date('2027-01-01T04:59:00Z');

    expect(jourCivil(reveillon, 0, 'America/Toronto')).toBe('2026-12-31');
    expect(jourCivil(reveillon, 1, 'America/Toronto')).toBe('2027-01-01');
  });

  it('à défaut de fuseau, lit celui du navigateur', () => {
    expect(jourCivil(SOIR_A_MONTREAL)).toBe(SOIR_A_MONTREAL.toLocaleDateString('en-CA'));
  });
});

describe('Instant du serveur dit en clair', () => {
  it('se lit au fuseau voulu, non en UTC : 11 h 02 UTC est 6 h 02 à Montréal l’hiver', () => {
    expect(instantEnClair('2026-12-09T11:02:41.123Z', 'America/Montreal')).toBe('2026-12-09 06:02');
  });

  it('change de jour quand le fuseau le veut, et suit l’heure avancée', () => {
    expect(instantEnClair('2026-12-09T03:30:00Z', 'America/Montreal')).toBe('2026-12-08 22:30');
    expect(instantEnClair('2026-07-01T12:00:00Z', 'America/Montreal')).toBe('2026-07-01 08:00');
  });

  it('minuit se dit 00, jamais 24', () => {
    expect(instantEnClair('2026-12-09T05:00:00Z', 'America/Montreal')).toBe('2026-12-09 00:00');
  });

  it('un instant absent ou illisible se dit d’un tiret', () => {
    expect(instantEnClair(null)).toBe('—');
    expect(instantEnClair(undefined)).toBe('—');
    expect(instantEnClair('')).toBe('—');
    expect(instantEnClair('pas une date')).toBe('—');
  });

  it('sans fuseau, suit celui du navigateur', () => {
    const instant = new Date(2026, 11, 9, 14, 7);
    expect(instantEnClair(instant.toISOString())).toBe('2026-12-09 14:07');
  });
});
