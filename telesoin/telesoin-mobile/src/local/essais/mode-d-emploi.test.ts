import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { SectionDAide } from '../../services/contrats';
import { sectionsDuMobile } from '../mode-d-emploi';

/** FONC-S10 : le mode d'emploi du téléphone garde ce qui le concerne, et rien des écrans web (ME-01 à ME-04). */
const section = (titre: string, champs: Partial<SectionDAide> = {}): SectionDAide =>
  ({ titre, pourQui: '', roles: [], contenu: '', module: 'socle', ...champs });

const titres = (sections: readonly SectionDAide[]): string[] => sectionsDuMobile(sections).map(({ titre }) => titre);

describe('Mode d’emploi sur le téléphone', () => {
  it('ME-01 : garde un onglet mobile et écarte un écran web', () => {
    assert.deepEqual(titres([
      section('Ma santé', { surface: 'MOBILE', ecran: 'ma-sante' }),
      section('Agenda', { surface: 'WEB', ecran: '/agenda' }),
    ]), ['Ma santé']);
  });

  it('ME-02 : garde une question courante dont le serveur omet la surface et l’écran', () => {
    assert.deepEqual(titres([section('Mot de passe oublié')]), ['Mot de passe oublié']);
  });

  it('ME-03 : la garde aussi quand ces champs arrivent vides', () => {
    assert.deepEqual(titres([section('Mot de passe oublié', { surface: null, ecran: null })]), ['Mot de passe oublié']);
  });

  it('ME-04 : garde le parcours d’un métier du domicile et écarte celui d’un autre métier', () => {
    assert.deepEqual(titres([
      section('Prendre ses mesures', { roles: ['ROLE_TS_USAGER'] }),
      section('Coder un acte', { roles: ['ROLE_TS_ARCHIVISTE'] }),
    ]), ['Prendre ses mesures']);
  });
});
