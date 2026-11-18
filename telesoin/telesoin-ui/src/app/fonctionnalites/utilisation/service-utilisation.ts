import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ModulesOfferts } from '../../noyau/modules-offerts';

export interface LigneActe {
  readonly acte: string;
  readonly libelle: string;
  readonly clinique: boolean;
  readonly occurrences: number;
}

export interface LigneAuteur {
  readonly auteur: string;
  readonly actesCliniques: number;
  readonly actesTotaux: number;
}

export interface Utilisation {
  readonly debut: string;
  readonly fin: string;
  readonly joursDeReference: number;
  readonly intervenantsActifs: number;
  readonly actesCliniques: number;
  readonly actesTotaux: number;
  readonly repartition: readonly LigneActe[];
  readonly auteurs: readonly LigneAuteur[];
  readonly definitionRetenue: string;
}

/** Volume d'appels sur la période — section 10.6 de l'avis. */
export interface CompteursDAppels {
  readonly ouverts: number;
  readonly aboutis: number;
  readonly manques: number;
  readonly dureeTotaleMinutes: number;
}

/** Charge d'intervention documentée — ce que la section 12 demande de mesurer. */
export interface ChargeDIntervention {
  readonly nombreDeNotes: number;
  readonly dureeTotaleMinutes: number;
  readonly usagersRejoints: number;
}

/**
 * Décompte des licences d'intervenants — section 12 de l'avis.
 *
 * <p>Quatre chiffres, parce qu'un seul se lit toujours de travers : ce qui est ouvert, ce qui est
 * réellement occupé, ce qui pourrait être rendu, et ce qui existe sans pouvoir servir.
 */
export interface DecompteDeLicences {
  readonly postesOuverts: number;
  readonly postesOccupes: number;
  readonly postesInutilises: number;
  readonly postesSuspendus: number;
  readonly joursDeReference: number;
  readonly definitionRetenue: string;
}

/**
 * Volumétrie de l'établissement en temps réel — section 12 de l'avis.
 *
 * <p>Les compteurs que l'Établissement suivra chaque semaine : usagers recrutés et suivis, appareils
 * en service, en réserve, réattribués ou indisponibles. Ils ne suivent pas la période de l'écran :
 * ce sont des états du moment, non des cumuls.
 */
export interface Volumetrie {
  readonly usagersUniquesRecrutes: number;
  readonly usagersActifsSimultanement: number;
  readonly suivisSuspendus: number;
  readonly suivisTermines: number;
  readonly suivisInterrompus: number;
  readonly alertesOuvertes: number;
  readonly alertesPrioritaires: number;
  readonly appareilsTotal: number;
  readonly appareilsActifs: number;
  readonly appareilsEnReserve: number;
  readonly appareilsReattribues: number;
  readonly appareilsIndisponibles: number;
  readonly compteursDeParcDisponibles: boolean;
}

/** La valeur d'une lecture aboutie; rien pour une lecture refusée, en échec ou non tentée. */
function valeurOuRien<T>(lecture: PromiseSettledResult<T>): T | null {
  return lecture.status === 'fulfilled' ? lecture.value : null;
}

/**
 * Utilisation réelle de la plateforme, lue depuis le journal (lot A).
 *
 * <p>Section 12 de l'avis : le nombre d'intervenants actifs. Il est ici <strong>mesuré</strong>, pas
 * déclaré — un compte ouvert n'est pas un intervenant actif, et la différence entre les deux est
 * exactement ce que l'Établissement cherchera à connaître pendant les quatorze mois d'évaluation.
 */
@Injectable({ providedIn: 'root' })
export class ServiceUtilisation {
  private readonly http = inject(HttpClient);
  private readonly modules = inject(ModulesOfferts);

  private readonly donnees = signal<Utilisation | null>(null);
  private readonly appels = signal<CompteursDAppels | null>(null);
  private readonly charge = signal<ChargeDIntervention | null>(null);
  private readonly licencesLues = signal<DecompteDeLicences | null>(null);
  private readonly volumetrieLue = signal<Volumetrie | null>(null);
  private readonly chargementEnCours = signal(false);
  private readonly jours = signal(7);
  private readonly appelsOfferts = signal(true);
  private readonly chargeOfferte = signal(true);
  private readonly volumetrieOfferte = signal(true);

  readonly utilisation = this.donnees.asReadonly();
  readonly compteursDAppels = this.appels.asReadonly();
  readonly chargeDIntervention = this.charge.asReadonly();
  readonly licences = this.licencesLues.asReadonly();
  readonly volumetrie = this.volumetrieLue.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly joursDeReference = this.jours.asReadonly();

