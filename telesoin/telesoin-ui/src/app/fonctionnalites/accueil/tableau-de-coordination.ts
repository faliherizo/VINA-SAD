import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { Horloge } from '../../noyau/horloge';
import { libellesDeLEcran } from '../../noyau/libelles';
import { ChargeDeTravail } from '../charges/service-charges';
import { VueAnomalie, VueAnomalies } from '../planification/anomalies-de-planification';
import { SuiviDesInterventions } from '../services-rendus/service-suivi-des-interventions';
import { CompteursTaches } from '../taches/service-taches';
import { CarteDeLAccueil } from './carte-de-l-accueil';
import { Carte, remplir } from './lecture-d-une-carte';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';
import { LIBELLES_TABLEAU_DE_COORDINATION } from './libelles-tableau-de-coordination';
import {
  ChoixDePeriode,
  INTERVENTIONS_MONTREES,
  Periode,
  ServiceDeLAccueil,
  bornesDe,
  enHeures,
} from './service-de-l-accueil';

/** Ce qu'une tuile montre : son libellé, son nombre (absent tant que la carte n'est pas lue) et sa précision. */
interface Tuile {
  readonly cle: string;
  readonly libelle: string;
  readonly nombre: number | null;
  readonly precision: string | null;
  readonly lien: string;
  readonly fragment: string | null;
}

/** Un raccourci vers la file des demandes : catégorie et nombre. */
interface Raccourci {
  readonly categorie: string;
  readonly libelle: string;
  readonly nombre: number;
}

const PILOTAGE: readonly Role[] = ['ROLE_TS_PILOTAGE'];
const NON_ASSIGNEE = 'NON_ASSIGNEE';

/**
 * Tableau de coordination (US-573, maquette E01b; ADR-0181, note 6) : l'accueil de la coordination clinique — la
 * charge de chacun, les interventions par état, les anomalies de planification et la file des demandes (Devis
 * 5.6, 5.9, 6.7, 2.1).
 *
 * <p>Aucun ajout d'API : chaque carte lit l'adresse de l'écran détaillé qu'elle résume (charge de travail, suivi
 * des interventions, anomalies, compteurs des demandes et des tâches), sous la permission que le serveur exige.
 * L'équipe et la période rechargent la charge, le décompte et les anomalies.
 */
