import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import {
  Page,
  TAILLE_PAGE_PAR_DEFAUT,
  accumuler,
  aUnePageSuivante,
  pageVide,
} from '../../partage/modeles-pagination';

export type EtatSuivi =
  | 'ACTIF'
  | 'SUSPENDU'
  | 'TERMINE_COMME_PREVU'
  | 'RETRAIT_VOLONTAIRE'
  | 'RETRAIT_MOTIF_CLINIQUE'
  | 'HOSPITALISATION'
  | 'CHANGEMENT_MILIEU_VIE'
  | 'PROBLEME_ADHESION'
  | 'PROBLEME_TECHNOLOGIQUE'
  | 'PROBLEME_CONNECTIVITE'
  | 'PERTE_OU_BRIS_EQUIPEMENT'
  | 'DECES';

export interface LigneCohorte {
  readonly identifiantEpisode: string;
  readonly usager: string;
  /** Nom de la personne, ou {@code null} si aucune fiche ne la porte au registre. */
  readonly nomAffichage: string | null;
  readonly codeProtocole: string;
  readonly etat: EtatSuivi;
  readonly libelleEtat: string;
  readonly activeA: string;
  readonly joursDeSuivi: number;
  readonly suiviInterrompu: boolean;
}

/**
 * Cohorte suivie, chargée page par page.
 *
 * <p>Aucune liste n'est chargée intégralement : le serveur pagine, l'interface accumule. Changer un
 * filtre repart de la page zéro et remplace l'accumulation, plutôt que d'empiler des résultats qui
 * ne correspondent plus aux critères affichés.
 */
@Injectable({ providedIn: 'root' })
export class ServiceCohorte {
  private readonly http = inject(HttpClient);

  private readonly lignes = signal<readonly LigneCohorte[]>([]);
  private readonly derniereePage = signal<Page<LigneCohorte>>(pageVide<LigneCohorte>());
  private readonly chargementEnCours = signal(false);
  private readonly terme = signal('');
  private readonly etatsFiltres = signal<readonly EtatSuivi[]>(['ACTIF', 'SUSPENDU']);

  readonly elements = this.lignes.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly termeRecherche = this.terme.asReadonly();
  readonly etats = this.etatsFiltres.asReadonly();

  readonly total = computed(() => this.derniereePage().total);
  readonly nombreCharges = computed(() => this.lignes().length);
  readonly resteACharger = computed(() => aUnePageSuivante(this.derniereePage()));

  readonly nombreInterrompus = computed(
    () => this.lignes().filter((ligne) => ligne.suiviInterrompu).length,
  );

  async rafraichir(): Promise<void> {
    await this.charger(0);
  }

  async chargerLaSuite(): Promise<void> {
    if (!this.resteACharger() || this.chargementEnCours()) {
      return;
    }
    await this.charger(this.derniereePage().numeroPage + 1);
  }

  rechercher(terme: string): void {
    this.terme.set(terme);
    void this.rafraichir();
  }

  filtrerParEtats(etats: readonly EtatSuivi[]): void {
    this.etatsFiltres.set(etats);
    void this.rafraichir();
  }

  private async charger(numeroPage: number): Promise<void> {
    this.chargementEnCours.set(true);
    try {
      let parametres = new HttpParams()
        .set('page', numeroPage)
        .set('taille', TAILLE_PAGE_PAR_DEFAUT);

      const terme = this.terme().trim();
      if (terme.length > 0) {
        parametres = parametres.set('terme', terme);
      }
      for (const etat of this.etatsFiltres()) {
        parametres = parametres.append('etats', etat);
      }

      const page = await firstValueFrom(
        this.http.get<Page<LigneCohorte>>(urlApi('/api/tableau-bord/cohorte'), {
          params: parametres,
        }),
      );

      this.derniereePage.set(page);
      this.lignes.update((dejaCharges) => accumuler(dejaCharges, page));
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur ; on conserve ce qui est affiché.
    } finally {
      this.chargementEnCours.set(false);
    }
  }
}
