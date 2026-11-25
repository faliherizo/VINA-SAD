import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ConsigneSignalee, ConsignesSignalees } from '../../partage/consignes-signalees';
import { Notifications } from '../../noyau/notifications';
import { Choix } from '../organisation/service-organisation';
import { EquipeDePlanification, ServicePlanification } from './service-planification';
import { AnomaliesDePlanification } from './anomalies-de-planification';
import { RouteExecutee } from './route-executee';
import { MOTIF_DE_TRANSFERT } from './service-continuite';
import { CarteDesRoutes } from './cartographie/carte-des-routes';
import { COULEURS_DES_ROUTES } from './cartographie/donnees-de-la-carte';
import { ARCHIVE_DU_FOND_DE_CARTE } from './cartographie/rendu-cartographique';

export interface VueEtape {
  readonly occurrence: string;
  readonly lieu: string | null;
  readonly arrivee: string;
  readonly depart: string;
  readonly trajetMinutes: number;
  readonly distanceKm: number;
  readonly latitude: number;
  readonly longitude: number;
  /** Les consignes de sécurité en vigueur de l'usager visité (critère 3.5, ADR-0051). */
  readonly consignes?: readonly ConsigneSignalee[];
}

export interface VueRoute {
  readonly intervenant: string;
  readonly departLatitude: number;
  readonly departLongitude: number;
  readonly etapes: readonly VueEtape[];
  readonly distanceKm: number;
  readonly trajetMinutes: number;
  /** Tracé sur le réseau routier, polyligne encodée de précision 5 (ADR-0104); absent d'un plan antérieur au tracé. */
  readonly trace?: string | null;
}

export interface VuePlan {
  readonly identifiant: string;
  readonly equipe: string;
  readonly jour: string;
  readonly version: number;
  readonly origine: string;
  readonly par: string;
  readonly le: string;
  readonly routes: readonly VueRoute[];
  readonly nonAffectees: readonly { occurrence: string; lieu: string | null; raison: string; enClair: string }[];
  readonly verrous: Readonly<Record<string, string>>;
}

/** Ce que l'application du plan a changé aux assignations, et ce qu'elle a laissé tel quel (critère 6.5). */
export interface VueApplication {
  readonly version: number;
  readonly changements: readonly { occurrence: string; sortant: string | null; entrant: string }[];
  readonly maintenues: readonly { occurrence: string; intervenant: string; raison: string; enClair: string }[];
  readonly avertissementsAcceptes: readonly { intervenant: string; libelle: string }[];
  readonly avisEmis: number;
}

/** Une route dessinée : ses points projetés dans le cadre de la carte, son numéro de séquence et sa couleur. */
interface Trace {
  readonly intervenant: string;
  readonly couleur: string;
  readonly points: string;
  readonly depart: { x: number; y: number };
  readonly etapes: readonly { x: number; y: number; rang: number }[];
}

const LARGEUR = 640;
const HAUTEUR = 360;
const MARGE = 24;

/**
 * Routes d'une équipe pour un jour (critères 6.1, 6.2, 6.3, 6.5, 6.6, 6.7; ADR-0062). Le répartiteur lance
 * l'optimisation, lit chaque route — la séquence, les heures prévues, les trajets et les distances —, la voit sur une
 * carte (fond de carte de l'environnement s'il est configuré, ADR-0097; sinon un schéma) dont le tableau est
 * l'alternative textuelle, verrouille une intervention chez un intervenant et relance,
 * réaffecte avec un motif, et lit les interventions qu'aucune route n'a pu accueillir, avec leur raison.
 */
