import { EtatDeLaCoquille } from './etat-de-la-coquille';

/** US-568 : un seul panneau de la coquille déplié à la fois. */
describe('État de la coquille', () => {
  let etat: EtatDeLaCoquille;

  beforeEach(() => (etat = new EtatDeLaCoquille()));

  it('part tout replié', () => {
    expect([etat.menu(), etat.compte(), etat.recherche()]).toEqual([false, false, false]);
  });

  it('bascule le menu et le compte, chacun refermant l’autre', () => {
    etat.basculerLeMenu();
    expect(etat.menu()).toBeTrue();
    etat.basculerLeCompte();
    expect([etat.menu(), etat.compte()]).toEqual([false, true]);
    etat.basculerLeCompte();
    expect(etat.compte()).toBeFalse();
    etat.basculerLeMenu();
    etat.basculerLeMenu();
    expect(etat.menu()).toBeFalse();
  });

  it('déplie la recherche en refermant le reste, puis la replie', () => {
    etat.basculerLeMenu();
    etat.deplierLaRecherche();
    expect([etat.menu(), etat.recherche()]).toEqual([false, true]);
    etat.replierLaRecherche();
    expect(etat.recherche()).toBeFalse();
  });

  it('bascule le panneau des notifications, qui referme le compte et que le compte referme (ADR-0268)', () => {
    etat.basculerLeCompte();
    etat.basculerLesNotifications();
    expect([etat.compte(), etat.notifications()]).toEqual([false, true]);
    etat.basculerLesNotifications();
    expect(etat.notifications()).toBeFalse();
    etat.basculerLesNotifications();
    etat.basculerLeMenu();
    expect([etat.menu(), etat.notifications()]).toEqual([true, false]);
  });

  it('referme tout d’un coup', () => {
    etat.basculerLesNotifications();
    etat.fermerTout();
    expect([etat.menu(), etat.compte(), etat.recherche(), etat.notifications()]).toEqual([false, false, false, false]);
  });
});
