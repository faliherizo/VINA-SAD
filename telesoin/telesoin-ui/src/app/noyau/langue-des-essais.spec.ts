/*
 * Avant chaque essai de la suite, la page repart en français, sans langue retenue par le navigateur.
 *
 * Pourquoi : la langue servie est un état global (`<html lang>`, `localStorage`), que plusieurs services relisent
 * (dates, nombres, tailles de fichiers, ADR-0121). Jasmine mélange l'ordre des essais; un essai qui laisse
 * l'anglais derrière lui — même par un effet qui s'exécute après son `afterEach` — faisait échouer, au hasard
 * de l'ordre, un essai voisin qui attend le format français. Déclaré hors de tout `describe`, ce `beforeEach`
 * s'applique à toute la suite.
 */
beforeEach(() => {
  document.documentElement.lang = 'fr';
  try {
    localStorage.removeItem('telesoin.langue');
  } catch {
    // Stockage indisponible : rien n'a pu y être retenu.
  }
});
