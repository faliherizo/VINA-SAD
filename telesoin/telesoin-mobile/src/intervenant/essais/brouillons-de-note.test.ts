import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { BrouillonsDeTerrain } from '../brouillons-de-note';
import { chiffrementWebCrypto, TROUSSEAU_INDISPONIBLE } from '../chiffrement';
import { CoffreDeTournee } from '../coffre';
import { coffreChiffre, HorlogeReglable, StockageEnMemoire } from './doublures';

const DEBUT = new Date('2026-11-21T14:00:00Z');
const ECHEANCE = '2026-11-22T14:00:00Z';
const SAISIE = { type: 'type-1', texte: 'Pansement refait, plaie propre', duree: '20' };

describe('Brouillons des notes de terrain (Devis 4.5, ADR-0057)', () => {
  it('garde le texte en cours chiffré, jamais en clair, et le reprend après fermeture de l’application', async () => {
    const temps = new HorlogeReglable(DEBUT);
    const { coffre, stockage, trousseau } = coffreChiffre(temps);
    const brouillons = new BrouillonsDeTerrain(coffre, temps.horloge);
    assert.equal(brouillons.persistants, true);

    await brouillons.garder('occ-1', SAISIE, ECHEANCE);

    for (const fragment of ['Pansement', 'plaie', 'occ-1', 'type-1', '{']) {
      assert.equal(stockage.toutLeTexte().includes(fragment), false, `« ${fragment} » paraît en clair`);
    }
    // Fermeture puis réouverture : un coffre neuf, sur le même stockage et le même trousseau.
    const rouvert = new BrouillonsDeTerrain(new CoffreDeTournee({ trousseau, chiffrement: chiffrementWebCrypto(),
      stockage, horloge: temps.horloge }), temps.horloge);
    assert.deepEqual(await rouvert.lire('occ-1'), { ...SAISIE, modifieA: DEBUT.toISOString() });
    assert.equal(await rouvert.lire('occ-2'), null);
  });

  it('garde un brouillon par visite, et oublie celui dont la note est partie en file', async () => {
    const temps = new HorlogeReglable(DEBUT);
    const { coffre, stockage } = coffreChiffre(temps);
    const brouillons = new BrouillonsDeTerrain(coffre, temps.horloge);
    await brouillons.garder('occ-1', SAISIE, ECHEANCE);
    await brouillons.garder('occ-2', { type: null, texte: 'Autre visite', duree: '' }, ECHEANCE);

    await brouillons.oublier('occ-1', ECHEANCE);
    assert.equal(await brouillons.lire('occ-1'), null);
    assert.equal((await brouillons.lire('occ-2'))?.texte, 'Autre visite');

    await brouillons.oublier('inconnue', ECHEANCE);
    await brouillons.oublier('occ-2', ECHEANCE);
    assert.equal(stockage.valeurs.size, 0, 'le dernier brouillon oublié, l’entrée disparaît');
  });

  it('une saisie vidée efface le brouillon plutôt que de garder une coquille', async () => {
    const temps = new HorlogeReglable(DEBUT);
    const { coffre } = coffreChiffre(temps);
    const brouillons = new BrouillonsDeTerrain(coffre, temps.horloge);
    await brouillons.garder('occ-1', SAISIE, ECHEANCE);

    await brouillons.garder('occ-1', { type: null, texte: '   ', duree: '20' }, ECHEANCE);

    assert.equal(await brouillons.lire('occ-1'), null);
  });

  it('expire avec le paquet de la tournée, réseau ou non', async () => {
    const temps = new HorlogeReglable(DEBUT);
    const { coffre } = coffreChiffre(temps);
    const brouillons = new BrouillonsDeTerrain(coffre, temps.horloge);
    await brouillons.garder('occ-1', SAISIE, ECHEANCE);

    temps.avancer(24 * 3600 * 1000);

    assert.equal(await brouillons.lire('occ-1'), null);
  });

  it('s’efface à la déconnexion, avec tout le coffre', async () => {
    const temps = new HorlogeReglable(DEBUT);
    const { coffre, stockage } = coffreChiffre(temps);
    const brouillons = new BrouillonsDeTerrain(coffre, temps.horloge);
    await brouillons.garder('occ-1', SAISIE, ECHEANCE);

    await coffre.effacerTout();

    assert.equal(stockage.valeurs.size, 0);
    assert.equal(await brouillons.lire('occ-1'), null);
  });

  it('sans trousseau sécurisé, reste en mémoire seulement — rien sur l’appareil, rien en clair', async () => {
    const temps = new HorlogeReglable(DEBUT);
    const stockage = new StockageEnMemoire();
    const coffre = new CoffreDeTournee({ trousseau: TROUSSEAU_INDISPONIBLE, chiffrement: chiffrementWebCrypto(),
      stockage, horloge: temps.horloge });
    const brouillons = new BrouillonsDeTerrain(coffre, temps.horloge);
    assert.equal(brouillons.persistants, false);

    await brouillons.garder('occ-1', SAISIE, ECHEANCE);

    assert.equal(stockage.valeurs.size, 0);
    assert.equal((await brouillons.lire('occ-1'))?.texte, SAISIE.texte);
  });
});
