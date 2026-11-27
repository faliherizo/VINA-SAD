import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  chiffrementWebCrypto,
  cryptoDuSysteme,
  depuisBase64,
  generateurDIdentifiant,
  TROUSSEAU_INDISPONIBLE,
  versBase64,
} from '../chiffrement';
import { CoffreDeTournee } from '../coffre';
import { coffreChiffre, HorlogeReglable, PAQUET, StockageEnMemoire, TrousseauEnMemoire } from './doublures';

const DEBUT = new Date('2026-11-20T12:00:00Z');

describe('Coffre chiffré de la tournée', () => {
  it('ne laisse aucun texte en clair dans le stockage de l’appareil', async () => {
    const { coffre, stockage, trousseau } = coffreChiffre(new HorlogeReglable(DEBUT));
    await coffre.ecrire('paquet', PAQUET, PAQUET.expireA);

    const brut = stockage.toutLeTexte();
    assert.ok(brut.length > 0);
    for (const fragment of ['Gagnon', 'chien', 'Pins', 'usager-1', 'Plan SAD', 'expireA', '{']) {
      assert.equal(brut.includes(fragment), false, `« ${fragment} » paraît en clair`);
    }
    // La clé vit dans le trousseau, jamais à côté des données.
    const cle = [...trousseau.cles.values()][0]!;
    assert.equal(brut.includes(cle), false);
    assert.deepEqual(await coffre.lire('paquet'), PAQUET);
  });

  it('ADR-0143 : les valeurs du dossier emportées pour préremplir sont chiffrées avec le paquet et effacées avec lui',
    async () => {
      const temps = new HorlogeReglable(DEBUT);
      const { coffre, stockage } = coffreChiffre(temps);
      const paquet = { ...PAQUET, dossiers: PAQUET.dossiers.map((dossier) => ({ ...dossier,
        preremplissages: [{ formulaire: 'IDENTITE', question: 'ALLERGIES', libelle: 'Allergies au dossier',
          valeur: 'Pénicilline', lueA: '2026-11-20T12:00:00Z' }] })) };
      await coffre.ecrire('paquet', paquet, paquet.expireA);

      for (const fragment of ['Pénicilline', 'ALLERGIES', 'Allergies au dossier', 'preremplissages']) {
        assert.equal(stockage.toutLeTexte().includes(fragment), false, `« ${fragment} » paraît en clair`);
      }
      assert.deepEqual(await coffre.lire('paquet'), paquet);
      temps.avancer(24 * 3600 * 1000);
      assert.equal(await coffre.lire('paquet'), null);
      assert.equal(stockage.valeurs.size, 0);
    });

  it('se donne à une autre personne vide, et garde tout pour la même (ADR-0118)', async () => {
    const { coffre } = coffreChiffre(new HorlogeReglable(DEBUT));
    await coffre.attribuerA('inf.a');
    await coffre.ecrire('file', { a: 1 });
    await coffre.attribuerA('inf.a');
    assert.deepEqual(await coffre.lire('file'), { a: 1 });
    await coffre.attribuerA('inf.b');
    assert.equal(await coffre.lire('file'), null);
    assert.equal(await coffre.lire('proprietaire'), 'inf.b');
  });

  it('un espace ne touche ni la clé ni le contenu de l’autre', async () => {
    const trousseau = new TrousseauEnMemoire();
    const stockage = new StockageEnMemoire();
    const dependances = { trousseau, chiffrement: chiffrementWebCrypto(), stockage, horloge: () => DEBUT };
    const tournee = new CoffreDeTournee(dependances);
    const mesures = new CoffreDeTournee(dependances, 'mesures');
    await tournee.ecrire('file', { a: 1 });
    await mesures.ecrire('mesures', [1]);
    await tournee.effacerTout();
    assert.deepEqual(await mesures.lire('mesures'), [1]);
    assert.equal(await tournee.lire('file'), null);
  });

  it('chiffre deux fois le même contenu en deux textes différents (IV aléatoire)', async () => {
    const { coffre, stockage } = coffreChiffre(new HorlogeReglable(DEBUT));
    await coffre.ecrire('file', { a: 1 });
    const premier = stockage.toutLeTexte();
    await coffre.ecrire('file', { a: 1 });
    assert.notEqual(stockage.toutLeTexte(), premier);
    assert.equal(coffre.persistant, true);
  });

  it('rend illisible et efface un paquet expiré, même sans réseau', async () => {
    const temps = new HorlogeReglable(DEBUT);
    const { coffre, stockage } = coffreChiffre(temps);
    await coffre.ecrire('paquet', PAQUET, PAQUET.expireA);
    temps.avancer(24 * 3600 * 1000 - 1);
    assert.notEqual(await coffre.lire('paquet'), null);
    temps.avancer(1);
    assert.equal(await coffre.lire('paquet'), null);
    assert.equal(stockage.valeurs.size, 0);
  });

  it('efface données et clé à la déconnexion : une copie du stockage ne se relit plus', async () => {
    const temps = new HorlogeReglable(DEBUT);
    const { coffre, stockage, trousseau } = coffreChiffre(temps);
    await coffre.ecrire('paquet', PAQUET);
    await coffre.ecrire('file', { enAttente: [], traces: [] });
    const copie = new Map(stockage.valeurs);

    await coffre.effacerTout();
    assert.equal(stockage.valeurs.size, 0);
    assert.equal(trousseau.cles.size, 0);

    copie.forEach((valeur, cle) => stockage.valeurs.set(cle, valeur));
    assert.equal(await coffre.lire('paquet'), null);
  });

  it('écarte un texte altéré ou chiffré par une autre clé', async () => {
    const { coffre, stockage, trousseau } = coffreChiffre(new HorlogeReglable(DEBUT));
    await coffre.ecrire('paquet', PAQUET);
    trousseau.cles.set('telesoin.tournee.cle', await chiffrementWebCrypto()!.genererCle());
    assert.equal(await coffre.lire('paquet'), null);
    assert.equal(stockage.valeurs.size, 0);
  });

  it('rend null pour une entrée jamais écrite', async () => {
    const { coffre } = coffreChiffre(new HorlogeReglable(DEBUT));
    assert.equal(await coffre.lire('paquet'), null);
  });

  it('sans trousseau sécurisé, n’écrit rien sur l’appareil et garde en mémoire', async () => {
    const stockage = new StockageEnMemoire();
    const coffre = new CoffreDeTournee({
      trousseau: TROUSSEAU_INDISPONIBLE,
      chiffrement: chiffrementWebCrypto(),
      stockage,
      horloge: () => DEBUT,
    });
    assert.equal(coffre.persistant, false);
    await coffre.ecrire('paquet', PAQUET, PAQUET.expireA);
    assert.equal(stockage.valeurs.size, 0);
    assert.deepEqual(await coffre.lire('paquet'), PAQUET);
    await coffre.effacerTout();
    assert.equal(await coffre.lire('paquet'), null);
  });

  it('sans chiffrement disponible, reste en mémoire même avec un trousseau', async () => {
    const stockage = new StockageEnMemoire();
    const coffre = new CoffreDeTournee({
      trousseau: new TrousseauEnMemoire(),
      chiffrement: chiffrementWebCrypto(null),
      stockage,
      horloge: () => DEBUT,
    });
    assert.equal(coffre.persistant, false);
    await coffre.ecrire('file', [1]);
    assert.equal(stockage.valeurs.size, 0);
  });
});

