import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { condenseurWebCrypto, cryptoDuSysteme } from '../chiffrement';
import { ContenuDeNote } from '../contrats';
import { FileDeSaisies } from '../file-de-saisies';
import { libelleDeLaNature, libelles } from '../libelles';
import { contenuCanonique, FORME_DU_CONTENU, SignataireHorsLigne, SignatureImpossible } from '../signature-hors-ligne';
import { coffreChiffre, HorlogeReglable, identifiantsSuivis, VISITE } from './doublures';

/**
 * Addenda 1 Q24 (ADR-0171) : la note se signe sur l'appareil, hors ligne; sa signature voyage avec elle dans la file
 * chiffrée, et le serveur la vérifie à la synchronisation.
 */

const OCCURRENCE = '0b0e5a4e-6f43-4c8a-9d4e-1c3b2a7f9e01';
const NOTE: ContenuDeNote = {
  type: '7c1d2e3f-4a5b-4c6d-8e9f-0a1b2c3d4e5f',
  resume: 'Bain donné, peau intacte.\nÀ revoir jeudi.',
  dureeMinutes: 45,
  realiseeA: '2026-11-20T14:00:00.000Z',
};
const SIGNEE_A = '2026-11-20T14:05:30.250Z';
/** Le vecteur partagé avec le serveur (`NoteSigneeHorsLigneTest`) : les deux côtés calculent cette empreinte. */
const EMPREINTE = 'c202c702d808765d68e7450d100abccfb4fa0a7457ca5130decb26c52d0864a6';

const condenser = condenseurWebCrypto()!;

describe('Contenu canonique de la note signée', () => {
  it('a la forme du serveur, ligne pour ligne, instants en millisecondes et texte en dernier', () => {
    assert.equal(contenuCanonique(OCCURRENCE, NOTE, 'inf.tremblay', SIGNEE_A), [
      FORME_DU_CONTENU,
      `occurrence=${OCCURRENCE}`,
      `type=${NOTE.type}`,
      'dureeMinutes=45',
      'realiseeA=1795183200000',
      'signataire=inf.tremblay',
      'signeeA=1795183530250',
      'resume=Bain donné, peau intacte.\nÀ revoir jeudi.',
    ].join('\n'));
  });

  it('écrit les identifiants en minuscules et ignore la façon d’écrire un instant', () => {
    const autrement = { ...NOTE, type: NOTE.type.toUpperCase(), realiseeA: '2026-11-20T09:00:00-05:00' };
    assert.equal(contenuCanonique(OCCURRENCE.toUpperCase(), autrement, 'inf.tremblay', '2026-11-20T14:05:30.25Z'),
      contenuCanonique(OCCURRENCE, NOTE, 'inf.tremblay', SIGNEE_A));
  });

  it('donne l’empreinte du vecteur partagé avec le serveur', async () => {
    assert.equal(await condenser(contenuCanonique(OCCURRENCE, NOTE, 'inf.tremblay', SIGNEE_A)), EMPREINTE);
  });
});

describe('Signataire hors ligne', () => {
  it('fige le signataire, l’heure de l’appareil et l’empreinte du contenu', async () => {
    const signataire = new SignataireHorsLigne(condenser, () => new Date(SIGNEE_A));

    const signee = await signataire.signer(OCCURRENCE, NOTE, 'inf.tremblay');

    assert.deepEqual(signee, { ...NOTE, signature: { signataire: 'inf.tremblay', signeeA: SIGNEE_A, empreinte: EMPREINTE } });
  });

  it('change d’empreinte si un seul caractère du texte change', async () => {
    const signataire = new SignataireHorsLigne(condenser, () => new Date(SIGNEE_A));

    const autre = await signataire.signer(OCCURRENCE, { ...NOTE, resume: `${NOTE.resume} ` }, 'inf.tremblay');

    assert.notEqual(autre.signature?.empreinte, EMPREINTE);
  });

  it('refuse de signer sans personne nommée par la tournée', async () => {
    const signataire = new SignataireHorsLigne(condenser, () => new Date(SIGNEE_A));

    await assert.rejects(signataire.signer(OCCURRENCE, NOTE, ' '), SignatureImpossible);
  });
});

describe('Condenseur', () => {
  it('passe par WebCrypto quand il existe, et n’existe pas sans lui', async () => {
    assert.ok(cryptoDuSysteme());
    assert.equal(condenseurWebCrypto(null), null);
    assert.equal(await condenser(''), 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855');
  });
});

describe('La note signée dans la file', () => {
  it('voyage avec sa signature, chiffrée au coffre, et la trace dit qu’elle est signée', async () => {
    const horloge = new HorlogeReglable(new Date(SIGNEE_A));
    const { coffre, stockage } = coffreChiffre(horloge);
    const file = new FileDeSaisies(coffre, identifiantsSuivis(), horloge.horloge);
    const signee = await new SignataireHorsLigne(condenser, horloge.horloge).signer(VISITE.occurrence, NOTE,
      'inf.tremblay');

    const trace = await file.noter(VISITE, signee);
    await file.noter(VISITE, NOTE);

    assert.equal(trace.signee, true);
    const [lot] = await file.lots();
    assert.deepEqual(lot?.[0]?.note?.signature, signee.signature);
    assert.equal(lot?.[1]?.note?.signature, undefined);
    assert.equal(stockage.toutLeTexte().includes(signee.signature!.empreinte), false, 'rien en clair sur l’appareil');
    const etats = await file.etats();
    assert.deepEqual(etats.map((etat) => etat.signee), [undefined, true]);
  });

  it('reste une « Note » dans « Mes saisies », et l’écran dit à part qu’elle est signée', () => {
    assert.equal(libelleDeLaNature('NOTE_D_INTERVENTION'), libelles.noteNature);
    assert.match(libelles.noteSignee, /^Signée sur l’appareil/);
    assert.match(libelles.noter, /^Signer et mettre la note en file$/);
  });
});
