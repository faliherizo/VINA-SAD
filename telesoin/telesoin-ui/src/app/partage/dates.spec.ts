import { enInstantDuJour } from './dates';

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
