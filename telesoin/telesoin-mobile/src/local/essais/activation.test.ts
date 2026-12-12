import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  REFUS_D_ACTIVATION,
  SERVICE_INJOIGNABLE,
  TROP_D_ESSAIS,
  criteresDuMotDePasse,
  demandeDActivation,
  estUneDate,
  jetonDuLien,
  messageDEchec,
} from '../activation';

const JETON = 'q3V8kZ2mR7tY1wX9pL4nB6cD0fH5jK8sA2eG7uI3oQw';
const SAISIE = { code: ' k7mq 3pxw ', dateDeNaissance: '1948-05-31', motDePasse: 'Un mot de passe assez long',
  confirmation: 'Un mot de passe assez long' };

describe('Activation du compte depuis le lien (US-643)', () => {
  it('lit le jeton du schéma de l’application et de l’adresse web', () => {
    assert.equal(jetonDuLien(`vinatelesoin://activation#jeton=${JETON}`), JETON);
    assert.equal(jetonDuLien(`https://demo.sante.exemple/activation#jeton=${JETON}`), JETON);
    assert.equal(jetonDuLien(`https://demo.sante.exemple/activation/?x=1#jeton=${JETON}`), JETON);
  });

  it('ignore toute autre adresse, et un jeton sans la forme émise', () => {
    assert.equal(jetonDuLien(null), null);
    assert.equal(jetonDuLien(''), null);
    assert.equal(jetonDuLien(`vinatelesoin://accueil#jeton=${JETON}`), null);
    assert.equal(jetonDuLien(`https://demo.sante.exemple/connexion#jeton=${JETON}`), null);
    assert.equal(jetonDuLien('vinatelesoin://activation'), null);
    assert.equal(jetonDuLien('vinatelesoin://activation#jeton=court'), null);
    assert.equal(jetonDuLien('vinatelesoin://activation#jeton=<script>alert(1)</script>aaaaaa'), null);
  });

  it('n’accepte qu’une date du calendrier', () => {
    assert.equal(estUneDate('1948-05-31'), true);
    assert.equal(estUneDate('1948-02-30'), false);
    assert.equal(estUneDate('31/05/1948'), false);
    assert.equal(estUneDate(''), false);
  });

  it('dit chaque critère du mot de passe en toutes lettres', () => {
    assert.deepEqual(criteresDuMotDePasse('court', ''), [
      { texte: 'Au moins 12 caractères (5 saisis)', fait: false },
      { texte: 'La confirmation est identique au mot de passe', fait: false },
    ]);
    assert.deepEqual(criteresDuMotDePasse('', '').map((critere) => critere.fait), [false, false]);
    assert.deepEqual(criteresDuMotDePasse(SAISIE.motDePasse, SAISIE.confirmation).map((c) => c.fait), [true, true]);
  });

  it('ne forme la demande qu’une fois la saisie complète', () => {
    assert.deepEqual(demandeDActivation(JETON, SAISIE), {
      jeton: JETON, code: 'k7mq 3pxw', dateDeNaissance: '1948-05-31', motDePasse: SAISIE.motDePasse,
    });
    assert.equal(demandeDActivation(JETON, { ...SAISIE, code: '  ' }), null);
    assert.equal(demandeDActivation(JETON, { ...SAISIE, dateDeNaissance: '1948-13-01' }), null);
    assert.equal(demandeDActivation(JETON, { ...SAISIE, confirmation: 'autre' }), null);
  });

  it('un seul refus; la politique telle que dite; le frein et la panne ont leur message', () => {
    assert.equal(messageDEchec(403, 'détail du serveur'), REFUS_D_ACTIVATION);
    assert.equal(messageDEchec(400, null), REFUS_D_ACTIVATION);
    assert.equal(messageDEchec(422, ' Le mot de passe compte au moins 14 caractères. '),
      'Le mot de passe compte au moins 14 caractères.');
    assert.equal(messageDEchec(422, '  '), REFUS_D_ACTIVATION);
    assert.equal(messageDEchec(429, null), TROP_D_ESSAIS);
    assert.equal(messageDEchec(503, null), SERVICE_INJOIGNABLE);
    assert.equal(messageDEchec(0, null), SERVICE_INJOIGNABLE);
  });
});
