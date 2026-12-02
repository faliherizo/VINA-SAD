import { Component } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { ContexteUtilisateur, Role } from './contexte-utilisateur';
import { EcransOuverts } from './ecrans-ouverts';
import { NavigationOfferte, titreDeLaRubrique } from './navigation-offerte';

@Component({ template: '' })
class Vide {}

/** US-568 (ADR-0181) : ce que la navigation offre, rangé en rubriques, et où l'on se trouve. */
describe('Navigation offerte', () => {
  let navigation: NavigationOfferte;
  let contexte: ContexteUtilisateur;
  let offertsParLeServeur: ReadonlySet<string> | null;

  function connecter(...roles: Role[]): void {
    contexte.definir({ identifiant: 'u', nomAffichage: 'Julie Tremblay', etablissement: 'E', nomEtablissement: 'CISSS', roles });
  }

  beforeEach(() => {
    offertsParLeServeur = null;
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: 'cohorte', title: 'Cohorte suivie — VINA TÉLÉSOIN', component: Vide },
          { path: 'usagers/:id/fiche', title: 'Une fiche', component: Vide },
          { path: 'demandes', component: Vide },
        ]),
      ],
    });
    navigation = TestBed.inject(NavigationOfferte);
    contexte = TestBed.inject(ContexteUtilisateur);
    spyOn(TestBed.inject(EcransOuverts), 'ouvertParLeServeur').and.callFake((chemin: string) =>
      offertsParLeServeur === null ? null : offertsParLeServeur.has(chemin));
  });

  it('n’offre aucune rubrique sans identité', () => {
    expect(navigation.rubriques()).toEqual([]);
    expect(navigation.rail()).toEqual([]);
    expect(navigation.administration()).toBeNull();
    expect(navigation.aPropos()).toBeNull();
    expect(navigation.groupes()).toEqual([]);
  });

  it('range l’offre de l’intervenante : sa journée, ses rubriques, l’administration en bas, l’à-propos au compte', () => {
    connecter('ROLE_TS_INTERVENANT');
    expect(navigation.rail().map((rubrique) => rubrique.cle))
      .toEqual(['journee', 'demandes', 'usagers', 'agenda', 'partenaires']);
    expect(navigation.rail()[0].libelle).toBe('Ma journée');
    expect(navigation.administration()?.destinations.map((destination) => destination.chemin))
      .toEqual(['/organisation', '/horaire-des-rappels', '/parc', '/console-objets']);
    expect(navigation.aPropos()?.destinations.map((destination) => destination.chemin)).toEqual(['/nouveautes', '/demandes-de-soutien']);
    expect(navigation.estOffert('/taches')).toBeTrue();
    expect(navigation.estOffert('/exploitation')).toBeFalse();
    expect(navigation.rubrique('usagers')?.lien).toBe('/rubriques/usagers');
    expect(navigation.rubrique('indicateurs')).toBeNull();
  });

  it('nomme la première rubrique selon le rôle : coordination, ou accueil', () => {
    connecter('ROLE_TS_PILOTAGE');
    expect(navigation.rail()[0].libelle).toBe('Coordination');
    expect(navigation.rail().length).toBe(7);
    connecter('ROLE_TS_USAGER');
    expect(navigation.rail()[0].libelle).toBe('Accueil');
    expect(navigation.rail()[0].destinations.map((destination) => destination.chemin)).toEqual(['/mon-suivi', '/messagerie']);
  });

  it('suit le serveur, maître de l’offre : une rubrique dont rien n’est offert disparaît', () => {
    connecter('ROLE_TS_INTERVENANT');
    offertsParLeServeur = new Set(['/demandes', '/registre-usagers']);
    // Le signal d'identité recompose la navigation; la réponse du serveur est lue au calcul.
    connecter('ROLE_TS_INTERVENANT');
    expect(navigation.rail().map((rubrique) => rubrique.cle)).toEqual(['journee', 'demandes', 'usagers']);
    expect(navigation.rubrique('usagers')?.lien).toBe('/registre-usagers');
    expect(navigation.administration()).toBeNull();
  });

  it('donne chaque destination une fois, avec le libellé de son groupe', () => {
    connecter('ROLE_TS_INTERVENANT', 'ROLE_TS_USAGER');
    const messagerie = navigation.rubrique('journee')?.destinations.filter((destination) => destination.chemin === '/messagerie');
    expect(messagerie?.length).toBe(1);
    expect(messagerie?.[0].groupe).toBe('Mon suivi');
  });

  it('suit l’adresse et nomme la page courante au bout du fil d’Ariane', async () => {
    connecter('ROLE_TS_INTERVENANT');
    const visite = await RouterTestingHarness.create('/cohorte');
    expect(navigation.adresse()).toBe('/cohorte');
    expect(navigation.rubriqueCourante()?.cle).toBe('usagers');
    expect(navigation.filDAriane()).toEqual([
      { libelle: 'Usagers', lien: '/rubriques/usagers' },
      { libelle: 'Cohorte suivie', lien: null },
    ]);

    await visite.navigateByUrl('/usagers/u-1/fiche');
    expect(navigation.filDAriane().at(-1)).toEqual({ libelle: 'Une fiche', lien: null });

    await visite.navigateByUrl('/demandes');
    expect(navigation.filDAriane()).toEqual([]);
  });

  it('titre la page d’atterrissage du nom de la rubrique', () => {
    connecter('ROLE_TS_INTERVENANT');
    expect(titreDeLaRubrique('usagers', navigation)).toBe('Usagers — VINA TÉLÉSOIN');
    expect(titreDeLaRubrique('inconnue', navigation)).toBe('VINA TÉLÉSOIN');
  });
});
