import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { theme } from '../../theme';
import {
  disposer,
  hauteurDuContenu,
  LARGEUR_DE_LECTURE,
  LARGEUR_DU_RAIL,
  largeurDUneColonne,
  planDeLaBarre,
  Surface,
} from '../disposition';

/**
 * Chaque surface de référence, portrait et paysage (Devis 23.6, WCAG 1.3.4).
 *
 * <p>Les surfaces « zone sûre déduite » sont celles d'un iPhone à encoche couché : 47 points de
 * chaque côté, 21 en bas pour la barre de gestes.
 */
const SURFACES: readonly { nom: string; surface: Surface }[] = [
  { nom: 'petit téléphone, portrait', surface: { largeur: 320, hauteur: 568 } },
  { nom: 'petit téléphone, paysage', surface: { largeur: 568, hauteur: 320 } },
  { nom: 'téléphone, portrait', surface: { largeur: 390, hauteur: 844 } },
  { nom: 'téléphone, paysage', surface: { largeur: 844, hauteur: 390 } },
  { nom: 'téléphone, paysage, zone sûre déduite', surface: { largeur: 750, hauteur: 369 } },
  { nom: 'tablette, portrait', surface: { largeur: 820, hauteur: 1180 } },
  { nom: 'tablette, paysage', surface: { largeur: 1180, hauteur: 820 } },
  { nom: 'petite tablette, paysage', surface: { largeur: 1024, hauteur: 768 } },
];

/** Six onglets pour l'usager, deux pour l'intervenant (`App.tsx`). */
const NOMBRES_D_ONGLETS = [6, 2];

/** WCAG 2.5.8 porté à 44 points : l'application s'adresse d'abord à des personnes âgées. */
const CIBLE = 44;

describe('Aucune fonction ne disparaît en tournant l’appareil (23.6)', () => {
  for (const { nom, surface } of SURFACES) {
    for (const nombre of NOMBRES_D_ONGLETS) {
      it(`${nom} : ${nombre} onglets atteignables, chacun d’au moins ${CIBLE} points`, () => {
        const disposition = disposer(surface);
        const plan = planDeLaBarre(disposition, surface, nombre);
        assert.ok(plan.largeurDUnOnglet >= CIBLE, `largeur ${plan.largeurDUnOnglet}`);
        assert.ok(plan.hauteurDUnOnglet >= CIBLE, `hauteur ${plan.hauteurDUnOnglet}`);
        // Tous les onglets tiennent, ou la barre défile : aucun n'est rogné sans recours.
        const occupe =
          disposition.barre === 'bas' ? plan.largeurDUnOnglet * nombre : plan.hauteurDUnOnglet * nombre;
        const disponible = disposition.barre === 'bas' ? surface.largeur : surface.hauteur;
        assert.ok(occupe <= disponible + 0.001 || plan.defile, `${occupe} > ${disponible} sans défilement`);
      });
    }

    it(`${nom} : le contenu garde au moins deux cibles de haut et ne déborde pas`, () => {
      const disposition = disposer(surface);
      assert.ok(hauteurDuContenu(disposition, surface) >= 2 * theme.cibleMinimale);
      const rail = disposition.barre === 'cote' ? LARGEUR_DU_RAIL : 0;
      assert.ok(disposition.largeurDuContenu + rail <= surface.largeur);
      // Une colonne n'est jamais plus étroite que le contenu du plus petit téléphone.
      assert.ok(largeurDUneColonne(disposition) >= 320 - 2 * theme.espace4);
    });
  }
});

describe('Disposition selon l’orientation', () => {
  it('téléphone en portrait : barre en bas, une colonne', () => {
    assert.deepEqual(disposer({ largeur: 390, hauteur: 844 }), {
      orientation: 'portrait',
      appareil: 'telephone',
      barre: 'bas',
      colonnes: 1,
      largeurDuContenu: 390,
      tailleDuLibelle: 12,
    });
  });

  it('téléphone couché : la barre passe sur le côté, le contenu reste à une colonne bornée', () => {
    const disposition = disposer({ largeur: 844, hauteur: 390 });
    assert.equal(disposition.orientation, 'paysage');
    assert.equal(disposition.appareil, 'telephone');
    assert.equal(disposition.barre, 'cote');
    assert.equal(disposition.colonnes, 1);
    assert.equal(disposition.largeurDuContenu, LARGEUR_DE_LECTURE);
    assert.equal(disposition.tailleDuLibelle, 12);
  });

  it('tablette couchée : barre en bas, deux colonnes', () => {
    const disposition = disposer({ largeur: 1180, hauteur: 820 });
    assert.equal(disposition.appareil, 'tablette');
    assert.equal(disposition.barre, 'bas');
    assert.equal(disposition.colonnes, 2);
    assert.equal(disposition.largeurDuContenu, 1180);
    assert.equal(largeurDUneColonne(disposition), (1180 - 32 - 16) / 2);
  });

  it('tablette debout : une colonne, à la largeur de lecture', () => {
    const disposition = disposer({ largeur: 820, hauteur: 1180 });
    assert.equal(disposition.orientation, 'portrait');
    assert.equal(disposition.appareil, 'tablette');
    assert.equal(disposition.colonnes, 1);
    assert.equal(disposition.largeurDuContenu, LARGEUR_DE_LECTURE);
  });

  it('grand écran : deux colonnes plafonnées', () => {
    assert.equal(disposer({ largeur: 1680, hauteur: 1050 }).largeurDuContenu, 1200);
  });

  it('carré : traité comme un portrait', () => {
    assert.equal(disposer({ largeur: 600, hauteur: 600 }).orientation, 'portrait');
  });

  it('le libellé rétrécit sous 360 points, en bas seulement', () => {
    assert.equal(disposer({ largeur: 320, hauteur: 568 }).tailleDuLibelle, 10);
    assert.equal(disposer({ largeur: 360, hauteur: 640 }).tailleDuLibelle, 12);
  });

  it('une fenêtre encore nulle donne la disposition du portrait, sans erreur', () => {
    const disposition = disposer({ largeur: Number.NaN, hauteur: -1 });
    assert.equal(disposition.orientation, 'portrait');
    assert.equal(disposition.barre, 'bas');
    assert.equal(disposition.colonnes, 1);
  });
});

describe('Plan de la barre d’onglets', () => {
  it('sur le côté, la barre défile quand six onglets ne tiennent pas à leur hauteur minimale', () => {
    const surface = { largeur: 568, hauteur: 300 };
    const plan = planDeLaBarre(disposer(surface), surface, 6);
    assert.equal(plan.hauteurDUnOnglet, theme.cibleMinimale);
    assert.equal(plan.defile, true);
  });

  it('sur le côté, les onglets se partagent la hauteur quand elle suffit', () => {
    const surface = { largeur: 844, hauteur: 390 };
    const plan = planDeLaBarre(disposer(surface), surface, 6);
    assert.equal(plan.largeurDUnOnglet, LARGEUR_DU_RAIL);
    assert.equal(plan.hauteurDUnOnglet, 65);
    assert.equal(plan.defile, false);
  });

  it('un nombre d’onglets nul compte pour un', () => {
    const surface = { largeur: 390, hauteur: 844 };
    assert.equal(planDeLaBarre(disposer(surface), surface, 0).largeurDUnOnglet, 390);
  });
});
