import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import {
  LienDActivation,
  ServiceActivation,
  demandeDuFragment,
  issueParLIdentiteNumerique,
  jetonDuFragment,
  motifDEchec,
} from './service-activation';

/** US-643 — le jeton pris au fragment, les trois adresses publiques, et ce que dit chaque échec. */
describe('Activation du compte : service', () => {
  const JETON = 'AbCdEfGhIjKlMnOpQrStUvWxYz0123456789-_abcde';

  describe('le jeton du fragment', () => {
    it('se lit au fragment, avec ou sans dièse', () => {
      expect(jetonDuFragment(`#jeton=${JETON}`)).toBe(JETON);
      expect(jetonDuFragment(`jeton=${JETON}`)).toBe(JETON);
    });

    it('manque, ou n’a pas la forme d’un jeton émis : rien', () => {
      expect(jetonDuFragment('')).toBeNull();
      expect(jetonDuFragment('#autre=1')).toBeNull();
      expect(jetonDuFragment('#jeton=court')).toBeNull();
      expect(jetonDuFragment('#jeton=<script>alert(1)</script>aaaaaaaaaa')).toBeNull();
    });

    it('est effacé de l’adresse et de l’historique une fois lu', () => {
      const depart = location.pathname + location.search;
      history.replaceState(history.state, '', `${depart}#jeton=${JETON}`);

      expect(TestBed.inject(LienDActivation).prendreLeJeton()).toBe(JETON);
      expect(location.hash).toBe('');
      expect(location.pathname + location.search).toBe(depart);
    });

    it('US-650 : le lien d’une demande de l’usager se dit sans code, et seulement lui', () => {
      expect(demandeDuFragment(`#jeton=${JETON}&demande=1`)).toBeTrue();
      expect(demandeDuFragment(`#jeton=${JETON}`)).toBeFalse();
      expect(demandeDuFragment(`#jeton=${JETON}&demande=oui`)).toBeFalse();

      const depart = location.pathname + location.search;
      history.replaceState(history.state, '', `${depart}#jeton=${JETON}&demande=1`);
      const lien = TestBed.inject(LienDActivation);
      expect(lien.prendreLeJeton()).toBe(JETON);
      expect(lien.sansCode).toBeTrue();
      expect(location.hash).toBe('');
    });

    it('sans fragment, l’adresse reste telle quelle', () => {
      const depart = location.href;
      expect(TestBed.inject(LienDActivation).prendreLeJeton()).toBeNull();
      expect(location.href).toBe(depart);
    });
  });

  describe('le motif d’un échec', () => {
    const reponse = (status: number, error: unknown = null) => new HttpErrorResponse({ status, error });

    it('distingue le frein, l’injoignable et la politique; tout le reste est le même refus', () => {
      expect(motifDEchec(reponse(429))).toBe('trop-d-essais');
      expect(motifDEchec(reponse(0))).toBe('injoignable');
      expect(motifDEchec(reponse(503))).toBe('injoignable');
      expect(motifDEchec(new Error('réseau'))).toBe('injoignable');
      expect(motifDEchec(reponse(422, { detail: 'Le mot de passe compte au moins 14 caractères.' }))).toBe('politique');
      expect(motifDEchec(reponse(422, {}))).toBe('refus');
      expect(motifDEchec(reponse(403, { detail: 'Activation impossible.' }))).toBe('refus');
      expect(motifDEchec(reponse(400))).toBe('refus');
    });
  });

  describe('les adresses', () => {
    let http: HttpTestingController;
    let service: ServiceActivation;

    beforeEach(() => {
      TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
      http = TestBed.inject(HttpTestingController);
      service = TestBed.inject(ServiceActivation);
    });

    afterEach(() => http.verify());

    it('active, amorce et confirme sans annonce de l’intercepteur', async () => {
      const demande = { jeton: JETON, code: 'ABCD2345', dateDeNaissance: '1948-05-31', motDePasse: 'x'.repeat(12) };
      const active = service.activer(demande);
      const requete = http.expectOne(urlApi('/api/activation'));
      expect(requete.request.method).toBe('POST');
      expect(requete.request.body).toEqual(demande);
      expect(requete.request.context.get(SANS_ANNONCE)).toBeTrue();
      requete.flush({ identifiant: 'abcd-ef23-gh', nature: 'USAGER', secondFacteur: 'PROPOSE' });
      expect((await active).identifiant).toBe('abcd-ef23-gh');

      const amorce = service.amorcerLeSecondFacteur();
      const premiere = http.expectOne(urlApi('/api/activation/second-facteur'));
      expect(premiere.request.context.get(SANS_ANNONCE)).toBeTrue();
      premiere.flush({ secret: 'JBSWY3DPEHPK3PXP', adresseOtpauth: 'otpauth://totp/x?secret=JBSWY3DPEHPK3PXP' });
      expect((await amorce).secret).toBe('JBSWY3DPEHPK3PXP');

      const confirmation = service.confirmerLeSecondFacteur('123456');
      const seconde = http.expectOne(urlApi('/api/activation/second-facteur/confirmation'));
      expect(seconde.request.body).toEqual({ code: '123456' });
      expect(seconde.request.context.get(SANS_ANNONCE)).toBeTrue();
      seconde.flush(['AAAA-BBBB']);
      expect(await confirmation).toEqual(['AAAA-BBBB']);
    });

    it('US-649 : part par l’identité numérique avec la preuve seule, sans mot de passe ni annonce', async () => {
      const preuve = { jeton: JETON, code: 'ABCD2345', dateDeNaissance: '1948-05-31' };
      const depart = service.partirParLIdentiteNumerique(preuve);
      const requete = http.expectOne(urlApi('/api/activation/identite-numerique'));
      expect(requete.request.method).toBe('POST');
      expect(requete.request.body).toEqual(preuve);
      expect(requete.request.context.get(SANS_ANNONCE)).toBeTrue();
      requete.flush({ adresse: 'https://citoyen/autoriser' });
      expect(await depart).toBe('https://citoyen/autoriser');
    });
  });

  describe('l’issue d’un retour de l’identité numérique (US-649)', () => {
    it('se lit telle quelle si elle est connue; toute autre valeur est un refus; absente, rien', () => {
      for (const issue of ['activee', 'garantie-insuffisante', 'deja-liee', 'non-offerte', 'refus'] as const) {
        expect(issueParLIdentiteNumerique(issue)).toBe(issue);
      }
      expect(issueParLIdentiteNumerique('<script>')).toBe('refus');
      expect(issueParLIdentiteNumerique(null)).toBeNull();
    });
  });
});
