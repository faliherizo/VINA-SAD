import { erreurDOuverture } from './saisie-d-ouverture';

/**
 * Ce que l'écran dit de l'ouverture d'une tâche ponctuelle avant l'envoi (Devis 5.7) : chaque refus nomme ce
 * qu'il faut corriger. Le serveur refait tout; la règle évite un clic sans effet ni explication.
 */
describe('Saisie de l’ouverture d’une tâche', () => {
  it('accepte un libellé et une échéance', () => {
    expect(erreurDOuverture('Rappeler la fille de l’usagère', '2026-12-01')).toBeNull();
  });

  it('exige le libellé, espaces seuls compris', () => {
    expect(erreurDOuverture('', '2026-12-01')).toContain('libellé de la tâche est obligatoire');
    expect(erreurDOuverture('   ', '2026-12-01')).toContain('libellé de la tâche est obligatoire');
  });

  it('exige l’échéance', () => {
    expect(erreurDOuverture('Rappeler', '')).toContain('Indiquez l’échéance');
  });

  it('nomme d’abord le libellé quand les deux manquent', () => {
    expect(erreurDOuverture('', '')).toContain('libellé');
  });
});
