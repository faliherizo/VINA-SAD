import assert from 'node:assert/strict';
import { randomBytes } from 'node:crypto';
import { describe, it } from 'node:test';

import { chiffrementAesGcm, chiffrementWebCrypto, cryptoDuSysteme } from '../chiffrement';
import { CoffreDeTournee } from '../coffre';
import { synchroniserAuRetourDuReseau } from '../reseau';
import { HorlogeReglable, PAQUET, StockageEnMemoire, TrousseauEnMemoire } from './doublures';

const aleatoire = (octets: number) => new Uint8Array(randomBytes(octets));

describe('Appareil sans WebCrypto (critères 4.5, 6.8, 6.9)', () => {
  it('AES-GCM par @noble/ciphers lit ce que WebCrypto écrit, et l’inverse', async () => {
    const noble = chiffrementAesGcm(aleatoire);
    const web = chiffrementWebCrypto(cryptoDuSysteme())!;
    const cle = await noble.genererCle();
    assert.equal(await web.dechiffrer(cle, await noble.chiffrer(cle, 'Chien non attaché')), 'Chien non attaché');
    assert.equal(await noble.dechiffrer(cle, await web.chiffrer(cle, 'Escalier glissant')), 'Escalier glissant');
  });

  it('refuse un texte altéré et une autre clé', async () => {
    const noble = chiffrementAesGcm(aleatoire);
    const cle = await noble.genererCle();
    const chiffre = await noble.chiffrer(cle, 'Plaie au talon');
    const altere = chiffre.slice(0, -4) + (chiffre.endsWith('AAAA') ? 'BBBB' : 'AAAA');
    await assert.rejects(() => noble.dechiffrer(cle, altere));
    const autreCle = await noble.genererCle();
    await assert.rejects(() => noble.dechiffrer(autreCle, chiffre));
  });

  it('le coffre persiste, chiffré, avec un trousseau sécurisé et ce chiffrement', async () => {
    const stockage = new StockageEnMemoire();
    const coffre = new CoffreDeTournee({ trousseau: new TrousseauEnMemoire(), chiffrement: chiffrementAesGcm(aleatoire),
      stockage, horloge: new HorlogeReglable(new Date('2026-11-20T12:00:00Z')).horloge });
    await coffre.ecrire('paquet', PAQUET, PAQUET.expireA);
    assert.equal(coffre.persistant, true);
    assert.equal(stockage.toutLeTexte().includes('Gagnon'), false);
    assert.deepEqual(await coffre.lire('paquet'), PAQUET);
  });

  it('synchronise au retour du réseau, une fois par retour, jamais à la première lecture', () => {
    let rappel: (enLigne: boolean) => void = () => undefined;
    let arretee = false;
    let envois = 0;
    const arreter = synchroniserAuRetourDuReseau((surChangement) => {
      rappel = surChangement;
      return () => {
        arretee = true;
      };
    }, () => {
      envois += 1;
    });
    rappel(true);
    rappel(false);
    rappel(false);
    rappel(true);
    rappel(true);
    rappel(false);
    rappel(true);
    assert.equal(envois, 2);
    arreter();
    assert.equal(arretee, true);
  });
});
