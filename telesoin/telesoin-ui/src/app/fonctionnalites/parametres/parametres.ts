import { DateRegionale } from '../../noyau/formats-regionaux';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Horloge } from '../../noyau/horloge';
import { Notifications } from '../../noyau/notifications';
import { VueChamp } from '../exploitation/reglages-module';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_PARAMETRES } from './libelles-parametres';

interface VueValeur {
  readonly cle: string;
  readonly valeur: string;
  readonly effectifDu: string;
  readonly auteur: string;
  readonly saisieA: string;
}

interface VueModule {
  readonly module: string;
  /** Nom lisible du module, donné par le serveur; sa clé à défaut. */
  readonly libelle?: string;
  readonly champs: readonly VueChamp[];
  readonly enVigueur: Readonly<Record<string, string>>;
  readonly aVenir: readonly VueValeur[];
  readonly historique: readonly VueValeur[];
}

/**
 * Paramètres de l'établissement (DYN-05, US-205) — délais, seuils et politiques que déclarent les
 * modules, fixés par l'administration avec une date d'effet.
 *
 * <p>Une valeur ne s'applique jamais au passé, et rien ne s'efface : l'historique dit qui a fixé
 * quoi, et à partir de quand. L'écran ne connaît aucun paramètre : il lit le type, les bornes et le
 * défaut que déclare chaque module.
 */
