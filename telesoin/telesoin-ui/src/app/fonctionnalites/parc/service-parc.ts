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
import { libellesDeLEcran, Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_PARC } from './libelles-service-parc';

export type EtatAppareil =
  | 'EN_STOCK'
  | 'ATTRIBUE'
  | 'ACTIF'
  | 'EN_DEFAUT'
  | 'EN_REPARATION'
  | 'PERDU'
  | 'EN_RECUPERATION'
  | 'EN_DESINFECTION'
  | 'RETIRE';

export type FamilleAppareil =
  | 'THERMOMETRE'
  | 'BALANCE'
  | 'OXYMETRE'
  | 'GLUCOMETRE'
  | 'TENSIOMETRE'
  | 'PILULIER'
  | 'DETECTEUR_DE_CHUTE'
  | 'CAPTEUR_DE_MOUVEMENT'
  | 'PASSERELLE';

export interface LigneParc {
  readonly numeroDeSerie: string;
  readonly famille: FamilleAppareil;
  readonly libelleFamille: string;
  readonly modele: string | null;
  readonly etat: EtatAppareil;
  readonly libelleEtat: string;
  readonly usager: string | null;
  readonly attribueA: string | null;
  readonly reattributions: number;
  readonly motif: string | null;
}

/**
 * Un modèle du catalogue des objets connectés, tel que le formulaire d'entrée s'en sert.
 *
 * <p>Réduit à ce dont l'inventaire a besoin : le code, ce qu'on lit à l'écran, la famille qu'il
 * impose, et de quoi dire à l'utilisateur ce que la plateforme saura décoder. La fiche complète —
 * autonomie, entretien, homologation — vit à l'écran des objets connectés.
 */
export interface ModeleDuCatalogue {
  readonly code: string;
  readonly fabricant: string;
  readonly modele: string;
  readonly famille: FamilleAppareil;
  readonly libelleFamille: string;
  readonly libelleProtocole: string;
  readonly libelleFormat: string;
  readonly exigeUnePasserelle: boolean;
}

export interface CompteursParc {
  readonly total: number;
  readonly actifs: number;
  readonly enReserve: number;
  readonly reattributions: number;
  readonly enDefautOuPerdus: number;
}

/**
 * Inventaire du parc et actions logistiques (lot E).
 *
 * <p>Après chaque action, l'inventaire et les compteurs sont rechargés depuis le serveur plutôt que
 * corrigés localement : le cycle de vie d'un appareil est arbitré par le domaine, qui refuse les
 * transitions interdites. Recopier ces règles ici les ferait diverger à la première évolution.
 */
