import { DatePipe, NgTemplateOutlet } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { Horloge } from '../../noyau/horloge';
import { Notifications } from '../../noyau/notifications';
import { VueChamp } from '../exploitation/reglages-module';
import {
  Lieu,
  ModuleLocal,
  ServiceParametresLocaux,
  ValeurResolue,
  libelleDuParametre,
  provenance,
} from './service-parametres-locaux';

/**
 * Paramètres par territoire et par unité administrative (critère 1.3 du Devis, ADR-0024).
 *
 * <p>Chaque lieu montre ce qui y vaut aujourd'hui et d'où cela vient : l'unité, puis son territoire,
 * puis l'établissement, puis le défaut du module. Fixer une valeur l'ajoute à l'historique avec sa
 * date d'effet — jamais avant aujourd'hui —; revenir à la valeur héritée en ajoute une sans valeur.
 * Rien ne s'efface.
 *
 * <p>Le formulaire s'ouvre sous la ligne du lieu, dans le flux de la page : rien n'est recouvert.
 */
@Component({
  selector: 'ts-parametres-locaux',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, FormsModule, NgTemplateOutlet, RouterLink],
  styles: `
    .ts-carte + .ts-carte {
      margin-top: var(--ts-espace-5);
    }

    .liste {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .liste--unites {
      margin-top: var(--ts-espace-2);
      flex: 1 1 100%;
    }

    .ligne {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      align-items: flex-start;
      justify-content: space-between;
      padding: var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }

    .ligne--inactive {
      background: var(--ts-surface-attenuee);
    }

    .ligne__principal {
      flex: 1 1 16rem;
      min-width: 0;
    }

    .ligne__titre {
      margin: 0 0 var(--ts-espace-1);
      font-weight: var(--ts-graisse-forte);
      overflow-wrap: anywhere;
    }

    .ligne__meta,
    .aide,
    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .formulaire {
      display: grid;
      grid-template-columns: minmax(0, 2fr) minmax(0, 1fr);
      gap: var(--ts-espace-2);
      flex: 1 1 100%;
      padding: var(--ts-espace-4);
      border: 1px dashed var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
    }

    @media (max-width: 40rem) {
      .formulaire {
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

    .actions {
      grid-column: 1 / -1;
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1);
    }

    details {
      flex: 1 1 100%;
      font-size: var(--ts-taille-s);
    }

    details summary {
      cursor: pointer;
      min-height: 24px;
    }
  `,
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Paramètres par territoire</h1>
        <p class="ts-entete-page__precision">
          Une valeur distincte pour un territoire ou une unité administrative. La plus précise
          l'emporte&nbsp;: unité, puis territoire, puis établissement (écran
          <a routerLink="/parametres">Paramètres</a>), puis défaut du module.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @for (module of modules(); track module.module) {
      @for (champ of module.champs; track champ.cle) {
        <section class="ts-carte" [attr.aria-labelledby]="'titre-' + module.module + '-' + champ.cle">
          <div class="ts-carte__entete">
            <h2 [id]="'titre-' + module.module + '-' + champ.cle">{{ libelle(champ.cle) }}</h2>
          </div>
          <div class="ts-carte__corps">
            <p class="aide">
              Établissement : <strong>{{ valeurDe(module.etablissement, champ.cle)?.valeur }}</strong>
              ({{ provenanceDe(module.etablissement, champ.cle) }}). {{ bornes(champ) }}
            </p>
            <ul class="liste">
              @for (territoire of module.territoires; track territoire.code) {
                <li class="ligne" [class.ligne--inactive]="!territoire.actif">
                  <ng-container
                    *ngTemplateOutlet="ligneDuLieu; context: { lieu: territoire, module, champ }"
                  ></ng-container>
                  @if (territoire.unites.length > 0) {
                    <ul class="liste liste--unites" [attr.aria-label]="'Unités de ' + territoire.libelle">
                      @for (unite of territoire.unites; track unite.code) {
                        <li class="ligne" [class.ligne--inactive]="!unite.actif">
                          <ng-container
                            *ngTemplateOutlet="ligneDuLieu; context: { lieu: unite, module, champ }"
                          ></ng-container>
                        </li>
                      }
                    </ul>
                  }
                </li>
              } @empty {
                <li class="vide">
                  Aucun territoire : déclarez-les à l'écran <a routerLink="/organisation">Organisation</a>.
                </li>
              }
            </ul>
          </div>
        </section>
      }
    } @empty {
      <p class="vide">{{ chargement() ? 'Chargement…' : 'Aucun paramètre ne se règle par lieu pour vos modules.' }}</p>
    }

    <ng-template #ligneDuLieu let-lieu="lieu" let-module="module" let-champ="champ">
      <div class="ligne__principal">
        <p class="ligne__titre">
          {{ lieu.niveau === 'UNITE' ? 'Unité' : 'Territoire' }} — {{ lieu.libelle }}
          @if (!lieu.actif) {
            <span class="ts-etiquette">Désactivé</span>
          }
        </p>
        <p class="ligne__meta">
          Vaut <strong>{{ valeurDe(lieu.valeurs, champ.cle)?.valeur }}</strong>
          ({{ provenanceDe(lieu.valeurs, champ.cle) }})
        </p>
      </div>
      @if (lieu.actif) {
        <button
          type="button"
          class="ts-bouton ts-bouton--compact"
          [attr.aria-expanded]="edition() === cle(module, champ, lieu)"
          [attr.aria-label]="'Modifier la valeur pour ' + lieu.libelle"
          (click)="ouvrir(module, champ, lieu)"
        >
          Modifier
        </button>
      }
      @if (edition() === cle(module, champ, lieu)) {
        <form class="formulaire" (ngSubmit)="enregistrer(module, champ, lieu, saisie.valeur)">
          <div class="champ">
            <label [for]="'valeur-' + cle(module, champ, lieu)">Valeur pour {{ lieu.libelle }}</label>
            <input
              [id]="'valeur-' + cle(module, champ, lieu)"
              class="ts-champ__controle"
              name="valeur"
              [type]="champ.type === 'integer' ? 'number' : 'text'"
              [attr.min]="champ.minimum"
              [attr.max]="champ.maximum"
              [(ngModel)]="saisie.valeur"
              required
            />
          </div>
          <div class="champ">
            <label [for]="'du-' + cle(module, champ, lieu)">À partir du</label>
            <input
              [id]="'du-' + cle(module, champ, lieu)"
              class="ts-champ__controle"
              type="date"
              name="du"
              [min]="aujourdHui"
              [(ngModel)]="saisie.du"
            />
          </div>
          <div class="actions">
            <button type="submit" class="ts-bouton">Enregistrer la valeur</button>
            <button type="button" class="ts-bouton ts-bouton--discret" (click)="enregistrer(module, champ, lieu, '')">
              Revenir à la valeur héritée
            </button>
            <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">Annuler</button>
          </div>
        </form>
      }
      @if (lieu.historique.length > 0) {
        <details>
          <summary>Historique de {{ lieu.libelle }} ({{ lieu.historique.length }})</summary>
          <ul>
            @for (surcharge of lieu.historique; track surcharge.saisieA) {
              <li>
                {{ surcharge.valeur ?? 'retour à la valeur héritée' }}, à partir du
                {{ surcharge.effectifDu | date: 'longDate' }} — {{ surcharge.auteur }}
              </li>
            }
          </ul>
        </details>
      }
    </ng-template>
  `,
})
export class ParametresLocaux {
  private readonly service = inject(ServiceParametresLocaux);
  private readonly notifications = inject(Notifications);

  protected readonly modules = signal<readonly ModuleLocal[]>([]);
  protected readonly chargement = signal(true);
  protected readonly edition = signal<string | null>(null);
  protected readonly annonce = signal('');
  protected readonly aujourdHui = inject(Horloge).aujourdHui();
  protected saisie = { valeur: '', du: '' };

  constructor() {
    void this.charger();
  }

  protected libelle(cle: string): string {
    return libelleDuParametre(cle);
  }

  protected valeurDe(valeurs: readonly ValeurResolue[], cle: string): ValeurResolue | undefined {
    return valeurs.find((valeur) => valeur.cle === cle);
  }

  protected provenanceDe(valeurs: readonly ValeurResolue[], cle: string): string {
    const valeur = this.valeurDe(valeurs, cle);
    return valeur ? provenance(valeur) : '';
  }

  protected bornes(champ: VueChamp): string {
    return champ.minimum !== null && champ.maximum !== null
      ? `De ${champ.minimum} à ${champ.maximum}.`
      : '';
  }

  protected cle(module: ModuleLocal, champ: VueChamp, lieu: Lieu): string {
    return `${module.module}-${champ.cle}-${lieu.niveau}-${lieu.code}`;
  }

  protected ouvrir(module: ModuleLocal, champ: VueChamp, lieu: Lieu): void {
    const cle = this.cle(module, champ, lieu);
    this.saisie = { valeur: this.valeurDe(lieu.valeurs, champ.cle)?.valeur ?? '', du: '' };
    this.edition.set(this.edition() === cle ? null : cle);
  }

  /** Une valeur vide rend le lieu à la valeur héritée, à partir de la date choisie. */
  protected async enregistrer(module: ModuleLocal, champ: VueChamp, lieu: Lieu, valeur: string): Promise<void> {
    try {
      await this.service.surcharger(module.module, champ.cle, lieu, valeur, this.saisie.du);
      const message = valeur
        ? `${lieu.libelle} : ${valeur} à partir du ${this.saisie.du || 'jour même'}.`
        : `${lieu.libelle} revient à la valeur héritée.`;
      this.notifications.succes('Paramètre enregistré', message);
      this.annonce.set(message);
      this.edition.set(null);
      await this.charger();
    } catch {
      // Le refus du serveur (date passée, valeur hors bornes, lieu désactivé) est affiché par
      // l'intercepteur.
    }
  }

  private async charger(): Promise<void> {
    try {
      this.modules.set(await this.service.charger());
    } catch {
      this.modules.set([]);
    } finally {
      this.chargement.set(false);
    }
  }
}
