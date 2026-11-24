import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from './configuration';
import { intercepteurErreurs } from './intercepteurs';
import { LibellesDeLInterface, interpoler } from './libelles';
import { Notifications } from './notifications';

/** Libellés de l'interface surchargés par l'établissement (critère 1.2, ADR-0087). */
describe('Libellés de l’interface', () => {
  let libelles: LibellesDeLInterface;
  let http: HttpTestingController;
  const adresse = urlApi('/api/interface/libelles');

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([intercepteurErreurs])), provideHttpClientTesting()],
    });
    libelles = TestBed.inject(LibellesDeLInterface);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('montre le libellé livré tant que le serveur n’a rien dit, puis la surcharge de l’établissement', async () => {
    expect(libelles.libelle('navigation.administration.libelle', 'Administration')).toBe('Administration');

    const lecture = libelles.charger();
    const requete = http.expectOne(adresse);
    expect(requete.request.headers.get('Accept-Language')).toBe(document.documentElement.lang || 'fr');
    requete.flush({ 'navigation.administration.libelle': 'Gestion' });
    await lecture;

    expect(libelles.libelle('navigation.administration.libelle', 'Administration')).toBe('Gestion');
    expect(libelles.libelle('navigation.suivi.libelle', 'Suivi')).toBe('Suivi');

    libelles.oublier();
    expect(libelles.libelle('navigation.administration.libelle', 'Administration')).toBe('Administration');
  });

  it('une lecture en échec garde les libellés connus, sans message d’erreur', async () => {
    const erreur = spyOn(TestBed.inject(Notifications), 'erreur');
    const premiere = libelles.charger();
    http.expectOne(adresse).flush({ 'navigation.suivi.libelle': 'Mon travail' });
    await premiere;

    const seconde = libelles.charger();
    http.expectOne(adresse).flush('panne', { status: 503, statusText: 'Indisponible' });
    await seconde;

    expect(libelles.libelle('navigation.suivi.libelle', 'Suivi')).toBe('Mon travail');
    expect(erreur).not.toHaveBeenCalled();
  });

  it('interpole les paramètres {{nom}}, et laisse tel quel un paramètre sans valeur', () => {
    expect(libelles.libelle('coquille.environnement.bandeau', 'Environnement de {{ environnement }}', {
      environnement: 'démonstration',
    })).toBe('Environnement de démonstration');
    expect(interpoler('{{a}} et {{b}}', { a: 'un' })).toBe('un et {{b}}');
  });
});