  /**
   * Vrai quand le relevé est là mais qu'un compteur complémentaire manque : l'écran le dit, plutôt
   * que de laisser croire que la section n'existe pas.
   *
   * <p>Un compteur dont le module n'est pas offert ne « manque » pas : il n'existe pas pour cet
   * établissement, comme l'entrée de menu de son module (FONC-T06).
   */
  readonly compteursIncomplets = computed(
    () =>
      this.donnees() !== null &&
      ((this.appelsOfferts() && this.appels() === null) ||
        (this.chargeOfferte() && this.charge() === null) ||
        (this.volumetrieOfferte() && this.volumetrieLue() === null) ||
        this.licencesLues() === null),
  );

  /** Les actes les plus fréquents d'abord : la longue traîne n'apprend rien. */
  readonly repartitionTriee = computed(() =>
    [...(this.donnees()?.repartition ?? [])].sort((a, b) => b.occurrences - a.occurrences),
  );

  readonly occurrencesMaximales = computed(() =>
    this.repartitionTriee().reduce((maximum, ligne) => Math.max(maximum, ligne.occurrences), 0),
  );

  async rafraichir(): Promise<void> {
    this.chargementEnCours.set(true);
    try {
      // Les compteurs d'appels et d'interventions relèvent d'autres modules : ceux que
      // l'établissement n'offre pas ne sont pas demandés. Offre inconnue : tout est demandé.
      await this.modules.charger();
      this.appelsOfferts.set(this.modules.aMontrer('communication') !== false);
      this.chargeOfferte.set(this.modules.aMontrer('dossier-sante') !== false);
      this.volumetrieOfferte.set(this.modules.aMontrer('rapports') !== false);
      const parametres = new HttpParams().set('joursDeReference', this.jours());
      const surLaPeriode = new HttpParams().set('jours', this.jours());
      /*
       * Cinq lectures en parallèle plutôt qu'une agrégation côté serveur.
       *
       * Les indicateurs viennent de contextes qui ne se connaissent pas — journal, appels,
       * interventions, licences, volumétrie — et les fondre en une réponse obligerait l'un d'eux à
       * lire chez les autres. Cinq requêtes concurrentes coûtent moins qu'un couplage.
       *
       * Chacune aboutit ou échoue pour elle-même (DYN-09) : l'écran s'ouvre par la permission de
       * la plateforme, qui sert le relevé du journal; les compteurs d'appels, d'interventions, de
       * licences et de volumétrie relèvent d'autres modules et d'autres permissions. Un refus de l'un d'eux — rôle
       * personnalisé, module non offert, extraction sans la charge d'intervention — retire sa
       * section, il ne fait pas disparaître le relevé.
       */
      const [utilisation, compteurs, charge, licences, volumetrie] = await Promise.allSettled([
        firstValueFrom(
          this.http.get<Utilisation>(urlApi('/api/utilisation'), { params: parametres }),
        ),
        this.appelsOfferts()
          ? firstValueFrom(
              this.http.get<CompteursDAppels>(urlApi('/api/appels/compteurs'), {
                params: surLaPeriode,
              }),
            )
          : Promise.resolve(null),
        this.chargeOfferte()
          ? firstValueFrom(
              this.http.get<ChargeDIntervention>(urlApi('/api/interventions/charge'), {
                params: surLaPeriode,
              }),
            )
          : Promise.resolve(null),
        /*
         * Le décompte des licences ne suit pas la période de l'écran, délibérément.
         *
         * Sur sept jours, un intervenant en congé ou en rotation de garde porterait son poste
         * libre alors qu'il l'occupe, et l'écran annoncerait des licences à rendre qui ne le sont
         * pas. La fenêtre du serveur — trente jours — est laissée à sa valeur par défaut, et la
         * règle appliquée est affichée à côté du chiffre.
         */
        firstValueFrom(
          this.http.get<DecompteDeLicences>(urlApi('/api/utilisation/licences')),
        ),
        // Un état du moment, sans période : la volumétrie se lit telle qu'elle est maintenant.
        this.volumetrieOfferte()
          ? firstValueFrom(this.http.get<Volumetrie>(urlApi('/api/tableau-bord/volumetrie')))
          : Promise.resolve(null),
      ]);
      this.donnees.set(valeurOuRien(utilisation));
      this.appels.set(valeurOuRien(compteurs));
      this.charge.set(valeurOuRien(charge));
      this.licencesLues.set(valeurOuRien(licences));
      this.volumetrieLue.set(valeurOuRien(volumetrie));
    } finally {
      this.chargementEnCours.set(false);
    }
  }

  changerLaPeriode(jours: number): void {
    this.jours.set(jours);
    void this.rafraichir();
  }
}
