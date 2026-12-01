import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, ElementRef, OnInit, inject, signal, viewChild } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_PLANS_PARTAGES } from './libelles-plans-partages';

export interface PlanAuPortail {
  readonly acces: string;
  readonly usager: string;
  readonly type: string;
  readonly titre: string;
  readonly role: string;
  readonly jusquAu: string;
  readonly portee: 'ELEMENTS_QUI_LE_CONCERNENT' | 'PLAN_COMPLET';
}

export interface ElementPartage {
  readonly problematique: string;
  readonly objectif: string;
  readonly moyens: string;
  readonly responsables: readonly string[];
  readonly echeance: string | null;
  readonly etat: string;
  readonly resultatAttendu: string | null;
}

export interface PlanPartage {
  readonly plan: PlanAuPortail;
  readonly version: number;
  readonly enVigueurLe: string;
  readonly elements: readonly ElementPartage[];
  readonly planComplet: boolean;
}

/**
 * Au portail du partenaire, les plans auxquels l'établissement l'a nommé et dont il lui a ouvert l'accès (addenda 1,
 * Q18; critère 8.2; ADR-0178) — en lecture seule : aucun champ, aucun bouton n'y écrit. Seule la version en vigueur
 * se lit, et de ses éléments ceux que l'accès et les règles du type ouvrent; chaque lecture s'inscrit au dossier.
 */
@Component({
  selector: 'ts-plans-partages',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  template: `
    <section class="ts-carte" aria-labelledby="titre-plans-partages">
      <div class="ts-carte__entete"><h2 id="titre-plans-partages">{{ t('ecran.plans-partages.titre') }}</h2></div>
      <div class="ts-carte__corps">
        <p class="attenue">{{ t('ecran.plans-partages.precision') }}</p>
        <ul class="liste" [attr.aria-label]="t('ecran.plans-partages.liste')">
          @for (plan of plans(); track plan.acces) {
            <li class="ligne">
              <div class="principal">
                <p class="titre">{{ plan.titre }}</p>
                <p class="attenue">{{ t('ecran.plans-partages.ligne', { type: plan.type, usager: plan.usager }) }}</p>
                <p class="attenue">{{ t('ecran.plans-partages.role-et-fin', { role: plan.role, jusquAu: (plan.jusquAu | date: 'mediumDate') }) }}</p>
              </div>
              <button type="button" class="ts-bouton" [attr.aria-label]="t('ecran.plans-partages.lire-le-plan', { titre: plan.titre })"
                      [attr.aria-expanded]="lu()?.plan?.acces === plan.acces" (click)="lire(plan)">
                {{ t('ecran.plans-partages.lire') }}
              </button>
            </li>
          } @empty {
            <li class="attenue">{{ t('ecran.plans-partages.aucun') }}</li>
          }
        </ul>

        @if (lu(); as plan) {
          <article class="plan" aria-labelledby="titre-plan-partage">
            <h3 id="titre-plan-partage" tabindex="-1" #titre>{{ plan.plan.titre }}</h3>
            <p>{{ t('ecran.plans-partages.version', { version: plan.version, le: (plan.enVigueurLe | date: 'mediumDate') }) }}</p>
            <p class="note" role="note">{{ t('ecran.plans-partages.lecture-seule') }}
              {{ plan.planComplet ? t('ecran.plans-partages.plan-complet') : t('ecran.plans-partages.vos-elements') }}</p>
            @for (element of plan.elements; track $index) {
              <section class="element" [attr.aria-label]="element.objectif">
                <h4>{{ element.objectif }}</h4>
                <dl class="proprietes">
                  <dt>{{ t('ecran.plans-partages.etat') }}</dt>
                  <dd>{{ element.etat }}</dd>
                  <dt>{{ t('ecran.plans-partages.problematique') }}</dt>
                  <dd>{{ element.problematique }}</dd>
                  <dt>{{ t('ecran.plans-partages.moyens') }}</dt>
                  <dd>{{ element.moyens }}</dd>
                  <dt>{{ t('ecran.plans-partages.responsables') }}</dt>
                  <dd>{{ element.responsables.length ? element.responsables.join(', ') : t('ecran.plans-partages.non-precise') }}</dd>
                  <dt>{{ t('ecran.plans-partages.echeance') }}</dt>
                  <dd>{{ element.echeance ? (element.echeance | date: 'mediumDate') : t('ecran.plans-partages.aucune') }}</dd>
                  <dt>{{ t('ecran.plans-partages.resultat-attendu') }}</dt>
                  <dd>{{ element.resultatAttendu ?? t('ecran.plans-partages.non-precise') }}</dd>
                </dl>
              </section>
            } @empty {
              <p class="attenue">{{ t('ecran.plans-partages.aucun-element') }}</p>
            }
            <button type="button" class="ts-bouton ts-bouton--discret" (click)="fermer()">{{ t('ecran.plans-partages.fermer') }}</button>
          </article>
        }
      </div>
    </section>
  `,
  styles: `
    :host { display: block; min-width: 0; grid-column: 1 / -1; }
    section.ts-carte { margin: var(--ts-espace-3) 0; }
    .liste { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--ts-espace-2); min-width: 0; }
    .liste > li { min-width: 0; overflow-wrap: anywhere; }
    .ligne { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: center; justify-content: space-between; }
    .principal { flex: 1 1 16rem; min-width: 0; }
    .principal p { margin: 0; }
    .titre { font-weight: 600; }
    .ts-bouton { min-height: 44px; }
    .plan { margin-top: var(--ts-espace-4); min-width: 0; overflow-wrap: anywhere; }
    .element { border: 1px solid var(--ts-bordure); border-radius: var(--ts-rayon-m); padding: var(--ts-espace-3); margin-bottom: var(--ts-espace-3); }
    .element h4 { margin: 0 0 var(--ts-espace-2); }
    .proprietes { display: grid; grid-template-columns: minmax(0, max-content) minmax(0, 1fr); gap: var(--ts-espace-1) var(--ts-espace-3); margin: 0; }
    .proprietes dt { font-weight: 600; }
    .proprietes dd { margin: 0; min-width: 0; }
    .note { border-left: 4px solid var(--ts-information); padding-left: var(--ts-espace-2); }
    .attenue { color: var(--ts-texte-attenue); }
    @media (max-width: 30rem) { .proprietes { grid-template-columns: minmax(0, 1fr); } }
  `,
})
export class PlansPartages implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_PLANS_PARTAGES);
  private readonly http = inject(HttpClient);
  private readonly titre = viewChild<ElementRef<HTMLElement>>('titre');

  protected readonly plans = signal<readonly PlanAuPortail[]>([]);
  protected readonly lu = signal<PlanPartage | null>(null);

  async ngOnInit(): Promise<void> {
    try {
      this.plans.set(await firstValueFrom(this.http.get<PlanAuPortail[]>(urlApi('/api/portail-partenaire/plans'))));
    } catch {
      // Fonction fermée au type ou hors des plages d'accès : l'intercepteur le dit, la liste reste vide.
      this.plans.set([]);
    }
  }

  protected async lire(plan: PlanAuPortail): Promise<void> {
    try {
      this.lu.set(await firstValueFrom(this.http.get<PlanPartage>(
        urlApi(`/api/portail-partenaire/plans/${encodeURIComponent(plan.acces)}`))));
      setTimeout(() => this.titre()?.nativeElement.focus());
    } catch {
      // Accès retiré ou échu depuis l'affichage : l'intercepteur le dit.
      this.lu.set(null);
    }
  }

  protected fermer(): void {
    this.lu.set(null);
  }
}
