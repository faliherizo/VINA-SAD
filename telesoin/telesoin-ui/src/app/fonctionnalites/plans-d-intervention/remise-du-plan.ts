import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';

import { PhraseAvecRefus } from '../../noyau/annonce-du-refus';
import { CodeDeLangue, LANGUES_OFFERTES } from '../../noyau/langues';
import { LibellesDeLInterface, libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_REMISE_DU_PLAN } from './libelles-remise-du-plan';
import { RemiseImpossible, ServicePlanRemis } from './service-plan-remis';

/**
 * « Remettre le plan à l'usager » (Devis 4.2, addenda 1 Q19; ADR-0179) : produit, dans la langue choisie, le PDF de
 * la version affichée — il se lit à l'écran, s'envoie ou s'imprime tel quel —, puis dit son nom, ou pourquoi il n'a
 * pas été produit. La langue proposée d'abord est celle de l'interface; chaque langue est nommée dans sa langue.
 */
@Component({
  selector: 'ts-remise-du-plan',
  imports: [PhraseAvecRefus],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host {
      display: block;
      min-width: 0;
    }
    .remise {
      display: grid;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }
    h4,
    p {
      margin: 0;
      overflow-wrap: anywhere;
    }
    .actions {
      display: flex;
      flex-wrap: wrap;
      align-items: end;
      gap: var(--ts-espace-2);
    }
    .champ {
      display: grid;
      gap: var(--ts-espace-1);
      min-width: 0;
    }
    .champ select {
      min-width: 0;
      max-width: 100%;
      min-height: 44px;
    }
    .ts-bouton {
      min-height: 44px;
    }
    .message--erreur {
      color: var(--ts-critique);
      font-weight: var(--ts-graisse-moyenne);
    }
  `,
  template: `
    <section class="remise" aria-labelledby="titre-remise">
      <h4 id="titre-remise">{{ t('ecran.remise-du-plan.titre') }}</h4>
      <p>{{ t('ecran.remise-du-plan.explication', { numero: version() }) }}</p>
      <div class="actions">
        <div class="champ">
          <label for="remise-langue">{{ t('ecran.remise-du-plan.langue') }}</label>
          <select id="remise-langue" class="ts-champ__controle" [disabled]="enCours()" (change)="choisir($event)">
            @for (offerte of langues; track offerte.code) {
              <option [value]="offerte.code" [attr.lang]="offerte.code" [selected]="offerte.code === langue()">
                {{ offerte.nom }}
              </option>
            }
          </select>
        </div>
        <button type="button" class="ts-bouton" [disabled]="enCours()" [attr.aria-busy]="enCours()"
                (click)="produire()">
          {{ t(enCours() ? 'ecran.remise-du-plan.en-cours' : 'ecran.remise-du-plan.produire') }}
        </button>
      </div>
      @if (erreur(); as raison) {
        <p class="message--erreur" role="alert"><ts-phrase-avec-refus [phrase]="t('ecran.remise-du-plan.echec', { raison })" /></p>
      }
      <p role="status">{{ resultat() }}</p>
    </section>
  `,
})
export class RemiseDuPlan {
  protected readonly t = libellesDeLEcran(LIBELLES_REMISE_DU_PLAN);
  private readonly service = inject(ServicePlanRemis);

  /** Identifiant de l'usager au registre. */
  readonly usager = input.required<string>();
  /** Identifiant du plan. */
  readonly plan = input.required<string>();
  /** Numéro de la version affichée : c'est elle qu'on remet. */
  readonly version = input.required<number>();

  protected readonly langues = LANGUES_OFFERTES;
  protected readonly langue = signal<CodeDeLangue>(inject(LibellesDeLInterface).langueServie());
  protected readonly enCours = signal(false);
  protected readonly resultat = signal('');
  protected readonly erreur = signal<string | null>(null);

  protected choisir(evenement: Event): void {
    this.langue.set((evenement.target as HTMLSelectElement).value as CodeDeLangue);
  }

  protected async produire(): Promise<void> {
    this.enCours.set(true);
    this.erreur.set(null);
    this.resultat.set('');
    try {
      const remis = await this.service.remettre(this.usager(), this.plan(), this.version(), this.langue());
      this.service.enregistrer(remis);
      this.resultat.set(this.t('ecran.remise-du-plan.produit', { nom: remis.nom }));
    } catch (echec) {
      this.erreur.set(echec instanceof RemiseImpossible ? echec.message : this.t('ecran.remise-du-plan.non-enregistre'));
    } finally {
      this.enCours.set(false);
    }
  }
}
