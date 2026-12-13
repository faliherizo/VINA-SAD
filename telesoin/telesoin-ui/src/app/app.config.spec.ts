import { formatDate } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, Routes } from '@angular/router';

import { configurationApplication } from './app.config';
import { routes } from './app.routes';
import { RenduCartographique } from './fonctionnalites/planification/cartographie/rendu-cartographique';
import { RenduMapLibre } from './fonctionnalites/planification/cartographie/rendu-maplibre';
import { gardeAuthentification } from './noyau/garde-authentification';
import { gardeEcranOuvert } from './noyau/garde-ecran-ouvert';

/** Assemblage de l'application : français canadien, routes montées, et aucun écran ouvert sans garde. */
describe('Assemblage de l’application', () => {
  beforeEach(() => TestBed.configureTestingModule({ providers: configurationApplication.providers }));

  it('met les dates en forme en français canadien', () => {
    expect(TestBed.inject(LOCALE_ID)).toBe('fr-CA');
    expect(formatDate('2026-11-20T12:00:00', 'd MMMM y', 'fr-CA')).toBe('20 novembre 2026');
  });

  it('monte les routes, le client HTTP et le rendu cartographique', () => {
    expect(TestBed.inject(Router).config).toEqual(routes);
    expect(TestBed.inject(HttpClient)).toBeTruthy();
    expect(TestBed.inject(RenduCartographique)).toBeInstanceOf(RenduMapLibre);
  });

  describe('les routes', () => {
    /**
     * Lus sans session, par décision écrite à leur déclaration : la vitrine, la connexion, l'activation du compte du
     * portail, la demande d'accès au portail par l'usager (US-650) et son « mot de passe oublié » (US-645), l'accusé de
     * clôture.
     */
    const PUBLIQUES = ['', 'connexion', 'activation', 'demande-d-acces', 'mot-de-passe-oublie', 'fin-de-contrat'];
    const ecrans: Routes = routes.filter((route) => route.redirectTo === undefined);

    it('n’ouvrent sans session que les écrans publics énumérés', () => {
      expect(ecrans.filter((route) => !route.canActivate?.includes(gardeAuthentification)).map((route) => route.path))
        .toEqual(PUBLIQUES);
    });

    it('vérifient d’abord la session, en dernier que le serveur ouvre l’écran', () => {
      for (const route of ecrans.filter((candidate) => candidate.canActivate)) {
        expect(route.canActivate![0]).withContext(route.path!).toBe(gardeAuthentification);
        expect(route.canActivate!.at(-1)).withContext(route.path!).toBe(gardeEcranOuvert);
      }
    });

    it('nomment chaque écran, ne déclarent aucun chemin deux fois, et renvoient l’inconnu à l’accueil', () => {
      expect(ecrans.filter((route) => !route.title).map((route) => route.path)).toEqual([]);
      const chemins = routes.map((route) => route.path);
      expect(chemins.filter((chemin, rang) => chemins.indexOf(chemin) !== rang)).toEqual([]);
      expect(routes.at(-1)).toEqual({ path: '**', redirectTo: 'accueil' });
    });
  });
});