@Component({
  selector: 'ts-parametres',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.parametres.parametres') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.parametres.les-reglages-propres-a-votre-etablissement') }}
        </p>
      </div>
    </header>

    @for (module of modules(); track module.module) {
      <section class="ts-carte" [attr.aria-labelledby]="'titre-' + module.module">
        <div class="ts-carte__entete"><h2 [id]="'titre-' + module.module">{{ module.libelle ?? module.module }}</h2></div>
        <div class="ts-carte__corps">
          @for (champ of module.champs; track champ.cle) {
            <form class="parametre" (submit)="$event.preventDefault(); fixer(module.module, champ)">
              <div class="ts-champ">
                <label class="ts-champ__intitule" [for]="identifiant(module.module, champ, 'valeur')">
                  {{ t('ecran.parametres.en-vigueur', { cle: nom(champ) }) }} <strong>{{ lisible(champ, module.enVigueur[champ.cle]) }}</strong>
                </label>
                @if (champ.type === 'boolean' || champ.choix.length > 0) {
                  <select
                    class="ts-champ__controle"
                    [id]="identifiant(module.module, champ, 'valeur')"
                    required
                    [attr.aria-describedby]="identifiant(module.module, champ, 'aide')"
                    (change)="saisir(module.module, champ, $any($event.target).value)"
                  >
                    <option value="">{{ t('ecran.parametres.choisissez') }}</option>
                    @for (valeur of valeursPermises(champ); track valeur) {
                      <option [value]="valeur">{{ lisible(champ, valeur) }}</option>
                    }
                  </select>
                } @else {
                  <input
                    class="ts-champ__controle"
                    [id]="identifiant(module.module, champ, 'valeur')"
                    [type]="champ.type === 'integer' ? 'number' : 'text'"
                    [attr.min]="champ.minimum"
                    [attr.max]="champ.maximum"
                    required
                    [attr.aria-describedby]="identifiant(module.module, champ, 'aide')"
                    (input)="saisir(module.module, champ, $any($event.target).value)"
                  />
                }
                <p class="precision" [id]="identifiant(module.module, champ, 'aide')">{{ aide(champ) }}</p>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" [for]="identifiant(module.module, champ, 'du')">{{ t('ecran.parametres.a-partir') }}</label>
                <input
                  class="ts-champ__controle"
                  type="date"
                  [id]="identifiant(module.module, champ, 'du')"
                  [min]="aujourdHui"
                  (input)="dater(module.module, champ, $any($event.target).value)"
                />
              </div>
              <button type="submit" class="ts-bouton ts-bouton--principal">
                {{ t('ecran.parametres.fixer') }}<span class="ts-lecteur-ecran"> {{ nom(champ) }}</span>
              </button>
            </form>
          }
          @if (module.aVenir.length > 0) {
            <p class="a-venir" role="note">
              {{ t('ecran.parametres.a-venir') }}
              @for (valeur of module.aVenir; track valeur.saisieA) {
                <span>{{ t('ecran.parametres.le', { cle: nomDe(module, valeur.cle), valeur: lisibleDe(module, valeur), effectifDu: (valeur.effectifDu | date: 'longDate') }) }}</span>
              }
            </p>
          }
          @if (module.historique.length > 0) {
            <details>
              <summary>{{ t('ecran.parametres.historique', { historique: module.historique.length }) }}</summary>
              <ul class="historique">
                @for (valeur of module.historique; track valeur.saisieA) {
                  <li>
                    {{ nomDe(module, valeur.cle) }} = <strong>{{ lisibleDe(module, valeur) }}</strong>{{ t('ecran.parametres.a-partir-2', { effectifDu: (valeur.effectifDu | date: 'longDate'), auteur: valeur.auteur }) }}
                  </li>
                }
              </ul>
            </details>
          }
        </div>
      </section>
    } @empty {
      <p class="attenue">{{ t(chargement() ? 'ecran.parametres.chargement' : 'ecran.parametres.aucun-parametre-pour-vos-modules') }}</p>
    }
  `,
  styles: `
    .ts-carte + .ts-carte {
      margin-top: var(--ts-espace-3);
    }

    /* Une colonne sur téléphone : intitulé, valeur, aide, date, bouton, dans l'ordre de lecture. */
    .parametre {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: var(--ts-espace-2);
      padding-bottom: var(--ts-espace-3);
    }

    /*
     * Dès 40 rem, une rangée par paramètre (signalé le 2026-12-14 : les champs s'empilaient). Les intitulés, les
     * contrôles et l'aide occupent trois rangées communes : l'aide sous la valeur ne décale plus la valeur par rapport
     * à la date et au bouton, qui partagent la rangée des contrôles. « display: contents » ne retire aucune sémantique :
     * les enveloppes sont des div sans rôle.
     */
    @media (min-width: 40.0625rem) {
      .parametre {
        grid-template-columns: minmax(0, 2fr) minmax(0, 1fr) auto;
        column-gap: var(--ts-espace-2);
        row-gap: var(--ts-espace-1);
        align-items: end;
      }

      .parametre > .ts-champ {
        display: contents;
      }

      .parametre > .ts-champ > .ts-champ__intitule {
        grid-row: 1;
      }

      .parametre > .ts-champ > .ts-champ__controle,
      .parametre > button {
        grid-row: 2;
      }

      .parametre > .ts-champ > .precision {
        grid-row: 3;
        grid-column: 1;
      }

      .parametre > .ts-champ:first-child > * {
        grid-column: 1;
      }

      .parametre > .ts-champ:nth-child(2) > * {
        grid-column: 2;
      }

      .parametre > button {
        grid-column: 3;
      }
    }

    .precision,
    .attenue,
    .a-venir {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .a-venir span + span::before {
      content: ' · ';
    }

    details summary {
      cursor: pointer;
      min-height: 24px;
      margin-top: var(--ts-espace-2);
    }

    .historique {
      margin: var(--ts-espace-1) 0 0;
      padding-left: var(--ts-espace-3);
      font-size: var(--ts-taille-s);
    }
  `,
})
export class Parametres implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_PARAMETRES);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly modules = signal<readonly VueModule[]>([]);
  protected readonly chargement = signal(true);
  protected readonly aujourdHui = inject(Horloge).aujourdHui();
  private readonly saisies = new Map<string, { valeur: string; du: string }>();

  ngOnInit(): void {
    void this.charger();
  }

  protected identifiant(module: string, champ: VueChamp, suffixe: string): string {
    return `parametre-${module}-${champ.cle}-${suffixe}`;
  }

  /** Le nom du paramètre que donne le serveur; sa clé à défaut. */
  protected nom(champ: VueChamp): string {
    return champ.libelle ?? champ.cle;
  }

  protected nomDe(module: VueModule, cle: string): string {
    const champ = module.champs.find((candidat) => candidat.cle === cle);
    return champ ? this.nom(champ) : cle;
  }

  /** Les valeurs qu'un paramètre à choix admet : oui ou non pour un booléen, ses choix sinon. */
  protected valeursPermises(champ: VueChamp): readonly string[] {
    return champ.type === 'boolean' ? ['true', 'false'] : champ.choix;
  }

  /**
   * Une valeur dite en mots : oui ou non, le libellé d'un choix connu (« Blocage », « Non déclaré »). Un choix qu'un
   * module ajouterait sans libellé se montre par son code, plutôt que de disparaître; une valeur vide, « aucune ».
   */
  protected lisible(champ: VueChamp, valeur: string | null | undefined): string {
    if (valeur === null || valeur === undefined || valeur === '') {
      return this.t('ecran.parametres.aucun');
    }
    if (champ.type === 'boolean') {
      return this.t(valeur === 'true' ? 'ecran.parametres.oui' : 'ecran.parametres.non');
    }
    const cle = `ecran.parametres.choix.${valeur.toLowerCase().replaceAll('_', '-')}`;
    return cle in LIBELLES_PARAMETRES ? this.t(cle as keyof typeof LIBELLES_PARAMETRES) : valeur;
  }

  protected lisibleDe(module: VueModule, valeur: { readonly cle: string; readonly valeur: string }): string {
    const champ = module.champs.find((candidat) => candidat.cle === valeur.cle);
    return champ ? this.lisible(champ, valeur.valeur) : valeur.valeur;
  }

  /** Bornes et défaut; le serveur omet une borne absente, d'où la comparaison large à « null ». */
  protected aide(champ: VueChamp): string {
    const bornes =
      champ.minimum != null && champ.maximum != null ? (this.t('ecran.parametres.de', { minimum: champ.minimum, maximum: champ.maximum }) + ' ') : '';
    return this.t('ecran.parametres.par-defaut', { bornes, defaut: this.lisible(champ, champ.defaut) });
  }

  protected saisir(module: string, champ: VueChamp, valeur: string): void {
    this.saisie(module, champ).valeur = valeur;
  }

  protected dater(module: string, champ: VueChamp, du: string): void {
    this.saisie(module, champ).du = du;
  }

  protected async fixer(module: string, champ: VueChamp): Promise<void> {
    const saisie = this.saisie(module, champ);
    try {
      await firstValueFrom(
        this.http.put(
          urlApi(`/api/administration/parametres/${encodeURIComponent(module)}/${encodeURIComponent(champ.cle)}`),
          { valeur: saisie.valeur, effectifDu: saisie.du || null },
        ),
      );
      this.notifications.succes(
        this.t('ecran.parametres.parametre-fixe'),
        saisie.du
          ? this.t('ecran.parametres.vaudra-a-partir', { cle: this.nom(champ), valeur: this.lisible(champ, saisie.valeur), du: saisie.du })
          : this.t('ecran.parametres.vaut', { cle: this.nom(champ), valeur: this.lisible(champ, saisie.valeur) }),
      );
      await this.charger();
    } catch {
      // Le refus du serveur (date passée, valeur hors bornes) est affiché par l'intercepteur.
    }
  }

  private saisie(module: string, champ: VueChamp): { valeur: string; du: string } {
    const cle = `${module}/${champ.cle}`;
    let saisie = this.saisies.get(cle);
    if (!saisie) {
      saisie = { valeur: '', du: '' };
      this.saisies.set(cle, saisie);
    }
    return saisie;
  }

  private async charger(): Promise<void> {
    try {
      this.modules.set(await firstValueFrom(this.http.get<VueModule[]>(urlApi('/api/administration/parametres'))));
    } catch {
      this.modules.set([]);
    } finally {
      this.chargement.set(false);
    }
  }
}
