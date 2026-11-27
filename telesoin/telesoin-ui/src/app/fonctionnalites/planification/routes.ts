import { DateRegionale, NombreRegional } from '../../noyau/formats-regionaux';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ConsigneSignalee, ConsignesSignalees } from '../../partage/consignes-signalees';
import { Notifications } from '../../noyau/notifications';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Choix } from '../organisation/service-organisation';
import { EquipeDePlanification, ServicePlanification } from './service-planification';
import { AnomaliesDePlanification } from './anomalies-de-planification';
import { RouteExecutee } from './route-executee';
import { MOTIF_DE_TRANSFERT } from './service-continuite';
import { CarteDesRoutes } from './cartographie/carte-des-routes';
import { COULEURS_DES_ROUTES } from './cartographie/donnees-de-la-carte';
import { ARCHIVE_DU_FOND_DE_CARTE } from './cartographie/rendu-cartographique';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_ROUTES } from './libelles-routes';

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
  /** Instant où la reprise a reconstitué le tracé d'un plan antérieur au tracé (ADR-0144); absent sinon. */
  readonly traceReconstitueLe?: string | null;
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

/** Le bilan d'un passage de la reprise des tracés (critère 6.3, ADR-0144). */
export interface VueBilanDeReprise {
  readonly identifiant: string;
  readonly declencheur: string;
  readonly statut: 'MOTEUR_ABSENT' | 'MOTEUR_EN_DEFAUT' | 'A_POURSUIVRE' | 'TERMINEE';
  readonly debut: string;
  readonly fin: string;
  readonly reconstituees: number;
  readonly sansChemin: number;
  readonly lieuxInconnus: number;
}

