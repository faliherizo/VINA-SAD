import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Dossier } from '../../partage/modeles-dossier';
import { ServiceDossier } from './service-dossier';

/**
 * Chargement du dossier de télésuivi (FONC-T01) : un refus du serveur — usager hors de ses équipes —
 * se distingue d'un dossier absent, et garde la raison que le serveur en donne.
 */
describe('Chargement du dossier de télésuivi', () => {
  let service: ServiceDossier;
  let http: HttpTestingController;
  const adresse = urlApi('/api/usagers/u-1/dossier');
  const raison =
    "Cet usager relève d'une équipe dont vous n'êtes pas membre : votre rôle limite cette lecture aux usagers de vos équipes.";

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceDossier);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function charger(reponse: object | null, statut = 200): Promise<void> {
    const chargement = service.charger('u-1');
    const requete = http.expectOne(adresse);
    if (statut === 200) {
      requete.flush(reponse);
    } else {
      requete.flush(reponse, { status: statut, statusText: 'Refus' });
    }
    await chargement;
  }

  it('rend le dossier lu, sans refus', async () => {
    await charger({ codeProtocole: 'MPOC-STD' });

    expect(service.dossier()).toEqual({ codeProtocole: 'MPOC-STD' } as unknown as Dossier);
    expect(service.refus()).toBeNull();
    expect(service.estIntrouvable()).toBeFalse();
    expect(service.enChargement()).toBeFalse();
  });

  it('garde la raison d’un refus du serveur', async () => {
    await charger({ title: 'Accès refusé', status: 403, detail: raison }, 403);

    expect(service.refus()).toBe(raison);
    expect(service.dossier()).toBeNull();
  });

  it('dit un refus sans raison en termes généraux', async () => {
    await charger({ title: 'Accès refusé', status: 403 }, 403);

    expect(service.refus()).toBe("Votre habilitation ne permet pas d'ouvrir ce dossier.");
  });

  it('ne prend pas une absence pour un refus, et oublie le refus précédent', async () => {
    await charger({ detail: raison }, 403);
    await charger({ detail: 'Aucun suivi.' }, 404);

    expect(service.refus()).toBeNull();
    expect(service.estIntrouvable()).toBeTrue();
  });
});
