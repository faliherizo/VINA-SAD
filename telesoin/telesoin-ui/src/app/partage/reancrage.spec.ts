import { Observateur, reancrerPendantLeChargement } from './reancrage';

/**
 * Réancrage pendant le chargement (WCAG 2.4.3) : tant que la page grandit, on redéfile vers le fragment; jamais sans
 * fragment, plus après la durée, plus dès que la personne prend la main.
 */
describe('reancrerPendantLeChargement', () => {
  let rappel: () => void;
  let observateur: jasmine.SpyObj<Observateur>;
  const fabrique = (recu: () => void) => {
    rappel = recu;
    return observateur;
  };
  const hote = document.createElement('div');

  beforeEach(() => {
    observateur = jasmine.createSpyObj<Observateur>('Observateur', ['observe', 'disconnect']);
  });

  it('sans fragment, n’observe rien', () => {
    const defiler = jasmine.createSpy('defiler');
    reancrerPendantLeChargement(hote, null, defiler, { observateur: fabrique })();
    expect(observateur.observe).not.toHaveBeenCalled();
    expect(defiler).not.toHaveBeenCalled();
  });

  it('redéfile vers le fragment chaque fois que la page grandit, puis s’arrête après la durée', () => {
    jasmine.clock().install();
    try {
      const defiler = jasmine.createSpy('defiler');
      reancrerPendantLeChargement(hote, 'interpretation', defiler, { observateur: fabrique, duree: 1000 });
      expect(observateur.observe).toHaveBeenCalledWith(hote);
      rappel();
      rappel();
      expect(defiler).toHaveBeenCalledTimes(2);
      expect(defiler).toHaveBeenCalledWith('interpretation');
      jasmine.clock().tick(1001);
      expect(observateur.disconnect).toHaveBeenCalled();
    } finally {
      jasmine.clock().uninstall();
    }
  });

  it('cesse dès que la personne prend la main, et l’arrêt explicite suffit à tout libérer', () => {
    const defiler = jasmine.createSpy('defiler');
    reancrerPendantLeChargement(hote, 'interpretation', defiler, { observateur: fabrique });
    window.dispatchEvent(new WheelEvent('wheel'));
    expect(observateur.disconnect).toHaveBeenCalledTimes(1);
    window.dispatchEvent(new KeyboardEvent('keydown'));
    expect(observateur.disconnect).toHaveBeenCalledTimes(1);

    const arreter = reancrerPendantLeChargement(hote, 'interpretation', defiler, { observateur: fabrique });
    arreter();
    expect(observateur.disconnect).toHaveBeenCalledTimes(2);
  });

  it('observe avec ResizeObserver hors des essais', () => {
    const arreter = reancrerPendantLeChargement(hote, 'interpretation', () => undefined);
    expect(() => arreter()).not.toThrow();
  });
});
