import { DOCUMENT, Injectable, InjectionToken, inject } from '@angular/core';
import type { Map as CarteMapLibre } from 'maplibre-gl';

import { DonneesDeLaCarte } from './donnees-de-la-carte';
import { DENSITE_DES_REPERES, imageDuDepart, imageDuRepere } from './repere-de-visite';
import { CarteAffichee, RenduCartographique } from './rendu-cartographique';
import { styleDuFondDeCarte } from './style-du-fond-de-carte';
import { libellesDeLEcran } from '../../../noyau/libelles';
import { LIBELLES_RENDU_MAPLIBRE } from './libelles-rendu-maplibre';

/** Ce que l'adaptateur emploie des deux bibliothèques : le strict nécessaire, pour qu'un double s'y substitue. */
export interface BibliothequesCartographiques {
  readonly maplibre: Pick<typeof import('maplibre-gl'), 'Map' | 'NavigationControl' | 'addProtocol' | 'setWorkerUrl'>;
  readonly pmtiles: Pick<typeof import('pmtiles'), 'Protocol'>;
}

/**
 * Charge MapLibre et le lecteur PMTiles à la demande : un million d'octets que seul l'écran des routes emploie, hors du
 * paquet initial de l'application.
 */
export async function chargerLesBibliotheques(): Promise<BibliothequesCartographiques> {
  const [maplibre, pmtiles] = await Promise.all([import('maplibre-gl'), import('pmtiles')]);
  return { maplibre, pmtiles };
}

export const CHARGEUR_DES_BIBLIOTHEQUES = new InjectionToken<() => Promise<BibliothequesCartographiques>>(
  'chargeur des bibliothèques cartographiques', { providedIn: 'root', factory: () => chargerLesBibliotheques });

/**
 * Fil d'exécution de MapLibre, copié avec les ressources de l'application (`angular.json`) : servi par la même origine,
 * il respecte la politique de contenu sans y ouvrir « blob: » ni « data: ».
 */
export const FIL_D_EXECUTION = 'assets/cartographie/maplibre-gl-worker.mjs';

const MARGE_D_EMPRISE = 40;

/**
 * Rendu des routes avec MapLibre GL JS sur un fond de carte PMTiles (ADR-0097). Les tuiles sont lues par le protocole
 * « pmtiles:// », en requêtes de plage HTTP sur l'adresse configurée : aucun serveur de tuiles, aucun service tiers.
 */
@Injectable()
export class RenduMapLibre extends RenduCartographique {
  private readonly charger = inject(CHARGEUR_DES_BIBLIOTHEQUES);
  private readonly document = inject(DOCUMENT);
  private protocoleEnregistre = false;
  private readonly t = libellesDeLEcran(LIBELLES_RENDU_MAPLIBRE, { annonce: false });

  /** Libellés des commandes de la carte, dans la langue servie. */
  private libelles(): Record<string, string> {
    return {
      'Map.Title': this.t('ecran.rendu-maplibre.titre'),
      'NavigationControl.ZoomIn': this.t('ecran.rendu-maplibre.zoom-avant'),
      'NavigationControl.ZoomOut': this.t('ecran.rendu-maplibre.zoom-arriere'),
      'NavigationControl.ResetBearing': this.t('ecran.rendu-maplibre.orienter-au-nord'),
    };
  }

