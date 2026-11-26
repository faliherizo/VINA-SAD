import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { Notifications } from '../../noyau/notifications';
import { refusEnClair } from '../../partage/refus-en-clair';
import { CiblageLu, Ciblages, ServicePlansDIntervention, TypeDePlan } from './service-plans-d-intervention';
import { libellesDeLEcran, Traduction } from '../../noyau/libelles';
import { LIBELLES_CIBLAGE_DES_TYPES_DE_PLAN } from './libelles-ciblage-des-types-de-plan';
import { LIBELLES_REFUS_EN_CLAIR } from '../../partage/libelles-refus-en-clair';
import { AnnonceDuRefus } from '../../noyau/refus-du-serveur';

/** Les dimensions d'un ciblage, dans l'ordre du serveur, et ce que l'écran en dit. */
const DIMENSIONS = (traduire: Traduction<keyof typeof LIBELLES_CIBLAGE_DES_TYPES_DE_PLAN>): readonly { readonly cle: string; readonly libelle: string }[] => ([
  { cle: 'professions', get libelle() { return traduire('ecran.ciblage-des-types-de-plan.professions'); } },
  { cle: 'roles', get libelle() { return traduire('ecran.ciblage-des-types-de-plan.roles'); } },
  { cle: 'services', get libelle() { return traduire('ecran.ciblage-des-types-de-plan.services'); } },
  { cle: 'programmes', get libelle() { return traduire('ecran.ciblage-des-types-de-plan.programmes'); } },
  { cle: 'territoires', get libelle() { return traduire('ecran.ciblage-des-types-de-plan.territoires'); } },
  { cle: 'contextes', get libelle() { return traduire('ecran.ciblage-des-types-de-plan.contextes-d-intervention'); } },
]);

/**
 * Ciblage des types de plan (Devis 4.9, ADR-0056) : à quelles professions, quels rôles, services, programmes,
 * territoires et contextes d'intervention chaque type est proposé à la création d'un plan — la règle
 * d'applicabilité des formulaires enrichis.
 *
 * <p>Chaque type actif se relit avec son ciblage, en mots; le formulaire est dans le flux, ses cases mesurent
 * 44 px, et un refus du serveur — code inconnu, type désactivé — se lit sous lui.
 */
