import { DateRegionale } from '../../noyau/formats-regionaux';
import { HttpClient, HttpParams } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_DOUBLONS_D_USAGERS } from './libelles-doublons-d-usagers';

export interface VueDossier {
  readonly identifiant: string;
  readonly nom: string;
  readonly nam: string;
  readonly dateDeNaissance: string;
}

export interface VueDecision {
  readonly etat: string;
  readonly libelle: string;
  readonly motif: string;
  readonly par: string;
  readonly le: string;
}

export interface VueDoublon {
  readonly identifiant: string;
  readonly conserve: VueDossier;
  readonly verse: VueDossier;
  readonly origine: string;
  readonly libelleOrigine: string;
  readonly etat: 'PROPOSE' | 'FUSIONNE' | 'ECARTE' | 'ANNULE';
  readonly libelleEtat: string;
  readonly signaleLe: string;
  readonly decisions: readonly VueDecision[];
  readonly effet: VueEffet;
}

/** L'effet de la fusion sur les accès de la personne (US-647) : comptes du portail et consentements aux proches. */
export interface VueEffet {
  readonly surLesComptes: 'AUCUN' | 'REDIRIGE' | 'SUSPENDU' | 'RETABLI';
  readonly consentementsReportes: number;
  readonly courrielsRemis: number;
}

const TEXTE_DE_L_EFFET = {
  AUCUN: 'ecran.doublons-d-usagers.effet-aucun',
  REDIRIGE: 'ecran.doublons-d-usagers.effet-redirige',
  SUSPENDU: 'ecran.doublons-d-usagers.effet-suspendu',
  RETABLI: 'ecran.doublons-d-usagers.effet-retabli',
} as const satisfies Record<VueEffet['surLesComptes'], keyof typeof LIBELLES_DOUBLONS_D_USAGERS>;

type Geste = 'fusion' | 'ecart' | 'annulation';

/**
 * Doublons d'usagers (critère 19.7, ADR-0065) : deux dossiers que l'index patient (fusion A40, lien A24) ou un
 * rapprochement contradictoire disent être la même personne. Une personne décide — fusionner, ou écarter parce que ce
 * sont deux personnes — et une fusion s'annule; chaque geste est motivé. Aucun dossier n'est effacé.
 */
