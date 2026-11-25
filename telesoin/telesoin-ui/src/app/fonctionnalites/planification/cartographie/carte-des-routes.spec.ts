import { ComponentFixture, TestBed } from '@angular/core/testing';

import type { VueRoute } from '../routes';
import { CarteDesRoutes } from './carte-des-routes';
import { DonneesDeLaCarte } from './donnees-de-la-carte';
import { ARCHIVE_DU_FOND_DE_CARTE, CarteAffichee, RenduCartographique } from './rendu-cartographique';

/** Double du rendu : il retient ce que le composant lui confie, et s'ouvre quand l'essai le décide. */
class RenduSimule extends RenduCartographique {
  readonly ouvertures: { conteneur: HTMLElement; archive: string; donnees: DonneesDeLaCarte }[] = [];
  readonly dessins: DonneesDeLaCarte[] = [];
  detruite = 0;
  private ouvrir!: (carte: CarteAffichee) => void;
  private refuser!: (raison: Error) => void;

  afficher(conteneur: HTMLElement, archive: string, donnees: DonneesDeLaCarte): Promise<CarteAffichee> {
    this.ouvertures.push({ conteneur, archive, donnees });
    return new Promise((resolution, rejet) => {
      this.ouvrir = resolution;
      this.refuser = rejet;
    });
  }

  terminer(): void {
    this.ouvrir({ dessiner: (donnees) => this.dessins.push(donnees), detruire: () => this.detruite++ });
  }

  echouer(): void {
    this.refuser(new Error('WebGL indisponible'));
  }
}

/** Carte des routes (critère 6.3, ADR-0097) : légende, états, et cycle de vie de la carte. */
describe('Carte des routes', () => {
  let fixture: ComponentFixture<CarteDesRoutes>;
  let rendu: RenduSimule;
  const route = (intervenant: string, latitude: number): VueRoute => ({
    intervenant, departLatitude: 48.45, departLongitude: -68.52, distanceKm: 6.4, trajetMinutes: 18,
    etapes: [{ occurrence: `o-${intervenant}`, lieu: '12, rue des Érables', arrivee: '2026-11-24T14:00:00Z',
      depart: '2026-11-24T14:45:00Z', trajetMinutes: 9, distanceKm: 3.2, latitude, longitude: -68.54 }],
  });
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await fixture.whenStable();
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  beforeEach(async () => {
    rendu = new RenduSimule();
    TestBed.configureTestingModule({
      imports: [CarteDesRoutes],
      providers: [{ provide: RenduCartographique, useValue: rendu }, { provide: ARCHIVE_DU_FOND_DE_CARTE, useValue: '/tuiles/rimouski.pmtiles' }],
    });
    fixture = TestBed.createComponent(CarteDesRoutes);
    fixture.componentRef.setInput('routes', [route('inf.a', 48.43), route('inf.b', 48.47)]);
    fixture.detectChanges();
    await stabiliser();
  });

  it('ouvre la carte dans son conteneur, sur l’archive configurée, avec les données du plan', async () => {
    expect(rendu.ouvertures.length).toBe(1);
    expect(rendu.ouvertures[0].archive).toBe('/tuiles/rimouski.pmtiles');
    expect(rendu.ouvertures[0].conteneur).toBe(racine().querySelector<HTMLElement>('.fond')!);
    expect(rendu.ouvertures[0].donnees.routes.map((r) => r.intervenant)).toEqual(['inf.a', 'inf.b']);
    expect(racine().querySelector('figure')!.getAttribute('data-etat')).toBe('chargement');

    rendu.terminer();
    await stabiliser();

    expect(racine().querySelector('figure')!.getAttribute('data-etat')).toBe('prete');
  });

  it('légende chaque route : motif de trait, visites, distance et trajet; puis l’attribution OpenStreetMap', () => {
    const legende = racine().querySelector('ul[aria-label="Légende de la carte des routes"]')!;
    const elements = Array.from(legende.querySelectorAll('li'));

    expect(elements.length).toBe(2);
    expect(elements[0].textContent).toMatch(/Route de inf\.a — 1 visite\(s\), 6[.,]4 km, 18 min de trajet/);
    expect(elements[0].querySelector('line')!.getAttribute('stroke-dasharray')).toBeNull();
    expect(elements[1].querySelector('line')!.getAttribute('stroke-dasharray')).toBe('12 6');
    expect(elements[0].querySelector('svg')!.getAttribute('aria-hidden')).toBe('true');
    const attribution = racine().querySelector('figcaption')!;
    expect(attribution.textContent).toContain('© les contributeurs d\'OpenStreetMap');
    expect(attribution.textContent).toContain('ODbL');
    expect(attribution.querySelector('a')!.getAttribute('href')).toBe('https://www.openstreetmap.org/copyright');
  });

  it('dit pour chaque route si son trait suit les rues ou relie les visites en ligne droite (ADR-0104)', () => {
    fixture.componentRef.setInput('routes', [{ ...route('inf.a', 48.43), trace: 'o{ufH~xeaLnwH~rNozD_vJ_|B_|B' },
      route('inf.b', 48.47)]);
    fixture.detectChanges();

    const elements = Array.from(racine().querySelectorAll('ul[aria-label="Légende de la carte des routes"] li'));
    expect(elements[0].textContent).toContain('tracé par les rues');
    expect(elements[1].textContent).toContain('visites reliées en ligne droite');
  });

  it('redessine la carte ouverte quand le plan change', async () => {
    rendu.terminer();
    await stabiliser();

    fixture.componentRef.setInput('routes', [route('inf.b', 48.47)]);
    fixture.detectChanges();
    await stabiliser();

    expect(rendu.ouvertures.length).toBe(1);
    expect(rendu.dessins.at(-1)!.routes.map((r) => r.intervenant)).toEqual(['inf.b']);
  });

  it('montre le plan le plus récent quand il a changé pendant l’ouverture de la carte', async () => {
    fixture.componentRef.setInput('routes', [route('inf.b', 48.47)]);
    fixture.detectChanges();
    await stabiliser();
    expect(rendu.ouvertures.length).toBe(1);

    rendu.terminer();
    await stabiliser();

    expect(rendu.dessins.map((d) => d.routes.map((r) => r.intervenant))).toEqual([['inf.b']]);
  });

  it('ne redessine pas une carte qui montre déjà le plan', async () => {
    rendu.terminer();
    await stabiliser();

    expect(rendu.dessins).toEqual([]);
  });

  it('dit, sans masquer les tableaux, que la carte n’a pas pu être affichée', async () => {
    rendu.echouer();
    await stabiliser();

    expect(racine().querySelector('figure')!.getAttribute('data-etat')).toBe('indisponible');
    expect(racine().querySelector('[role="status"]')!.textContent).toContain('chaque route reste détaillée dans son tableau');
    expect(racine().querySelector<HTMLElement>('.fond')!.hidden).toBeTrue();
  });

  it('libère la carte quand l’écran se ferme', async () => {
    rendu.terminer();
    await stabiliser();

    fixture.destroy();

    expect(rendu.detruite).toBe(1);
  });

  it('libère aussitôt une carte qui s’ouvre après la fermeture de l’écran', async () => {
    fixture.destroy();
    rendu.terminer();
    await new Promise((resolution) => setTimeout(resolution, 0));

    expect(rendu.detruite).toBe(1);
  });
});
