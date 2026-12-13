import { CANAUX_DU_LIEN, CANAUX_EN_MAIN_PROPRE, canauxDuCode, estADistance } from './canaux-de-remise';

/** US-644 (ADR-0244) : l'écran ne propose que ce que la règle des deux canaux admet. */
describe('Canaux de remise de l’invitation', () => {
  it('le lien à distance laisse son code partir ailleurs, jamais par courriel', () => {
    expect(canauxDuCode('COURRIEL')).toEqual(['EN_PERSONNE', 'LETTRE', 'TEXTO']);
    expect(canauxDuCode('TEXTO')).toEqual(['EN_PERSONNE', 'LETTRE']);
  });

  it('le lien remis en main propre emporte son code', () => {
    expect(canauxDuCode('LETTRE')).toEqual(['LETTRE']);
    expect(canauxDuCode('EN_PERSONNE')).toEqual(['EN_PERSONNE']);
  });

  it('seuls le courriel et le texto voyagent à distance; un proche reçoit en main propre', () => {
    expect(CANAUX_DU_LIEN.filter(estADistance)).toEqual(['COURRIEL', 'TEXTO']);
    expect(CANAUX_EN_MAIN_PROPRE.some(estADistance)).toBeFalse();
  });
});