@Component({
  selector: 'ts-tableau-de-coordination',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [CarteDeLAccueil, DateRegionale, Pagination, RouterLink],
  template: `
    <header class="entete">
      <h1>{{ t('ecran.tableau-de-coordination.titre') }}</h1>
      <form class="filtres" [attr.aria-label]="t('ecran.tableau-de-coordination.equipe-et-periode')" (submit)="$event.preventDefault()">
        @if (equipes().length > 0) {
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.tableau-de-coordination.equipe') }}</span>
            <select class="ts-champ__controle" [value]="equipe() ?? ''" (change)="choisirLEquipe($any($event.target).value)">
              @for (choix of equipes(); track choix.id) {
                <option [value]="choix.id" [selected]="choix.id === equipe()">{{ choix.libelle }}</option>
              }
            </select>
          </label>
        }
        <label class="ts-champ">
          <span class="ts-champ__intitule">{{ t('ecran.tableau-de-coordination.periode') }}</span>
          <select class="ts-champ__controle" [value]="choixDePeriode()" (change)="choisirLaPeriode($any($event.target).value)">
            <option value="semaine" [selected]="choixDePeriode() === 'semaine'">{{ t('ecran.tableau-de-coordination.cette-semaine') }}</option>
            <option value="mois" [selected]="choixDePeriode() === 'mois'">{{ t('ecran.tableau-de-coordination.ce-mois-ci') }}</option>
          </select>
        </label>
      </form>
      <p class="sous-titre">{{ t('ecran.tableau-de-coordination.du-au', { du: (periode().du | date: 'longDate') ?? '', au: (periode().au | date: 'longDate') ?? '' }) }}</p>
    </header>

    @if (tuiles().length > 0) {
      <nav class="tuiles" [attr.aria-label]="t('ecran.tableau-de-coordination.resume')">
        @for (tuile of tuiles(); track tuile.cle) {
          <a class="ts-carte tuile" [routerLink]="tuile.lien" [fragment]="tuile.fragment ?? undefined">
            <span class="tuile__libelle">{{ tuile.libelle }}<span class="ts-lecteur-ecran"> : </span></span>
            @if (tuile.nombre === null) {
              <span class="tuile__nombre" aria-hidden="true">…</span><span class="ts-lecteur-ecran">{{ t('ecran.tableau-de-coordination.nombre-en-lecture') }}</span>
            } @else {
              <span class="tuile__nombre">{{ tuile.nombre }} </span>
            }
            @if (tuile.precision; as precision) {
              <span class="ts-badge ts-badge--urgente">{{ precision }}</span>
            }
          </a>
        }
      </nav>
    }

    @if (aucuneCarte()) {
      <p class="ts-carte ts-etat-vide">{{ t('ecran.tableau-de-coordination.aucune-carte') }}</p>
    }

    <div class="cartes">
      @if (charge(); as carte) {
        <ts-carte-de-l-accueil
          class="large"
          cle="coordination-charge"
          [titre]="t('ecran.tableau-de-coordination.charge-de-travail')"
          [etat]="carte"
          [illisible]="t('ecran.tableau-de-coordination.charge-illisible')"
          lien="/charge-de-travail"
          [libelleDuLien]="t('ecran.tableau-de-coordination.ouvrir-le-tableau-des-charges')"
          (reessayer)="lireLaCharge()"
        >
          @if (carte.etat === 'lue') {
            @if (carte.valeur.intervenants.length === 0 && carte.valeur.nonAssignees.activites === 0) {
              <p class="vide">{{ t('ecran.tableau-de-coordination.aucune-activite') }}</p>
            } @else {
              <table class="charge">
                <caption>{{ t('ecran.tableau-de-coordination.charge-du-au', { du: (carte.valeur.du | date: 'longDate') ?? '', au: (carte.valeur.au | date: 'longDate') ?? '' }) }}</caption>
                <thead>
                  <tr>
                    <th scope="col">{{ t('ecran.tableau-de-coordination.intervenant') }}</th>
                    <th scope="col">{{ t('ecran.tableau-de-coordination.planifie') }}</th>
                    <th scope="col">{{ t('ecran.tableau-de-coordination.realise') }}</th>
                    <th scope="col">{{ t('ecran.tableau-de-coordination.ecart') }}</th>
                    <th scope="col">{{ t('ecran.tableau-de-coordination.direct') }}</th>
                  </tr>
                </thead>
                <tbody>
                  @for (ligne of pagesDeLaCharge.elements(); track ligne.intervenant) {
                    <tr>
                      <th scope="row">{{ ligne.intervenant }}</th>
                      <td [attr.data-entete]="t('ecran.tableau-de-coordination.planifie')">{{ heures(ligne.heures.minutesPlanifiees) }}</td>
                      <td [attr.data-entete]="t('ecran.tableau-de-coordination.realise')">{{ heures(ligne.heures.minutesRealisees) }}</td>
                      <td [attr.data-entete]="t('ecran.tableau-de-coordination.ecart')">{{ heures(ligne.heures.ecartMinutes) }}</td>
                      <td [attr.data-entete]="t('ecran.tableau-de-coordination.direct')">{{ heures(ligne.heures.directesPlanifiees) }}</td>
                    </tr>
                  }
                  <tr class="non-assignees">
                    <th scope="row">{{ t('ecran.tableau-de-coordination.non-assignees') }}</th>
                    <td [attr.data-entete]="t('ecran.tableau-de-coordination.planifie')">{{ heures(carte.valeur.nonAssignees.minutesPlanifiees) }}</td>
                    <td [attr.data-entete]="t('ecran.tableau-de-coordination.realise')">{{ heures(carte.valeur.nonAssignees.minutesRealisees) }}</td>
                    <td [attr.data-entete]="t('ecran.tableau-de-coordination.ecart')">{{ heures(carte.valeur.nonAssignees.ecartMinutes) }}</td>
                    <td [attr.data-entete]="t('ecran.tableau-de-coordination.direct')">{{ heures(carte.valeur.nonAssignees.directesPlanifiees) }}</td>
                  </tr>
                </tbody>
              </table>
              <ts-pagination [pagination]="pagesDeLaCharge" [objet]="t('ecran.tableau-de-coordination.charge-par-intervenant')" />
            }
          }
        </ts-carte-de-l-accueil>
      }

      @if (suivi(); as carte) {
        <ts-carte-de-l-accueil
          cle="coordination-etats"
          [titre]="t('ecran.tableau-de-coordination.interventions-par-etat')"
          [etat]="carte"
          [illisible]="t('ecran.tableau-de-coordination.suivi-illisible')"
          lien="/suivi-des-interventions"
          [libelleDuLien]="t('ecran.tableau-de-coordination.ouvrir-le-suivi')"
          (reessayer)="lireLeSuivi()"
        >
          @if (carte.etat === 'lue') {
            <div class="etats" role="group" [attr.aria-label]="t('ecran.tableau-de-coordination.decompte-par-etat')">
              @for (decompte of carte.valeur.decompte; track decompte.etat) {
                <button type="button" class="ts-bouton etat" [attr.aria-pressed]="etatChoisi() === decompte.etat"
                        (click)="basculerLEtat(decompte.etat)">
                  {{ t('ecran.tableau-de-coordination.etat-et-nombre', { etat: decompte.libelle, nombre: decompte.nombre }) }}
                </button>
              }
            </div>
            <p class="annonce" aria-live="polite">{{ annonceDuFiltre() }}</p>
            @if (filtrees(); as liste) {
              @if (liste.etat === 'lue') {
                <ul class="liste">
                  @for (intervention of liste.valeur.interventions.slice(0, interventionsMontrees); track intervention.occurrence) {
                    <li>
                      <strong>{{ intervention.jour | date: 'EEE d MMM' }}, {{ intervention.debut }}–{{ intervention.fin }} </strong>
                      <span class="meta">{{ intervention.usager?.nom ?? t('ecran.tableau-de-coordination.sans-usager') }} · {{ intervention.service.libelle }} · {{ intervention.libelleEtat }}</span>
                    </li>
                  }
                </ul>
              } @else if (liste.etat === 'illisible') {
                <p class="motif">{{ liste.motif }}</p>
              }
            }
          }
        </ts-carte-de-l-accueil>
      }

      @if (anomalies(); as carte) {
        <ts-carte-de-l-accueil
          cle="anomalies"
          [titre]="t('ecran.tableau-de-coordination.anomalies-de-planification')"
          [etat]="carte"
          [illisible]="t('ecran.tableau-de-coordination.anomalies-illisibles')"
          lien="/routes"
          [libelleDuLien]="t('ecran.tableau-de-coordination.ouvrir-les-routes')"
          (reessayer)="lireLesAnomalies()"
        >
          @if (carte.etat === 'lue') {
            <p class="meta">{{ t('ecran.tableau-de-coordination.anomalies-du-au', { du: (carte.valeur.du | date: 'longDate') ?? '', au: (carte.valeur.au | date: 'longDate') ?? '', nombre: carte.valeur.anomalies.length }) }}</p>
            @if (carte.valeur.anomalies.length > 0) {
              <ul class="liste">
                @for (anomalie of carte.valeur.anomalies; track anomalie.occurrence + anomalie.nature) {
                  <li class="anomalie">
                    <span>
                      <strong>{{ raisonEnMots(anomalie) }} </strong>
                      <span class="meta">{{ momentDe(anomalie) }}@if (anomalie.intervenant) { · {{ anomalie.intervenant }}}@if (anomalie.raison) { · {{ anomalie.raison }}}</span>
                    </span>
                    <a class="ts-bouton regler" routerLink="/agenda" [queryParams]="{ occurrence: anomalie.occurrence }">
                      {{ t('ecran.tableau-de-coordination.regler') }}<span class="ts-lecteur-ecran"> {{ t('ecran.tableau-de-coordination.regler-l-anomalie', { moment: momentDe(anomalie) }) }}</span>
                    </a>
                  </li>
                }
              </ul>
            }
          }
        </ts-carte-de-l-accueil>
      }

      @if (demandes(); as carte) {
        <ts-carte-de-l-accueil
          cle="coordination-demandes"
          [titre]="t('ecran.tableau-de-coordination.file-des-demandes')"
          [etat]="carte"
          [illisible]="t('ecran.tableau-de-coordination.demandes-illisibles')"
          lien="/demandes"
          [libelleDuLien]="t('ecran.tableau-de-coordination.ouvrir-la-file-des-demandes')"
          (reessayer)="lireLesDemandes()"
        >
          @if (carte.etat === 'lue') {
            <ul class="raccourcis">
              @for (raccourci of raccourcis(carte.valeur); track raccourci.categorie) {
                <li>
                  <a class="ts-bouton raccourci" routerLink="/demandes">{{ t('ecran.tableau-de-coordination.raccourci', { libelle: raccourci.libelle, nombre: raccourci.nombre }) }}</a>
                </li>
              }
            </ul>
          }
        </ts-carte-de-l-accueil>
      }
    </div>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .entete {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    h1 {
      margin: 0;
    }

    .filtres {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    .filtres .ts-champ {
      flex: 1 1 14rem;
      min-width: 0;
    }

    .sous-titre {
      margin: 0;
      color: var(--ts-texte-attenue);
    }

    .tuiles {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: var(--ts-espace-3);
    }

    @media (min-width: 1024px) {
      .tuiles {
        grid-template-columns: repeat(4, minmax(0, 1fr));
      }
    }

    .tuile {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: var(--ts-espace-1);
      min-height: var(--ts-cible-min);
      padding: var(--ts-espace-4);
      color: inherit;
      text-decoration: none;
      overflow-wrap: anywhere;
    }

    .tuile:hover {
      border-color: var(--ts-accent);
    }

    .tuile__libelle {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .tuile__nombre {
      font-size: var(--ts-taille-xl);
      font-weight: var(--ts-graisse-forte);
      font-variant-numeric: tabular-nums;
    }

    .cartes {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: var(--ts-espace-4);
    }

    @media (min-width: 1024px) {
      .cartes {
        grid-template-columns: repeat(2, minmax(0, 1fr));
      }

      .large {
        grid-column: 1 / -1;
      }
    }

    .charge {
      width: 100%;
      border-collapse: collapse;
      font-variant-numeric: tabular-nums;
    }

    .charge caption {
      text-align: left;
      color: var(--ts-texte-attenue);
      padding-bottom: var(--ts-espace-2);
    }

    .charge th,
    .charge td {
      padding: var(--ts-espace-2);
      border-bottom: 1px solid var(--ts-bordure);
      text-align: left;
      overflow-wrap: anywhere;
    }

    .non-assignees th,
    .non-assignees td {
      font-style: italic;
    }

    /* Sous 600 px, le tableau devient une carte par intervenant : chaque cellule précédée de son en-tête. */
    @media (max-width: 599px) {
      .charge thead {
        position: absolute;
        width: 1px;
        height: 1px;
        overflow: hidden;
        clip-path: inset(50%);
      }

      .charge tr,
      .charge th,
      .charge td {
        display: block;
      }

      .charge tr {
        padding: var(--ts-espace-2) 0;
        border-bottom: 1px solid var(--ts-bordure);
      }

      .charge th,
      .charge td {
        border: 0;
        padding: var(--ts-espace-1) 0;
      }

      .charge td::before {
        content: attr(data-entete) ' : ';
        color: var(--ts-texte-attenue);
      }
    }

    .etats {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .annonce {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .liste,
    .raccourcis {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .raccourcis {
      flex-direction: row;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .liste li {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      overflow-wrap: anywhere;
    }

    .liste .anomalie {
      flex-direction: row;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-2);
    }

    .anomalie > span {
      display: flex;
      flex-direction: column;
      min-width: 0;
      flex: 1 1 14rem;
    }

    .meta,
    .motif {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
    }
  `,
})
export class TableauDeCoordination {
  protected readonly t = libellesDeLEcran(LIBELLES_TABLEAU_DE_COORDINATION);
  private readonly service = inject(ServiceDeLAccueil);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly horloge = inject(Horloge);

