import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';

import { ServiceSecondFacteur } from './service-second-facteur';

/**
 * Second facteur d'authentification, réglé par chacun pour lui-même.
 *
 * <p>Le secret est présenté <strong>à recopier</strong>, non sous forme de code graphique. Ce n'est
 * pas un renoncement : un code graphique que nous ne saurions pas relire serait invérifiable, et
 * un code faux qui s'affiche joliment coûte plus qu'un secret qu'on tape. Toutes les applications
 * d'authentification acceptent la saisie manuelle ; le secret est donc groupé par quatre, comme on
 * lit un numéro.
 *
 * <p>L'ordre des étapes n'est pas décoratif : le facteur n'est <em>exigé</em> qu'après avoir été
 * confirmé. Une personne qui s'arrête en chemin — application refermée, secret mal recopié — se
 * reconnecte comme avant. C'est ce qui évite d'enfermer quelqu'un hors de son propre compte.
 */
@Component({
  selector: 'ts-second-facteur',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="ts-carte bloc" aria-labelledby="titre-second-facteur">
      <div class="ts-carte__entete">
        <h2 id="titre-second-facteur">Second facteur d'authentification</h2>
      </div>

      <div class="ts-carte__corps">
        @if (service.etat(); as etat) {
          @if (!etat.actif && !service.amorce()) {
            <p class="explication">
              Un code à six chiffres, changeant toutes les trente secondes, s'ajoute à votre mot de
              passe. Il se lit dans une application d'authentification, sur votre téléphone, et
              <strong>ne demande aucun réseau</strong> — il fonctionne là où le cellulaire ne passe
              pas.
            </p>
            <button
              type="button"
              class="ts-bouton ts-bouton--principal"
              [disabled]="service.enCours()"
              (click)="service.amorcer()"
            >
              Activer le second facteur
            </button>
          }

          @if (service.amorce(); as amorce) {
            <p class="explication">
              Dans votre application d'authentification, ajoutez un compte et recopiez cette clé.
              Elle ne sera plus affichée ensuite.
            </p>
            <p class="secret ts-chiffres" aria-label="Clé à recopier">{{ groupe(amorce.secret) }}</p>

            <form class="rangee" (submit)="confirmer($event)">
              <label class="ts-champ">
                <span class="ts-champ__intitule" for="code-confirmation">
                  Code affiché par l'application
                </span>
                <input
                  id="code-confirmation"
                  class="ts-champ__controle"
                  inputmode="numeric"
                  autocomplete="one-time-code"
                  [value]="code()"
                  (input)="changerLeCode($event)"
                />
              </label>
              <button
                type="submit"
                class="ts-bouton ts-bouton--principal"
                [disabled]="service.enCours() || code().trim().length === 0"
              >
                Confirmer
              </button>
            </form>
            <p class="explication">
              Tant que vous n'avez pas confirmé, rien ne change : vous vous connectez comme avant.
            </p>
          }

          @if (etat.actif) {
            <p class="ts-avis ts-avis--information" role="status">
              Le second facteur est actif sur votre compte.
              {{ etat.codesDeSecoursRestants }} code(s) de secours restant(s).
            </p>
            <div class="rangee">
              <button
                type="button"
                class="ts-bouton"
                [disabled]="service.enCours()"
                (click)="service.renouvelerLesCodesDeSecours()"
              >
                Renouveler mes codes de secours
              </button>
              <button
                type="button"
                class="ts-bouton ts-bouton--danger"
                [disabled]="service.enCours()"
                (click)="service.retirer()"
              >
                Retirer le second facteur
              </button>
            </div>
          }
        }

        @if (service.codesDeSecours(); as codes) {
          <!--
            Montrés une seule fois, et l'écran le dit avant qu'on referme. Les redemander n'est pas
            possible — seulement les renouveler, ce qui annule les précédents.
          -->
          <div class="ts-avis ts-avis--avertissement" role="status">
            <p>
              <strong>Notez ces codes maintenant.</strong> Ils ne seront plus affichés. Chacun ne
              sert qu'une fois, le jour où vous n'aurez pas votre téléphone.
            </p>
            <ul class="codes">
              @for (code of codes; track code) {
                <li class="ts-chiffres">{{ code }}</li>
              }
            </ul>
            <button type="button" class="ts-bouton" (click)="service.oublierLesCodes()">
              Je les ai notés
            </button>
          </div>
        }

        @if (service.echec(); as echec) {
          <p class="ts-avis ts-avis--avertissement" role="alert">{{ echec }}</p>
        }
      </div>
    </section>
  `,
  styles: `
    .explication {
      margin: 0 0 var(--ts-espace-3);
      color: var(--ts-texte-attenue);
      max-width: 66ch;
    }

    .secret {
      margin: 0 0 var(--ts-espace-4);
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      font-size: var(--ts-taille-l);
      /* La clé fait trente-deux caractères : sans coupure, elle déborde sur un téléphone. */
      overflow-wrap: anywhere;
    }

    .rangee {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
      margin-bottom: var(--ts-espace-3);
    }

    .rangee .ts-champ {
      flex: 1 1 14rem;
      min-width: 0;
    }

    .codes {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(9rem, 100%), 1fr));
      gap: var(--ts-espace-2);
      margin: var(--ts-espace-3) 0;
      padding: 0;
      list-style: none;
    }
  `,
})
export class SecondFacteur implements OnInit {
  protected readonly service = inject(ServiceSecondFacteur);

  private readonly codeSaisi = signal('');
  protected readonly code = this.codeSaisi.asReadonly();

  ngOnInit(): void {
    void this.service.charger();
  }

  protected changerLeCode(evenement: Event): void {
    this.codeSaisi.set((evenement.target as HTMLInputElement).value);
  }

  protected async confirmer(evenement: Event): Promise<void> {
    evenement.preventDefault();
    await this.service.confirmer(this.codeSaisi());
    this.codeSaisi.set('');
  }

  /** Groupé par quatre : une clé de trente-deux caractères ne se recopie pas d'un trait. */
  protected groupe(secret: string): string {
    return (secret.match(/.{1,4}/g) ?? []).join(' ');
  }
}
