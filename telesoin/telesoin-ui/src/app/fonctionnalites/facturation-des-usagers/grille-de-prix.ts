import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';
import { LIBELLES_GRILLE_DE_PRIX } from './libelles-grille-de-prix';
import {
  GrillesDePrix,
  ModeleDeLicence,
  ServiceFacturationDesUsagers,
  VersionDeGrille,
} from './service-facturation-des-usagers';

/** Les items du bordereau de chaque modèle de licence (addenda no 3). */
export const ITEMS_DU_MODELE: Readonly<Record<ModeleDeLicence, readonly number[]>> = {
  USAGERS: [11, 12],
  UTILISATEURS: [5, 6, 7, 8, 9, 10],
};

/** Seuil d'alerte proposé tant qu'aucune version n'en fixe un : le prorata dépassé de plus de 20 %. */
export const SEUIL_PROPOSE = 80;

/** Un prix en cours de saisie : texte tel que tapé, le serveur le valide en décimal exact. */
export interface PrixSaisi {
  item: number;
  annee: number;
  cout: string;
  volume: string;
}

/** Les prix d'une version, prêts à reprendre pour la suivante. */
export function prixRepris(version: VersionDeGrille | null | undefined): PrixSaisi[] {
  return (version?.prix ?? []).map((prix) => ({
    item: prix.item,
    annee: prix.annee,
    cout: prix.coutUnitaireAnnuel,
    volume: prix.volume === null || prix.volume === undefined ? '' : String(prix.volume),
  }));
}

/** La prochaine année du contrat à saisir. */
export function anneeSuivante(prix: readonly PrixSaisi[]): number {
  return prix.reduce((plusGrande, unPrix) => Math.max(plusGrande, unPrix.annee), 0) + 1;
}

/**
 * Grille de prix d'un établissement (US-630, ADR-0250) : l'exploitation saisit les coûts unitaires du bordereau
 * signé, en versions successives. Aucun prix n'est proposé d'office : l'écran reprend la version en vigueur.
 */
