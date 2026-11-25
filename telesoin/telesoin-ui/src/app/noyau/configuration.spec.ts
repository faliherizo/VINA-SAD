import { chargerConfiguration, config, urlApi } from './configuration';

/** Configuration à l'exécution : absente ou illisible, les valeurs de développement restent. */
describe('Configuration à l’exécution', () => {
  const DEFAUT = { racineApi: '', environnement: 'developpement', version: '0.1.0', fondDeCarte: '' } as const;
  let lecture: jasmine.Spy;

  beforeEach(() => (lecture = spyOn(window, 'fetch')));

  afterEach(async () => {
    // L'état est propre au module : le remettre, pour que les essais suivants gardent leurs adresses.
    lecture.and.resolveTo(new Response('{}'));
    await chargerConfiguration();
    expect(config()).toEqual(DEFAUT);
  });

  it('complète ce que le déploiement fixe par les valeurs par défaut, sans cache', async () => {
    lecture.and.resolveTo(new Response(JSON.stringify({ racineApi: 'https://api', environnement: 'recette' })));
    expect(await chargerConfiguration())
      .toEqual({ racineApi: 'https://api', environnement: 'recette', version: '0.1.0', fondDeCarte: '' });
    expect(lecture).toHaveBeenCalledOnceWith('assets/configuration.json', { cache: 'no-store' });
    expect(urlApi('/x')).toBe('https://api/x');
  });

  it('absente (404), garde les valeurs de développement', async () => {
    lecture.and.resolveTo(new Response('', { status: 404 }));
    expect(await chargerConfiguration()).toEqual(DEFAUT);
    expect(urlApi('/x')).toBe('/x');
  });

  it('réseau coupé ou réponse illisible, garde les valeurs de développement sans lever', async () => {
    lecture.and.rejectWith(new TypeError('réseau'));
    expect(await chargerConfiguration()).toEqual(DEFAUT);
    lecture.and.resolveTo(new Response('<html>'));
    expect(await chargerConfiguration()).toEqual(DEFAUT);
  });
});
