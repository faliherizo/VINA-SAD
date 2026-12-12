import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { libellesDeLEcran } from '../../noyau/libelles';
import { Page, pageVide } from '../../partage/modeles-pagination';
import { Pagination } from '../../partage/pagination';
import { PaginationServeur } from '../../partage/pagination-serveur';
import { LIBELLES_FUSION_DU_DOSSIER } from './libelles-fusion-du-dossier';
import { DossierFusionne, ElementRegroupe, ServiceFusionDuDossier, VueDeLaFusion } from './service-fusion-du-dossier';

type EtatDeLaVue = 'chargement' | 'lue' | 'illisible';

/**
 * La fusion du dossier ouvert (critère 19.7, US-637, ADR-0243), selon la présentation que l'établissement a retenue.
 *
 * <p><strong>Redirection</strong> : un dossier versé mène au dossier conservé, à la même section; l'avis de la fusion
 * paraît dans une région « status », présente avant lui, pour qu'un lecteur d'écran l'annonce sans déplacer le focus.
 * <strong>Vue regroupée</strong> : le dossier conservé, comme chacun de ses versés, montre les éléments de tous,
 * chacun étiqueté de son dossier source, de ses identifiants sources et de « Lecture seule » s'il vient d'un versé —
 * en toutes lettres, jamais par la seule couleur. Un dossier jamais fusionné ne montre rien.
 */
@Component({
  selector: 'ts-fusion-du-dossier',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, RouterLink, Pagination],
  template: `
    <div role="status" class="annonce" [class.ts-lecteur-ecran]="!message()">
      @if (message(); as texte) {
        <p class="ts-avis ts-avis--information"><span aria-hidden="true">ⓘ </span>{{ texte }}</p>
      }
    </div>

    @if (regroupement(); as fusion) {
      <section class="ts-carte" aria-labelledby="titre-fusion-du-dossier">
        <div class="ts-carte__entete">
          <h2 id="titre-fusion-du-dossier">{{ t('ecran.fusion-du-dossier.titre') }}</h2>
          @if (fusion.demandeEstVerse) {
            <a class="ts-bouton" [routerLink]="['/usagers', fusion.conserve.identifiant, 'apercu']">
              {{ t('ecran.fusion-du-dossier.ouvrir-le-conserve', { nom: fusion.conserve.nomAffichage }) }}
            </a>
          }
        </div>
        <div class="ts-carte__corps">
          <details [open]="fusion.demandeEstVerse">
            <summary>{{ t('ecran.fusion-du-dossier.vue-regroupee') }}</summary>
            @switch (etat()) {
              @case ('chargement') {
                <p>{{ t('ecran.fusion-du-dossier.chargement') }}</p>
              }
              @case ('illisible') {
                <p class="ts-avis ts-avis--avertissement">{{ t('ecran.fusion-du-dossier.illisible') }}</p>
              }
              @default {
                @if (pages.total() === 0) {
                  <p>{{ t('ecran.fusion-du-dossier.aucun-element') }}</p>
                } @else {
                  <div class="ts-tableau-cadre" tabindex="0" role="region" [attr.aria-label]="t('ecran.fusion-du-dossier.legende')">
                    <table class="ts-tableau">
                      <caption class="ts-lecteur-ecran">{{ t('ecran.fusion-du-dossier.legende') }}</caption>
                      <thead>
                        <tr>
                          <th scope="col">{{ t('ecran.fusion-du-dossier.date') }}</th>
                          <th scope="col">{{ t('ecran.fusion-du-dossier.element') }}</th>
                          <th scope="col">{{ t('ecran.fusion-du-dossier.dossier-source') }}</th>
                          <th scope="col">{{ t('ecran.fusion-du-dossier.statut') }}</th>
                        </tr>
                      </thead>
                      <tbody>
                        @for (regroupe of pages.elements(); track regroupe.dossierSource.identifiant + regroupe.element.identifiant) {
                          <tr>
                            <td>
                              <time [attr.datetime]="regroupe.element.effetA">{{ regroupe.element.effetA | date: 'd MMMM y, HH:mm' }}</time>
                            </td>
                            <td>{{ regroupe.element.rubriqueLibelle }} — {{ regroupe.element.titre }}</td>
                            <td>
                              <span class="source">{{ t('ecran.fusion-du-dossier.dossier', { nom: regroupe.dossierSource.nomAffichage, nam: regroupe.dossierSource.nam }) }}</span>
                              <span class="source">{{ identifiants(regroupe.dossierSource) }}</span>
                              <span class="source">{{ t('ecran.fusion-du-dossier.provenance', { source: regroupe.dossierSource.libelleSource }) }}</span>
                            </td>
                            <td>
                              @if (regroupe.enLectureSeule) {
                                <span class="ts-badge ts-badge--neutre">{{ t('ecran.fusion-du-dossier.lecture-seule') }}</span>
                              } @else {
                                <span class="ts-badge ts-badge--information">{{ t('ecran.fusion-du-dossier.conserve') }}</span>
                              }
                            </td>
                          </tr>
                        }
                      </tbody>
                    </table>
                  </div>
                  <ts-pagination [pagination]="pages" [objet]="t('ecran.fusion-du-dossier.objet')" />
                }
              }
            }
          </details>
        </div>
      </section>
    }
  `,
  styles: `
    /* Ses blocs prennent place dans l'espace du dossier : un dossier jamais fusionné n'y ajoute aucun écart. */
    :host {
      display: contents;
    }

    .annonce .ts-avis {
      margin: 0;
    }

    .ts-carte__entete {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-2);
    }

    .ts-carte__entete a {
      min-height: var(--ts-cible-min);
    }

    summary {
      display: flex;
      align-items: center;
      min-height: var(--ts-cible-min);
      font-weight: var(--ts-graisse-moyenne);
      cursor: pointer;
    }

    .source {
      display: block;
      overflow-wrap: anywhere;
    }
  `,
})
export class FusionDuDossier {
  protected readonly t = libellesDeLEcran(LIBELLES_FUSION_DU_DOSSIER);
  private readonly service = inject(ServiceFusionDuDossier);
  private readonly routeur = inject(Router);