  protected readonly interventionsMontrees = INTERVENTIONS_MONTREES;

  protected readonly choixDePeriode = signal<ChoixDePeriode>('semaine');
  protected readonly periode = computed<Periode>(() => bornesDe(this.choixDePeriode(), this.horloge.aujourdHui()));
  /** L'équipe retenue; `null` tant que le serveur n'a pas dit laquelle il retient par défaut. */
  protected readonly equipe = signal<string | null>(null);

  protected readonly charge = signal<Carte<ChargeDeTravail>>(null);
  /** Dix intervenants par page (ADR-0198); la ligne « Non assignées » reste au pied de chaque page. */
  protected readonly pagesDeLaCharge = new PaginationLocale(() => {
    const carte = this.charge();
    return carte?.etat === 'lue' ? carte.valeur.intervenants : [];
  });
  protected readonly suivi = signal<Carte<SuiviDesInterventions>>(null);
  protected readonly anomalies = signal<Carte<VueAnomalies>>(null);
  protected readonly demandes = signal<Carte<Readonly<Record<string, number>>>>(null);
  protected readonly taches = signal<Carte<CompteursTaches>>(null);

  protected readonly etatChoisi = signal<string | null>(null);
  protected readonly filtrees = signal<Carte<SuiviDesInterventions>>(null);

