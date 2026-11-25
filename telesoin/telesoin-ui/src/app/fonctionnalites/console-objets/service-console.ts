import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Horloge } from '../../noyau/horloge';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_CONSOLE } from './libelles-service-console';

export interface ModeleDisponible {
  readonly code: string;
  readonly fabricant: string;
  readonly modele: string;
  readonly famille: string;
  readonly libelleFamille: string;
  readonly libelleProtocole: string;
  readonly libelleFormat: string;
  readonly parametresRecueillis: readonly string[];
  readonly exigeUnePasserelle: boolean;
}

export interface TrameSimulee {
  readonly numeroDeSerie: string;
  readonly codeModele: string;
  readonly chargeHexadecimale?: string | null;
  readonly champs?: Record<string, string> | null;
  readonly recueA: string;
}

export interface LectureDecodee {
  readonly parametre: string;
  readonly libelleParametre: string;
  readonly valeur: number;
  readonly unite: string;
  readonly codeLoinc: string;
  readonly priseA: string;
}

export interface ResultatDeBanc {
  readonly decodee: boolean;
  readonly codeModele: string;
  readonly format: string;
  readonly libelleFormat: string;
  readonly protocole: string;
  readonly lectures: readonly LectureDecodee[];
  readonly motifDEchec?: string | null;
}

/**
 * Console d'essai des objets connectés.
 *
 * <p>Elle répond à une question qu'aucun écran ne posait : <strong>cet appareil parle-t-il une
 * langue que la plateforme comprend ?</strong> On ne pouvait y répondre qu'en appairant l'appareil
 * à une personne réelle et en attendant de voir — c'est-à-dire en essayant sur le dossier de
 * quelqu'un.
 *
 * <p>La console sépare l'essai de l'engagement. Le banc décode sans rien écrire ; la mise en service
 * n'a lieu qu'ensuite, et seulement si l'on a vu la mesure arriver.
 */
@Injectable({ providedIn: 'root' })
export class ServiceConsole {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_CONSOLE);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);
  private readonly horloge = inject(Horloge);

  private readonly modelesDisponibles = signal<readonly ModeleDisponible[]>([]);
  private readonly derniereSimulation = signal<TrameSimulee | null>(null);
  private readonly dernierResultat = signal<ResultatDeBanc | null>(null);
  private readonly enCours = signal(false);

  readonly modeles = this.modelesDisponibles.asReadonly();
  readonly simulation = this.derniereSimulation.asReadonly();
  readonly resultat = this.dernierResultat.asReadonly();
  readonly enChargement = this.enCours.asReadonly();

  /** Le modèle décode-t-il ce qu'on lui a soumis ? C'est la seule question du banc. */
  readonly essaiConcluant = computed(() => this.dernierResultat()?.decodee === true);

  async chargerLesModeles(): Promise<void> {
    if (this.modelesDisponibles().length > 0) {
      return;
    }
    this.modelesDisponibles.set(
      await firstValueFrom(
        this.http.get<ModeleDisponible[]>(urlApi('/api/objets-connectes/modeles')),
      ),
    );
  }

  /**
   * Fabrique la trame qu'émettrait l'appareil, puis la soumet au banc.
   *
   * <p>Les deux gestes sont enchaînés parce qu'ils ne se séparent jamais en pratique : on simule
   * pour éprouver, et une charge simulée qu'on n'éprouve pas ne dit rien.
   */
  async eprouver(codeModele: string, valeur: number): Promise<void> {
    this.enCours.set(true);
    this.dernierResultat.set(null);
    try {
      const trame = await firstValueFrom(
        this.http.post<TrameSimulee>(urlApi('/api/objets-connectes/simulation'), {
          numeroDeSerie: 'BANC-ESSAI',
          codeModele,
          valeur,
          priseA: this.horloge.maintenant().toISOString(),
        }),
      );
      this.derniereSimulation.set(trame);

      this.dernierResultat.set(
        await firstValueFrom(
          this.http.post<ResultatDeBanc>(urlApi('/api/objets-connectes/banc-essai'), {
            codeModele,
            chargeHexadecimale: trame.chargeHexadecimale ?? null,
            champs: trame.champs ?? null,
          }),
        ),
      );
    } finally {
      this.enCours.set(false);
    }
  }

  /** Soumet une charge saisie à la main : celle qu'un fabricant a fournie, ou relevée sur le terrain. */
  async eprouverUneCharge(codeModele: string, chargeHexadecimale: string): Promise<void> {
    this.enCours.set(true);
    this.derniereSimulation.set(null);
    this.dernierResultat.set(null);
    try {
      this.dernierResultat.set(
        await firstValueFrom(
          this.http.post<ResultatDeBanc>(urlApi('/api/objets-connectes/banc-essai'), {
            codeModele,
            chargeHexadecimale,
          }),
        ),
      );
    } finally {
      this.enCours.set(false);
    }
  }

  /**
   * Entre l'appareil au parc : il devient disponible pour un appairage.
   *
   * <p>Séparé de l'essai à dessein. Un appareil dont on n'a pas vu la mesure arriver n'a rien à
   * faire dans l'inventaire : il y serait tenu pour bon, et le défaut ne se découvrirait qu'au
   * domicile de quelqu'un.
   */
  async mettreEnService(numeroDeSerie: string, famille: string, modele: string): Promise<boolean> {
    try {
      await firstValueFrom(
        this.http.post(urlApi('/api/parc'), { numeroDeSerie, famille, modele }),
      );
      this.notifications.succes(
        this.t('ecran.service-console.appareil-entre-au-parc'),
        this.t('ecran.service-console.est-pret-a-etre-apparie-a-une-personne-suivie', { numeroDeSerie }),
      );
      return true;
    } catch {
      // L'intercepteur a déjà informé : ne pas doubler l'avis.
      return false;
    }
  }
}
