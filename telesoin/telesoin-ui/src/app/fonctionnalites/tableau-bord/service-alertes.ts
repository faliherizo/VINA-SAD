import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { LigneFile, NiveauAlerte } from '../../partage/modeles';
import {
  Page,
  accumuler,
  aUnePageSuivante,
  pageVide,
} from '../../partage/modeles-pagination';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_ALERTES } from './libelles-service-alertes';

/**
 * Dix alertes par tranche — la file a sa propre taille, plus courte que les autres listes.
 *
 * <p>La taille commune est de vingt-cinq, ce qui convient à un registre que l'on parcourt. Une file
 * d'alertes se <em>traite</em>, dans l'ordre : ce qui compte est que la plus prioritaire soit sous
 * les yeux, non qu'il y en ait beaucoup de chargées. Vingt-cinq lignes de triage remplissent deux
 * écrans et demi sur un portable, et la première chose que fait alors l'intervenante est de faire
 * défiler pour retrouver le haut.
 *
 * <p>Dix est aussi ce qui rend le chargement au défilement supportable : chaque tranche arrive
 * assez vite pour que la liste ne saute pas sous le doigt.
 */
const TAILLE_DE_TRANCHE = 10;

/** Indicateurs portant sur la file entière, calculés par le serveur. */
interface Indicateurs {
  readonly total: number;
  readonly prioritaires: number;
  readonly nonConsultees: number;
  readonly anciennetePlusVieilleMinutes: number;
}

interface FileAlertes {
  readonly page: Page<LigneFile>;
  readonly indicateurs: Indicateurs;
}

/**
 * État de la file d'alertes.
 *
 * Le magasin `Store<T>` du socle existant (un `BehaviorSubject` enveloppé) est remplacé par des
 * signaux : les indicateurs dérivés se recalculent seuls, sans abonnement à gérer ni fuite
 * possible à la destruction du composant.
 */
@Injectable({ providedIn: 'root' })
export class ServiceAlertes {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_ALERTES);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  private readonly lignes = signal<readonly LigneFile[]>([]);
  private readonly dernierePage = signal<Page<LigneFile>>(pageVide<LigneFile>());
  private readonly indicateursCourants = signal<Indicateurs>({
    total: 0,
    prioritaires: 0,
    nonConsultees: 0,
    anciennetePlusVieilleMinutes: 0,
  });
  private readonly chargementEnCours = signal(false);
  private readonly filtreNiveau = signal<NiveauAlerte | 'TOUS'>('TOUS');

  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly niveauSelectionne = this.filtreNiveau.asReadonly();
  readonly elements = this.lignes.asReadonly();

  /**
   * Indicateurs de tête : ils viennent du serveur et portent sur la file ENTIÈRE.
   *
   * Les calculer sur les lignes chargées annoncerait « 2 urgentes » là où il y en a quarante — le
   * piège classique d'une liste paginée dont l'en-tête compte la page affichée.
   */
  readonly nombreTotal = computed(() => this.indicateursCourants().total);
  readonly nombreCritiques = computed(() => this.indicateursCourants().prioritaires);
  readonly nombreNonConsultees = computed(() => this.indicateursCourants().nonConsultees);
  readonly anciennetePlusVieilleMinutes = computed(
    () => this.indicateursCourants().anciennetePlusVieilleMinutes,
  );

  /** Dépassements de délai, comptés sur les lignes chargées — la valeur est donc un minimum. */
  readonly nombreEscalades = computed(
    () => this.lignes().filter((ligne) => ligne.escaladeRequise).length,
  );

  readonly nombreCharges = computed(() => this.lignes().length);
  readonly resteACharger = computed(() => aUnePageSuivante(this.dernierePage()));

  async rafraichir(): Promise<void> {
    await this.charger(0);
  }

  async chargerLaSuite(): Promise<void> {
    if (!this.resteACharger() || this.chargementEnCours()) {
      return;
    }
    await this.charger(this.dernierePage().numeroPage + 1);
  }

  /** Le filtrage est appliqué par le serveur : filtrer la page reçue donnerait un résultat faux. */
  filtrerParNiveau(niveau: NiveauAlerte | 'TOUS'): void {
    this.filtreNiveau.set(niveau);
    void this.rafraichir();
  }

  private async charger(numeroPage: number): Promise<void> {
    this.chargementEnCours.set(true);
    try {
      let parametres = new HttpParams()
        .set('page', numeroPage)
        .set('taille', TAILLE_DE_TRANCHE);

      const niveau = this.filtreNiveau();
      if (niveau !== 'TOUS') {
        parametres = parametres.set('niveaux', niveau);
      }

      const reponse = await firstValueFrom(
        this.http.get<FileAlertes>(urlApi('/api/tableau-bord/alertes'), { params: parametres }),
      );

      this.dernierePage.set(reponse.page);
      this.indicateursCourants.set(reponse.indicateurs);
      this.lignes.update((dejaCharges) => accumuler(dejaCharges, reponse.page));
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur ; on conserve l'affichage précédent
      // plutôt que de vider la file sous les yeux de l'intervenant.
    } finally {
      this.chargementEnCours.set(false);
    }
  }

  /**
   * Consigne qu'une alerte a été ouverte et lue.
   *
   * <p>Ce n'est pas la prise en charge : c'est le fait de l'avoir regardée. La distinction porte
   * l'indicateur que demande la section 17.3 de l'avis — le délai entre la génération d'une alerte
   * et le moment où quelqu'un l'a vue, distinct du délai avant d'agir. Sans cet appel, les deux se
   * confondaient et le premier délai n'existait pas.
   *
   * <p>Silencieux à dessein : lire une alerte ne mérite pas une notification, et un échec ici ne
   * doit pas empêcher de la traiter.
   */
  async marquerConsultee(identifiant: string): Promise<void> {
    try {
      await firstValueFrom(
        this.http.post<void>(urlApi(`/api/alertes/${identifiant}/consultation`), {}),
      );
    } catch {
      // Sans effet visible : l'indicateur perdra une mesure, l'intervenante ne perdra rien.
    }
  }

  async prendreEnCharge(identifiant: string): Promise<void> {
    await this.agir(identifiant, 'prise-en-charge', {}, this.t('ecran.service-alertes.alerte-prise-en-charge'));
  }

  /** {@code disposition} : identifiant d'un motif du référentiel « motif-de-fermeture-d-alerte ». */
  async fermer(identifiant: string, disposition: string, note?: string): Promise<void> {
    await this.agir(identifiant, 'fermeture', { disposition, note }, this.t('ecran.service-alertes.alerte-fermee'));
  }

  async escalader(identifiant: string, justification: string): Promise<void> {
    await this.agir(identifiant, 'escalade', { justification }, this.t('ecran.service-alertes.alerte-escaladee'));
  }

  private async agir(
    identifiant: string,
    action: string,
    corps: unknown,
    confirmation: string,
  ): Promise<void> {
    try {
      await firstValueFrom(
        this.http.post<void>(urlApi(`/api/alertes/${identifiant}/${action}`), corps),
      );
      this.notifications.succes(confirmation);
      await this.rafraichir();
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur.
    }
  }
}
