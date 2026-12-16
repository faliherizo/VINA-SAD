import { NgTemplateOutlet } from '@angular/common';
import { DateRegionale } from '../../noyau/formats-regionaux';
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
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_PARAMETRES_LOCAUX } from './libelles-parametres-locaux';
import { LIBELLES_SERVICE_PARAMETRES_LOCAUX } from './libelles-service-parametres-locaux';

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
  imports: [DateRegionale, FormsModule, NgTemplateOutlet, RouterLink],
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
        <h1>{{ t('ecran.parametres-locaux.parametres-par-territoire') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.parametres-locaux.une-valeur-distincte-pour-un-territoire') }}
          <a routerLink="/parametres">{{ t('ecran.parametres-locaux.parametres') }}</a>{{ t('ecran.parametres-locaux.puis-defaut-du-module') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @for (module of modules(); track module.module) {
      @for (champ of module.champs; track champ.cle) {
        <section class="ts-carte" [attr.aria-labelledby]="'titre-' + module.module + '-' + champ.cle">
          <div class="ts-carte__entete">
            <h2 [id]="'titre-' + module.module + '-' + champ.cle">{{ libelle(champ) }}</h2>
          </div>
          <div class="ts-carte__corps">
            <p class="aide">
              {{ t('ecran.parametres-locaux.etablissement') }} <strong>{{ lisible(champ, valeurDe(module.etablissement, champ.cle)?.valeur) }}</strong>
              ({{ provenanceDe(module.etablissement, champ.cle) }}). {{ bornes(champ) }}
            </p>
            <ul class="liste">
              @for (territoire of module.territoires; track territoire.code) {
                <li class="ligne" [class.ligne--inactive]="!territoire.actif">
                  <ng-container
                    *ngTemplateOutlet="ligneDuLieu; context: { lieu: territoire, module, champ }"
                  ></ng-container>
                  @if (territoire.unites.length > 0) {
                    <ul class="liste liste--unites" [attr.aria-label]="t('ecran.parametres-locaux.unites', { territoire: territoire.libelle })">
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
                  {{ t('ecran.parametres-locaux.aucun-territoire-declarez-les-a-l-ecran') }} <a routerLink="/organisation">{{ t('ecran.parametres-locaux.organisation') }}</a>.
                </li>
              }
            </ul>
          </div>
        </section>
      }
    } @empty {
      <p class="vide">{{ t(chargement() ? 'ecran.parametres-locaux.chargement' : 'ecran.parametres-locaux.aucun-parametre-ne-se-regle-par-lieu-pour-vos') }}</p>
    }

    <ng-template #ligneDuLieu let-lieu="lieu" let-module="module" let-champ="champ">
      <div class="ligne__principal">
        <p class="ligne__titre">
          {{ t(lieu.niveau === 'UNITE' ? 'ecran.parametres-locaux.unite' : 'ecran.parametres-locaux.territoire') }} — {{ lieu.libelle }}
          @if (!lieu.actif) {
            <span class="ts-etiquette">{{ t('ecran.parametres-locaux.desactive') }}</span>
          }
        </p>
        <p class="ligne__meta">
          {{ t('ecran.parametres-locaux.vaut') }} <strong>{{ lisible(champ, valeurDe(lieu.valeurs, champ.cle)?.valeur) }}</strong>
          ({{ provenanceDe(lieu.valeurs, champ.cle) }})
        </p>
      </div>
      @if (lieu.actif) {
        <button
          type="button"
          class="ts-bouton ts-bouton--compact"
          [attr.aria-expanded]="edition() === cle(module, champ, lieu)"
          [attr.aria-label]="t('ecran.parametres-locaux.modifier-la-valeur', { lieu: lieu.libelle })"
          (click)="ouvrir(module, champ, lieu)"
        >
          {{ t('ecran.parametres-locaux.modifier') }}
        </button>
      }
      @if (edition() === cle(module, champ, lieu)) {
        <form class="formulaire" (ngSubmit)="enregistrer(module, champ, lieu, saisie.valeur)">
          <div class="champ">
            <label [for]="'valeur-' + cle(module, champ, lieu)">{{ t('ecran.parametres-locaux.valeur', { lieu: lieu.libelle }) }}</label>
            @if (champ.choix.length > 0) {
              <select
                [id]="'valeur-' + cle(module, champ, lieu)"
                class="ts-champ__controle"
                name="valeur"
                [(ngModel)]="saisie.valeur"
                required
              >
                <option value="">{{ t('ecran.parametres-locaux.choisissez') }}</option>
                @for (choix of champ.choix; track choix) {
                  <option [value]="choix">{{ lisible(champ, choix) }}</option>
                }
              </select>
            } @else {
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
            }
          </div>
          <div class="champ">
            <label [for]="'du-' + cle(module, champ, lieu)">{{ t('ecran.parametres-locaux.a-partir') }}</label>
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
            <button type="submit" class="ts-bouton">{{ t('ecran.parametres-locaux.enregistrer-la-valeur') }}</button>
            <button type="button" class="ts-bouton ts-bouton--discret" (click)="enregistrer(module, champ, lieu, '')">
              {{ t('ecran.parametres-locaux.revenir-a-la-valeur-heritee') }}
            </button>
            <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">{{ t('ecran.parametres-locaux.annuler') }}</button>
          </div>
        </form>
      }
      @if (lieu.historique.length > 0) {
        <details>
          <summary>{{ t('ecran.parametres-locaux.historique', { lieu: lieu.libelle, historique: lieu.historique.length }) }}</summary>
          <ul>
            @for (surcharge of lieu.historique; track surcharge.saisieA) {
              <li>
                {{ t('ecran.parametres-locaux.a-partir-2', { valeur: surcharge.valeur ?? t('ecran.parametres-locaux.retour-a-la-valeur-heritee'), effectifDu: (surcharge.effectifDu | date: 'longDate'), auteur: surcharge.auteur }) }}
              </li>
            }
          </ul>
        </details>
      }
    </ng-template>
  `,
})
export class ParametresLocaux {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_PARAMETRES_LOCAUX, ...LIBELLES_SERVICE_PARAMETRES_LOCAUX });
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

  /** Le libellé que le serveur donne au paramètre (US-613); à défaut, celui que l'écran connaît, sinon sa clé. */
  protected libelle(champ: VueChamp): string {
    return champ.libelle && champ.libelle !== champ.cle ? champ.libelle : libelleDuParametre(champ.cle, this.t);
  }

  /** Un choix connu dit en mots (« Blocage »); une autre valeur telle quelle. */
  protected lisible(champ: VueChamp, valeur: string | null | undefined): string {
    if (!valeur || champ.choix.length === 0) {
      return valeur ?? '';
    }
    const cle = `ecran.parametres-locaux.choix.${valeur.toLowerCase()}`;
    return cle in LIBELLES_PARAMETRES_LOCAUX ? this.t(cle as keyof typeof LIBELLES_PARAMETRES_LOCAUX) : valeur;
  }

  protected valeurDe(valeurs: readonly ValeurResolue[], cle: string): ValeurResolue | undefined {
    return valeurs.find((valeur) => valeur.cle === cle);
  }

  protected provenanceDe(valeurs: readonly ValeurResolue[], cle: string): string {
    const valeur = this.valeurDe(valeurs, cle);
    return valeur ? provenance(valeur, this.t) : '';
  }

  protected bornes(champ: VueChamp): string {
    return (champ.minimum ?? null) !== null && (champ.maximum ?? null) !== null
      ? this.t('ecran.parametres-locaux.de', { minimum: champ.minimum, maximum: champ.maximum })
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
        ? this.t('ecran.parametres-locaux.a-partir-3', { lieu: lieu.libelle, valeur, du: this.saisie.du || this.t('ecran.parametres-locaux.jour-meme') })
        : this.t('ecran.parametres-locaux.revient-a-la-valeur-heritee', { lieu: lieu.libelle });
      this.notifications.succes(this.t('ecran.parametres-locaux.parametre-enregistre'), message);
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
