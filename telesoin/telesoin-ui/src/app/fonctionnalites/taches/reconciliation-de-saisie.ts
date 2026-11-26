import { DateRegionale } from '../../noyau/formats-regionaux';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, effect, inject, input, signal, untracked } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable, firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_RECONCILIATION_DE_SAISIE } from './libelles-reconciliation-de-saisie';

/** Un champ nommé et sa valeur, en mots. */
export interface ChampDeReconciliation {
  readonly libelle: string;
  readonly valeur: string;
}

/** La décision prise sur la saisie. */
export interface DecisionDeReconciliation {
  readonly sens: 'APPLIQUEE' | 'ECARTEE';
  readonly versionDuService: number | null;
  readonly motif: string | null;
  readonly par: string;
  readonly le: string;
}

/** Le conflit, ses deux côtés, et sa décision s'il y en a une (critère 6.9, ADR-0084). */
export interface VueReconciliation {
  readonly tache: string;
  readonly occurrence: string;
  readonly usager: string;
  readonly intervenant: string;
  readonly nature: 'CONFIRMATION_DE_SERVICE' | 'NOTE_D_INTERVENTION';
  readonly libelleNature: string;
  readonly saisieA: string;
  readonly recueA: string;
  readonly motifDuConflit: string | null;
  readonly saisie: readonly ChampDeReconciliation[];
  readonly serveur: readonly ChampDeReconciliation[];
  readonly versionAttendue: number;
  readonly versionActuelle: number;
  readonly rejouable: boolean;
  readonly decision: DecisionDeReconciliation | null;
  readonly tacheAchevee: boolean | null;
}

/**
 * La réconciliation d'une saisie de terrain en conflit (critère 6.9 du Devis, ADR-0084), ouverte depuis la tâche
 * « Saisie hors ligne à réconcilier ». Les deux côtés se lisent l'un à côté de l'autre — l'un sous l'autre sur un
 * téléphone. « Appliquer » renvoie la version du service affichée : si elle a changé entre-temps, le serveur refuse
 * (409), l'intercepteur le dit dans les messages, et l'écran se relit. Le formulaire d'écart s'ouvre dans le flux,
 * jamais par-dessus la page.
 */
