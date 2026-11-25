import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import {
  Page,
  TAILLE_PAGE_PAR_DEFAUT,
  accumuler,
  aUnePageSuivante,
  pageVide,
} from '../../partage/modeles-pagination';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_OBJETS_CONNECTES } from './libelles-service-objets-connectes';

/** Fiche d'un modèle, telle que la section 9 de l'avis la demande. */
/** Une étape de la mise en service, telle qu'on la suit au domicile. */
export interface EtapeDeMiseEnService {
  readonly rang: number;
  readonly intitule: string;
  readonly detail: string;
}

export interface VueModele {
  readonly code: string;
  readonly fabricant: string;
  readonly modele: string;
  readonly famille: string;
  readonly libelleFamille: string;
  readonly statutCommercial: string;
  readonly homologationSanteCanada: string;
  readonly parametresRecueillis: readonly string[];
  readonly precision: string;
  readonly frequenceHeures: number;
  readonly protocole: string;
  readonly libelleProtocole: string;
  readonly format: string;
  readonly libelleFormat: string;
  readonly connectivite: string;
  readonly exigeUnePasserelle: boolean;
  readonly fonctionneHorsConnexion: boolean;
  readonly mesuresMemorisees: number;
  readonly autonomieJours: number;
  readonly appariement: string;
  readonly consommables: string;
  readonly installation: string;
  readonly entretien: string;
  readonly desinfection: string;
  readonly dureeDeVieJours: number;
  readonly miseAJourMicrologiciel: string;
  readonly cybersecurite: string;
  readonly optionSansTelephone: string;
  readonly convientSansTelephone: boolean;
  /** Marche à suivre pour mettre l'appareil en service, déduite de ce que le modèle déclare. */
  readonly miseEnService: readonly EtapeDeMiseEnService[];
  /** Ce que la plateforme attend de ses trames : transport, puis lecture de la charge. */
  readonly contratDeDonnees: string;
}

export interface VueAppairage {
  readonly numeroDeSerie: string;
  readonly codeModele: string;
  readonly fabricant: string | null;
  readonly modele: string | null;
  readonly famille: string | null;
  readonly protocole: string | null;
  readonly format: string | null;
  readonly usager: string;
  readonly appairePar: string;
  readonly appaireA: string;
  readonly termineA: string | null;
  readonly motifDeFin: string | null;
  readonly actif: boolean;
}

export interface TrameArchivee {
  readonly numeroDeSerie: string;
  readonly codeModele: string;
  readonly charge: string | null;
  readonly recueA: string;
  readonly resultat: string;
}

export interface VueTrameSimulee {
  readonly numeroDeSerie: string;
  readonly codeModele: string;
  readonly chargeHexadecimale: string | null;
  readonly champs: Readonly<Record<string, string>>;
  readonly recueA: string;
}

/**
 * Catalogue, appairage et diagnostic des objets connectés (section 9 de l'avis).
 *
 * <p>Le catalogue vient du serveur plutôt que d'une liste écrite ici : c'est la fiche déclarée à
 * côté du décodeur qui fait foi. Recopier les caractéristiques dans l'interface les ferait diverger
 * du comportement réel au premier changement de protocole d'un fabricant.
 */