@Component({
  selector: 'ts-grille-de-prix',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule, Pagination],
  styles: `
    :host {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: var(--ts-espace-3);
      min-width: 0;
    }

    :host > * {
      min-width: 0;
    }

    .entete,
    .ligne {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: var(--ts-espace-3);
      align-items: end;
      min-width: 0;
    }

    .ligne {
      grid-template-columns: repeat(4, minmax(0, 1fr)) auto;
      margin: 0;
      padding: var(--ts-espace-2) 0;
      border: 0;
      border-top: 1px solid var(--ts-bordure);
    }

    @media (max-width: 48rem) {
      .entete,
      .ligne {
        grid-template-columns: minmax(0, 1fr);
      }
    }

    .champ {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      min-width: 0;
    }

    .champ > label {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .prix {
      list-style: none;
      margin: 0;
      padding: 0;
    }

    .aide,
    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    td,
    th {
      overflow-wrap: anywhere;
    }
  `,
  template: `
    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
    <p class="aide">{{ t('ecran.grille-de-prix.precision') }}</p>
    @if (grilles(); as lesGrilles) {
      @if (lesGrilles.enVigueur; as enVigueur) {
        <p>
          {{ t('ecran.grille-de-prix.en-vigueur', { version: enVigueur.version, saisieLe: (enVigueur.saisieLe | date: 'medium'), saisiePar: enVigueur.saisiePar }) }}
        </p>
      } @else {
        <p class="ts-avis ts-avis--avertissement">{{ t('ecran.grille-de-prix.aucune-grille') }}</p>
      }

      @if (lesGrilles.versions.length > 0) {
        <div class="ts-tableau-cadre" tabindex="0" role="region" [attr.aria-label]="t('ecran.grille-de-prix.legende-versions')">
          <table class="ts-tableau">
            <caption class="ts-lecteur-ecran">{{ t('ecran.grille-de-prix.legende-versions') }}</caption>
            <thead>
              <tr>
                <th scope="col">{{ t('ecran.grille-de-prix.version') }}</th>
                <th scope="col">{{ t('ecran.grille-de-prix.modele') }}</th>
                <th scope="col">{{ t('ecran.grille-de-prix.seuil') }}</th>
                <th scope="col">{{ t('ecran.grille-de-prix.nombre-de-prix') }}</th>
                <th scope="col">{{ t('ecran.grille-de-prix.saisie-le') }}</th>
                <th scope="col">{{ t('ecran.grille-de-prix.saisie-par') }}</th>
              </tr>
            </thead>
            <tbody>
              @for (version of pagesDesVersions.elements(); track version.version) {
                <tr>
                  <th scope="row">{{ version.version }}</th>
                  <td>{{ libelleDuModele(version.modele) }}</td>
                  <td class="ts-chiffres">{{ version.seuilDAlerte }}</td>
                  <td class="ts-chiffres">{{ version.prix.length }}</td>
                  <td>{{ version.saisieLe | date: 'medium' }}</td>
                  <td>{{ version.saisiePar }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        <ts-pagination [pagination]="pagesDesVersions" [objet]="t('ecran.grille-de-prix.versions')" />
      }

      <form (ngSubmit)="enregistrer()">
        <h3>{{ t('ecran.grille-de-prix.saisir') }}</h3>
        <div class="entete">
          <div class="champ">
            <label for="grille-modele">{{ t('ecran.grille-de-prix.modele') }}</label>
            <select id="grille-modele" class="ts-champ__controle" name="modele" [ngModel]="modele()"
              (ngModelChange)="changerDeModele($event)">
              <option value="USAGERS">{{ t('ecran.grille-de-prix.modele-usagers') }}</option>
              <option value="UTILISATEURS">{{ t('ecran.grille-de-prix.modele-utilisateurs') }}</option>
            </select>
          </div>
          <div class="champ">
            <label for="grille-seuil">{{ t('ecran.grille-de-prix.seuil') }}</label>
            <input id="grille-seuil" class="ts-champ__controle" type="number" name="seuil" min="1" max="100"
              required [(ngModel)]="seuil" />
          </div>
        </div>
        <p id="grille-aide-cout" class="aide">{{ t('ecran.grille-de-prix.aide-cout') }}</p>
        @if (prix().length > 0) {
          <ul class="prix" [attr.aria-label]="t('ecran.grille-de-prix.prix')">
            @for (unPrix of pagesDesPrix.elements(); track unPrix) {
              @let rang = prix().indexOf(unPrix) + 1;
              <li>
                <fieldset class="ligne">
                  <legend class="ts-lecteur-ecran">{{ t('ecran.grille-de-prix.prix-n', { rang }) }}</legend>
                  <div class="champ">
                    <label [for]="'grille-item-' + rang">{{ t('ecran.grille-de-prix.item') }}</label>
                    <select [id]="'grille-item-' + rang" class="ts-champ__controle" [name]="'item-' + rang"
                      [(ngModel)]="unPrix.item">
                      @for (item of items(); track item) {
                        <option [ngValue]="item">{{ t('ecran.grille-de-prix.item-n', { item }) }}</option>
                      }
                    </select>
                  </div>
                  <div class="champ">
                    <label [for]="'grille-annee-' + rang">{{ t('ecran.grille-de-prix.annee') }}</label>
                    <input [id]="'grille-annee-' + rang" class="ts-champ__controle" type="number" min="1" max="20"
                      required [name]="'annee-' + rang" [(ngModel)]="unPrix.annee" />
                  </div>
                  <div class="champ">
                    <label [for]="'grille-cout-' + rang">{{ t('ecran.grille-de-prix.cout') }}</label>
                    <input [id]="'grille-cout-' + rang" class="ts-champ__controle" type="text" inputmode="decimal"
                      required autocomplete="off" aria-describedby="grille-aide-cout" [name]="'cout-' + rang"
                      [(ngModel)]="unPrix.cout" />
                  </div>
                  <div class="champ">
                    <label [for]="'grille-volume-' + rang">{{ t('ecran.grille-de-prix.volume') }}</label>
                    <input [id]="'grille-volume-' + rang" class="ts-champ__controle" type="number" min="0"
                      [name]="'volume-' + rang" [(ngModel)]="unPrix.volume" />
                  </div>
                  <button type="button" class="ts-bouton ts-bouton--discret"
                    [attr.aria-label]="t('ecran.grille-de-prix.retirer-le-prix', { rang })" (click)="retirer(unPrix)">
                    {{ t('ecran.grille-de-prix.retirer') }}
                  </button>
                </fieldset>
              </li>
            }
          </ul>
          <ts-pagination [pagination]="pagesDesPrix" [objet]="t('ecran.grille-de-prix.prix')" />
        } @else {
          <p class="vide">{{ t('ecran.grille-de-prix.aucun-prix') }}</p>
        }
        <div class="actions">
          <button type="button" class="ts-bouton ts-bouton--discret" (click)="ajouterUneAnnee()">
            {{ t('ecran.grille-de-prix.ajouter-une-annee', { annee: prochaineAnnee() }) }}
          </button>
          <button type="submit" class="ts-bouton" [disabled]="envoi() || prix().length === 0">
            {{ t('ecran.grille-de-prix.enregistrer') }}
          </button>
        </div>
      </form>
    } @else {
      <p class="vide">{{ t(chargement() ? 'ecran.grille-de-prix.chargement' : 'ecran.grille-de-prix.indisponible') }}</p>
    }
  `,
})
export class GrilleDePrix {
  protected readonly t = libellesDeLEcran(LIBELLES_GRILLE_DE_PRIX);
  readonly code = input.required<string>();
  private readonly service = inject(ServiceFacturationDesUsagers);
  private readonly notifications = inject(Notifications);

