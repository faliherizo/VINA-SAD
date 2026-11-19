import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../noyau/configuration';
import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { EcransOuverts } from '../noyau/ecrans-ouverts';
import { AccesDeSoutien } from '../fonctionnalites/soutien/service-soutien';
import { BanniereDuSoutien } from './banniere-du-soutien';

/** Bandeau des accès de soutien en cours (critère 16.7 : « signalé à l'utilisateur », ADR-0037). */
describe('Bandeau des accès de soutien', () => {
  let fixture: ComponentFixture<BanniereDuSoutien>;
  let serveur: HttpTestingController;
  let ouvert: boolean | null;
  let connecte: boolean;

  const enCours: AccesDeSoutien = {
    identifiant: 'a1', etablissement: 'SQ-CN', demandeur: 'soutien.a', motif: 'M', referenceDuBillet: 'B',
    portees: [], heuresDemandees: 4, demandeLe: '2026-11-19T14:00:00Z', situation: 'EN_COURS', situationEnClair: 'En cours',
    debut: '2026-11-19T15:00:00Z', fin: '2026-11-19T19:00:00Z', echeanceLocale: '2026-11-19T14:00:00',
    fuseau: 'America/Toronto', decisions: [],
  };
  const adresse = urlApi('/api/administration/soutien/acces/en-cours');

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  async function creer(): Promise<void> {
    TestBed.configureTestingModule({
      imports: [BanniereDuSoutien],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    serveur = TestBed.inject(HttpTestingController);
    const ecrans = TestBed.inject(EcransOuverts);
    spyOn(ecrans, 'charger').and.resolveTo();
    spyOn(ecrans, 'ouvertParLeServeur').and.callFake(() => ouvert);
    spyOn(TestBed.inject(ContexteUtilisateur), 'utilisateur').and.callFake((() => (connecte ? { identifiant: 'admin' } : null)) as never);
    fixture = TestBed.createComponent(BanniereDuSoutien);
    fixture.detectChanges();
    await stabiliser();
  }

  beforeEach(() => {
    ouvert = true;
    connecte = true;
  });

  afterEach(() => serveur.verify());

  it('signale chaque accès en cours, avec son échéance et un lien vers l’écran', async () => {
    await creer();
    serveur.expectOne(adresse).flush([enCours, { ...enCours, identifiant: 'a2', demandeur: 'soutien.b' }]);
    await stabiliser();
    expect(texte()).toContain('Accès de soutien en cours');
    expect(texte()).toContain('soutien.a, jusqu’au 19 novembre 2026, 14 h 00');
    expect(texte()).toContain('soutien.b');
    expect((fixture.nativeElement as HTMLElement).querySelector('a')?.getAttribute('href')).toBe('/soutien');
  });

  it('ne montre rien sans accès en cours, ni quand la lecture échoue', async () => {
    await creer();
    serveur.expectOne(adresse).error(new ProgressEvent('panne'));
    await stabiliser();
    expect(texte().trim()).toBe('');
  });

  it('ne lit rien pour qui l’écran des accès de soutien n’est pas ouvert, ni sans identité', async () => {
    ouvert = null;
    await creer();
    serveur.expectNone(adresse);
    expect(texte().trim()).toBe('');
    TestBed.resetTestingModule();
    connecte = false;
    ouvert = true;
    await creer();
    serveur.expectNone(adresse);
  });
});
