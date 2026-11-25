import { TestBed } from '@angular/core/testing';

import { DonneesDeLaCarte } from './donnees-de-la-carte';
import {
  BibliothequesCartographiques, CHARGEUR_DES_BIBLIOTHEQUES, FIL_D_EXECUTION, RenduMapLibre, chargerLesBibliotheques,
} from './rendu-maplibre';

type Rappel = (evenement?: unknown) => void;

/** Double de la carte MapLibre : il retient ce que l'adaptateur lui demande, sans WebGL. */
class CarteSimulee {
  static derniere: CarteSimulee;
  static issue: 'load' | 'error' | 'erreur-muette' = 'load';
  readonly sources = new Map<string, unknown>();
  readonly couches: { id: string; paint?: Record<string, unknown>; layout?: Record<string, unknown> }[] = [];
  readonly images = new Map<string, { pixelRatio: number }>();
  readonly cadrages: unknown[] = [];
  readonly controles: unknown[] = [];
  readonly retraits: string[] = [];
  retiree = false;
  private readonly rappels = new Map<string, Rappel>();

  constructor(readonly options: Record<string, unknown>) {
    CarteSimulee.derniere = this;
    queueMicrotask(() => {
      if (CarteSimulee.issue === 'load') {
        this.rappels.get('load')?.();
      } else {
        this.rappels.get('error')?.(CarteSimulee.issue === 'error' ? { error: new Error('archive illisible') } : {});
      }
    });
  }

  once(evenement: string, rappel: Rappel): void { this.rappels.set(evenement, rappel); }
  off(evenement: string): void { this.rappels.delete(evenement); }
  addControl(controle: unknown): void { this.controles.push(controle); }
  addSource(id: string, source: unknown): void { this.sources.set(id, source); }
  addLayer(couche: { id: string }): void { this.couches.push(couche); }
  removeLayer(id: string): void { this.retraits.push(id); this.couches.splice(this.couches.findIndex((c) => c.id === id), 1); }
  removeSource(id: string): void { this.sources.delete(id); }
  hasImage(nom: string): boolean { return this.images.has(nom); }
  addImage(nom: string, _image: unknown, options: { pixelRatio: number }): void { this.images.set(nom, options); }
  fitBounds(emprise: unknown): void { this.cadrages.push(emprise); }
  remove(): void { this.retiree = true; }
}

class ControleSimule { constructor(readonly options: unknown) {} }
class ProtocoleSimule { readonly tile = 'lecteur-pmtiles'; }

