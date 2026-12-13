import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';
import { LIBELLES_RELEVE_MENSUEL } from './libelles-releve-mensuel';
import { FacturationDuType, ReleveMensuel } from './service-facturation-des-usagers';

/**
 * Un relevé mensuel de facturation des usagers (US-630, ADR-0250), tel que l'exploitation et l'établissement le
 * lisent : des totaux, jamais un usager. Les montants arrivent en texte décimal exact et se montrent tels quels.
 */
@Component({
  selector: 'ts-releve-mensuel',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, Pagination],
  styles: `
    :host {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: var(--ts-espace-3);
      min-width: 0;
    }

    :host > * {
      min-width: 0;
    }

    h3 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .contexte,
    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .totaux {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(10rem, 1fr));
      gap: var(--ts-espace-3);
      margin: 0;
    }

    .totaux div {
      min-width: 0;
    }

    .totaux dt {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .totaux dd {
      margin: 0;
      font-size: var(--ts-taille-l);
      font-weight: var(--ts-graisse-forte);
    }

    td,
    th {
      overflow-wrap: anywhere;
    }

    /* Une empreinte est un seul mot de 64 signes : sans coupure, elle déborderait sur téléphone. */
    .empreinte {
      overflow-wrap: anywhere;
    }
  `,
  template: `
    @let totaux = releve().totaux;
    <p>
      @if (releve().etat === 'CLOS' && releve().cloture; as cloture) {
        <span class="ts-etiquette">
          {{ t('ecran.releve-mensuel.clos', { closLe: (cloture.closLe | date: 'medium'), closPar: cloture.closPar }) }}
        </span>
      } @else {
        <span class="ts-etiquette">{{ t('ecran.releve-mensuel.provisoire') }}</span>
      }
    </p>
    <p class="contexte">
      {{ t('ecran.releve-mensuel.contexte', { annee: totaux.anneeDuContrat, version: totaux.versionDeLaGrille, modele: t(totaux.modele === 'USAGERS' ? 'ecran.releve-mensuel.modele-usagers' : 'ecran.releve-mensuel.modele-utilisateurs') }) }}
    </p>

    @if (releve().montantNet) {
      <dl class="totaux">
        <div>
          <dt>{{ t('ecran.releve-mensuel.montant-total') }}</dt>
          <dd>{{ montant(totaux.montantTotal) }}</dd>
        </div>
        <div>
          <dt>{{ t('ecran.releve-mensuel.total-des-avoirs') }}</dt>
          <dd>{{ montant(releve().totalDesAvoirs) }}</dd>
        </div>
        <div>
          <dt>{{ t('ecran.releve-mensuel.montant-net') }}</dt>
          <dd>{{ montant(releve().montantNet) }}</dd>
        </div>
      </dl>
    } @else {
      <p class="vide">{{ t('ecran.releve-mensuel.sans-montant') }}</p>
    }

    <h3>{{ t('ecran.releve-mensuel.effectifs') }}</h3>
    <div class="ts-tableau-cadre" tabindex="0" role="region" [attr.aria-label]="t('ecran.releve-mensuel.legende-effectifs')">
      <table class="ts-tableau">
        <caption class="ts-lecteur-ecran">{{ t('ecran.releve-mensuel.legende-effectifs') }}</caption>
        <thead>
          <tr>
            <th scope="col">{{ t('ecran.releve-mensuel.actifs-au-debut') }}</th>
            <th scope="col">{{ t('ecran.releve-mensuel.nouveaux') }}</th>
            <th scope="col">{{ t('ecran.releve-mensuel.termines') }}</th>
            <th scope="col">{{ t('ecran.releve-mensuel.actifs-a-la-fin') }}</th>
            <th scope="col">{{ t('ecran.releve-mensuel.bascules') }}</th>
          </tr>
        </thead>
        <tbody>
          <tr>
            <td class="ts-chiffres">{{ totaux.effectifs.actifsAuDebut }}</td>
            <td class="ts-chiffres">{{ totaux.effectifs.nouveaux }}</td>
            <td class="ts-chiffres">{{ totaux.effectifs.termines }}</td>
            <td class="ts-chiffres">{{ totaux.effectifs.actifsALaFin }}</td>
            <td class="ts-chiffres">{{ totaux.effectifs.basculesEnLongTerme }}</td>
          </tr>
        </tbody>
      </table>
    </div>

    <h3>{{ t('ecran.releve-mensuel.facturation') }}</h3>
    <div class="ts-tableau-cadre" tabindex="0" role="region" [attr.aria-label]="t('ecran.releve-mensuel.legende-facturation')">
      <table class="ts-tableau">
        <caption class="ts-lecteur-ecran">{{ t('ecran.releve-mensuel.legende-facturation') }}</caption>
        <thead>
          <tr>
            <th scope="col">{{ t('ecran.releve-mensuel.type') }}</th>
            <th scope="col">{{ t('ecran.releve-mensuel.facturables') }}</th>
            <th scope="col">{{ t('ecran.releve-mensuel.cout-unitaire') }}</th>
            <th scope="col">{{ t('ecran.releve-mensuel.montant-du-mois') }}</th>
            <th scope="col">{{ t('ecran.releve-mensuel.cumul') }}</th>
            <th scope="col">{{ t('ecran.releve-mensuel.volume') }}</th>
            <th scope="col">{{ t('ecran.releve-mensuel.consommation') }}</th>
            <th scope="col">{{ t('ecran.releve-mensuel.ecart') }}</th>
            <th scope="col">{{ t('ecran.releve-mensuel.alerte') }}</th>
          </tr>
        </thead>
        <tbody>
          @for (type of types(); track type.type) {
            <tr>
              <th scope="row">{{ t(type.type === 'COURT_TERME' ? 'ecran.releve-mensuel.court-terme' : 'ecran.releve-mensuel.long-terme') }}</th>
              <td class="ts-chiffres">{{ type.facturables }}</td>
              <td class="ts-chiffres">{{ montant(type.coutUnitaireAnnuel) }}</td>
              <td class="ts-chiffres">{{ montant(type.montant) }}</td>
              <td class="ts-chiffres">{{ type.cumulUsagersMois }}</td>
              <td class="ts-chiffres">{{ nombre(type.volumeAnnuel) }}</td>
              <td class="ts-chiffres">{{ pourcentage(type.consommation) }}</td>
              <td class="ts-chiffres">{{ nombre(type.ecartAuProrata) }}</td>
              <td>
                @if (type.alerte) {
                  <span class="ts-etiquette">{{ t('ecran.releve-mensuel.alerte') }}</span>
                } @else {
                  {{ t('ecran.releve-mensuel.sans-alerte') }}
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </div>

    @if (releve().cloture; as cloture) {
      <h3>{{ t('ecran.releve-mensuel.empreinte') }}</h3>
      <p><code class="empreinte">{{ cloture.empreinte }}</code></p>
      <p [class]="cloture.integre ? 'ts-avis ts-avis--information' : 'ts-avis ts-avis--avertissement'">
        {{ t(cloture.integre ? 'ecran.releve-mensuel.integre' : 'ecran.releve-mensuel.altere') }}
      </p>

      <h3>{{ t('ecran.releve-mensuel.avoirs') }}</h3>
      @if (releve().avoirs.length > 0) {
        <div class="ts-tableau-cadre" tabindex="0" role="region" [attr.aria-label]="t('ecran.releve-mensuel.legende-avoirs')">
          <table class="ts-tableau">
            <caption class="ts-lecteur-ecran">{{ t('ecran.releve-mensuel.legende-avoirs') }}</caption>
            <thead>
              <tr>
                <th scope="col">{{ t('ecran.releve-mensuel.numero') }}</th>
                <th scope="col">{{ t('ecran.releve-mensuel.montant-total') }}</th>
                <th scope="col">{{ t('ecran.releve-mensuel.motif') }}</th>
                <th scope="col">{{ t('ecran.releve-mensuel.emis') }}</th>
                <th scope="col">{{ t('ecran.releve-mensuel.emis-par') }}</th>
              </tr>
            </thead>
            <tbody>
              @for (avoir of pagesDesAvoirs.elements(); track avoir.numero) {
                <tr>
                  <th scope="row">{{ avoir.numero }}</th>
                  <td class="ts-chiffres">{{ montant(avoir.montant) }}</td>
                  <td>{{ avoir.motif }}</td>
                  <td>{{ avoir.emisLe | date: 'medium' }}</td>
                  <td>{{ avoir.emisPar }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        <ts-pagination [pagination]="pagesDesAvoirs" [objet]="t('ecran.releve-mensuel.avoirs')" />
      } @else {
        <p class="vide">{{ t('ecran.releve-mensuel.aucun-avoir') }}</p>
      }
    }
  `,
})
export class ReleveMensuelAffiche {
  protected readonly t = libellesDeLEcran(LIBELLES_RELEVE_MENSUEL);
  readonly releve = input.required<ReleveMensuel>();
  protected readonly types = computed<readonly FacturationDuType[]>(() => [
    this.releve().totaux.longTerme,
    this.releve().totaux.courtTerme,
  ]);
  protected readonly pagesDesAvoirs = new PaginationLocale(() => this.releve().avoirs);

  protected montant(valeur: string | null | undefined): string {
    return valeur ? this.t('ecran.releve-mensuel.montant', { montant: valeur }) : this.t('ecran.releve-mensuel.non-renseigne');
  }

  protected nombre(valeur: number | null | undefined): string {
    return valeur === null || valeur === undefined ? this.t('ecran.releve-mensuel.non-renseigne') : String(valeur);
  }

  protected pourcentage(valeur: number | null | undefined): string {
    return valeur === null || valeur === undefined
      ? this.t('ecran.releve-mensuel.non-renseigne')
      : this.t('ecran.releve-mensuel.pourcentage', { valeur });
  }
}
