import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ServiceComptes, VueCompte } from './service-comptes';

/** Comptes de l'établissement : chaque geste relit la liste; une vérification qui échoue ne vaut jamais « oui ». */
describe('ServiceComptes', () => {
  let http: HttpTestingController;
  let service: ServiceComptes;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceComptes);
  });

  afterEach(() => http.verify());

  const COMPTES = urlApi('/api/administration/comptes');
  const compte = (identifiant: string, actif: boolean) => ({ identifiant, actif }) as VueCompte;
  const relecture = async (...comptes: VueCompte[]): Promise<void> => {
    await tic();
    http.expectOne({ method: 'GET', url: COMPTES }).flush(comptes);
  };

  it('charge les comptes et compte les actifs; un échec remonte et rend la main', async () => {
    const fin = service.charger();
    expect(service.enChargement()).toBeTrue();
    await relecture(compte('a', true), compte('b', false));
    await fin;
    expect(service.comptes().length).toBe(2);
    expect(service.actifs()).toBe(1);

    const echec = service.charger();
    http.expectOne(COMPTES).flush(null, REFUS);
    await expectAsync(echec).toBeRejected();
    expect(service.enChargement()).toBeFalse();
    expect(service.comptes().length).withContext('la liste affichée reste').toBe(2);
  });

  it('rapproche une saisie des comptes déjà ouverts dès trois lettres, casse et accents mis à part', async () => {
    const nomme = (identifiant: string, nomAffichage: string, actif = true) =>
      ({ identifiant, nomAffichage, actif }) as VueCompte;
    const fin = service.charger();
    await relecture(
      nomme('inf.gagnon', 'Émilie Gagnon'),
      nomme('inf.roy', 'Anne Roy', false),
      ...Array.from({ length: 12 }, (_, rang) => nomme(`aux.${rang}`, `Auxiliaire ${rang}`)),
    );
    await fin;

    expect(service.semblables('em')).withContext('en deçà de trois lettres').toEqual([]);
    expect(service.semblables('  EMI ').map((c) => c.identifiant)).toEqual(['inf.gagnon']);
    expect(service.semblables('inf.r').map((c) => c.identifiant)).withContext('par l’identifiant, fermé compris')
      .toEqual(['inf.roy']);
    expect(service.semblables('auxiliaire').length).withContext('au plus dix').toBe(10);

    expect(service.homonyme('emilie gagnon')?.identifiant).toBe('inf.gagnon');
    expect(service.homonyme('Émilie Gagnon-Roy')).withContext('un nom qui ne fait que contenir').toBeUndefined();
    expect(service.homonyme('   ')).withContext('rien de saisi').toBeUndefined();
  });

  it('ouvre un compte, l’annonce et relit; un refus n’annonce rien', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const fin = service.creer('inf.roy', 'Anne Roy', ['ROLE_TS_INTERVENANT'], 'Provisoire-2026');
    const requete = http.expectOne({ method: 'POST', url: COMPTES });
    expect(requete.request.body).toEqual({ identifiant: 'inf.roy', nomAffichage: 'Anne Roy',
      roles: ['ROLE_TS_INTERVENANT'], motDePasseInitial: 'Provisoire-2026' });
    requete.flush(null);
    await relecture(compte('inf.roy', true));
    expect(await fin).toBeTrue();
    expect(succes.calls.mostRecent().args[1]).toContain('inf.roy');
    expect(JSON.stringify(succes.calls.allArgs())).withContext('le mot de passe ne s’affiche jamais')
      .not.toContain('Provisoire-2026');

    succes.calls.reset();
    const refuse = service.creer('inf.roy', 'Anne Roy', [], 'x');
    http.expectOne({ method: 'POST', url: COMPTES }).flush(null, REFUS);
    expect(await refuse).toBeFalse();
    expect(succes).not.toHaveBeenCalled();
  });

  const GESTES: readonly [string, (s: ServiceComptes) => Promise<void>, string, string][] = [
    ['désactiver', (s) => s.desactiver('a b'), 'POST', '/api/administration/comptes/a%20b/desactivation'],
    ['réactiver', (s) => s.reactiver('a b'), 'POST', '/api/administration/comptes/a%20b/reactivation'],
    ['retirer le second facteur', (s) => s.retirerLeSecondFacteur('a b'), 'DELETE', '/api/second-facteur/comptes/a%20b'],
  ];
  for (const [nom, geste, method, chemin] of GESTES) {
    for (const reponse of ['accepté', 'refusé'] as const) {
      it(`${nom} — ${reponse} — relit l’état réel du serveur`, async () => {
        const fin = geste(service);
        http.expectOne({ method, url: urlApi(chemin) }).flush(null, reponse === 'refusé' ? REFUS : undefined);
        await relecture(compte('a b', reponse === 'refusé'));
        await fin;
        expect(service.actifs()).toBe(reponse === 'refusé' ? 1 : 0);
      });
    }
  }

  it('réinitialise le mot de passe, l’annonce et relit; un refus n’annonce ni ne relit', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const adresse = `${COMPTES}/inf.roy/reinitialisation`;
    const fin = service.reinitialiser('inf.roy', 'Nouveau-2026');
    const requete = http.expectOne(adresse);
    expect(requete.request.body).toEqual({ motDePasseInitial: 'Nouveau-2026' });
    requete.flush(null);
    await relecture();
    await fin;
    expect(succes).toHaveBeenCalledTimes(1);

    const refuse = service.reinitialiser('inf.roy', 'x');
    http.expectOne(adresse).flush(null, REFUS);
    await refuse;
    expect(succes).toHaveBeenCalledTimes(1);
  });

  it('lit les énoncés de récupération; aucun si le serveur refuse', async () => {
    const adresse = urlApi('/api/questions-de-recuperation/comptes/inf.roy');
    const lus = service.enoncesDeRecuperation('inf.roy');
    http.expectOne(adresse).flush({ enonces: ['Premier animal ?'] });
    expect(await lus).toEqual(['Premier animal ?']);
    const refuses = service.enoncesDeRecuperation('inf.roy');
    http.expectOne(adresse).flush(null, REFUS);
    expect(await refuses).toEqual([]);
  });

  it('une identité ne vaut vérifiée que sur le verdict du serveur; une panne la refuse', async () => {
    const adresse = urlApi('/api/questions-de-recuperation/comptes/inf.roy/verification');
    for (const concordent of [true, false]) {
      const verdict = service.verifierLIdentite('inf.roy', ['Rex']);
      const requete = http.expectOne(adresse);
      expect(requete.request.body).toEqual({ reponses: ['Rex'] });
      requete.flush({ concordent });
      expect(await verdict).toBe(concordent);
    }
    const panne = service.verifierLIdentite('inf.roy', ['Rex']);
    http.expectOne(adresse).flush(null, { status: 500, statusText: 'Panne' });
    expect(await panne).toBeFalse();
  });
});