  async afficher(conteneur: HTMLElement, archive: string, donnees: DonneesDeLaCarte): Promise<CarteAffichee> {
    const { maplibre, pmtiles } = await this.charger();
    this.enregistrerLeProtocole(maplibre, pmtiles);
    const carte = new maplibre.Map({
      container: conteneur,
      style: styleDuFondDeCarte(new URL(archive, this.document.baseURI).href),
      bounds: donnees.emprise ? [...donnees.emprise[0], ...donnees.emprise[1]] : undefined,
      fitBoundsOptions: { padding: MARGE_D_EMPRISE },
      attributionControl: false,
      // La molette fait défiler la page, non la carte : elle ne piège pas la lecture de l'écran.
      scrollZoom: false,
      dragRotate: false,
      pitchWithRotate: false,
      touchPitch: false,
      locale: this.libelles(),
    });
    carte.addControl(new maplibre.NavigationControl({ showCompass: false }), 'top-right');
    await new Promise<void>((resolution, rejet) => {
      // Seule une erreur d'avant le chargement compromet la carte; une tuile manquante ensuite laisse les routes lisibles.
      const echec = (evenement: { error?: { message: string } }) => {
        carte.remove();
        rejet(new Error(evenement.error?.message ?? 'Fond de carte illisible.'));
      };
      carte.once('error', echec);
      carte.once('load', () => {
        carte.off('error', echec);
        resolution();
      });
    });
    const dessin = new DessinDesRoutes(carte, this.document);
    dessin.dessiner(donnees);
    return { dessiner: (nouvelles) => dessin.dessiner(nouvelles), detruire: () => carte.remove() };
  }

  private enregistrerLeProtocole(maplibre: BibliothequesCartographiques['maplibre'],
    pmtiles: BibliothequesCartographiques['pmtiles']): void {
    if (this.protocoleEnregistre) {
      return;
    }
    maplibre.setWorkerUrl(new URL(FIL_D_EXECUTION, this.document.baseURI).href);
    maplibre.addProtocol('pmtiles', new pmtiles.Protocol().tile);
    this.protocoleEnregistre = true;
  }
}

/** Couches des routes posées sur le fond : un tracé par route, puis les départs et les visites numérotées. */
class DessinDesRoutes {
  private couches: string[] = [];

  constructor(private readonly carte: CarteMapLibre, private readonly document: Document) {}

  dessiner(donnees: DonneesDeLaCarte): void {
    this.retirer();
    donnees.routes.forEach((route, indice) => {
      const identifiant = `route-${indice}`;
      this.carte.addSource(identifiant, {
        type: 'geojson',
        data: { type: 'Feature', properties: {}, geometry: { type: 'LineString', coordinates: route.trace.map((p) => [...p]) } },
      });
      this.carte.addLayer({
        id: identifiant, type: 'line', source: identifiant,
        layout: { 'line-cap': 'round', 'line-join': 'round' },
        paint: { 'line-color': route.couleur, 'line-width': 4, ...(route.motif.length ? { 'line-dasharray': [...route.motif] } : {}) },
      });
      this.couches.push(identifiant);
    });
    this.poserLesReperes(donnees);
    if (donnees.emprise) {
      this.carte.fitBounds([...donnees.emprise[0], ...donnees.emprise[1]], { padding: MARGE_D_EMPRISE, animate: false });
    }
  }

  private poserLesReperes(donnees: DonneesDeLaCarte): void {
    const points = [
      ...donnees.routes.map((route) => ({ icone: this.image(`depart-${route.couleur}`, () => imageDuDepart(route.couleur, this.document)),
        position: route.depart })),
      ...donnees.reperes.map((repere) => ({
        icone: this.image(`rang-${repere.rang}-${repere.couleur}`, () => imageDuRepere(repere.rang, repere.couleur, this.document)),
        position: repere.position })),
    ];
    this.carte.addSource('reperes', {
      type: 'geojson',
      data: { type: 'FeatureCollection', features: points.map(({ icone, position }) => ({
        type: 'Feature', properties: { icone }, geometry: { type: 'Point', coordinates: [...position] } })) },
    });
    this.carte.addLayer({
      id: 'reperes', type: 'symbol', source: 'reperes',
      layout: { 'icon-image': ['get', 'icone'], 'icon-allow-overlap': true, 'icon-ignore-placement': true },
    });
    this.couches.push('reperes');
  }

  private image(nom: string, produire: () => Parameters<CarteMapLibre['addImage']>[1]): string {
    if (!this.carte.hasImage(nom)) {
      this.carte.addImage(nom, produire(), { pixelRatio: DENSITE_DES_REPERES });
    }
    return nom;
  }

  private retirer(): void {
    for (const couche of this.couches) {
      this.carte.removeLayer(couche);
      this.carte.removeSource(couche);
    }
    this.couches = [];
  }
}
