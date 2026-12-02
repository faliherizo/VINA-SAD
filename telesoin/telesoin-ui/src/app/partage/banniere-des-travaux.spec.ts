import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { CodeDeLangue } from '../noyau/langues';
import { LibellesDeLInterface } from '../noyau/libelles';
import { SANS_ANNONCE } from '../noyau/sans-annonce';
import { TravauxAnnonces } from '../fonctionnalites/exploitation/service-travaux-planifies';
import { BanniereDesTravaux } from './banniere-des-travaux';

/** Bandeau des travaux planifiés (Devis 14.8, 17.1; US-586). */
describe('Bandeau des travaux planifiés', () => {
  let fixture: ComponentFixture<BanniereDesTravaux>;
  let serveur: HttpTestingController;
  let connecte: boolean;
  const langue = signal<CodeDeLangue>('fr');

  const aVenir: TravauxAnnonces = {
    identifiant: 't1', environnement: 'PRODUCTION', debut: '2027-02-14T07:00:00Z', fin: '2027-02-14T09:00:00Z',
    motif: 'Mise à niveau de la base', motifEnAnglais: 'Database upgrade', enCours: false,
  };
  const enCours: TravauxAnnonces = { ...aVenir, identifiant: 't2', motif: 'Correctif de sécurité', motifEnAnglais: null, enCours: true };
  const adresse = urlApi('/api/travaux-annonces');

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function racine(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function texte(): string {
    return racine().textContent?.replace(/\s+/g, ' ') ?? '';
  }

  async function creer(): Promise<void> {
    TestBed.configureTestingModule({
      imports: [BanniereDesTravaux],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    serveur = TestBed.inject(HttpTestingController);
    spyOn(TestBed.inject(ContexteUtilisateur), 'utilisateur').and.callFake((() => (connecte ? { identifiant: 'inf' } : null)) as never);
    spyOn(TestBed.inject(LibellesDeLInterface), 'langueServie').and.callFake((() => langue()) as never);
    fixture = TestBed.createComponent(BanniereDesTravaux);
    fixture.detectChanges();
    await stabiliser();
  }

  beforeEach(() => {
    connecte = true;
    langue.set('fr');
  });

  afterEach(() => serveur.verify());

  it('annonce chaque fenêtre, en cours ou à venir, avec son motif, sans prolonger la session ni annoncer d’échec', async () => {
    await creer();
    const requete = serveur.expectOne(adresse);
    expect(requete.request.context.get(SANS_ANNONCE)).toBeTrue();
    requete.flush([enCours, aVenir]);
    await stabiliser();

    expect(racine().querySelector('[role="status"]')).not.toBeNull();
    expect(texte()).toContain('Maintenance en cours');
    expect(texte()).toContain('Travaux planifiés');
    expect(texte()).toContain('Correctif de sécurité');
    expect(texte()).toContain('Mise à niveau de la base');
    expect(racine().querySelector('[lang]')).toBeNull();
  });

  it('montre le motif anglais dans l’interface anglaise, et signale la langue du motif resté en français', async () => {
    langue.set('en');
    await creer();
    serveur.expectOne(adresse).flush([aVenir, enCours]);
    await stabiliser();

    expect(texte()).toContain('Database upgrade');
    expect(texte()).not.toContain('Mise à niveau de la base');
    const enFrancais = racine().querySelectorAll('[lang="fr"]');
    expect(enFrancais.length).toBe(1);
    expect(enFrancais[0]!.textContent).toBe('Correctif de sécurité');
  });

  it('ne montre rien sans travaux annoncés, ni quand la lecture échoue', async () => {
    await creer();
    serveur.expectOne(adresse).flush([]);
    await stabiliser();
    expect(texte().trim()).toBe('');
    TestBed.resetTestingModule();
    await creer();
    serveur.expectOne(adresse).error(new ProgressEvent('panne'));
    await stabiliser();
    expect(texte().trim()).toBe('');
  });

  it('ne lit rien sans identité', async () => {
    connecte = false;
    await creer();
    serveur.expectNone(adresse);
    expect(texte().trim()).toBe('');
  });
});