describe('Trousseau indisponible', () => {
  it('ne garde rien et refuse d’écrire', async () => {
    assert.equal(await TROUSSEAU_INDISPONIBLE.lire('x'), null);
    await assert.rejects(TROUSSEAU_INDISPONIBLE.ecrire('x', 'y'));
    await TROUSSEAU_INDISPONIBLE.effacer('x');
  });
});

describe('Outils de chiffrement', () => {
  it('encode et décode le base64 sur toutes les longueurs', () => {
    for (let longueur = 0; longueur < 8; longueur += 1) {
      const octets = Uint8Array.from({ length: longueur }, (_, rang) => (rang * 53 + 7) % 256);
      const texte = versBase64(octets);
      assert.equal(texte, Buffer.from(octets).toString('base64'));
      assert.deepEqual([...depuisBase64(texte)], [...octets]);
    }
    assert.throws(() => depuisBase64('ab$c'));
  });

  it('trouve le WebCrypto du moteur, ou rien', () => {
    assert.notEqual(cryptoDuSysteme(), null);
    const original = Object.getOwnPropertyDescriptor(globalThis, 'crypto')!;
    Object.defineProperty(globalThis, 'crypto', { value: undefined, configurable: true });
    try {
      assert.equal(cryptoDuSysteme(), null);
    } finally {
      Object.defineProperty(globalThis, 'crypto', original);
    }
  });

  it('tire des UUID v4 distincts, avec ou sans tirage cryptographique', () => {
    const forme = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
    for (const generer of [generateurDIdentifiant(), generateurDIdentifiant(null)]) {
      const tires = new Set(Array.from({ length: 50 }, generer));
      assert.equal(tires.size, 50);
      tires.forEach((identifiant) => assert.match(identifiant, forme));
    }
  });
});
