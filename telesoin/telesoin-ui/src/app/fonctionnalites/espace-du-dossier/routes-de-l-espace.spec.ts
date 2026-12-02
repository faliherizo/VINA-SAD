import { routes } from '../../app.routes';
import { ONGLETS_DU_DOSSIER } from './espace-du-dossier';
import { identifiantDeLEspace } from './routage-de-l-espace';

/**
 * US-569 : les adresses de l'usager. Les anciennes (« /fiche », « /sante », « /chronologie », « /historique »,
 * « /fiche/historique ») sont devenues les onglets de l'espace, à l'identique; l'adresse nue mène à l'Aperçu.
 */
describe('Adresses de l’espace de l’usager', () => {
  const espace = routes.find((route) => route.path === 'usagers/:identifiant')!;
  const enfants = espace.children ?? [];

  it('un seul espace par usager : aucune autre route ne commence par « usagers/ »', () => {
    expect(routes.filter((route) => route.path?.startsWith('usagers/')).map((route) => route.path))
      .toEqual(['usagers/:identifiant']);
  });

  it('chaque onglet a sa route, et les anciennes adresses restent celles des onglets', () => {
    const chemins = enfants.map((route) => route.path);
    expect(chemins).toEqual(jasmine.arrayContaining(ONGLETS_DU_DOSSIER.map((onglet) => onglet.chemin)));
    expect(chemins).toEqual(jasmine.arrayContaining(['fiche', 'fiche/historique', 'sante', 'chronologie', 'historique']));
    expect(enfants[0]).toEqual({ path: '', pathMatch: 'full', redirectTo: 'apercu' });
  });

  it('US-571 : « Formulaires » est devenu « Notes et formulaires »; l’ancienne adresse y mène', () => {
    expect(enfants).toContain({ path: 'formulaires', redirectTo: 'notes-et-formulaires' });
    expect(enfants.find((route) => route.path === 'notes-et-formulaires')?.loadComponent).toBeDefined();
  });

  it('chaque onglet reçoit l’usager de l’espace, est titré, et se relit quand l’usager change', () => {
    for (const enfant of enfants.slice(1).filter((route) => route.redirectTo === undefined)) {
      expect(enfant.resolve?.['identifiant']).withContext(enfant.path!).toBe(identifiantDeLEspace);
      expect(enfant.runGuardsAndResolvers).withContext(enfant.path!).toBe('always');
      expect(enfant.title).withContext(enfant.path!).toMatch(/ — VINA TÉLÉSOIN$/);
    }
  });

  it('les onglets qui hébergent un écran gardé gardent sa garde; la note en cours reste protégée', () => {
    const gardes = (chemin: string) => enfants.find((route) => route.path === chemin)?.canActivate?.length ?? 0;
    const chemins = ['fiche', 'fiche/historique', 'chronologie', 'sante', 'plans', 'notes-et-formulaires', 'historique'];
    for (const chemin of chemins) {
      expect(gardes(chemin)).withContext(chemin).toBe(1);
    }
    expect(enfants.find((route) => route.path === 'notes-et-formulaires')?.canDeactivate?.length).toBe(1);
    expect(enfants.find((route) => route.path === 'plans')?.resolve?.['usagerDeLEspace']).toBe(identifiantDeLEspace);
  });
});
