import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Horloge } from '../../noyau/horloge';
import { libellesDeLEcran } from '../../noyau/libelles';
import { BandeauConsignes } from '../../partage/bandeau-consignes';
import { Allergie } from '../../partage/modeles-sante';
import { LIBELLES_BANDEAU_DE_L_USAGER } from './libelles-bandeau-de-l-usager';
import { IdentiteDeLUsager, ServiceEspaceDuDossier, ageAu, namMasque } from './service-espace-du-dossier';

/** Ce que l'espace sait de l'identité : en lecture, lue, ou illisible (introuvable, hors de portée, panne). */
export type LectureDeLIdentite =
  | { readonly etat: 'chargement' }
  | { readonly etat: 'lue'; readonly identite: IdentiteDeLUsager }
  | { readonly etat: 'illisible' };

/**
 * Bandeau d'identité et de consignes de l'espace de l'usager (US-569, maquette E05 ③).
 *
 * <p>Ce qu'il faut savoir avant d'intervenir, au-dessus de tous les onglets : qui (nom, âge, NAM masqué), où (le milieu
 * de vie en vigueur), ce qu'il faut craindre (les consignes de sécurité, puis l'allergie la plus grave). Chaque
 * information secondaire se lit sous son propre droit, et manque sans bruit à qui ne l'a pas : le bandeau ne dit
 * jamais « accès refusé » à la place d'un milieu de vie.
 */
@Component({
  selector: 'ts-bandeau-de-l-usager',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, BandeauConsignes],
  template: `
    <section class="bandeau" tabindex="-1" [attr.aria-label]="t('ecran.bandeau-de-l-usager.identite-et-consignes')">
      @switch (lecture().etat) {
        @case ('chargement') {
          <p class="chargement" role="status">{{ t('ecran.bandeau-de-l-usager.chargement') }}</p>
        }
        @case ('illisible') {
          <div class="indisponible" role="status">
            <strong>{{ t('ecran.bandeau-de-l-usager.fiche-indisponible') }}</strong>
            <span>{{ t('ecran.bandeau-de-l-usager.fiche-indisponible-precision') }}</span>
            <a routerLink="/registre-usagers" class="ts-bouton">{{ t('ecran.bandeau-de-l-usager.revenir-aux-usagers') }}</a>
          </div>
        }
        @case ('lue') {
          @if (identite(); as personne) {
            <div class="entete">
              <div class="identite">
                <h1>{{ personne.nomAffichage }}</h1>
                <p class="details">
                  <span>{{ t('ecran.bandeau-de-l-usager.age', { age: age() }) }}</span>
                  <span class="separateur" aria-hidden="true">·</span>
                  <span aria-hidden="true">{{ t('ecran.bandeau-de-l-usager.nam', { nam: nam() }) }}</span>
                  <span class="ts-lecteur-ecran">
                    {{ t('ecran.bandeau-de-l-usager.nam-masque', { fin: finDuNam() }) }}
                  </span>
                  @if (milieu(); as lieu) {
                    <span class="separateur" aria-hidden="true">·</span>
                    <span>{{ lieu }}</span>
                  }
                </p>
              </div>
              @if (peutRedigerUneNote() || peutPlanifier()) {
                <div class="actions" role="group" [attr.aria-label]="t('ecran.bandeau-de-l-usager.actions')">
                  @if (peutRedigerUneNote()) {
                    <a class="ts-bouton ts-bouton--principal" [routerLink]="['/usagers', usager(), 'notes-et-formulaires']">
                      {{ t('ecran.bandeau-de-l-usager.nouvelle-note') }}
                    </a>
                  }
                  @if (peutPlanifier()) {
                    <a class="ts-bouton" routerLink="/agenda">{{ t('ecran.bandeau-de-l-usager.planifier') }}</a>
                  }
                </div>
              }
            </div>
          }
        }
      }

      <!-- Critère 3.5 : les consignes en vigueur, en évidence; rien n'est rendu s'il n'y en a pas. -->
      <ts-bandeau-consignes [usager]="usager()" (consignesLues)="consignesLues.emit($event)" />

      @if (allergie(); as grave) {
        <p class="allergie">
          {{ t('ecran.bandeau-de-l-usager.allergie', { substance: grave.substance, criticite: grave.criticiteLibelle }) }}
        </p>
      }
    </section>
  `,
  styles: `
    :host {
      display: block;
    }

    .bandeau {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-4) var(--ts-espace-5);
      background: var(--ts-surface);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-l);
    }

    .bandeau:focus-visible {
      outline-offset: 2px;
    }

    .entete {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: var(--ts-espace-3) var(--ts-espace-5);
    }

    .identite {
      min-width: 0;
    }

    h1 {
      margin: 0;
      font-size: var(--ts-taille-xl);
      overflow-wrap: anywhere;
    }

    .details {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1) var(--ts-espace-2);
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      overflow-wrap: anywhere;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .actions .ts-bouton {
      min-height: var(--ts-cible-min);
    }

    .chargement,
    .allergie {
      margin: 0;
    }

    /* Le mot « Allergie » porte le message; la couleur ne fait que l'appuyer (WCAG 1.4.1). */
    .allergie {
      font-weight: var(--ts-graisse-forte);
      color: var(--ts-critique);
      overflow-wrap: anywhere;
    }

    .indisponible {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: var(--ts-espace-2);
    }
  `,
})
export class BandeauDeLUsager {
  protected readonly t = libellesDeLEcran(LIBELLES_BANDEAU_DE_L_USAGER);
  private readonly service = inject(ServiceEspaceDuDossier);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly horloge = inject(Horloge);