/** Adaptateur MapLibre (ADR-0097), éprouvé contre un double de la bibliothèque : ce qu'il demande à la carte. */
describe('Rendu MapLibre de la carte des routes', () => {
  let protocoles: [string, unknown][];
  let filsDExecution: string[];
  let rendu: RenduMapLibre;
  const donnees: DonneesDeLaCarte = {
    routes: [
      { intervenant: 'inf.a', couleur: '#0b5cad', motif: [], surLeReseau: false, trace: [[-68.52, 48.45], [-68.54, 48.43], [-68.52, 48.45]],
        depart: [-68.52, 48.45], visites: 1, distanceKm: 6.4, trajetMinutes: 18 },
      { intervenant: 'inf.b', couleur: '#a2410e', motif: [3, 1.5], surLeReseau: true, trace: [[-68.52, 48.45], [-68.5, 48.47], [-68.52, 48.45]],
        depart: [-68.52, 48.45], visites: 1, distanceKm: 4, trajetMinutes: 10 },
    ],
    reperes: [
      { intervenant: 'inf.a', rang: 1, couleur: '#0b5cad', position: [-68.54, 48.43] },
      { intervenant: 'inf.b', rang: 1, couleur: '#a2410e', position: [-68.5, 48.47] },
    ],
    emprise: [[-68.54, 48.43], [-68.5, 48.47]],
  };

  beforeEach(() => {
    protocoles = [];
    filsDExecution = [];
    CarteSimulee.issue = 'load';
    const bibliotheques = {
      maplibre: {
        Map: CarteSimulee, NavigationControl: ControleSimule,
        addProtocol: (nom: string, lecteur: unknown) => protocoles.push([nom, lecteur]),
        setWorkerUrl: (adresse: string) => filsDExecution.push(adresse),
      },
      pmtiles: { Protocol: ProtocoleSimule },
    } as unknown as BibliothequesCartographiques;
    TestBed.configureTestingModule({
      providers: [RenduMapLibre, { provide: CHARGEUR_DES_BIBLIOTHEQUES, useValue: () => Promise.resolve(bibliotheques) }],
    });
    rendu = TestBed.inject(RenduMapLibre);
  });

  it('ouvre la carte sur l’archive configurée, cadrée sur les routes, sans attribution ni molette captive', async () => {
    await rendu.afficher(document.createElement('div'), '/tuiles/rimouski.pmtiles', donnees);
    const options = CarteSimulee.derniere.options;

    expect((options['style'] as { sources: { fond: { url: string } } }).sources.fond.url)
      .toBe(`pmtiles://${new URL('/tuiles/rimouski.pmtiles', document.baseURI).href}`);
    expect(options['bounds']).toEqual([-68.54, 48.43, -68.5, 48.47]);
    expect(options['attributionControl']).toBeFalse();
    expect(options['scrollZoom']).toBeFalse();
    expect((options['locale'] as Record<string, string>)['NavigationControl.ZoomIn']).toBe('Zoom avant');
    expect(CarteSimulee.derniere.controles[0]).toEqual(new ControleSimule({ showCompass: false }));
  });

  it('enregistre le lecteur PMTiles et le fil d’exécution de la même origine une seule fois', async () => {
    await rendu.afficher(document.createElement('div'), '/tuiles/rimouski.pmtiles', donnees);
    await rendu.afficher(document.createElement('div'), '/tuiles/rimouski.pmtiles', donnees);

    expect(protocoles).toEqual([['pmtiles', 'lecteur-pmtiles']]);
    expect(filsDExecution).toEqual([new URL(FIL_D_EXECUTION, document.baseURI).href]);
  });

  it('trace chaque route avec sa couleur et son motif, puis pose les départs et les visites numérotées', async () => {
    await rendu.afficher(document.createElement('div'), '/tuiles/rimouski.pmtiles', donnees);
    const carte = CarteSimulee.derniere;

    expect(carte.couches.map((couche) => couche.id)).toEqual(['route-0', 'route-1', 'reperes']);
    expect(carte.couches[0].paint).toEqual({ 'line-color': '#0b5cad', 'line-width': 4 });
    expect(carte.couches[1].paint).toEqual({ 'line-color': '#a2410e', 'line-width': 4, 'line-dasharray': [3, 1.5] });
    expect(carte.couches[2].layout?.['icon-allow-overlap']).toBeTrue();
    expect([...carte.images.keys()]).toEqual(['depart-#0b5cad', 'depart-#a2410e', 'rang-1-#0b5cad', 'rang-1-#a2410e']);
    const reperes = carte.sources.get('reperes') as { data: { features: { properties: { icone: string } }[] } };
    expect(reperes.data.features.map((point) => point.properties.icone))
      .toEqual(['depart-#0b5cad', 'depart-#a2410e', 'rang-1-#0b5cad', 'rang-1-#a2410e']);
    expect(carte.cadrages).toEqual([[-68.54, 48.43, -68.5, 48.47]]);
  });

  it('redessine un plan modifié : les anciennes couches sont retirées, les images déjà produites réemployées', async () => {
    const affichee = await rendu.afficher(document.createElement('div'), '/tuiles/rimouski.pmtiles', donnees);
    const carte = CarteSimulee.derniere;

    affichee.dessiner({ ...donnees, routes: [donnees.routes[0]], reperes: [donnees.reperes[0]], emprise: null });

    expect(carte.retraits).toEqual(['route-0', 'route-1', 'reperes']);
    expect(carte.couches.map((couche) => couche.id)).toEqual(['route-0', 'reperes']);
    expect(carte.images.size).toBe(4);
    expect(carte.cadrages.length).toBe(1);
  });

  it('n’impose aucun cadrage quand le plan n’a aucun point', async () => {
    await rendu.afficher(document.createElement('div'), '/tuiles/rimouski.pmtiles', { routes: [], reperes: [], emprise: null });

    expect(CarteSimulee.derniere.options['bounds']).toBeUndefined();
    expect(CarteSimulee.derniere.cadrages).toEqual([]);
  });

  it('rejette et libère la carte quand le fond est illisible avant son chargement', async () => {
    CarteSimulee.issue = 'error';

    await expectAsync(rendu.afficher(document.createElement('div'), '/tuiles/absente.pmtiles', donnees))
      .toBeRejectedWithError('archive illisible');
    expect(CarteSimulee.derniere.retiree).toBeTrue();
  });

  it('rejette avec une raison lisible quand MapLibre ne dit rien de l’erreur', async () => {
    CarteSimulee.issue = 'erreur-muette';

    await expectAsync(rendu.afficher(document.createElement('div'), '/tuiles/rimouski.pmtiles', donnees))
      .toBeRejectedWithError('Fond de carte illisible.');
  });

  it('libère la carte à sa destruction', async () => {
    const affichee = await rendu.afficher(document.createElement('div'), '/tuiles/rimouski.pmtiles', donnees);

    affichee.detruire();

    expect(CarteSimulee.derniere.retiree).toBeTrue();
  });

  it('charge à la demande MapLibre et le lecteur PMTiles réels', async () => {
    const { maplibre, pmtiles } = await chargerLesBibliotheques();

    expect(typeof maplibre.Map).toBe('function');
    expect(typeof maplibre.addProtocol).toBe('function');
    expect(typeof pmtiles.Protocol).toBe('function');
  });
});

describe('Chargeur des bibliothèques cartographiques', () => {
  it('charge par défaut les bibliothèques réelles, à la demande', () => {
    TestBed.configureTestingModule({});

    expect(TestBed.inject(CHARGEUR_DES_BIBLIOTHEQUES)).toBe(chargerLesBibliotheques);
  });
});