@Injectable({ providedIn: 'root' })
export class ServiceParc {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_PARC);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  private readonly lignes = signal<readonly LigneParc[]>([]);
  private readonly dernierePage = signal<Page<LigneParc>>(pageVide<LigneParc>());
  private readonly chargementEnCours = signal(false);
  private readonly compteursCourants = signal<CompteursParc | null>(null);
  private readonly etatFiltre = signal<EtatAppareil | null>(null);
  private readonly familleFiltre = signal<FamilleAppareil | null>(null);
  private readonly modelesCatalogue = signal<readonly ModeleDuCatalogue[]>([]);

  readonly elements = this.lignes.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly compteurs = this.compteursCourants.asReadonly();
  readonly etat = this.etatFiltre.asReadonly();
  readonly famille = this.familleFiltre.asReadonly();

  readonly total = computed(() => this.dernierePage().total);
  readonly nombreCharges = computed(() => this.lignes().length);
  readonly resteACharger = computed(() => aUnePageSuivante(this.dernierePage()));

  async rafraichir(): Promise<void> {
    await Promise.all([this.charger(0), this.chargerLesCompteurs()]);
  }

  async chargerLaSuite(): Promise<void> {
    if (!this.resteACharger() || this.chargementEnCours()) {
      return;
    }
    await this.charger(this.dernierePage().numeroPage + 1);
  }

  readonly modeles = this.modelesCatalogue.asReadonly();

  filtrerParEtat(etat: EtatAppareil | null): void {
    this.etatFiltre.set(etat);
    void this.charger(0);
  }

  filtrerParFamille(famille: FamilleAppareil | null): void {
    this.familleFiltre.set(famille);
    void this.charger(0);
  }

  /**
   * Modèles que la plateforme sait décoder.
   *
   * <p>Ce sont ceux du catalogue des objets connectés : chacun déclare son protocole de transport
   * et le format de ses trames, et la plateforme possède le décodeur correspondant. Entrer en parc
   * un modèle pris dans cette liste garantit que ses mesures seront comprises quand il émettra.
   *
   * <p>Un modèle saisi à la main n'apportait pas cette garantie : « Balance Withings » écrit dans
   * un champ libre ne dit rien au décodeur, et l'écart ne se découvrait qu'à la première trame
   * refusée — chez l'usager, après l'installation.
   */
  async chargerLesModeles(): Promise<void> {
    if (this.modelesCatalogue().length > 0) {
      return;
    }
    try {
      this.modelesCatalogue.set(
        await firstValueFrom(
          this.http.get<ModeleDuCatalogue[]>(urlApi('/api/objets-connectes/modeles')),
        ),
      );
    } catch {
      // Le catalogue est une aide au remplissage : son absence ne doit pas empêcher d'inventorier
      // un appareil, et le formulaire garde sa saisie libre.
    }
  }

  async entrerEnParc(
    numeroDeSerie: string,
    famille: FamilleAppareil,
    modele: string,
  ): Promise<boolean> {
    return this.agir(
      () =>
        firstValueFrom(
          this.http.post(urlApi('/api/parc'), { numeroDeSerie, famille, modele }),
        ) as Promise<unknown>,
      this.t('ecran.service-parc.appareil-entre-en-parc', { numeroDeSerie }),
    );
  }

  async attribuer(numeroDeSerie: string, usager: string): Promise<boolean> {
    return this.agir(
      () =>
        firstValueFrom(
          this.http.post(urlApi(`/api/parc/${encodeURIComponent(numeroDeSerie)}/attribution`), {
            usager,
          }),
        ) as Promise<unknown>,
      this.t('ecran.service-parc.appareil-attribue', { numeroDeSerie }),
    );
  }

  async activer(numeroDeSerie: string): Promise<boolean> {
    return this.transition(numeroDeSerie, 'activation', this.t('ecran.service-parc.appareil-active-au-domicile'));
  }

  async desinfecter(numeroDeSerie: string): Promise<boolean> {
    return this.transition(numeroDeSerie, 'desinfection', this.t('ecran.service-parc.appareil-mis-en-desinfection'));
  }

  async remettreEnStock(numeroDeSerie: string): Promise<boolean> {
    return this.transition(numeroDeSerie, 'remise-en-stock', this.t('ecran.service-parc.appareil-remis-en-reserve'));
  }

  async signalerUnDefaut(numeroDeSerie: string, motif: string): Promise<boolean> {
    return this.transition(numeroDeSerie, 'defaut', this.t('ecran.service-parc.defaut-signale'), motif);
  }

  async recuperer(numeroDeSerie: string, motif: string): Promise<boolean> {
    return this.transition(numeroDeSerie, 'recuperation', this.t('ecran.service-parc.recuperation-demandee'), motif);
  }

  private async transition(
    numeroDeSerie: string,
    action: string,
    confirmation: string,
    motif?: string,
  ): Promise<boolean> {
    const url = urlApi(`/api/parc/${encodeURIComponent(numeroDeSerie)}/${action}`);
    return this.agir(
      () =>
        firstValueFrom(
          this.http.post(url, motif === undefined ? {} : { motif }),
        ) as Promise<unknown>,
      confirmation,
    );
  }

  /**
   * Exécute une action, puis recharge. Une transition refusée par le domaine laisse l'inventaire
   * inchangé — l'intercepteur d'erreurs a déjà expliqué le refus.
   */
  private async agir(appel: () => Promise<unknown>, confirmation: string): Promise<boolean> {
    try {
      await appel();
      this.notifications.succes(confirmation);
      await this.rafraichir();
      return true;
    } catch {
      return false;
    }
  }

  private async charger(numeroPage: number): Promise<void> {
    this.chargementEnCours.set(true);
    try {
      let parametres = new HttpParams()
        .set('page', numeroPage)
        .set('taille', TAILLE_PAGE_PAR_DEFAUT);

      const etat = this.etatFiltre();
      if (etat) {
        parametres = parametres.set('etat', etat);
      }
      const famille = this.familleFiltre();
      if (famille) {
        parametres = parametres.set('famille', famille);
      }

      const page = await firstValueFrom(
        this.http.get<Page<LigneParc>>(urlApi('/api/parc'), { params: parametres }),
      );

      this.dernierePage.set(page);
      this.lignes.update((dejaCharges) => accumuler(dejaCharges, page));
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur.
    } finally {
      this.chargementEnCours.set(false);
    }
  }

  private async chargerLesCompteurs(): Promise<void> {
    try {
      this.compteursCourants.set(
        await firstValueFrom(this.http.get<CompteursParc>(urlApi('/api/parc/compteurs'))),
      );
    } catch {
      this.compteursCourants.set(null);
    }
  }
}

/** Familles proposées à la saisie, dans l'ordre où elles servent au télésuivi à domicile. */
export const FAMILLES = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_PARC> = livre(LIBELLES_SERVICE_PARC)): readonly { readonly code: FamilleAppareil; readonly libelle: string }[] => ([
  { code: 'OXYMETRE', get libelle() { return traduire('ecran.service-parc.oxymetre-de-pouls'); } },
  { code: 'TENSIOMETRE', get libelle() { return traduire('ecran.service-parc.tensiometre'); } },
  { code: 'BALANCE', get libelle() { return traduire('ecran.service-parc.balance'); } },
  { code: 'GLUCOMETRE', get libelle() { return traduire('ecran.service-parc.glucometre'); } },
  { code: 'THERMOMETRE', get libelle() { return traduire('ecran.service-parc.thermometre'); } },
  { code: 'PILULIER', get libelle() { return traduire('ecran.service-parc.pilulier-intelligent'); } },
  { code: 'DETECTEUR_DE_CHUTE', get libelle() { return traduire('ecran.service-parc.detecteur-de-chute'); } },
  { code: 'CAPTEUR_DE_MOUVEMENT', get libelle() { return traduire('ecran.service-parc.capteur-de-mouvement'); } },
  { code: 'PASSERELLE', get libelle() { return traduire('ecran.service-parc.passerelle-cellulaire'); } },
]);