  readonly usager = input.required<string>();
  readonly lecture = input.required<LectureDeLIdentite>();
  /** Relayé du bandeau des consignes : l'espace le redit sur sa ligne réduite. */
  readonly consignesLues = output<number>();

  protected readonly milieu = signal<string | null>(null);
  protected readonly allergie = signal<Allergie | null>(null);

  protected readonly identite = computed(() => {
    const lecture = this.lecture();
    return lecture.etat === 'lue' ? lecture.identite : null;
  });
  protected readonly age = computed(() => ageAu(this.identite()?.dateDeNaissance ?? '', this.horloge.aujourdHui()));
  protected readonly nam = computed(() => namMasque(this.identite()?.nam ?? ''));
  protected readonly finDuNam = computed(() => this.nam().slice(-4));

  /** Recopie l'appel exigerPermission de la rédaction d'une note (dossier-sante.dossier.consigner). */
  protected readonly peutRedigerUneNote = computed(() =>
    this.contexte.possedeLaPermission('dossier-sante.dossier.consigner', 'ROLE_TS_INTERVENANT'),
  );
  /** Recopie l'appel exigerPermission de PlanifierLesInterventions. */
  protected readonly peutPlanifier = computed(() =>
    this.contexte.possedeLaPermission('planification.interventions.planifier', 'ROLE_TS_PILOTAGE'),
  );

  constructor() {
    effect(() => {
      const usager = this.usager();
      void this.lireLeMilieu(usager);
      void this.lireLAllergie(usager);
    });
  }

  /** Le milieu de vie se lit sous les droits de la fiche (ADR-0172). */
  private async lireLeMilieu(usager: string): Promise<void> {
    this.milieu.set(null);
    if (!this.contexte.possedeLaPermission('usager.fiches.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION',
      'ROLE_TS_PILOTAGE')) {
      return;
    }
    try {
      this.milieu.set((await this.service.milieuDeVie(usager)).enVigueur?.milieu ?? null);
    } catch {
      // Le bandeau reste lisible sans le milieu : la fiche dit pourquoi elle ne peut le lire.
    }
  }

  /** L'allergie grave se lit sous le droit du dossier de santé, sinon elle est absente (maquette E05 ③). */
  private async lireLAllergie(usager: string): Promise<void> {
    this.allergie.set(null);
    if (!this.contexte.possedeLaPermission('dossier-sante.dossier.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE')) {
      return;
    }
    try {
      this.allergie.set(await this.service.allergieGrave(usager));
    } catch {
      // L'onglet Santé dit pourquoi le dossier ne peut être lu; le bandeau n'invente pas « aucune allergie ».
    }
  }
}
