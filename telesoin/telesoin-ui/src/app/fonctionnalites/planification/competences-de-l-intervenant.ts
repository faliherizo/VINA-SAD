import { ChangeDetectionStrategy, Component, effect, inject, input, output, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { libellesDeLEcran } from '../../noyau/libelles';
import { Choix } from '../organisation/service-organisation';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import { LIBELLES_COMPETENCES_DE_L_INTERVENANT } from './libelles-competences-de-l-intervenant';
import { Competence, CompetencesDeLIntervenant, ServicePlanification } from './service-planification';

/**
 * Les compétences reconnues à un intervenant (critère 5.3, ADR-0040), sous l'agenda de cet intervenant : les
 * reconnaître — avec, au besoin, leur date de validité; la reconnaître de nouveau la renouvelle (US-582) —, les
 * retirer. La maquette E09 les range dans la fiche de l'intervenant (onglet Horaires, E10) : elles
 * restent ici jusqu'à cet écran (US-576), pour ne rien retirer de ce qui est offert.
 */
@Component({
  selector: 'ts-competences-de-l-intervenant',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  styles: [STYLES_DES_HORAIRES],
  template: `
    <section class="ts-carte" aria-labelledby="titre-competences">
      <div class="ts-carte__entete">
        <h2 id="titre-competences">{{ t('ecran.competences-de-l-intervenant.titre', { intervenant: intervenant() }) }}</h2>
      </div>
      <div class="ts-carte__corps">
        <ul class="liste" [attr.aria-label]="t('ecran.competences-de-l-intervenant.liste')">
          @for (competence of reconnues()?.competences ?? []; track competence.id) {
            <li class="ligne">
              <div class="ligne__principal">
                <p class="ligne__titre">{{ competence.libelle }}</p>
                <p class="ligne__meta">{{ t('ecran.competences-de-l-intervenant.reconnue', { attribueePar: competence.attribueePar }) }} · {{ validite(competence) }}</p>
              </div>
              <button type="button" class="ts-bouton ts-bouton--discret" (click)="retirer(competence.id)">
                {{ t('ecran.competences-de-l-intervenant.retirer', { competence: competence.libelle }) }}
              </button>
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.competences-de-l-intervenant.aucune') }}</li>
          }
        </ul>
        <form class="barre" (ngSubmit)="attribuer()" [attr.aria-label]="t('ecran.competences-de-l-intervenant.reconnaitre-une-competence')">
          <div class="champ">
            <label for="competence-a-reconnaitre">{{ t('ecran.competences-de-l-intervenant.competence') }}</label>
            <select id="competence-a-reconnaitre" class="ts-champ__controle" name="competence" [(ngModel)]="aReconnaitre">
              <option value="">{{ t('ecran.competences-de-l-intervenant.choisissez') }}</option>
              @for (competence of competences(); track competence.id) {
                <option [value]="competence.id">{{ competence.libelle }}</option>
              }
            </select>
          </div>
          <div class="champ">
            <label for="competence-valide-jusqu-au">{{ t('ecran.competences-de-l-intervenant.valide-jusqu-au') }}</label>
            <input id="competence-valide-jusqu-au" class="ts-champ__controle" type="date" name="valideJusquau"
                   [(ngModel)]="valideJusquau" aria-describedby="aide-valide-jusqu-au" />
            <p id="aide-valide-jusqu-au" class="ligne__meta">{{ t('ecran.competences-de-l-intervenant.aide-validite') }}</p>
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.competences-de-l-intervenant.reconnaitre') }}</button>
        </form>
      </div>
    </section>
  `,
})
export class CompetencesDeLIntervenantEncart {
  protected readonly t = libellesDeLEcran(LIBELLES_COMPETENCES_DE_L_INTERVENANT);
  private readonly service = inject(ServicePlanification);

  readonly intervenant = input.required<string>();
  /** Les compétences du référentiel, actives. */
  readonly competences = input<readonly Choix[]>([]);
  readonly annonce = output<string>();

  protected readonly reconnues = signal<CompetencesDeLIntervenant | null>(null);
  protected aReconnaitre = '';
  protected valideJusquau = '';

  constructor() {
    effect(() => {
      const intervenant = this.intervenant();
      untracked(() => void this.lire(intervenant));
    });
  }

  protected async attribuer(): Promise<void> {
    if (!this.aReconnaitre) {
      return;
    }
    try {
      this.reconnues.set(await this.service.attribuer(this.intervenant(), this.aReconnaitre, this.valideJusquau || null));
      this.aReconnaitre = '';
      this.valideJusquau = '';
      this.annonce.emit(this.t('ecran.competences-de-l-intervenant.competence-reconnue'));
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  /** La validité en mots (US-582) : sans échéance, valide jusqu'au…, ou échue depuis le… */
  protected validite(competence: Competence): string {
    if (!competence.valideJusquau) {
      return this.t('ecran.competences-de-l-intervenant.sans-echeance');
    }
    return this.t(competence.echue ? 'ecran.competences-de-l-intervenant.echue-le' : 'ecran.competences-de-l-intervenant.valide-jusqu-au-le',
      { date: competence.valideJusquau });
  }

  protected async retirer(competence: string): Promise<void> {
    try {
      this.reconnues.set(await this.service.retirer(this.intervenant(), competence));
      this.annonce.emit(this.t('ecran.competences-de-l-intervenant.competence-retiree'));
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  private async lire(intervenant: string): Promise<void> {
    try {
      this.reconnues.set(await this.service.competences(intervenant));
    } catch {
      this.reconnues.set(null);
    }
  }
}