  /** Les équipes offertes au choix, telles que la charge ou le suivi les rend. */
  protected readonly equipes = computed(() => {
    const charge = this.charge();
    if (charge?.etat === 'lue') {
      return charge.valeur.equipes;
    }
    const suivi = this.suivi();
    return suivi?.etat === 'lue' ? suivi.valeur.equipes : [];
  });

  protected readonly aucuneCarte = computed(
    () => !this.charge() && !this.suivi() && !this.anomalies() && !this.demandes(),
  );

  protected readonly tuiles = computed<readonly Tuile[]>(() => {
    const tuiles: Tuile[] = [];
    const demandes = this.demandes();
    if (demandes) {
      const urgentes = demandes.etat === 'lue' ? demandes.valeur['URGENTES'] ?? 0 : 0;
      tuiles.push({ ...this.tuile('demandes', 'ecran.tableau-de-coordination.tuile-demandes',
        demandes.etat === 'lue' ? demandes.valeur['OUVERTES'] ?? 0 : null, '/demandes'),
      precision: urgentes > 0 ? this.t('ecran.tableau-de-coordination.urgentes', { nombre: urgentes }) : null });
    }
    const suivi = this.suivi();
    if (suivi) {
      const nonAssignees = suivi.etat === 'lue'
        ? suivi.valeur.decompte.find((decompte) => decompte.etat === NON_ASSIGNEE)?.nombre ?? 0
        : null;
      tuiles.push(this.tuile('non-assignees', 'ecran.tableau-de-coordination.tuile-non-assignees', nonAssignees, '/suivi-des-interventions'));
    }
    const anomalies = this.anomalies();
    if (anomalies) {
      const nombre = anomalies.etat === 'lue' ? anomalies.valeur.anomalies.length : null;
      tuiles.push({ ...this.tuile('anomalies', 'ecran.tableau-de-coordination.tuile-anomalies', nombre, '/accueil'),
        fragment: 'anomalies-carte',
        precision: (nombre ?? 0) > 0 ? this.t('ecran.tableau-de-coordination.a-regler') : null });
    }
    const taches = this.taches();
    if (taches) {
      tuiles.push(this.tuile('taches', 'ecran.tableau-de-coordination.tuile-taches-en-retard',
        taches.etat === 'lue' ? taches.valeur.enRetard : null, '/taches'));
    }
    return tuiles;
  });

