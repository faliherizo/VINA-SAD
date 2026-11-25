import { libelleEtat, libelleNiveau, libelleParametre, unite } from './modeles';

/** Libellés partagés : ce que l'écran dit d'un code du serveur, avec l'unité de la mesure. */
describe('Libellés des modèles partagés', () => {
  it('dit le niveau, l’état et le paramètre en clair', () => {
    expect(libelleNiveau('CRITIQUE')).toBe('Critique');
    expect(libelleEtat('GENEREE')).withContext('une alerte générée est « nouvelle » pour qui la lit').toBe('Nouvelle');
    expect(libelleParametre('TENSION_DIASTOLIQUE')).toBe('Tension diastolique');
  });

  it('donne l’unité d’une mesure, et aucune à un événement', () => {
    expect(unite('GLYCEMIE')).toBe('mmol/L');
    expect(unite('CHUTE_DETECTEE')).toBe('');
  });
});
