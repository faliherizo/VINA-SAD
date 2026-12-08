import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_ECHEANCES_DES_COMPETENCES } from './libelles-echeances-des-competences';
import { Echeance, ReleveDesEcheances, ServicePlanification, adresseDesEcheancesEnCsv } from './service-planification';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

type Lecture = { readonly etat: 'chargement' } | { readonly etat: 'illisible' }
  | { readonly etat: 'lue'; readonly valeur: ReleveDesEcheances };

/** Les horizons offerts; le premier relevé prend celui que l'établissement a fixé. */
const HORIZONS = [30, 60, 90, 180, 365] as const;

/**
 * Le relevé des échéances des compétences, pour qui gère la planification (US-582, ADR-0185) : ce qui échoit dans
 * l'horizon choisi, échu compris, en tableau légendé. L'état se dit en mots (« Échue depuis 3 jour(s) », « À échoir
 * dans 17 jour(s) »), jamais par la seule couleur; le même relevé s'exporte en CSV.
 */
@Component({
  selector: 'ts-echeances-des-competences',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, FormsModule],
  styles: `
    :host {
      display: block;
    }

    .barre {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
      align-items: flex-end;
      margin-bottom: var(--ts-espace-3);
    }

    .champ {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
    }

    .ts-champ__controle,
    .ts-bouton {
      min-height: 44px;
    }

    .telecharger {
      display: inline-flex;
      align-items: center;
    }

    .meta {
      margin: 0;
      color: var(--ts-texte-attenue);
    }

    .echue {
      font-weight: var(--ts-graisse-forte);
    }
  `,
  template: `
    <section class="ts-carte" aria-labelledby="titre-echeances-des-competences">
      <div class="ts-carte__entete"><h2 id="titre-echeances-des-competences">{{ t('ecran.echeances-des-competences.titre') }}</h2></div>
      <div class="ts-carte__corps">
        <div class="barre">
          <div class="champ">
            <label for="horizon-des-echeances">{{ t('ecran.echeances-des-competences.horizon') }}</label>
            <select id="horizon-des-echeances" class="ts-champ__controle" name="horizon" [ngModel]="horizon()"
                    (ngModelChange)="changerLHorizon($event)">
              @for (jours of horizons(); track jours) {
                <option [ngValue]="jours">{{ t('ecran.echeances-des-competences.jours', { jours }) }}</option>
              }
            </select>
          </div>
          @if (horizon(); as jours) {
            <a class="ts-bouton telecharger" [href]="csv(jours)" download>{{ t('ecran.echeances-des-competences.exporter-en-csv') }}</a>
          }
        </div>
        @switch (lecture().etat) {
          @case ('chargement') {
            <p class="meta" aria-busy="true">{{ t('ecran.echeances-des-competences.chargement') }}</p>
          }
          @case ('illisible') {
            <p class="meta">{{ t('ecran.echeances-des-competences.illisibles') }}</p>
            <button type="button" class="ts-bouton" (click)="lire(horizon())">{{ t('ecran.echeances-des-competences.reessayer') }}</button>
          }
        }
        @if (releve(); as r) {
          @if (r.echeances.length === 0) {
            <p class="meta">{{ t('ecran.echeances-des-competences.aucune', { jours: r.horizon }) }}</p>
          } @else {
            <div class="ts-tableau-cadre">
              <table class="ts-tableau">
                <caption>{{ t('ecran.echeances-des-competences.legende', { jours: r.horizon, aujourdHui: r.aujourdHui }) }}</caption>
                <thead>
                  <tr>
                    <th scope="col">{{ t('ecran.echeances-des-competences.intervenant') }}</th>
                    <th scope="col">{{ t('ecran.echeances-des-competences.competence') }}</th>
                    <th scope="col">{{ t('ecran.echeances-des-competences.valide-jusqu-au') }}</th>
                    <th scope="col">{{ t('ecran.echeances-des-competences.etat') }}</th>
                  </tr>
                </thead>
                <tbody>
                  @for (echeance of pagesDesEcheances.elements(); track echeance.intervenant + echeance.competence) {
                    <tr>
                      <th scope="row">{{ echeance.intervenant }}</th>
                      <td>{{ echeance.libelle }}</td>
                      <td>{{ echeance.valideJusquau }}</td>
                      <td [class.echue]="echeance.etat === 'ECHUE'">{{ etatEnMots(echeance) }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
            <ts-pagination [pagination]="pagesDesEcheances" [objet]="t('ecran.echeances-des-competences.legende', { jours: r.horizon, aujourdHui: r.aujourdHui })" />
          }
        }
      </div>
    </section>
  `,
})
export class EcheancesDesCompetences implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_ECHEANCES_DES_COMPETENCES);
  protected readonly pagesDesEcheances = new PaginationLocale(() => this.releve()?.echeances);
  private readonly service = inject(ServicePlanification);

  protected readonly lecture = signal<Lecture>({ etat: 'chargement' });
  protected readonly horizon = signal<number | undefined>(undefined);
  protected readonly horizons = signal<readonly number[]>(HORIZONS);

  ngOnInit(): void {
    void this.lire(undefined);
  }

  protected releve(): ReleveDesEcheances | null {
    const lecture = this.lecture();
    return lecture.etat === 'lue' ? lecture.valeur : null;
  }

  protected csv(jours: number): string {
    return adresseDesEcheancesEnCsv(jours);
  }

  protected changerLHorizon(jours: number): void {
    void this.lire(jours);
  }

  protected etatEnMots(echeance: Echeance): string {
    if (echeance.etat === 'ECHUE') {
      return this.t('ecran.echeances-des-competences.echue-depuis', { jours: -echeance.jours });
    }
    return echeance.jours === 0
      ? this.t('ecran.echeances-des-competences.echoit-aujourd-hui')
      : this.t('ecran.echeances-des-competences.a-echoir-dans', { jours: echeance.jours });
  }

  /** Sans horizon, celui de l'établissement; ajouté à la liste s'il n'y figure pas, pour que le choix le dise. */
  protected async lire(jours: number | undefined): Promise<void> {
    this.lecture.set({ etat: 'chargement' });
    try {
      const valeur = await this.service.echeances(jours);
      this.horizon.set(valeur.horizon);
      if (!this.horizons().includes(valeur.horizon)) {
        this.horizons.set([...this.horizons(), valeur.horizon].sort((a, b) => a - b));
      }
      this.lecture.set({ etat: 'lue', valeur });
    } catch {
      this.lecture.set({ etat: 'illisible' });
    }
  }
}