/** Le message de chaque statut de la reprise : il dit ce qui a été fait, ou pourquoi rien ne l'a été. */
const MESSAGE_DE_LA_REPRISE = {
  MOTEUR_ABSENT: 'ecran.routes.reprise-moteur-absent',
  MOTEUR_EN_DEFAUT: 'ecran.routes.reprise-moteur-en-defaut',
  A_POURSUIVRE: 'ecran.routes.reprise-a-poursuivre',
  TERMINEE: 'ecran.routes.reprise-terminee',
} as const;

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
  imports: [AnomaliesDePlanification, CarteDesRoutes, ConsignesSignalees, DateRegionale, NombreRegional, RouteExecutee],
  template: `
    <h1>{{ t('ecran.routes.routes-de-l-equipe') }}</h1>
    <p class="introduction">
      {{ t('ecran.routes.chaque-version-du-plan-est-conservee') }}
    </p>

    <section class="ts-carte" aria-labelledby="titre-choix">
      <div class="ts-carte__entete"><h2 id="titre-choix">{{ t('ecran.routes.equipe-et-jour') }}</h2></div>
      <form class="ts-carte__corps grille" (submit)="$event.preventDefault(); lire()">
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="routes-equipe">{{ t('ecran.routes.equipe') }}</label>
          <select id="routes-equipe" class="ts-champ__controle" (change)="equipe.set($any($event.target).value)">
            @for (choix of equipes(); track choix.identifiant) {
              <option [value]="choix.identifiant" [selected]="choix.identifiant === equipe()">{{ choix.libelle }}</option>
            }
          </select>
        </div>
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="routes-jour">{{ t('ecran.routes.jour') }}</label>
          <input id="routes-jour" type="date" class="ts-champ__controle" [value]="jour()" (input)="jour.set($any($event.target).value)" />
        </div>
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="routes-motif">{{ t('ecran.routes.motif-de-reaffectation-facultatif') }}</label>
          <input id="routes-motif" class="ts-champ__controle" maxlength="500" [value]="motif()"
                 (input)="motif.set($any($event.target).value)" aria-describedby="routes-motif-aide" />
          <p id="routes-motif-aide" class="precision">{{ t('ecran.routes.absence-urgence-ou-imprevu-la-nouvelle-version') }}</p>
        </div>
        <div class="actions">
          <button type="submit" class="ts-bouton" [disabled]="!equipe()">{{ t('ecran.routes.lire-le-plan') }}</button>
          <button type="button" class="ts-bouton ts-bouton--principal" [disabled]="!equipe() || enCours()" (click)="optimiser()">
            {{ t(plan() ? 'ecran.routes.relancer-l-optimisation' : 'ecran.routes.optimiser-les-routes') }}
          </button>
        </div>
      </form>
    </section>

    <ts-anomalies-de-planification [equipe]="equipe()" />

    @if (plan(); as p) {
      <p role="status" class="etat">
        {{ t('ecran.routes.version-par-le-route-s-intervention-s-non', { version: p.version, origine: p.origine, par: p.par, le: (p.le | date: 'medium'), routes: p.routes.length, nonAffectees: p.nonAffectees.length }) }}
      </p>

      <section class="ts-carte" aria-labelledby="titre-application">
        <div class="ts-carte__entete"><h2 id="titre-application">{{ t('ecran.routes.appliquer-le-plan-aux-assignations') }}</h2></div>
        <form class="ts-carte__corps grille" (submit)="$event.preventDefault(); appliquer()">
          <p class="precision plein">
            {{ t('ecran.routes.chaque-intervention-revient-a-l-intervenant') }}
          </p>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="application-motif">{{ t('ecran.routes.motif-de-la-reaffectation') }}</label>
            <select id="application-motif" class="ts-champ__controle" required
                    (change)="motifDApplication.set($any($event.target).value)">
              <option value="" [selected]="!motifDApplication()">{{ t('ecran.routes.choisir-un-motif') }}</option>
              @for (choix of motifs(); track choix.id) {
                <option [value]="choix.id" [selected]="choix.id === motifDApplication()">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="application-precision">{{ t('ecran.routes.precision-facultative') }}</label>
            <input id="application-precision" class="ts-champ__controle" maxlength="500" [value]="precision()"
                   (input)="precision.set($any($event.target).value)" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="application-acceptation">{{ t('ecran.routes.motif-d-acceptation-des-avertissements') }}</label>
            <input id="application-acceptation" class="ts-champ__controle" maxlength="512" [value]="acceptation()"
                   (input)="acceptation.set($any($event.target).value)" aria-describedby="application-acceptation-aide" />
            <p id="application-acceptation-aide" class="precision">
              {{ t('ecran.routes.requis-seulement-si-les-controles') }}
            </p>
          </div>
          <div class="actions">
            <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!motifDApplication() || enCours()">
              {{ t('ecran.routes.appliquer-aux-assignations') }}
            </button>
          </div>
        </form>
        @if (resultat(); as r) {
          <div class="ts-carte__corps" role="status">
            <p>
              {{ t('ecran.routes.version-appliquee-intervention-s-reaffectee', { version: r.version, changements: r.changements.length, avisEmis: r.avisEmis }) }}
            </p>
            @if (r.maintenues.length) {
              <ul class="exceptions" [attr.aria-label]="t('ecran.routes.interventions-laissees-telles-quelles')">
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
               [attr.aria-label]="t('ecran.routes.schema-des-routes-chaque-route-part-du-point')">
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
            {{ t('ecran.routes.schema-sans-fond-de-carte-bac-a-sable-carre') }}
          </figcaption>
        </figure>
      }

      @for (route of p.routes; track route.intervenant; let i = $index) {
        <section class="ts-carte" [attr.aria-labelledby]="'route-' + i">
          <div class="ts-carte__entete">
            <h2 [id]="'route-' + i">{{ t('ecran.routes.route', { intervenant: route.intervenant }) }}</h2>
            <p class="precision">{{ t('ecran.routes.km-min-de-trajet', { distanceKm: (route.distanceKm | number: '1.1-1'), trajetMinutes: route.trajetMinutes }) }}</p>
            @if (route.trace && route.traceReconstitueLe) {
              <p class="precision">{{ t('ecran.routes.trace-reconstitue-le', { le: (route.traceReconstitueLe | date: 'mediumDate') }) }}</p>
            }
          </div>
          <div class="ts-carte__corps defilement">
            <table class="tableau">
              <caption class="ts-lecteur-ecran">{{ t('ecran.routes.sequence-de-la-route', { intervenant: route.intervenant }) }}</caption>
              <thead>
                <tr><th scope="col">{{ t('ecran.routes.rang') }}</th><th scope="col">{{ t('ecran.routes.lieu') }}</th><th scope="col">{{ t('ecran.routes.arrivee') }}</th><th scope="col">{{ t('ecran.routes.depart') }}</th>
                  <th scope="col">{{ t('ecran.routes.trajet') }}</th><th scope="col">{{ t('ecran.routes.distance') }}</th><th scope="col">{{ t('ecran.routes.verrou') }}</th>
                  <th scope="col">{{ t('ecran.routes.modifier') }}</th></tr>
              </thead>
              <tbody>
                @for (etape of route.etapes; track etape.occurrence; let rang = $index) {
                  <tr>
                    <td data-intitule="Rang">{{ rang + 1 }}</td>
                    <td data-intitule="Lieu">{{ etape.lieu }}<ts-consignes-signalees [consignes]="etape.consignes ?? []" /></td>
                    <td data-intitule="Arrivée">{{ etape.arrivee | date: 'shortTime' }}</td>
                    <td data-intitule="Départ">{{ etape.depart | date: 'shortTime' }}</td>
                    <td data-intitule="Trajet">{{ t('ecran.routes.min', { trajetMinutes: etape.trajetMinutes }) }}</td>
                    <td data-intitule="Distance">{{ t('ecran.routes.km', { distanceKm: (etape.distanceKm | number: '1.1-1') }) }}</td>
                    <td data-intitule="Verrou">
                      <label class="ts-lecteur-ecran" [for]="'verrou-' + etape.occurrence">{{ t('ecran.routes.verrouiller-la-visite-chez', { rang: rang + 1 }) }}</label>
                      <select [id]="'verrou-' + etape.occurrence" class="ts-champ__controle"
                              (change)="verrouiller(etape.occurrence, $any($event.target).value)">
                        <option value="" [selected]="!p.verrous[etape.occurrence]">{{ t('ecran.routes.aucun-verrou') }}</option>
                        @for (membre of membres(); track membre) {
                          <option [value]="membre" [selected]="p.verrous[etape.occurrence] === membre">{{ membre }}</option>
                        }
                      </select>
                    </td>
                    <td data-intitule="Modifier">
                      <div class="actions">
                        <button type="button" class="ts-bouton ts-bouton--compact" [disabled]="rang === 0 || enCours()"
                                [attr.aria-label]="t('ecran.routes.monter-la-visite', { rang: rang + 1, intervenant: route.intervenant })"
                                (click)="permuter(route, rang, rang - 1)">{{ t('ecran.routes.monter') }}</button>
                        <button type="button" class="ts-bouton ts-bouton--compact"
                                [disabled]="rang === route.etapes.length - 1 || enCours()"
                                [attr.aria-label]="t('ecran.routes.descendre-la-visite', { rang: rang + 1, intervenant: route.intervenant })"
                                (click)="permuter(route, rang, rang + 1)">{{ t('ecran.routes.descendre') }}</button>
                      </div>
                      <label class="ts-lecteur-ecran" [for]="'deplacer-' + etape.occurrence">{{ t('ecran.routes.deplacer-la-visite-vers', { rang: rang + 1 }) }}</label>
                      <select [id]="'deplacer-' + etape.occurrence" class="ts-champ__controle" [disabled]="enCours()"
                              (change)="deplacer(etape.occurrence, $any($event.target).value)">
                        <option value="" selected>{{ t('ecran.routes.deplacer-vers') }}</option>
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
        <div class="ts-carte__entete"><h2 id="titre-exceptions">{{ t('ecran.routes.interventions-non-affectees') }}</h2></div>
        <div class="ts-carte__corps">
          @if (p.nonAffectees.length === 0) {
            <p class="precision">{{ t('ecran.routes.toutes-les-interventions-du-jour-ont-une-route') }}</p>
          } @else {
            <ul class="exceptions" [attr.aria-label]="t('ecran.routes.interventions-non-affectees')">
              @for (laissee of p.nonAffectees; track laissee.occurrence) {
                <li><strong>{{ laissee.lieu ?? t('ecran.routes.lieu-inconnu') }}</strong> — {{ laissee.enClair }}</li>
              }
            </ul>
          }
        </div>
      </section>
    } @else if (lu()) {
      <p role="status" class="etat">{{ t('ecran.routes.aucun-plan-pour-cette-equipe-ce-jour-la-lancez') }}</p>
    }

    @if (reprendLesTraces) {
      <section class="ts-carte" aria-labelledby="titre-reprise">
        <div class="ts-carte__entete"><h2 id="titre-reprise">{{ t('ecran.routes.reprise-des-traces') }}</h2></div>
        <div class="ts-carte__corps">
          <p class="precision">{{ t('ecran.routes.reprise-des-traces-explication') }}</p>
          <div class="actions">
            <button type="button" class="ts-bouton" [disabled]="repriseEnCours()" (click)="reprendre()">
              {{ t('ecran.routes.reprendre-les-traces') }}
            </button>
          </div>
          <p role="status" class="etat">
            @if (bilan(); as b) {
              {{ t(messageDeLaReprise(b), { reconstituees: b.reconstituees, sansChemin: b.sansChemin, lieuxInconnus: b.lieuxInconnus }) }}
            }
          </p>
        </div>
      </section>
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
  protected readonly t = libellesDeLEcran(LIBELLES_ROUTES);
  private readonly http = inject(HttpClient);
  private readonly planification = inject(ServicePlanification);
  private readonly notifications = inject(Notifications);
  private readonly contexte = inject(ContexteUtilisateur);

  /** Reprise des tracés (ADR-0144) : permission propre, qu'aucun rôle de départ ne contient. */
  protected readonly reprendLesTraces = this.contexte.possedeLaPermission('planification.traces.reconstituer');
  protected readonly repriseEnCours = signal(false);
  protected readonly bilan = signal<VueBilanDeReprise | null>(null);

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
      this.notifications.succes(this.t('ecran.routes.routes'), this.t('ecran.routes.version-du-plan', { version: plan.version, origine: plan.origine.toLowerCase() }));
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
      this.notifications.succes(this.t('ecran.routes.routes'), this.t('ecran.routes.version-du-plan', { version: plan.version, origine: plan.origine.toLowerCase() }));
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
      this.notifications.succes(this.t('ecran.routes.verrou'), intervenant ? this.t('ecran.routes.verrouillee-chez-relancez-l-optimisation', { intervenant })
        : this.t('ecran.routes.verrou-retire-relancez-l-optimisation'));
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  protected messageDeLaReprise(bilan: VueBilanDeReprise): (typeof MESSAGE_DE_LA_REPRISE)[VueBilanDeReprise['statut']] {
    return MESSAGE_DE_LA_REPRISE[bilan.statut];
  }

  /**
   * Un passage de la reprise des tracés manquants (critère 6.3, ADR-0144) : un lot borné; le bilan dit ce qui a été
   * reconstitué, ce qui reste, ou qu'aucun service d'itinéraires n'est configuré. Le plan affiché est relu, pour
   * montrer aussitôt les tracés reconstitués.
   */
  protected async reprendre(): Promise<void> {
    this.repriseEnCours.set(true);
    try {
      this.bilan.set(await firstValueFrom(this.http.post<VueBilanDeReprise>(
        urlApi('/api/planification/routes/traces/reprise'), {})));
      if (this.plan()) {
        await this.lire();
      }
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    } finally {
      this.repriseEnCours.set(false);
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
      this.notifications.succes(this.t('ecran.routes.plan-applique'),
        this.t('ecran.routes.intervention-s-reaffectee-s-avis-envoye', { changements: resultat.changements.length, avisEmis: resultat.avisEmis }));
    } catch {
      // Le refus du serveur (avertissements à accepter, conflit bloquant, aucun plan) est affiché par l'intercepteur.
    } finally {
      this.enCours.set(false);
    }
  }
}