@Component({
  selector: 'ts-ciblage-des-types-de-plan',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, DateRegionale, FormsModule],
  template: `
    <section class="ts-carte" aria-labelledby="titre-ciblage">
      <div class="ts-carte__entete">
        <h2 id="titre-ciblage">{{ t('ecran.ciblage-des-types-de-plan.ciblage-des-types-de-plan') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="precision">
          {{ t('ecran.ciblage-des-types-de-plan.a-qui-chaque-type-de-plan-est-propose') }}
        </p>
        <ul class="liste" [attr.aria-label]="t('ecran.ciblage-des-types-de-plan.ciblage-de-chaque-type-de-plan')">
          @for (type of types(); track type.identifiant) {
            <li class="ligne">
              <p class="ligne__titre">{{ type.libelle }}</p>
              <p class="meta">{{ resume(type.identifiant) }}</p>
              @if (ciblageDe(type.identifiant); as defini) {
                @if (defini.definiPar) {
                  <p class="meta">{{ t('ecran.ciblage-des-types-de-plan.cible', { definiPar: defini.definiPar, definiA: (defini.definiA | date: 'medium') }) }}</p>
                }
              }
            </li>
          } @empty {
            <li class="meta">{{ t('ecran.ciblage-des-types-de-plan.aucun-type-de-plan-actif') }}</li>
          }
        </ul>

        <form class="formulaire" aria-labelledby="titre-cibler" (ngSubmit)="enregistrer()">
          <h3 id="titre-cibler">{{ t('ecran.ciblage-des-types-de-plan.cibler-un-type') }}</h3>
          <div class="champ">
            <label for="ciblage-type">{{ t('ecran.ciblage-des-types-de-plan.type-de-plan') }}</label>
            <select id="ciblage-type" class="ts-champ__controle" name="type" required [ngModel]="typeChoisi()"
                    (ngModelChange)="choisir($event)">
              <option value="">{{ t('ecran.ciblage-des-types-de-plan.choisir') }}</option>
              @for (type of types(); track type.identifiant) {
                <option [value]="type.identifiant">{{ type.libelle }}</option>
              }
            </select>
          </div>
          @if (typeChoisi()) {
            @for (dimension of dimensions; track dimension.cle) {
              <fieldset class="cases">
                <legend>{{ t('ecran.ciblage-des-types-de-plan.aucune-cochee-toutes', { dimension: dimension.libelle }) }}</legend>
                @for (option of offertes(dimension.cle); track option.code) {
                  <label class="case">
                    <input type="checkbox" [checked]="estCochee(dimension.cle, option.code)"
                           (change)="basculer(dimension.cle, option.code)" />
                    {{ option.libelle }}{{ (option.active ? '' : ' ' + t('ecran.ciblage-des-types-de-plan.desactivee')) }}
                  </label>
                } @empty {
                  <p class="meta">{{ t('ecran.ciblage-des-types-de-plan.aucune-valeur-dans-l-etablissement') }}</p>
                }
              </fieldset>
            }
          }
          @if (erreur()) {
            <p class="erreur" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
          }
          <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!typeChoisi()">
            {{ t('ecran.ciblage-des-types-de-plan.enregistrer-le-ciblage') }}
          </button>
        </form>
      </div>
    </section>
  `,
  styles: `
    :host {
      display: block;
      margin-top: var(--ts-espace-5);
    }
    .precision,
    .meta {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      max-width: 68ch;
      overflow-wrap: anywhere;
    }
    .liste {
      list-style: none;
      margin: var(--ts-espace-3) 0 0;
      padding: 0;
      display: grid;
      gap: var(--ts-espace-2);
    }
    .ligne {
      border-top: 1px solid var(--ts-bordure);
      padding-top: var(--ts-espace-2);
      min-width: 0;
    }
    .ligne__titre {
      margin: 0;
      font-weight: var(--ts-graisse-moyenne);
      overflow-wrap: anywhere;
    }
    .formulaire {
      display: grid;
      gap: var(--ts-espace-3);
      margin-top: var(--ts-espace-4);
      min-width: 0;
    }
    .formulaire h3 {
      margin: 0;
    }
    .champ {
      display: grid;
      gap: var(--ts-espace-1);
      min-width: 0;
    }
    .champ .ts-champ__controle {
      min-height: 44px;
      box-sizing: border-box;
      inline-size: 100%;
      max-inline-size: 100%;
      min-inline-size: 0;
    }
    .cases {
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      padding: var(--ts-espace-3);
      margin: 0;
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(16rem, 100%), 1fr));
      gap: var(--ts-espace-2);
      min-width: 0;
    }
    .cases legend {
      overflow-wrap: anywhere;
    }
    .case {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 44px;
      min-width: 0;
      overflow-wrap: anywhere;
    }
    /* Cible de 44 px : la case, non seulement son libellé. */
    .case input {
      inline-size: 44px;
      block-size: 44px;
      margin: 0;
      flex: none;
    }
    .erreur {
      margin: 0;
      color: var(--ts-critique);
      font-weight: var(--ts-graisse-moyenne);
      overflow-wrap: anywhere;
    }
    button {
      min-height: 44px;
      justify-self: start;
      max-width: 100%;
      white-space: normal;
    }
  `,
})
export class CiblageDesTypesDePlan implements OnInit {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_CIBLAGE_DES_TYPES_DE_PLAN, ...LIBELLES_REFUS_EN_CLAIR });
  private readonly service = inject(ServicePlansDIntervention);
  private readonly notifications = inject(Notifications);

  protected readonly dimensions = DIMENSIONS(this.t);
  protected readonly types = signal<readonly TypeDePlan[]>([]);
  protected readonly ciblages = signal<Ciblages>({ dimensions: {}, types: [] });
  protected readonly typeChoisi = signal('');
  protected readonly erreur = signal('');
  private readonly coches = signal<Readonly<Record<string, ReadonlySet<string>>>>({});

  /** Le ciblage défini de chaque type, par identifiant. */
  private readonly parType = computed(() => new Map(this.ciblages().types.map((ciblage) => [ciblage.type, ciblage])));

  async ngOnInit(): Promise<void> {
    const [types, ciblages] = await Promise.allSettled([this.service.types(), this.service.ciblages()]);
    this.types.set(types.status === 'fulfilled' ? types.value : []);
    if (ciblages.status === 'fulfilled') {
      this.ciblages.set(ciblages.value);
    }
  }

  protected ciblageDe(type: string): CiblageLu | undefined {
    return this.parType().get(type);
  }

  /** Le ciblage d'un type, en mots : « proposé à tous », ou les valeurs nommées par dimension. */
  protected resume(type: string): string {
    const ciblage = this.ciblageDe(type);
    const nommees = DIMENSIONS(this.t)
      .map((dimension) => ({ dimension, codes: ciblage?.dimensions[dimension.cle] ?? [] }))
      .filter(({ codes }) => codes.length > 0)
      .map(({ dimension, codes }) => `${dimension.libelle} : ${codes.map((code) =>
        this.libelleDe(dimension.cle, code)).join(', ')}`);
    return nommees.length === 0 ? this.t('ecran.ciblage-des-types-de-plan.propose-a-tous') : this.t('ecran.ciblage-des-types-de-plan.propose-seulement', { nommees: nommees.join(' · ') });
  }

  protected offertes(dimension: string): readonly { code: string; libelle: string; active: boolean }[] {
    return this.ciblages().dimensions[dimension] ?? [];
  }

  protected estCochee(dimension: string, code: string): boolean {
    return this.coches()[dimension]?.has(code) ?? false;
  }

  /** Choisir un type reprend son ciblage actuel, pour le modifier plutôt que le ressaisir. */
  protected choisir(type: string): void {
    this.typeChoisi.set(type);
    this.erreur.set('');
    const actuel = this.ciblageDe(type)?.dimensions ?? {};
    this.coches.set(Object.fromEntries(DIMENSIONS(this.t).map((dimension) =>
      [dimension.cle, new Set(actuel[dimension.cle] ?? [])])));
  }

  protected basculer(dimension: string, code: string): void {
    const suivantes = new Set(this.coches()[dimension] ?? []);
    if (suivantes.has(code)) {
      suivantes.delete(code);
    } else {
      suivantes.add(code);
    }
    this.coches.set({ ...this.coches(), [dimension]: suivantes });
  }

  protected async enregistrer(): Promise<void> {
    const type = this.typeChoisi();
    if (!type) {
      return;
    }
    this.erreur.set('');
    const dimensions = Object.fromEntries(DIMENSIONS(this.t).map((dimension) =>
      [dimension.cle, [...(this.coches()[dimension.cle] ?? [])]]));
    try {
      const defini = await this.service.cibler(type, dimensions);
      this.ciblages.set({ ...this.ciblages(),
        types: [...this.ciblages().types.filter((ciblage) => ciblage.type !== type), defini] });
      this.notifications.succes(this.t('ecran.ciblage-des-types-de-plan.ciblage-de-enregistre', { defini: defini.libelle }));
    } catch (erreur) {
      this.erreur.set(refusEnClair(erreur, this.t));
    }
  }

  private libelleDe(dimension: string, code: string): string {
    return this.offertes(dimension).find((option) => option.code === code)?.libelle ?? code;
  }
}