@Component({
  selector: 'ts-doublons-d-usagers',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  template: `
    <h1>{{ t('ecran.doublons-d-usagers.doublons-d-usagers') }}</h1>
    <p class="introduction">
      {{ t('ecran.doublons-d-usagers.une-fusion-designe-le-dossier-conserve') }}
    </p>
    <div class="case">
      <input id="doublons-tous" type="checkbox" [checked]="tous()" (change)="basculer()" />
      <label for="doublons-tous">{{ t('ecran.doublons-d-usagers.afficher-aussi-les-doublons-deja-decides') }}</label>
    </div>

    @if (doublons(); as liste) {
      @if (liste.length === 0) {
        <p role="status" class="etat">{{ t('ecran.doublons-d-usagers.aucun-doublon-a-decider') }}</p>
      }
      @for (doublon of liste; track doublon.identifiant) {
        <section class="ts-carte" [attr.aria-labelledby]="'doublon-' + doublon.identifiant">
          <div class="ts-carte__entete">
            <h2 [id]="'doublon-' + doublon.identifiant">{{ t('ecran.doublons-d-usagers.et', { conserve: doublon.conserve.nom, verse: doublon.verse.nom }) }}</h2>
            <p class="precision">
              {{ t('ecran.doublons-d-usagers.le', { libelleOrigine: doublon.libelleOrigine, signaleLe: (doublon.signaleLe | date: 'medium'), libelleEtat: doublon.libelleEtat }) }}
            </p>
          </div>
          <div class="ts-carte__corps">
            <dl class="dossiers">
              <div>
                <dt>{{ t('ecran.doublons-d-usagers.dossier-conserve') }}</dt>
                <dd>{{ t('ecran.doublons-d-usagers.nam-ne-e', { conserve: doublon.conserve.nom, nam: doublon.conserve.nam, dateDeNaissance: doublon.conserve.dateDeNaissance }) }}</dd>
              </div>
              <div>
                <dt>{{ t('ecran.doublons-d-usagers.dossier-verse') }}</dt>
                <dd>{{ t('ecran.doublons-d-usagers.nam-ne-e-2', { verse: doublon.verse.nom, nam: doublon.verse.nam, dateDeNaissance: doublon.verse.dateDeNaissance }) }}</dd>
              </div>
            </dl>
            @if (doublon.decisions.length) {
              <ol class="decisions" [attr.aria-label]="t('ecran.doublons-d-usagers.decisions-sur-ce-doublon')">
                @for (decision of doublon.decisions; track $index) {
                  <li>{{ t('ecran.doublons-d-usagers.par', { decision: decision.libelle, par: decision.par, le: (decision.le | date: 'medium'), motif: decision.motif }) }}</li>
                }
              </ol>
            }
            @if (doublon.etat === 'FUSIONNE' || doublon.etat === 'ANNULE') {
              <p class="effet">
                <strong>{{ t('ecran.doublons-d-usagers.acces-de-la-personne') }}</strong> :
                {{ effet(doublon) }}
              </p>
            }
            @if (doublon.etat === 'PROPOSE' || doublon.etat === 'FUSIONNE') {
              <form class="geste" (submit)="$event.preventDefault()">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" [for]="'motif-' + doublon.identifiant">{{ t('ecran.doublons-d-usagers.motif-de-la-decision') }}</label>
                  <input [id]="'motif-' + doublon.identifiant" class="ts-champ__controle" required maxlength="500"
                         [value]="motif()" (input)="motif.set($any($event.target).value)" />
                </div>
                <div class="actions">
                  @if (doublon.etat === 'PROPOSE') {
                    <button type="button" class="ts-bouton ts-bouton--principal" [disabled]="!motif().trim()"
                            (click)="decider(doublon, 'fusion')">{{ t('ecran.doublons-d-usagers.fusionner') }}</button>
                    <button type="button" class="ts-bouton" [disabled]="!motif().trim()"
                            (click)="decider(doublon, 'ecart')">{{ t('ecran.doublons-d-usagers.ecarter-deux-personnes') }}</button>
                  } @else {
                    <button type="button" class="ts-bouton" [disabled]="!motif().trim()"
                            (click)="decider(doublon, 'annulation')">{{ t('ecran.doublons-d-usagers.annuler-la-fusion') }}</button>
                  }
                </div>
              </form>
            }
          </div>
        </section>
      }
    } @else {
      <p role="status">{{ t('ecran.doublons-d-usagers.chargement-des-doublons') }}</p>
    }
  `,
  styles: `
    .introduction, .precision { color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); margin: 0; }
    .case { display: flex; gap: var(--ts-espace-2); align-items: center; margin: var(--ts-espace-3) 0; }
    .case input { inline-size: 1.5rem; block-size: 1.5rem; }
    .dossiers { display: grid; grid-template-columns: repeat(auto-fit, minmax(16rem, 1fr)); gap: var(--ts-espace-3); margin: 0; }
    .dossiers dt { font-weight: 600; }
    .dossiers dd { margin: 0; overflow-wrap: anywhere; }
    .decisions { margin: var(--ts-espace-3) 0; padding-left: var(--ts-espace-4); }
    .geste { display: grid; grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr)); gap: var(--ts-espace-3);
      align-items: end; margin-top: var(--ts-espace-3); }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .etat { margin: var(--ts-espace-3) 0; }
    .effet { margin: var(--ts-espace-3) 0 0; overflow-wrap: anywhere; }
    section { margin: var(--ts-espace-3) 0; }
  `,
})
export class DoublonsDUsagers implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_DOUBLONS_D_USAGERS);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly doublons = signal<readonly VueDoublon[] | null>(null);
  protected readonly tous = signal(false);
  protected readonly motif = signal('');

  ngOnInit(): void {
    void this.charger();
  }

  protected basculer(): void {
    this.tous.update((valeur) => !valeur);
    void this.charger();
  }

  /** L'effet sur les comptes, puis le nombre de consentements reportés s'il y en a. */
  protected effet(doublon: VueDoublon): string {
    const effet = doublon.effet;
    if (!effet) {
      return this.t('ecran.doublons-d-usagers.effet-aucun');
    }
    const comptes = this.t(TEXTE_DE_L_EFFET[effet.surLesComptes] ?? TEXTE_DE_L_EFFET.AUCUN);
    return effet.consentementsReportes > 0
      ? `${comptes} ${this.t('ecran.doublons-d-usagers.consentements-reportes', { nombre: effet.consentementsReportes })}`
      : comptes;
  }

  protected async decider(doublon: VueDoublon, geste: Geste): Promise<void> {
    const adresse = geste === 'fusion'
      ? urlApi(`/api/registre-usagers/doublons/${encodeURIComponent(doublon.identifiant)}/fusion`)
      : geste === 'ecart'
        ? urlApi(`/api/registre-usagers/doublons/${encodeURIComponent(doublon.identifiant)}/ecart`)
        : urlApi(`/api/registre-usagers/doublons/${encodeURIComponent(doublon.identifiant)}/annulation`);
    try {
      const decide = await firstValueFrom(this.http.post<VueDoublon>(adresse, { motif: this.motif().trim() }));
      const effet = decide.etat === 'ECARTE' ? '' : ` ${this.effet(decide)}`;
      this.notifications.succes(this.t('ecran.doublons-d-usagers.doublon-decide'), `${decide.libelleEtat}.${effet}`);
      this.motif.set('');
      await this.charger();
    } catch {
      // Le refus du serveur (état, permission) est affiché par l'intercepteur.
    }
  }

  private async charger(): Promise<void> {
    try {
      this.doublons.set(await firstValueFrom(this.http.get<VueDoublon[]>(urlApi('/api/registre-usagers/doublons'),
        { params: new HttpParams().set('aDecider', !this.tous()) })));
    } catch {
      this.doublons.set([]);
    }
  }
}