@Component({
  selector: 'ts-reconciliation-de-saisie',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, RouterLink],
  styles: `
    :host { display: block; min-width: 0; }
    .retour { display: inline-flex; align-items: center; min-height: 44px; }
    .cotes { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 18rem), 1fr));
      gap: var(--ts-espace-4); margin-top: var(--ts-espace-4); }
    .cotes > section { min-width: 0; margin: 0; }
    .champs { display: grid; gap: var(--ts-espace-2); margin: 0; }
    .champs div { min-width: 0; }
    .champs dt { font-size: var(--ts-taille-s); color: var(--ts-texte-attenue); }
    .champs dd { margin: 0; overflow-wrap: anywhere; white-space: pre-line; }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: center;
      margin-top: var(--ts-espace-4); }
    .ts-bouton { min-height: 44px; }
    .formulaire { display: grid; gap: var(--ts-espace-2); margin-top: var(--ts-espace-3); max-width: 40rem; }
    .formulaire textarea { width: 100%; max-width: 100%; min-width: 0; min-height: 5rem; box-sizing: border-box; }
    .note { margin: var(--ts-espace-2) 0 0; overflow-wrap: anywhere; }
  `,
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.reconciliation-de-saisie.reconcilier-une-saisie-de-terrain') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.reconciliation-de-saisie.ce-que-l-intervenant-a-saisi-hors-ligne-a-cote') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
    <p><a class="retour" routerLink="/taches">{{ t('ecran.reconciliation-de-saisie.retour-aux-taches') }}</a></p>

    @if (vue(); as conflit) {
      <section class="ts-carte" aria-labelledby="titre-conflit">
        <div class="ts-carte__entete">
          <h2 id="titre-conflit">{{ t('ecran.reconciliation-de-saisie.en-conflit', { libelleNature: conflit.libelleNature }) }}</h2>
        </div>
        <div class="ts-carte__corps">
          <dl class="champs">
            <div><dt>{{ t('ecran.reconciliation-de-saisie.intervenant') }}</dt><dd>{{ conflit.intervenant }}</dd></div>
            <div><dt>{{ t('ecran.reconciliation-de-saisie.saisie-faite') }}</dt><dd>{{ conflit.saisieA | date: 'yyyy-MM-dd HH:mm' }}</dd></div>
            <div><dt>{{ t('ecran.reconciliation-de-saisie.recue') }}</dt><dd>{{ conflit.recueA | date: 'yyyy-MM-dd HH:mm' }}</dd></div>
            <div><dt>{{ t('ecran.reconciliation-de-saisie.pourquoi-elle-n-a-pas-ete-appliquee') }}</dt><dd>{{ conflit.motifDuConflit ?? '—' }}</dd></div>
          </dl>
        </div>
      </section>

      <div class="cotes">
        <section class="ts-carte" aria-labelledby="titre-saisie">
          <div class="ts-carte__entete">
            <h2 id="titre-saisie">{{ t('ecran.reconciliation-de-saisie.saisi-hors-ligne') }}</h2>
          </div>
          <div class="ts-carte__corps">
            <dl class="champs">
              @for (champ of conflit.saisie; track champ.libelle) {
                <div><dt>{{ champ.libelle }}</dt><dd>{{ champ.valeur }}</dd></div>
              }
              <div><dt>{{ t('ecran.reconciliation-de-saisie.version-du-service-au-telechargement') }}</dt><dd>{{ conflit.versionAttendue }}</dd></div>
            </dl>
          </div>
        </section>
        <section class="ts-carte" aria-labelledby="titre-serveur">
          <div class="ts-carte__entete">
            <h2 id="titre-serveur">{{ t('ecran.reconciliation-de-saisie.au-serveur') }}</h2>
          </div>
          <div class="ts-carte__corps">
            <dl class="champs">
              @for (champ of conflit.serveur; track champ.libelle) {
                <div><dt>{{ champ.libelle }}</dt><dd>{{ champ.valeur }}</dd></div>
              }
              <div><dt>{{ t('ecran.reconciliation-de-saisie.version-du-service-maintenant') }}</dt><dd>{{ conflit.versionActuelle }}</dd></div>
            </dl>
          </div>
        </section>
      </div>

      <section class="ts-carte" aria-labelledby="titre-decision">
        <div class="ts-carte__entete">
          <h2 id="titre-decision">{{ t('ecran.reconciliation-de-saisie.decision') }}</h2>
        </div>
        <div class="ts-carte__corps">
          @if (conflit.decision; as decision) {
            <p class="note">
              @if (decision.sens === 'APPLIQUEE') {
                {{ t('ecran.reconciliation-de-saisie.saisie-appliquee-sous-la-version-du-service', { versionDuService: decision.versionDuService, par: decision.par, le: (decision.le | date: 'yyyy-MM-dd HH:mm') }) }}
              } @else {
                {{ t('ecran.reconciliation-de-saisie.saisie-ecartee', { par: decision.par, le: (decision.le | date: 'yyyy-MM-dd HH:mm'), motif: decision.motif }) }}
              }
            </p>
            @if (conflit.tacheAchevee === false) {
              <p class="note">
                {{ t('ecran.reconciliation-de-saisie.la-tache-reste-ouverte-son-cycle-de-vie') }}
              </p>
            }
          } @else {
            @if (!conflit.rejouable) {
              <p class="note">
                {{ t('ecran.reconciliation-de-saisie.cette-saisie-a-ete-recue-avant-que-le-serveur') }}
              </p>
            }
            <div class="actions">
              <button type="button" class="ts-bouton ts-bouton--principal"
                      [disabled]="!conflit.rejouable || enCours()" (click)="appliquer(conflit)">
                {{ t('ecran.reconciliation-de-saisie.appliquer-la-saisie') }}
              </button>
              <button type="button" class="ts-bouton" aria-controls="ecart-de-saisie"
                      [attr.aria-expanded]="ecartOuvert()" [disabled]="enCours()"
                      (click)="ecartOuvert.set(!ecartOuvert())">
                {{ t('ecran.reconciliation-de-saisie.ecarter-la-saisie') }}
              </button>
            </div>
            @if (ecartOuvert()) {
              <form id="ecart-de-saisie" class="formulaire" (submit)="$event.preventDefault(); ecarter(conflit)">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="motif-de-l-ecart">{{ t('ecran.reconciliation-de-saisie.motif-de-l-ecart') }}</label>
                  <textarea id="motif-de-l-ecart" class="ts-champ__controle" maxlength="1000" [value]="motif()"
                            (input)="motif.set($any($event.target).value)"></textarea>
                </div>
                <div class="actions">
                  <button type="submit" class="ts-bouton ts-bouton--danger"
                          [disabled]="!motif().trim() || enCours()">{{ t('ecran.reconciliation-de-saisie.ecarter') }}</button>
                </div>
              </form>
            }
          }
        </div>
      </section>
    } @else if (introuvable()) {
      <p class="note">{{ t('ecran.reconciliation-de-saisie.aucune-saisie-en-conflit-n-est-rattachee') }}</p>
    }
  `,
})
export class ReconciliationDeSaisie {
  protected readonly t = libellesDeLEcran(LIBELLES_RECONCILIATION_DE_SAISIE);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  /** La tâche de réconciliation, tirée de l'adresse. */
  readonly tache = input.required<string>();

  protected readonly vue = signal<VueReconciliation | null>(null);
  protected readonly introuvable = signal(false);
  protected readonly annonce = signal('');
  protected readonly enCours = signal(false);
  protected readonly ecartOuvert = signal(false);
  protected readonly motif = signal('');

  constructor() {
    effect(() => {
      const tache = this.tache();
      untracked(() => void this.charger(tache));
    });
  }

  private adresse(tache: string): string {
    return urlApi(`/api/terrain/reconciliations/${encodeURIComponent(tache)}`);
  }

  protected async appliquer(conflit: VueReconciliation): Promise<void> {
    await this.decider(() => this.http.post<VueReconciliation>(`${this.adresse(conflit.tache)}/application`,
      { versionLue: conflit.versionActuelle }), this.t('ecran.reconciliation-de-saisie.saisie-appliquee-au-dossier'));
  }

  protected async ecarter(conflit: VueReconciliation): Promise<void> {
    await this.decider(() => this.http.post<VueReconciliation>(`${this.adresse(conflit.tache)}/ecart`,
      { motif: this.motif().trim() }), this.t('ecran.reconciliation-de-saisie.saisie-ecartee-2'));
  }

  private async decider(requete: () => Observable<VueReconciliation>, message: string): Promise<void> {
    this.enCours.set(true);
    try {
      this.vue.set(await firstValueFrom(requete()));
      this.ecartOuvert.set(false);
      this.motif.set('');
      this.notifications.succes(message);
      this.annonce.set(message);
    } catch {
      // L'intercepteur a dit pourquoi dans les messages; l'état a pu changer : l'écran se relit.
      this.annonce.set(this.t('ecran.reconciliation-de-saisie.la-decision-n-a-pas-ete-enregistree-l-ecran'));
      await this.charger(this.tache());
    } finally {
      this.enCours.set(false);
    }
  }

  private async charger(tache: string): Promise<void> {
    try {
      this.vue.set(await firstValueFrom(this.http.get<VueReconciliation>(this.adresse(tache))));
      this.introuvable.set(false);
    } catch {
      this.vue.set(null);
      this.introuvable.set(true);
    }
  }
}
