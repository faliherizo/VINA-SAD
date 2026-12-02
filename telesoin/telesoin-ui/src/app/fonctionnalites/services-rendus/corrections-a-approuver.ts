import { ChangeDetectionStrategy, Component, ElementRef, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { libellesDeLEcran } from '../../noyau/libelles';
import { STYLES_DES_DEMANDES } from '../demandes/styles-demandes';
import { LIBELLES_DES_SERVICES_RENDUS } from './libelles-des-services-rendus';
import { LIBELLES_SERVICE_SERVICES_RENDUS } from './libelles-service-services-rendus';
import { LIBELLES_SERVICES_RENDUS } from './libelles-services-rendus';
import { CorrectionAApprouver, ServiceServicesRendus, Version, heureEnClair, refusEnClair, texteOuRien } from './service-services-rendus';

/**
 * Vue « Corrections à approuver » de la page Services rendus (critère 7.5 du Devis, ADR-0043; maquette E12) :
 * chaque correction proposée, à côté de la version en vigueur, son auteur et son motif. « Approuver » et « Refuser »
 * dans le flux de la rangée; refuser exige un motif — manquant, le champ est nommé et reçoit le focus avant tout
 * appel. Sa propre correction se lit sans geste : une autre personne en décide.
 */
@Component({
  selector: 'ts-corrections-a-approuver',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, FormsModule, RouterLink],
  styles: [
    STYLES_DES_DEMANDES,
    `
      .detail {
        margin: 0;
        overflow-wrap: anywhere;
      }

      .lien {
        display: inline-flex;
        align-items: center;
        min-height: var(--ts-cible-min);
      }

      .erreur {
        margin: 0;
        padding: var(--ts-espace-3);
        border: 1px solid var(--ts-critique);
        border-radius: var(--ts-rayon-m);
        overflow-wrap: anywhere;
      }
    `,
  ],
  template: `
    <section class="ts-carte" aria-labelledby="titre-corrections-a-approuver">
      <div class="ts-carte__entete">
        <h2 id="titre-corrections-a-approuver">{{ t('ecran.services-rendus.corrections') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <ul class="liste" [attr.aria-label]="t('ecran.services-rendus.corrections')">
          @for (correction of corrections(); track correction.serviceRendu) {
            <li class="ligne">
              <div class="ligne__principal">
                <p class="ligne__titre">
                  {{ correction.jour }} · {{ correction.usager ?? t('ecran.services-rendus.sans-usager') }} ·
                  {{ correction.equipe }}
                </p>
                <p class="detail">{{ t('ecran.services-rendus.en-vigueur', { version: resume(correction.enVigueur) }) }}</p>
                <p class="detail">{{ t('ecran.services-rendus.proposee', { version: resume(correction.proposee) }) }}</p>
                <p class="ligne__meta">
                  {{
                    t('ecran.services-rendus.auteur-et-motif', {
                      auteur: correction.proposee.auteur,
                      motif: correction.proposee.motifDeCorrection ?? '',
                    })
                  }}
                </p>
                <a class="lien" routerLink="/services-rendus" [queryParams]="{ occurrence: correction.occurrence }">
                  {{ t('ecran.services-rendus.voir-l-occurrence', { jour: correction.jour }) }}
                </a>
              </div>
              @if (correction.peutDecider) {
                <form class="formulaire" (ngSubmit)="decider(correction, true)"
                      [attr.aria-label]="t('ecran.services-rendus.trancher', { jour: correction.jour })">
                  <div class="champ">
                    <label [for]="'motif-' + correction.serviceRendu">{{ t('ecran.services-rendus.motif') }}</label>
                    <textarea [id]="'motif-' + correction.serviceRendu" class="ts-champ__controle" name="motif"
                              maxlength="500" [(ngModel)]="motifs[correction.serviceRendu]"
                              [attr.aria-invalid]="erreurs()[correction.serviceRendu] ? 'true' : null"
                              [attr.aria-describedby]="erreurs()[correction.serviceRendu] ? 'erreur-' + correction.serviceRendu : null"></textarea>
                  </div>
                  @if (erreurs()[correction.serviceRendu]; as erreur) {
                    <p class="erreur" role="alert" [id]="'erreur-' + correction.serviceRendu" [tsRefusDuServeur]="erreur">{{ erreur }}</p>
                  }
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--principal">
                      {{ t('ecran.services-rendus.approuver') }}
                    </button>
                    <button type="button" class="ts-bouton" (click)="decider(correction, false)">
                      {{ t('ecran.services-rendus.refuser') }}
                    </button>
                  </div>
                </form>
              } @else {
                <p class="aide">{{ t('ecran.services-rendus.propre-correction') }}</p>
              }
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.services-rendus.aucune-correction') }}</li>
          }
        </ul>
      </div>
    </section>
  `,
})
export class CorrectionsAApprouver {
  protected readonly t = libellesDeLEcran({
    ...LIBELLES_DES_SERVICES_RENDUS, ...LIBELLES_SERVICES_RENDUS, ...LIBELLES_SERVICE_SERVICES_RENDUS,
  });
  private readonly service = inject(ServiceServicesRendus);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);

  /** Les corrections lues par la page, qui en tient le nombre dans le nom de la vue. */
  readonly corrections = input<readonly CorrectionAApprouver[]>([]);
  /** Une décision prise : son message, que la page annonce avant de relire les corrections. */
  readonly decidee = output<string>();

  protected readonly erreurs = signal<Readonly<Record<string, string>>>({});
  protected motifs: Record<string, string> = {};

  protected resume(version: Version): string {
    const periode = version.debut ? ` · ${heureEnClair(version.debut)}–${heureEnClair(version.fin).slice(11)}` : '';
    const duree = version.dureeMinutes ? ' ' + this.t('ecran.services-rendus.min', { dureeMinutes: version.dureeMinutes }) : '';
    const motif = version.motif ? ` · ${version.motif.libelle}` : '';
    return `${version.statut.libelle} · ${version.service.libelle}${periode}${duree}${motif}`;
  }

  protected async decider(correction: CorrectionAApprouver, approuver: boolean): Promise<void> {
    const cle = correction.serviceRendu;
    const motif = texteOuRien(this.motifs[cle]);
    if (!approuver && motif === null) {
      this.erreurs.set({ ...this.erreurs(), [cle]: this.t('ecran.services-rendus.motif-exige') });
      this.hote.nativeElement.querySelector<HTMLElement>(`#${CSS.escape('motif-' + cle)}`)?.focus();
      return;
    }
    this.erreurs.set({ ...this.erreurs(), [cle]: '' });
    try {
      await this.service.decider(cle, correction.proposee.numero, approuver, motif);
      this.motifs[cle] = '';
      this.decidee.emit(this.t(approuver ? 'ecran.services-rendus.correction-approuvee' : 'ecran.services-rendus.correction-refusee'));
    } catch (erreur) {
      this.erreurs.set({ ...this.erreurs(), [cle]: refusEnClair(erreur, this.t) });
    }
  }
}