  protected readonly grilles = signal<GrillesDePrix | null>(null);
  protected readonly chargement = signal(true);
  protected readonly envoi = signal(false);
  protected readonly annonce = signal('');
  protected readonly modele = signal<ModeleDeLicence>('USAGERS');
  protected readonly prix = signal<PrixSaisi[]>([]);
  protected seuil = SEUIL_PROPOSE;
  protected readonly items = computed(() => ITEMS_DU_MODELE[this.modele()]);
  protected readonly prochaineAnnee = computed(() => anneeSuivante(this.prix()));
  protected readonly pagesDesVersions = new PaginationLocale(() => this.grilles()?.versions);
  protected readonly pagesDesPrix = new PaginationLocale(() => this.prix());

  constructor() {
    effect(() => {
      const code = this.code();
      untracked(() => void this.charger(code));
    });
  }

  protected libelleDuModele(modele: ModeleDeLicence): string {
    return this.t(modele === 'USAGERS' ? 'ecran.grille-de-prix.modele-usagers' : 'ecran.grille-de-prix.modele-utilisateurs');
  }

  protected changerDeModele(modele: ModeleDeLicence): void {
    this.modele.set(modele);
    this.prix.set([]);
  }

  protected ajouterUneAnnee(): void {
    const annee = this.prochaineAnnee();
    this.prix.set([...this.prix(), ...this.items().map((item) => ({ item, annee, cout: '', volume: '' }))]);
  }

  protected retirer(unPrix: PrixSaisi): void {
    this.prix.set(this.prix().filter((autre) => autre !== unPrix));
  }

  protected async enregistrer(): Promise<void> {
    this.envoi.set(true);
    try {
      const grilles = await this.service.definirLaGrille(this.code(), {
        modele: this.modele(),
        seuilDAlerte: Number(this.seuil),
        prix: this.prix().map((unPrix) => ({
          item: Number(unPrix.item),
          annee: Number(unPrix.annee),
          coutUnitaireAnnuel: String(unPrix.cout).trim(),
          volume: String(unPrix.volume).trim() === '' ? null : Number(unPrix.volume),
        })),
      });
      this.montrer(grilles);
      const detail = this.t('ecran.grille-de-prix.enregistree-detail', { version: grilles.enVigueur?.version ?? '' });
      this.notifications.succes(this.t('ecran.grille-de-prix.enregistree'), detail);
      this.annonce.set(detail);
    } catch {
      // Le refus du serveur (prix mal formé, item hors du modèle, doublon) est annoncé par l'intercepteur.
    } finally {
      this.envoi.set(false);
    }
  }

  private async charger(code: string): Promise<void> {
    this.chargement.set(true);
    this.grilles.set(null);
    try {
      this.montrer(await this.service.grille(code));
    } catch {
      // Le refus du serveur est annoncé par l'intercepteur.
    } finally {
      this.chargement.set(false);
    }
  }

  private montrer(grilles: GrillesDePrix): void {
    this.grilles.set(grilles);
    this.modele.set(grilles.enVigueur?.modele ?? 'USAGERS');
    this.seuil = grilles.enVigueur?.seuilDAlerte ?? SEUIL_PROPOSE;
    this.prix.set(prixRepris(grilles.enVigueur));
  }
}