  protected readonly annonceDuFiltre = computed(() => {
    const etat = this.etatChoisi();
    const filtrees = this.filtrees();
    if (etat === null || filtrees?.etat !== 'lue') {
      return '';
    }
    const decompte = filtrees.valeur.decompte.find((un) => un.etat === etat);
    return this.t('ecran.tableau-de-coordination.interventions-affichees', {
      nombre: Math.min(filtrees.valeur.interventions.length, INTERVENTIONS_MONTREES),
      total: filtrees.valeur.interventions.length,
      etat: decompte?.libelle ?? etat,
    });
  });

  constructor() {
    void this.lireLesDemandes();
    void this.lireLesTaches();
    void this.recharger();
  }

  protected choisirLEquipe(equipe: string): void {
    this.equipe.set(equipe || null);
    void this.recharger();
  }

  protected choisirLaPeriode(choix: string): void {
    this.choixDePeriode.set(choix === 'mois' ? 'mois' : 'semaine');
    void this.recharger();
  }

  protected async basculerLEtat(etat: string): Promise<void> {
    if (this.etatChoisi() === etat) {
      this.etatChoisi.set(null);
      this.filtrees.set(null);
      return;
    }
    this.etatChoisi.set(etat);
    await remplir(this.filtrees, true, () => this.service.suivi(this.periode(), this.equipe(), etat));
  }