@Component({
  selector: 'ts-routes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnomaliesDePlanification, CarteDesRoutes, ConsignesSignalees, DatePipe, DecimalPipe, RouteExecutee],
  template: `
    <h1>Routes de l'équipe</h1>
    <p class="introduction">
      Chaque version du plan est conservée : une optimisation, une relance après verrouillage ou une réaffectation
      motivée en ajoute une, sans effacer la précédente.
    </p>

    <section class="ts-carte" aria-labelledby="titre-choix">
      <div class="ts-carte__entete"><h2 id="titre-choix">Équipe et jour</h2></div>
      <form class="ts-carte__corps grille" (submit)="$event.preventDefault(); lire()">
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="routes-equipe">Équipe</label>
          <select id="routes-equipe" class="ts-champ__controle" (change)="equipe.set($any($event.target).value)">
            @for (choix of equipes(); track choix.identifiant) {
              <option [value]="choix.identifiant" [selected]="choix.identifiant === equipe()">{{ choix.libelle }}</option>
            }
          </select>
        </div>
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="routes-jour">Jour</label>
          <input id="routes-jour" type="date" class="ts-champ__controle" [value]="jour()" (input)="jour.set($any($event.target).value)" />
        </div>
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="routes-motif">Motif de réaffectation (facultatif)</label>
          <input id="routes-motif" class="ts-champ__controle" maxlength="500" [value]="motif()"
                 (input)="motif.set($any($event.target).value)" aria-describedby="routes-motif-aide" />
          <p id="routes-motif-aide" class="precision">Absence, urgence ou imprévu : la nouvelle version le dira.</p>
        </div>
        <div class="actions">
          <button type="submit" class="ts-bouton" [disabled]="!equipe()">Lire le plan</button>
          <button type="button" class="ts-bouton ts-bouton--principal" [disabled]="!equipe() || enCours()" (click)="optimiser()">
            {{ plan() ? 'Relancer l’optimisation' : 'Optimiser les routes' }}
          </button>
        </div>
      </form>
    </section>

    <ts-anomalies-de-planification [equipe]="equipe()" />

    @if (plan(); as p) {
      <p role="status" class="etat">
        Version {{ p.version }} — {{ p.origine }}, par {{ p.par }} le {{ p.le | date: 'medium' }}.
        {{ p.routes.length }} route(s), {{ p.nonAffectees.length }} intervention(s) non affectée(s).
      </p>

      <section class="ts-carte" aria-labelledby="titre-application">
        <div class="ts-carte__entete"><h2 id="titre-application">Appliquer le plan aux assignations</h2></div>
        <form class="ts-carte__corps grille" (submit)="$event.preventDefault(); appliquer()">
          <p class="precision plein">
            Chaque intervention revient à l'intervenant de sa route; celui qui la tenait en est retiré, et chacun
            reçoit un avis. Une intervention conjointe, déjà commencée ou annulée reste telle quelle.
          </p>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="application-motif">Motif de la réaffectation</label>
            <select id="application-motif" class="ts-champ__controle" required
                    (change)="motifDApplication.set($any($event.target).value)">
              <option value="" [selected]="!motifDApplication()">Choisir un motif</option>
              @for (choix of motifs(); track choix.id) {
                <option [value]="choix.id" [selected]="choix.id === motifDApplication()">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="application-precision">Précision (facultative)</label>
            <input id="application-precision" class="ts-champ__controle" maxlength="500" [value]="precision()"
                   (input)="precision.set($any($event.target).value)" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="application-acceptation">Motif d'acceptation des avertissements</label>
            <input id="application-acceptation" class="ts-champ__controle" maxlength="512" [value]="acceptation()"
                   (input)="acceptation.set($any($event.target).value)" aria-describedby="application-acceptation-aide" />
            <p id="application-acceptation-aide" class="precision">
              Requis seulement si les contrôles d'assignation lèvent des avertissements.
            </p>
          </div>
          <div class="actions">
            <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!motifDApplication() || enCours()">
              Appliquer aux assignations
            </button>
          </div>
        </form>
        @if (resultat(); as r) {
          <div class="ts-carte__corps" role="status">
            <p>
              Version {{ r.version }} appliquée : {{ r.changements.length }} intervention(s) réaffectée(s),
              {{ r.avisEmis }} avis envoyé(s).
            </p>
            @if (r.maintenues.length) {
              <ul class="exceptions" aria-label="Interventions laissées telles quelles">
                @for (laissee of r.maintenues; track laissee.occurrence) {
                  <li><strong>{{ laissee.intervenant }}</strong> — {{ laissee.enClair }}</li>
                }
              </ul>
            }
          </div>
        }
      </section>

      <ts-route-executee [equipe]="equipe()" [jour]="jour()" />

      @if (avecFondDeCarte && p.routes.length) {
        <ts-carte-des-routes [routes]="p.routes" />
      } @else if (traces().length) {
        <figure class="ts-carte carte">
          <svg [attr.viewBox]="'0 0 ' + largeur + ' ' + hauteur" role="img"
               aria-label="Schéma des routes : chaque route part du point de service; le détail est dans le tableau qui suit.">
            <!-- Fond clair propre au schéma, quel que soit le thème : chaque tracé y contraste à plus de 4,5:1. -->
            <rect x="0" y="0" [attr.width]="largeur" [attr.height]="hauteur" fill="#f5f7fa" />
            @for (trace of traces(); track trace.intervenant) {
              <polyline [attr.points]="trace.points" fill="none" [attr.stroke]="trace.couleur" stroke-width="3" />
              <rect [attr.x]="trace.depart.x - 6" [attr.y]="trace.depart.y - 6" width="12" height="12" [attr.fill]="trace.couleur" />
              @for (etape of trace.etapes; track etape.rang) {
                <circle [attr.cx]="etape.x" [attr.cy]="etape.y" r="11" fill="#ffffff" [attr.stroke]="trace.couleur" stroke-width="3" />
                <text [attr.x]="etape.x" [attr.y]="etape.y + 4" text-anchor="middle" font-size="12" fill="#1a1a1a">{{ etape.rang }}</text>
              }
            }
          </svg>
          <figcaption class="precision">
            Schéma sans fond de carte (bac à sable) : carré, point de départ; cercles numérotés, séquence des visites.
          </figcaption>
        </figure>
      }

      @for (route of p.routes; track route.intervenant; let i = $index) {
        <section class="ts-carte" [attr.aria-labelledby]="'route-' + i">
          <div class="ts-carte__entete">
            <h2 [id]="'route-' + i">Route de {{ route.intervenant }}</h2>
            <p class="precision">{{ route.distanceKm | number: '1.1-1' }} km, {{ route.trajetMinutes }} min de trajet</p>
          </div>
          <div class="ts-carte__corps defilement">
            <table class="tableau">
              <caption class="ts-lecteur-ecran">Séquence de la route de {{ route.intervenant }}</caption>
              <thead>
                <tr><th scope="col">Rang</th><th scope="col">Lieu</th><th scope="col">Arrivée</th><th scope="col">Départ</th>
                  <th scope="col">Trajet</th><th scope="col">Distance</th><th scope="col">Verrou</th>
                  <th scope="col">Modifier</th></tr>
              </thead>
              <tbody>
                @for (etape of route.etapes; track etape.occurrence; let rang = $index) {
                  <tr>
                    <td data-intitule="Rang">{{ rang + 1 }}</td>
                    <td data-intitule="Lieu">{{ etape.lieu }}<ts-consignes-signalees [consignes]="etape.consignes ?? []" /></td>
                    <td data-intitule="Arrivée">{{ etape.arrivee | date: 'shortTime' }}</td>
                    <td data-intitule="Départ">{{ etape.depart | date: 'shortTime' }}</td>
                    <td data-intitule="Trajet">{{ etape.trajetMinutes }} min</td>
                    <td data-intitule="Distance">{{ etape.distanceKm | number: '1.1-1' }} km</td>
                    <td data-intitule="Verrou">
                      <label class="ts-lecteur-ecran" [for]="'verrou-' + etape.occurrence">Verrouiller la visite {{ rang + 1 }} chez</label>
                      <select [id]="'verrou-' + etape.occurrence" class="ts-champ__controle"
                              (change)="verrouiller(etape.occurrence, $any($event.target).value)">
                        <option value="" [selected]="!p.verrous[etape.occurrence]">Aucun verrou</option>
                        @for (membre of membres(); track membre) {
                          <option [value]="membre" [selected]="p.verrous[etape.occurrence] === membre">{{ membre }}</option>
                        }
                      </select>
                    </td>
                    <td data-intitule="Modifier">
                      <div class="actions">
                        <button type="button" class="ts-bouton ts-bouton--compact" [disabled]="rang === 0 || enCours()"
                                [attr.aria-label]="'Monter la visite ' + (rang + 1) + ' de ' + route.intervenant"
                                (click)="permuter(route, rang, rang - 1)">Monter</button>
                        <button type="button" class="ts-bouton ts-bouton--compact"
                                [disabled]="rang === route.etapes.length - 1 || enCours()"
                                [attr.aria-label]="'Descendre la visite ' + (rang + 1) + ' de ' + route.intervenant"
                                (click)="permuter(route, rang, rang + 1)">Descendre</button>
                      </div>
                      <label class="ts-lecteur-ecran" [for]="'deplacer-' + etape.occurrence">Déplacer la visite {{ rang + 1 }} vers</label>
                      <select [id]="'deplacer-' + etape.occurrence" class="ts-champ__controle" [disabled]="enCours()"
                              (change)="deplacer(etape.occurrence, $any($event.target).value)">
                        <option value="" selected>Déplacer vers…</option>
                        @for (membre of membres(); track membre) {
                          @if (membre !== route.intervenant) {
                            <option [value]="membre">{{ membre }}</option>
                          }
                        }
                      </select>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </section>
      }

      <section class="ts-carte" aria-labelledby="titre-exceptions">
        <div class="ts-carte__entete"><h2 id="titre-exceptions">Interventions non affectées</h2></div>
        <div class="ts-carte__corps">
          @if (p.nonAffectees.length === 0) {
            <p class="precision">Toutes les interventions du jour ont une route.</p>
          } @else {
            <ul class="exceptions" aria-label="Interventions non affectées">
              @for (laissee of p.nonAffectees; track laissee.occurrence) {
                <li><strong>{{ laissee.lieu ?? 'Lieu inconnu' }}</strong> — {{ laissee.enClair }}</li>
              }
            </ul>
          }
        </div>
      </section>
    } @else if (lu()) {
      <p role="status" class="etat">Aucun plan pour cette équipe ce jour-là : lancez l'optimisation.</p>
    }
  `,
  styles: `
    .introduction, .precision { color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); margin: 0; }
    .plein { grid-column: 1 / -1; }
    .grille { display: grid; grid-template-columns: repeat(auto-fit, minmax(13rem, 1fr)); gap: var(--ts-espace-3); align-items: end; }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .etat { margin: var(--ts-espace-3) 0; }
    .carte svg { width: 100%; height: auto; max-height: 24rem; }
    .defilement { overflow-x: auto; }
    .tableau { width: 100%; border-collapse: collapse; }
    .tableau th, .tableau td { text-align: left; padding: var(--ts-espace-1) var(--ts-espace-2); border-bottom: 1px solid var(--ts-bordure); }
    .exceptions { margin: 0; padding-left: var(--ts-espace-4); }
    /* Sur un écran étroit, chaque étape devient une fiche : aucun défilement horizontal, chaque valeur dit sa colonne. */
    @media (max-width: 40rem) {
      .tableau, .tableau tbody, .tableau tr, .tableau td { display: block; width: 100%; }
      .tableau thead { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); }
      .tableau tr { border-bottom: 1px solid var(--ts-bordure); padding: var(--ts-espace-2) 0; }
      .tableau td { border: 0; }
      .tableau td::before { content: attr(data-intitule) " : "; font-weight: 600; }
    }
    section, figure { margin: var(--ts-espace-3) 0; }
  `,
})
export class Routes implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly planification = inject(ServicePlanification);
  private readonly notifications = inject(Notifications);

  /** Fond de carte configuré pour l'environnement (ADR-0097); sinon, le schéma sans fond (ADR-0062). */
  protected readonly avecFondDeCarte = inject(ARCHIVE_DU_FOND_DE_CARTE) !== '';
  protected readonly largeur = LARGEUR;
  protected readonly hauteur = HAUTEUR;
  protected readonly equipes = signal<readonly EquipeDePlanification[]>([]);
  protected readonly equipe = signal('');
  protected readonly jour = signal(new Date().toISOString().slice(0, 10));
  protected readonly motif = signal('');
  protected readonly plan = signal<VuePlan | null>(null);
  protected readonly lu = signal(false);
  protected readonly enCours = signal(false);
  protected readonly motifs = signal<readonly Choix[]>([]);
  protected readonly motifDApplication = signal('');
  protected readonly precision = signal('');
  protected readonly acceptation = signal('');
  protected readonly resultat = signal<VueApplication | null>(null);
  protected readonly membres = computed(() =>
    this.equipes().find((equipe) => equipe.identifiant === this.equipe())?.membres ?? [],
  );
  protected readonly traces = computed<Trace[]>(() => {
    const plan = this.plan();
    if (!plan || plan.routes.length === 0) {
      return [];
    }
    const points = plan.routes.flatMap((route) => [
      { lat: route.departLatitude, lon: route.departLongitude },
      ...route.etapes.map((etape) => ({ lat: etape.latitude, lon: etape.longitude })),
    ]);
    const latitudes = points.map((point) => point.lat);
    const longitudes = points.map((point) => point.lon);
    const [minLat, maxLat] = [Math.min(...latitudes), Math.max(...latitudes)];
    const [minLon, maxLon] = [Math.min(...longitudes), Math.max(...longitudes)];
    const x = (lon: number) => MARGE + ((lon - minLon) / (maxLon - minLon || 1)) * (LARGEUR - 2 * MARGE);
    const y = (lat: number) => HAUTEUR - MARGE - ((lat - minLat) / (maxLat - minLat || 1)) * (HAUTEUR - 2 * MARGE);
    return plan.routes.map((route, indice) => {
      const depart = { x: x(route.departLongitude), y: y(route.departLatitude) };
      const etapes = route.etapes.map((etape, rang) => ({ x: x(etape.longitude), y: y(etape.latitude), rang: rang + 1 }));
      const trajet = [depart, ...etapes, depart].map((point) => `${point.x.toFixed(1)},${point.y.toFixed(1)}`).join(' ');
      return { intervenant: route.intervenant, couleur: COULEURS_DES_ROUTES[indice % COULEURS_DES_ROUTES.length], points: trajet, depart, etapes };
    });
  });

  async ngOnInit(): Promise<void> {
    try {
      const equipes = await this.planification.equipes();
      this.equipes.set(equipes);
      this.equipe.set(equipes[0]?.identifiant ?? '');
    } catch {
      this.equipes.set([]);
    }
    this.motifs.set(await this.planification.referentiel(MOTIF_DE_TRANSFERT).catch(() => []));
  }

  protected async lire(): Promise<void> {
    try {
      const plan = await firstValueFrom(this.http.get<VuePlan | null>(
        urlApi(`/api/planification/equipes/${encodeURIComponent(this.equipe())}/routes`), { params: { jour: this.jour() } }));
      this.plan.set(plan ?? null);
    } catch {
      this.plan.set(null);
    } finally {
      this.lu.set(true);
    }
  }

  protected async optimiser(): Promise<void> {
    this.enCours.set(true);
    try {
      const plan = await firstValueFrom(this.http.post<VuePlan>(
        urlApi(`/api/planification/equipes/${encodeURIComponent(this.equipe())}/routes/optimisation`),
        { jour: this.jour(), motif: this.motif().trim() || null }));
      this.plan.set(plan);
      this.motif.set('');
      this.notifications.succes('Routes', `Version ${plan.version} du plan : ${plan.origine.toLowerCase()}.`);
    } catch {
      // Le refus du serveur (moteur indisponible, équipe hors portée) est affiché par l'intercepteur.
    } finally {
      this.enCours.set(false);
      this.lu.set(true);
    }
  }

  /**
   * Échange deux visites d'une route (critère 6.2, ADR-0073) : l'alternative au glisser-déposer, utilisable au
   * clavier et d'un seul pointeur (WCAG 2.5.7).
   */
  protected async permuter(route: VueRoute, de: number, vers: number): Promise<void> {
    const ordre = route.etapes.map((etape) => etape.occurrence);
    [ordre[de], ordre[vers]] = [ordre[vers], ordre[de]];
    await this.modifier(route.intervenant, ordre);
  }

  /** Amène une visite à la fin de la route d'un autre intervenant; sa route d'origine se recalcule. */
  protected async deplacer(occurrence: string, vers: string): Promise<void> {
    if (!vers) {
      return;
    }
    const cible = this.plan()?.routes.find((route) => route.intervenant === vers);
    await this.modifier(vers, [...(cible?.etapes.map((etape) => etape.occurrence) ?? []), occurrence]);
  }

  private async modifier(intervenant: string, ordre: readonly string[]): Promise<void> {
    this.enCours.set(true);
    try {
      const plan = await firstValueFrom(this.http.post<VuePlan>(
        urlApi(`/api/planification/equipes/${encodeURIComponent(this.equipe())}/routes/modification`),
        { jour: this.jour(), intervenant, ordre, motif: this.motif().trim() || null }));
      this.plan.set(plan);
      this.notifications.succes('Routes', `Version ${plan.version} du plan : ${plan.origine.toLowerCase()}.`);
    } catch {
      // Le refus du serveur (fenêtre, quart ou compétence) est affiché par l'intercepteur; le plan reste tel quel.
    } finally {
      this.enCours.set(false);
    }
  }

  protected async verrouiller(occurrence: string, intervenant: string): Promise<void> {
    try {
      await firstValueFrom(this.http.post(
        urlApi(`/api/planification/equipes/${encodeURIComponent(this.equipe())}/routes/verrous`),
        { occurrence, intervenant: intervenant || null }));
      this.notifications.succes('Verrou', intervenant ? `Verrouillée chez ${intervenant} : relancez l'optimisation.`
        : 'Verrou retiré : relancez l\'optimisation.');
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  protected async appliquer(): Promise<void> {
    this.enCours.set(true);
    try {
      const resultat = await firstValueFrom(this.http.post<VueApplication>(
        urlApi(`/api/planification/equipes/${encodeURIComponent(this.equipe())}/routes/application`),
        { jour: this.jour(), motif: this.motifDApplication(), precision: this.precision().trim() || null,
          motifDAcceptation: this.acceptation().trim() || null }));
      this.resultat.set(resultat);
      this.notifications.succes('Plan appliqué',
        `${resultat.changements.length} intervention(s) réaffectée(s), ${resultat.avisEmis} avis envoyé(s).`);
    } catch {
      // Le refus du serveur (avertissements à accepter, conflit bloquant, aucun plan) est affiché par l'intercepteur.
    } finally {
      this.enCours.set(false);
    }
  }
}
