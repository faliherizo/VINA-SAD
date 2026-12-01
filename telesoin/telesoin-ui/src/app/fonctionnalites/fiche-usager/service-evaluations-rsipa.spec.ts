import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { EvaluationsRsipa, ServiceEvaluationsRsipa } from './service-evaluations-rsipa';

/** Addenda 1, Q13 (ADR-0177) : les évaluations du RSIPA de l'usager se lisent à son adresse. */
describe('Service des évaluations du RSIPA', () => {
  it('lit les évaluations versées au dossier de l’usager', async () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const service = TestBed.inject(ServiceEvaluationsRsipa);
    const http = TestBed.inject(HttpTestingController);
    const vue: EvaluationsRsipa = { usager: 'u 1', evaluations: [] };

    const lues = service.lire('u 1');
    http.expectOne(urlApi('/api/registre-usagers/u%201/evaluations-rsipa')).flush(vue);

    expect(await lues).toEqual(vue);
    http.verify();
  });
});