  protected lireLaCharge(): Promise<void> {
    return remplir(this.charge, this.permet('charges.travail.consulter'),
      () => this.service.chargeDeTravail(this.periode(), this.equipe()));
  }

  protected lireLeSuivi(): Promise<void> {
    return remplir(this.suivi, this.permet('services-rendus.interventions.suivre'),
      () => this.service.suivi(this.periode(), this.equipe()));
  }

  /** Les anomalies se relèvent par équipe : sans équipe connue, la carte attend que la charge ou le suivi en donne une. */
  protected lireLesAnomalies(): Promise<void> {
    const equipe = this.equipe();
    return remplir(this.anomalies, equipe !== null && this.permet('planification.interventions.planifier'),
      () => this.service.anomalies(equipe ?? ''));
  }

  protected lireLesDemandes(): Promise<void> {
    return remplir(this.demandes, this.contexte.possedeLaPermission('demandes.demandes.consulter',
      'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE', 'ROLE_TS_INSCRIPTION'), () => this.service.compteursDesDemandes());
  }

  protected lireLesTaches(): Promise<void> {
    return remplir(this.taches, this.contexte.possedeLaPermission('prise-en-charge.taches.compter',
      'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE', 'ROLE_TS_INSCRIPTION', 'ROLE_TS_PARC'),
    () => this.service.compteursDesTaches());
  }

  protected heures(minutes: number): string {
    return enHeures(minutes);
  }

  protected raisonEnMots(anomalie: VueAnomalie): string {
    switch (anomalie.nature) {
      case 'NON_ASSIGNEE':
        return this.t('ecran.tableau-de-coordination.sans-intervenant');
      case 'IMPOSSIBLE_A_PLACER':
        return this.t('ecran.tableau-de-coordination.impossible-a-placer');
      case 'CHEVAUCHEMENT':
        return this.t('ecran.tableau-de-coordination.chevauchement');
      default:
        return anomalie.enClair;
    }
  }

  protected momentDe(anomalie: VueAnomalie): string {
    return this.t('ecran.tableau-de-coordination.moment', { jour: anomalie.debut.slice(0, 10), heure: anomalie.debut.slice(11, 16) });
  }

  protected raccourcis(compteurs: Readonly<Record<string, number>>): readonly Raccourci[] {
    const categories: readonly [string, keyof typeof LIBELLES_TABLEAU_DE_COORDINATION][] = [
      ['URGENTES', 'ecran.tableau-de-coordination.urgentes-court'],
      ['ECHUES', 'ecran.tableau-de-coordination.echues'],
      ['INCOMPLETES', 'ecran.tableau-de-coordination.incompletes'],
    ];
    return categories.map(([categorie, libelle]) => ({ categorie, libelle: this.t(libelle), nombre: compteurs[categorie] ?? 0 }));
  }

  /**
   * Charge et suivi d'abord : ils disent l'équipe que le serveur retient par défaut, dont les anomalies se lisent
   * ensuite. Changer d'équipe ou de période efface le filtre par état, qui portait sur l'ancien décompte.
   */
  private async recharger(): Promise<void> {
    this.etatChoisi.set(null);
    this.filtrees.set(null);
    await Promise.all([this.lireLaCharge(), this.lireLeSuivi()]);
    if (this.equipe() === null) {
      this.equipe.set(this.equipeRetenueParLeServeur());
    }
    await this.lireLesAnomalies();
  }

  private equipeRetenueParLeServeur(): string | null {
    const charge = this.charge();
    if (charge?.etat === 'lue' && charge.valeur.equipe) {
      return charge.valeur.equipe;
    }
    const suivi = this.suivi();
    return suivi?.etat === 'lue' ? suivi.valeur.equipe : null;
  }

  private tuile(cle: string, libelle: keyof typeof LIBELLES_TABLEAU_DE_COORDINATION, nombre: number | null, lien: string): Tuile {
    return { cle, libelle: this.t(libelle), nombre, precision: null, lien, fragment: null };
  }

  private permet(permission: string): boolean {
    return this.contexte.possedeLaPermission(permission, ...PILOTAGE);
  }
}
