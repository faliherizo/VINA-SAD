import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';

import { DateRegionale, NombreRegional } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_EVALUATIONS_RSIPA } from './libelles-evaluations-rsipa';
import { EvaluationRsipa, EvaluationsRsipa as VueDesEvaluations, ServiceEvaluationsRsipa } from './service-evaluations-rsipa';

/**
 * Les évaluations du RSIPA versées au dossier de l'usager (addenda 1, Q13; critères 3.2 et 4.4; ADR-0177) : profil
 * ISO-SMAF, jour de l'évaluation OEMC et précisions, la plus récente d'abord, chacune avec sa provenance — le RSIPA,
 * le fichier, la ligne, la version du format, qui l'a importée et quand. Rien ne s'y saisit : l'OEMC reste au RSIPA.
 */
@Component({
  selector: 'ts-evaluations-rsipa',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  styles: `
    .aide,
    .vide,
    .ligne__meta {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
      overflow-wrap: anywhere;
    }

    .liste {
      list-style: none;
      margin: var(--ts-espace-3) 0 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .ligne {
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .ligne__titre {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      align-items: center;
    }

    .ligne__texte {
      margin: var(--ts-espace-1) 0 0;
    }
  `,
  template: `
    <section class="ts-carte" aria-labelledby="titre-evaluations-rsipa">
      <div class="ts-carte__entete">
        <h2 id="titre-evaluations-rsipa">{{ t('ecran.evaluations-rsipa.titre') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="aide">{{ t('ecran.evaluations-rsipa.precision-du-titre') }}</p>
        @if (indisponible()) {
          <p class="vide">{{ t('ecran.evaluations-rsipa.indisponible') }}</p>
        } @else if (evaluations(); as vue) {
          @if (vue.evaluations.length === 0) {
            <p class="vide">{{ t('ecran.evaluations-rsipa.aucune') }}</p>
          } @else {
            <ul class="liste" aria-labelledby="titre-evaluations-rsipa">
              @for (evaluation of vue.evaluations; track evaluation.identifiant; let premiere = $first) {
                <li class="ligne">
                  <div class="ligne__titre">
                    <strong>{{ t('ecran.evaluations-rsipa.profil', { profil: evaluation.profil }) }}</strong>
                    @if (premiere) {
                      <span class="ts-badge ts-badge--information">{{ t('ecran.evaluations-rsipa.plus-recente') }}</span>
                    }
                  </div>
                  <p class="ligne__texte">{{ resume(evaluation) }}</p>
                  @if (evaluation.score !== null && evaluation.score !== undefined) {
                    <p class="ligne__texte">{{ t('ecran.evaluations-rsipa.score', { score: score(evaluation.score) }) }}</p>
                  }
                  @if (evaluation.sommaire) {
                    <p class="ligne__texte">{{ evaluation.sommaire }}</p>
                  }
                  <p class="ligne__meta">{{ provenance(evaluation) }}</p>
                </li>
              }
            </ul>
          }
        }
      </div>
    </section>
  `,
})
export class EvaluationsRsipa {
  protected readonly t = libellesDeLEcran(LIBELLES_EVALUATIONS_RSIPA);
  private readonly service = inject(ServiceEvaluationsRsipa);
  private readonly dates = new DateRegionale();
  private readonly nombres = new NombreRegional();

  /** Identifiant de l'usager. */
  readonly usager = input.required<string>();

  protected readonly evaluations = signal<VueDesEvaluations | null>(null);
  protected readonly indisponible = signal(false);

  constructor() {
    effect(() => {
      void this.lire(this.usager());
    });
  }

  private async lire(usager: string): Promise<void> {
    try {
      this.evaluations.set(await this.service.lire(usager));
      this.indisponible.set(false);
    } catch {
      // L'intercepteur l'a dit; la carte le redit sans rien montrer d'autre.
      this.indisponible.set(true);
    }
  }

  /** Le jour de l'évaluation, sa nature et son numéro, quand le RSIPA les exporte. */
  protected resume(evaluation: EvaluationRsipa): string {
    return [
      this.t('ecran.evaluations-rsipa.evaluee-le', { le: this.jour(evaluation.evalueeLe) }),
      evaluation.type,
      evaluation.numero ? this.t('ecran.evaluations-rsipa.numero', { numero: evaluation.numero }) : null,
    ].filter((morceau) => !!morceau).join(' · ');
  }

  protected score(score: number): string {
    return String(this.nombres.transform(score, '1.0-1'));
  }

  protected provenance(evaluation: EvaluationRsipa): string {
    const provenance = evaluation.provenance;
    return this.t('ecran.evaluations-rsipa.provenance', {
      source: provenance.source,
      fichier: provenance.nomDuFichier,
      ligne: provenance.ligne,
      format: provenance.versionDuFormat === 0
        ? this.t('ecran.evaluations-rsipa.format-gabarit')
        : this.t('ecran.evaluations-rsipa.format-version', { version: provenance.versionDuFormat }),
      par: provenance.importePar,
      le: String(this.dates.transform(provenance.importeLe, 'longDate')),
    });
  }

  private jour(jour: string): string {
    return String(this.dates.transform(jour, 'longDate'));
  }
}