  /** Le dossier ouvert. */
  readonly usager = input.required<string>();

  protected readonly fusion = signal<VueDeLaFusion | null>(null);
  protected readonly etat = signal<EtatDeLaVue>('chargement');
  private readonly derniere = signal<Page<ElementRegroupe> | null>(null);
  protected readonly pages = new PaginationServeur<ElementRegroupe>(
    computed(() => this.derniere() ?? pageVide<ElementRegroupe>()),
    (rang) => this.charger(rang),
  );

  /** La fusion à montrer : seulement en vue regroupée, et seulement si un dossier y a été versé. */
  protected readonly regroupement = computed(() => {
    const fusion = this.fusion();
    return fusion?.presentation === 'vue-regroupee' && (fusion.demandeEstVerse || fusion.verses.length > 0)
      ? fusion
      : null;
  });

  protected readonly message = computed(() => {
    const avis = this.service.avisDeRedirection();
    if (avis && avis.conserve === this.usager()) {
      return this.t('ecran.fusion-du-dossier.redirige', { nom: avis.verse.nomAffichage, nam: avis.verse.nam });
    }
    const fusion = this.regroupement();
    if (!fusion) {
      return null;
    }
    return fusion.demandeEstVerse
      ? this.t('ecran.fusion-du-dossier.verse', { nom: fusion.conserve.nomAffichage, nam: fusion.conserve.nam })
      : this.t('ecran.fusion-du-dossier.regroupe', { nombre: fusion.verses.length });
  });

  constructor() {
    effect(() => {
      void this.lire(this.usager());
    });
  }

  /** Les identifiants sources d'un dossier, en une ligne. */
  protected identifiants(dossier: DossierFusionne): string {
    if (dossier.identifiantsSources.length === 0) {
      return this.t('ecran.fusion-du-dossier.sans-identifiant-source');
    }
    const enClair = dossier.identifiantsSources.map((source) => `${source.systeme} ${source.valeur}`).join(', ');
    return this.t('ecran.fusion-du-dossier.identifiants-sources', { identifiants: enClair });
  }

  private async lire(usager: string): Promise<void> {
    this.fusion.set(null);
    let fusion: VueDeLaFusion;
    try {
      fusion = await this.service.fusion(usager);
    } catch {
      return;
    }
    if (fusion.presentation === 'redirection' && fusion.demandeEstVerse) {
      this.rediriger(fusion);
      return;
    }
    this.fusion.set(fusion);
    if (this.regroupement()) {
      await this.charger(0);
    }
  }

  /** Mène au dossier conservé, à la même section, sans laisser le dossier versé dans l'historique. */
  private rediriger(fusion: VueDeLaFusion): void {
    const verse = fusion.verses.find((dossier) => dossier.identifiant === fusion.demande);
    if (verse) {
      this.service.avisDeRedirection.set({ verse, conserve: fusion.conserve.identifiant });
    }
    const adresse = this.routeur.url.replace(`/usagers/${fusion.demande}`, `/usagers/${fusion.conserve.identifiant}`);
    void this.routeur.navigateByUrl(adresse, { replaceUrl: true });
  }

  private async charger(rang: number): Promise<void> {
    const fusion = this.fusion();
    if (!fusion) {
      return;
    }
    this.etat.set('chargement');
    try {
      this.derniere.set(await this.service.vueRegroupee(fusion.demande, rang));
      this.etat.set('lue');
    } catch {
      this.etat.set('illisible');
    }
  }
}