@Injectable({ providedIn: 'root' })
export class ServiceObjetsConnectes {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_OBJETS_CONNECTES);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  private readonly catalogueCourant = signal<readonly VueModele[]>([]);
  private readonly lignes = signal<readonly VueAppairage[]>([]);
  private readonly dernierePage = signal<Page<VueAppairage>>(pageVide<VueAppairage>());
  private readonly chargementEnCours = signal(false);
  private readonly tramesCourantes = signal<readonly TrameArchivee[]>([]);
  private readonly appareilInspecte = signal<string | null>(null);
  private readonly derniereSimulation = signal<VueTrameSimulee | null>(null);
  private readonly sansTelephoneSeulement = signal(false);

  readonly catalogue = this.catalogueCourant.asReadonly();
  readonly elements = this.lignes.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly trames = this.tramesCourantes.asReadonly();
  readonly inspecte = this.appareilInspecte.asReadonly();
  readonly simulation = this.derniereSimulation.asReadonly();
  readonly sansTelephone = this.sansTelephoneSeulement.asReadonly();

  readonly total = computed(() => this.dernierePage().total);
  readonly nombreCharges = computed(() => this.lignes().length);
  readonly resteACharger = computed(() => aUnePageSuivante(this.dernierePage()));

  readonly appareilsActifs = computed(
    () => this.lignes().filter((appairage) => appairage.actif).length,
  );

  async rafraichir(): Promise<void> {
    await Promise.all([this.chargerLeCatalogue(), this.charger(0)]);
  }

  async chargerLaSuite(): Promise<void> {
    if (!this.resteACharger() || this.chargementEnCours()) {
      return;
    }
    await this.charger(this.dernierePage().numeroPage + 1);
  }

  basculerSansTelephone(): void {
    this.sansTelephoneSeulement.update((actif) => !actif);
    void this.chargerLeCatalogue();
  }

  async appairer(numeroDeSerie: string, codeModele: string, usager: string): Promise<boolean> {
    return this.agir(
      () =>
        firstValueFrom(
          this.http.post(urlApi('/api/objets-connectes/appairages'), {
            numeroDeSerie,
            codeModele,
            usager,
          }),
        ) as Promise<unknown>,
      this.t('ecran.service-objets-connectes.appareil-connecte-au-dossier', { numeroDeSerie }),
    );
  }

  /** La clôture exige un motif : récupération, panne ou perte n'appellent pas la même suite. */
  async clore(numeroDeSerie: string, motif: string): Promise<boolean> {
    return this.agir(
      () =>
        firstValueFrom(
          this.http.post(
            urlApi(`/api/objets-connectes/appairages/${encodeURIComponent(numeroDeSerie)}/cloture`),
            { motif },
          ),
        ) as Promise<unknown>,
      this.t('ecran.service-objets-connectes.appairage-cloture'),
    );
  }

  /**
   * Produit la trame qu'émettrait l'appareil, sans la déposer.
   *
   * <p>Sert au diagnostic d'un domicile silencieux : elle montre à quoi devrait ressembler la trame
   * attendue, ce qui permet de dire si le défaut vient de l'appareil, du réseau ou de la plateforme.
   */
  async simuler(numeroDeSerie: string, codeModele: string, valeur: number): Promise<void> {
    try {
      this.derniereSimulation.set(
        await firstValueFrom(
          this.http.post<VueTrameSimulee>(urlApi('/api/objets-connectes/simulation'), {
            numeroDeSerie,
            codeModele,
            valeur,
          }),
        ),
      );
    } catch {
      this.derniereSimulation.set(null);
    }
  }

  /** Dépose la trame simulée, qui traverse alors le décodeur de production. */
  async deposerLaSimulation(): Promise<boolean> {
    const trame = this.derniereSimulation();
    if (!trame) {
      return false;
    }
    return this.agir(
      () =>
        firstValueFrom(
          this.http.post(urlApi('/api/objets-connectes/trames'), {
            numeroDeSerie: trame.numeroDeSerie,
            codeModele: trame.codeModele,
            chargeHexadecimale: trame.chargeHexadecimale,
            champs: trame.champs,
          }),
        ) as Promise<unknown>,
      this.t('ecran.service-objets-connectes.trame-deposee-et-decodee'),
    );
  }

  async inspecter(numeroDeSerie: string | null): Promise<void> {
    this.appareilInspecte.set(numeroDeSerie);
    try {
      let parametres = new HttpParams().set('page', 0).set('taille', 25);
      if (numeroDeSerie) {
        parametres = parametres.set('numeroDeSerie', numeroDeSerie);
      }
      const page = await firstValueFrom(
        this.http.get<Page<TrameArchivee>>(urlApi('/api/objets-connectes/trames'), {
          params: parametres,
        }),
      );
      this.tramesCourantes.set(page.elements);
    } catch {
      this.tramesCourantes.set([]);
    }
  }

  private async agir(appel: () => Promise<unknown>, confirmation: string): Promise<boolean> {
    try {
      await appel();
      this.notifications.succes(confirmation);
      await this.charger(0);
      if (this.appareilInspecte() !== null) {
        await this.inspecter(this.appareilInspecte());
      }
      return true;
    } catch {
      // L'intercepteur d'erreurs a déjà expliqué le refus.
      return false;
    }
  }

  private async chargerLeCatalogue(): Promise<void> {
    try {
      const parametres = this.sansTelephoneSeulement()
        ? new HttpParams().set('sansTelephone', true)
        : new HttpParams();
      this.catalogueCourant.set(
        await firstValueFrom(
          this.http.get<VueModele[]>(urlApi('/api/objets-connectes/modeles'), {
            params: parametres,
          }),
        ),
      );
    } catch {
      this.catalogueCourant.set([]);
    }
  }

  private async charger(numeroPage: number): Promise<void> {
    this.chargementEnCours.set(true);
    try {
      const parametres = new HttpParams()
        .set('page', numeroPage)
        .set('taille', TAILLE_PAGE_PAR_DEFAUT);

      const page = await firstValueFrom(
        this.http.get<Page<VueAppairage>>(urlApi('/api/objets-connectes/appairages'), {
          params: parametres,
        }),
      );

      this.dernierePage.set(page);
      this.lignes.update((dejaCharges) => accumuler(dejaCharges, page));
    } catch {
      // Déjà signalé.
    } finally {
      this.chargementEnCours.set(false);
    }
  }
}
