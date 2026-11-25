import { LIBELLES_D_ANALYSE, libelleDAnalyse } from './analyse-antivirus';

describe('Analyse antivirus (ADR-0094)', () => {
  it('nomme chaque verdict en clair', () => {
    expect(LIBELLES_D_ANALYSE().SAIN).toBe('aucune menace détectée');
    expect(LIBELLES_D_ANALYSE().NON_ANALYSE).toBe('non analysé');
    expect(LIBELLES_D_ANALYSE().MENACE).toBe('menace détectée');
  });

  it('ajoute le détail de l’analyseur s’il y en a un', () => {
    expect(libelleDAnalyse('SAIN', 'ClamAV : aucune menace détectée.')).toBe(
      'Antivirus : aucune menace détectée — ClamAV : aucune menace détectée.',
    );
    expect(libelleDAnalyse('NON_ANALYSE', null)).toBe('Antivirus : non analysé');
    expect(libelleDAnalyse('MENACE', undefined)).toBe('Antivirus : menace détectée');
  });

  it('un verdict inconnu se lit « non analysé », jamais « sain »', () => {
    expect(libelleDAnalyse('INCONNU' as never, null)).toBe('Antivirus : non analysé');
  });
});
