import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { LibellesDeLInterface, libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { refusEnClair } from '../../partage/refus-en-clair';
import { LIBELLES_REFUS_EN_CLAIR } from '../../partage/libelles-refus-en-clair';
import { LIBELLES_GABARITS_DE_PLAN } from './libelles-gabarits-de-plan';
import {
  ActivationDeGabarit,
  ApercuDuGabarit,
  GabaritDePlan,
  SectionDuGabarit,
  ServiceGabaritsDePlan,
  selonLaLangue,
} from './service-gabarits-de-plan';
import { ServicePlansDIntervention, TypeDePlan } from './service-plans-d-intervention';

/**
 * Gabarits de plan (Devis 4.2, point ambigu 4.2, ADR-0142) : l'établissement importe un gabarit — un fichier du dépôt
 * ou le sien —, le relit en aperçu avant de l'enregistrer, puis fait suivre une version à chaque type de plan. Rien
 * n'est semé : sans import ni activation, chaque type reste en forme libre.
 *
 * <p>Tout est dans le flux de la page : l'aperçu se déplie sous le fichier choisi, les refus du serveur se lisent sous
 * le formulaire qui les a provoqués, et chaque cible mesure 44 px.
 */
@Component({
  selector: 'ts-gabarits-de-plan',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, DateRegionale, FormsModule],
  template: `
    <section class="ts-carte" aria-labelledby="titre-gabarits-de-plan">
      <div class="ts-carte__entete">
        <h2 id="titre-gabarits-de-plan">{{ t('ecran.gabarits-de-plan.titre') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="precision">{{ t('ecran.gabarits-de-plan.precision') }}</p>

        <h3 id="titre-versions-de-gabarits">{{ t('ecran.gabarits-de-plan.versions') }}</h3>
        <ul class="liste" aria-labelledby="titre-versions-de-gabarits">
          @for (gabarit of versions(); track gabarit.code + '-' + gabarit.version) {
            <li class="ligne">
              <p class="ligne__titre">{{ t('ecran.gabarits-de-plan.version-de', { libelle: nom(gabarit), version: gabarit.version }) }}</p>
              <p class="meta">{{ t('ecran.gabarits-de-plan.importe-par', { code: gabarit.code, definiPar: gabarit.definiPar, definiA: (gabarit.definiA | date: 'medium') }) }}</p>
              @if (gabarit.aConfirmer) {
                <p class="meta">{{ t('ecran.gabarits-de-plan.a-confirmer') }}</p>
              }
              @if (gabarit.source) {
                <p class="meta">{{ t('ecran.gabarits-de-plan.source', { source: gabarit.source }) }}</p>
              }
            </li>
          } @empty {
            <li class="meta">{{ t('ecran.gabarits-de-plan.aucun-gabarit') }}</li>
          }
        </ul>

        <h3 id="titre-importer-un-gabarit">{{ t('ecran.gabarits-de-plan.importer') }}</h3>
        <div class="formulaire">
          <div class="champ">
            <label for="gabarit-fichier">{{ t('ecran.gabarits-de-plan.fichier') }}</label>
            <input id="gabarit-fichier" type="file" accept=".json,application/json" class="ts-champ__controle"
                   aria-describedby="gabarit-fichier-aide" (change)="lire($any($event.target).files)" />
            <p class="meta" id="gabarit-fichier-aide">{{ t('ecran.gabarits-de-plan.fichier-aide') }}</p>
          </div>
          @if (erreurDImport()) {
            <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDImport()">{{ erreurDImport() }}</p>
          }
          @if (apercu(); as vu) {
            <div class="apercu" role="region" aria-labelledby="titre-apercu">
              <h4 id="titre-apercu">{{ t('ecran.gabarits-de-plan.apercu', { libelle: nom(vu.gabarit), version: vu.gabarit.version }) }}</h4>
              <p class="meta">{{ vu.remplace ? t('ecran.gabarits-de-plan.remplace', { version: vu.remplace }) : t('ecran.gabarits-de-plan.premiere-version') }}</p>
              @if (vu.gabarit.aConfirmer) {
                <p class="meta">{{ t('ecran.gabarits-de-plan.a-confirmer') }}</p>
              }
              <ol class="sections">
                @for (section of vu.gabarit.sections; track section.code) {
                  <li>
                    <p class="ligne__titre">{{ libelleDeSection(section) }}</p>
                    <p class="meta">{{ natureDeSection(section) }}</p>
                    <ul class="champs">
                      @for (champ of section.champs; track champ.code) {
                        <li>{{ t(champ.obligatoire ? 'ecran.gabarits-de-plan.champ-obligatoire' : 'ecran.gabarits-de-plan.champ-facultatif', { libelle: selon(champ.libelle, champ.libelleAnglais), nature: natureDeChamp(champ.nature) }) }}</li>
                      }
                    </ul>
                  </li>
                }
              </ol>
              <div class="actions">
                <button type="button" class="ts-bouton ts-bouton--principal" (click)="importer()">
                  {{ t('ecran.gabarits-de-plan.importer-cette-version') }}
                </button>
                <button type="button" class="ts-bouton ts-bouton--discret" (click)="abandonner()">
                  {{ t('ecran.gabarits-de-plan.abandonner') }}
                </button>
              </div>
            </div>
          }
        </div>

        <h3 id="titre-activer-un-gabarit">{{ t('ecran.gabarits-de-plan.activer') }}</h3>
        <ul class="liste" [attr.aria-label]="t('ecran.gabarits-de-plan.gabarit-de-chaque-type')">
          @for (type of types(); track type.identifiant) {
            <li class="ligne">
              <p class="ligne__titre">{{ type.libelle }}</p>
              <p class="meta">{{ suivi(type.identifiant) }}</p>
            </li>
          } @empty {
            <li class="meta">{{ t('ecran.gabarits-de-plan.aucun-type') }}</li>
          }
        </ul>
        <form class="formulaire" aria-labelledby="titre-activer-un-gabarit" (ngSubmit)="activer()">
          <div class="champ">
            <label for="activation-type">{{ t('ecran.gabarits-de-plan.type-de-plan') }}</label>
            <select id="activation-type" class="ts-champ__controle" name="type" required [(ngModel)]="typeChoisi">
              <option value="">{{ t('ecran.gabarits-de-plan.choisir') }}</option>
              @for (type of types(); track type.identifiant) {
                <option [value]="type.identifiant">{{ type.libelle }}</option>
              }
            </select>
          </div>
          <div class="champ">
            <label for="activation-gabarit">{{ t('ecran.gabarits-de-plan.gabarit-a-suivre') }}</label>
            <select id="activation-gabarit" class="ts-champ__controle" name="gabarit" [(ngModel)]="versionChoisie">
              <option value="">{{ t('ecran.gabarits-de-plan.forme-libre') }}</option>
              @for (gabarit of versions(); track gabarit.code + '-' + gabarit.version) {
                <option [value]="gabarit.code + '@' + gabarit.version">{{ t('ecran.gabarits-de-plan.version-de', { libelle: nom(gabarit), version: gabarit.version }) }}</option>
              }
            </select>
          </div>
          @if (erreurDActivation()) {
            <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDActivation()">{{ erreurDActivation() }}</p>
          }
          <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!typeChoisi">
            {{ t('ecran.gabarits-de-plan.enregistrer-l-activation') }}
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
    h3 {
      margin: var(--ts-espace-4) 0 var(--ts-espace-2);
      font-size: var(--ts-taille-m);
    }
    h4 {
      margin: 0;
      overflow-wrap: anywhere;
    }
    .liste,
    .sections,
    .champs {
      margin: 0;
      padding: 0;
      display: grid;
      gap: var(--ts-espace-2);
      min-width: 0;
    }
    .liste {
      list-style: none;
    }
    .sections,
    .champs {
      padding-left: var(--ts-espace-4);
      overflow-wrap: anywhere;
    }
    .champs {
      font-size: var(--ts-taille-s);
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
    .formulaire,
    .apercu {
      display: grid;
      gap: var(--ts-espace-3);
      min-width: 0;
    }
    .apercu {
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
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
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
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
export class GabaritsDePlan implements OnInit {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_GABARITS_DE_PLAN, ...LIBELLES_REFUS_EN_CLAIR });
  private readonly service = inject(ServiceGabaritsDePlan);
  private readonly plans = inject(ServicePlansDIntervention);
  private readonly notifications = inject(Notifications);
  private readonly langue = inject(LibellesDeLInterface).langueServie;

  protected readonly versions = signal<readonly GabaritDePlan[]>([]);
  protected readonly activations = signal<readonly ActivationDeGabarit[]>([]);
  protected readonly types = signal<readonly TypeDePlan[]>([]);
  protected readonly apercu = signal<ApercuDuGabarit | null>(null);
  protected readonly erreurDImport = signal('');
  protected readonly erreurDActivation = signal('');
  protected typeChoisi = '';
  protected versionChoisie = '';
  private fichier: unknown = null;

  private readonly parType = computed(() => new Map(this.activations().map((activation) =>
    [activation.type, activation])));

  async ngOnInit(): Promise<void> {
    const [types] = await Promise.allSettled([this.plans.types(), this.recharger()]);
    this.types.set(types.status === 'fulfilled' ? types.value : []);
  }

  protected selon(francais: string, anglais?: string | null): string {
    return selonLaLangue(this.langue(), francais, anglais);
  }

  protected nom(gabarit: GabaritDePlan): string {
    return this.selon(gabarit.libelle, gabarit.libelleAnglais);
  }

  protected libelleDeSection(section: SectionDuGabarit): string {
    const libelle = this.selon(section.libelle, section.libelleAnglais);
    return section.obligatoire ? this.t('ecran.gabarits-de-plan.section-obligatoire', { libelle }) : libelle;
  }

  protected natureDeSection(section: SectionDuGabarit): string {
    if (section.nature === 'ELEMENTS') {
      return this.t('ecran.gabarits-de-plan.nature-elements');
    }
    return section.cloture
      ? this.t('ecran.gabarits-de-plan.nature-registre-clos', { cloture: this.selon(section.cloture, section.clotureAnglais) })
      : this.t('ecran.gabarits-de-plan.nature-registre');
  }

  protected natureDeChamp(nature: string): string {
    return this.t(nature === 'DATE' ? 'ecran.gabarits-de-plan.nature-date'
      : nature === 'HEURE' ? 'ecran.gabarits-de-plan.nature-heure' : 'ecran.gabarits-de-plan.nature-texte');
  }

  /** Le gabarit qu'un type suit, en mots. */
  protected suivi(type: string): string {
    const activation = this.parType().get(type);
    if (!activation?.gabarit) {
      return this.t('ecran.gabarits-de-plan.type-libre');
    }
    const gabarit = this.versions().find((version) => version.code === activation.gabarit
      && version.version === activation.version);
    return this.t('ecran.gabarits-de-plan.type-suit', {
      libelle: gabarit ? this.nom(gabarit) : activation.gabarit, version: activation.version ?? '',
    });
  }

  /** Lit le fichier choisi et en demande l'aperçu; un fichier illisible le dit sans rien envoyer. */
  protected async lire(fichiers: FileList | null): Promise<void> {
    this.apercu.set(null);
    this.erreurDImport.set('');
    const choisi = fichiers?.[0];
    if (!choisi) {
      return;
    }
    try {
      this.fichier = JSON.parse(await choisi.text());
    } catch {
      this.erreurDImport.set(this.t('ecran.gabarits-de-plan.fichier-illisible'));
      return;
    }
    try {
      this.apercu.set(await this.service.apercu(this.fichier));
    } catch (erreur) {
      this.erreurDImport.set(refusEnClair(erreur, this.t));
    }
  }

  protected abandonner(): void {
    this.apercu.set(null);
    this.fichier = null;
  }

  protected async importer(): Promise<void> {
    try {
      const importe = await this.service.importer(this.fichier);
      this.apercu.set(null);
      this.fichier = null;
      await this.recharger();
      this.notifications.succes(this.t('ecran.gabarits-de-plan.importe', { libelle: this.nom(importe), version: importe.version }));
    } catch (erreur) {
      this.erreurDImport.set(refusEnClair(erreur, this.t));
    }
  }

  protected async activer(): Promise<void> {
    if (!this.typeChoisi) {
      return;
    }
    this.erreurDActivation.set('');
    const [code, version] = this.versionChoisie ? this.versionChoisie.split('@') : [null, null];
    try {
      const activation = await this.service.activer(this.typeChoisi, code, version ? Number(version) : null);
      this.activations.set([...this.activations().filter((existante) => existante.type !== activation.type),
        activation]);
      this.notifications.succes(this.t('ecran.gabarits-de-plan.active', { type: activation.libelleDuType }));
    } catch (erreur) {
      this.erreurDActivation.set(refusEnClair(erreur, this.t));
    }
  }

  private async recharger(): Promise<void> {
    try {
      const lus = await this.service.gabarits();
      this.versions.set(lus.versions);
      this.activations.set(lus.activations);
    } catch {
      // L'intercepteur a présenté la panne; la liste reste vide.
    }
  }
}
