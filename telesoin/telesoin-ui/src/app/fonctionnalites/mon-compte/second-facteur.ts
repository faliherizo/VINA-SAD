import { ChangeDetectionStrategy, Component, OnInit, effect, inject, input, signal } from '@angular/core';

import { codeQrDe } from './code-qr';
import { ServiceSecondFacteur } from './service-second-facteur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SECOND_FACTEUR } from './libelles-second-facteur';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';

/**
 * Second facteur d'authentification, réglé par chacun pour lui-même.
 *
 * <p>Le secret est présenté en <strong>code QR</strong>, et en texte groupé par quatre pour la saisie
 * à la main (ADR-0168). Le code QR n'était d'abord pas offert, faute de pouvoir le relire : un essai
 * le décode désormais et exige qu'il redonne exactement l'adresse d'enrôlement. Recopier trente-deux
 * caractères échouait trop souvent — un « O » pris pour un zéro, un « I » pour un un.
 *
 * <p>L'ordre des étapes n'est pas décoratif : le facteur n'est <em>exigé</em> qu'après avoir été
 * confirmé. Une personne qui s'arrête en chemin — application refermée, secret mal recopié — se
 * reconnecte comme avant. C'est ce qui évite d'enfermer quelqu'un hors de son propre compte.
 */
@Component({
  selector: 'ts-second-facteur',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus],
  template: `
    <section class="ts-carte bloc" aria-labelledby="titre-second-facteur">
      <div class="ts-carte__entete">
        <h2 id="titre-second-facteur">{{ t('ecran.second-facteur.second-facteur-d-authentification') }}</h2>
      </div>

      <div class="ts-carte__corps">
        @if (service.etat(); as etat) {
          @if (!etat.actif && !service.amorce()) {
            <p class="explication">
              {{ t('ecran.second-facteur.un-code-a-six-chiffres-changeant-toutes') }}
              <strong>{{ t('ecran.second-facteur.ne-demande-aucun-reseau') }}</strong> {{ t('ecran.second-facteur.il-fonctionne-la-ou-le-cellulaire-ne-passe-pas') }}
            </p>
            <button
              type="button"
              class="ts-bouton ts-bouton--principal"
              [disabled]="service.enCours()"
              (click)="service.amorcer()"
            >
              {{ t('ecran.second-facteur.activer-le-second-facteur') }}
            </button>
          }

          @if (service.amorce(); as amorce) {
            <p class="explication">
              {{ t('ecran.second-facteur.scannez-le-code-qr') }}
            </p>
            @if (codeQr(); as image) {
              <img class="code-qr" [src]="image" width="220" height="220" [alt]="t('ecran.second-facteur.code-qr-alternative')" />
            }
            <p class="explication">
              {{ t('ecran.second-facteur.dans-votre-application-d-authentification') }}
              {{ t('ecran.second-facteur.lettres-o-et-i') }}
            </p>
            <p class="secret ts-chiffres" [attr.aria-label]="t('ecran.second-facteur.cle-a-recopier')">{{ groupe(amorce.secret) }}</p>

            <form class="rangee" (submit)="confirmer($event)">
              <label class="ts-champ">
                <span class="ts-champ__intitule" for="code-confirmation">
                  {{ t('ecran.second-facteur.code-affiche-par-l-application') }}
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
                {{ t('ecran.second-facteur.confirmer') }}
              </button>
            </form>
            <p class="explication">
              {{ t('ecran.second-facteur.tant-que-vous-n-avez-pas-confirme-rien') }}
            </p>
          }

          @if (etat.actif) {
            <p class="ts-avis ts-avis--information" role="status">
              {{ t('ecran.second-facteur.le-second-facteur-est-actif-sur-votre-compte', { codesDeSecoursRestants: etat.codesDeSecoursRestants }) }}
            </p>
            <div class="rangee">
              <button
                type="button"
                class="ts-bouton"
                [disabled]="service.enCours()"
                (click)="service.renouvelerLesCodesDeSecours()"
              >
                {{ t('ecran.second-facteur.renouveler-mes-codes-de-secours') }}
              </button>
              @if (!impose()) {
                <button
                  type="button"
                  class="ts-bouton ts-bouton--danger"
                  [disabled]="service.enCours()"
                  (click)="service.retirer()"
                >
                  {{ t('ecran.second-facteur.retirer-le-second-facteur') }}
                </button>
              }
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
              <strong>{{ t('ecran.second-facteur.notez-ces-codes-maintenant') }}</strong> {{ t('ecran.second-facteur.ils-ne-seront-plus-affiches-chacun-ne-sert-qu') }}
            </p>
            <ul class="codes">
              @for (code of codes; track code) {
                <li class="ts-chiffres">{{ code }}</li>
              }
            </ul>
            <button type="button" class="ts-bouton" (click)="service.oublierLesCodes()">
              {{ t('ecran.second-facteur.je-les-ai-notes') }}
            </button>
          </div>
        }

        @if (service.echec(); as echec) {
          <p class="ts-avis ts-avis--avertissement" role="alert" [tsRefusDuServeur]="echec">{{ echec }}</p>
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

    .code-qr {
      display: block;
      width: 220px;
      max-width: 100%;
      height: auto;
      margin: 0 0 var(--ts-espace-4);
      /* Fond blanc et marge : un lecteur de code QR exige le contraste, en thème sombre aussi. */
      background: #ffffff;
      padding: var(--ts-espace-2);
      border-radius: var(--ts-rayon-m);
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
  protected readonly t = libellesDeLEcran(LIBELLES_SECOND_FACTEUR);
  protected readonly service = inject(ServiceSecondFacteur);

  /**
   * Vrai si le second facteur est imposé au compte (devis 18.5; partenaire externe, addenda no 3 Q16, ADR-0234) : le
   * serveur refuse alors de le retirer, et l'écran ne propose pas un geste voué au refus.
   */
  readonly impose = input(false);

  private readonly codeSaisi = signal('');
  protected readonly code = this.codeSaisi.asReadonly();

  /**
   * L'adresse d'enrôlement en code QR, produite dans le navigateur : la clé ne quitte pas la page pour un service
   * de dessin. Recopier trente-deux caractères échouait trop souvent — un « O » lu comme un zéro, un « I » comme
   * un un —, et l'application rendait alors des codes que le serveur ne pouvait que refuser.
   */
  protected readonly codeQr = signal<string | null>(null);

  constructor() {
    effect(() => {
      const amorce = this.service.amorce();
      this.codeQr.set(null);
      if (amorce) {
        void codeQrDe(amorce.adresseOtpauth).then((image) => {
          if (this.service.amorce() === amorce) {
            this.codeQr.set(image);
          }
        });
      }
    });
  }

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
