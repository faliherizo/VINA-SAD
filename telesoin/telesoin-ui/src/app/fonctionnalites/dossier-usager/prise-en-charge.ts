import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { LIBELLES_PRISE_EN_CHARGE } from './libelles-prise-en-charge';
import { EquipeProposee } from './transfert-de-suivi';

/** La prise en charge en cours de l'usager, telle que le serveur la rend. */
export interface VuePriseEnCharge {
  readonly episode: string;
  readonly equipe: string | null;
  readonly libelleEquipe: string | null;
  readonly libelleEtat: string;
  readonly depuis: string;
}

/**
 * La prise en charge de l'usager par une équipe (ADR-0166) : ce qui fonde la portée d'équipe de son dossier dans un
 * établissement sans télésurveillance. Montrée si elle existe; sinon, proposée à qui gère les suivis.
 */
@Component({
  selector: 'ts-prise-en-charge',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe],
  styles: `
    form {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-3);
    }

    p {
      margin: 0;
    }

    .erreur {
      color: var(--ts-critique);
    }
  `,
  template: `
    <section class="ts-carte ts-carte--d-un-tenant" aria-labelledby="titre-prise-en-charge">
      <h2 id="titre-prise-en-charge">{{ t('ecran.prise-en-charge.titre') }}</h2>
      @if (priseEnCharge(); as courante) {
        <p>
          {{ t('ecran.prise-en-charge.equipe-responsable', {
            equipe: courante.libelleEquipe ?? '—',
            etat: courante.libelleEtat,
            depuis: (courante.depuis | date: 'longDate'),
          }) }}
        </p>
      } @else if (lue()) {
        <p>{{ t('ecran.prise-en-charge.aucune') }}</p>
        @if (peutOuvrir()) {
          <form novalidate (submit)="ouvrir($event)" [attr.aria-describedby]="erreur() ? 'erreur-prise-en-charge' : null">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="equipe-prise-en-charge">{{ t('ecran.prise-en-charge.equipe') }}</label>
              <select id="equipe-prise-en-charge" class="ts-champ__controle" (change)="equipe.set(valeur($event))">
                <option value="">{{ t('ecran.prise-en-charge.choisir-une-equipe') }}</option>
                @for (une of equipes(); track une.identifiant) {
                  <option [value]="une.identifiant" [selected]="une.identifiant === equipe()">{{ une.libelle }}</option>
                }
              </select>
            </div>
            @if (erreur()) {
              <p id="erreur-prise-en-charge" class="erreur" role="alert">{{ t('ecran.prise-en-charge.choisissez-l-equipe') }}</p>
            }
            <div>
              <button type="submit" class="ts-bouton ts-bouton--compact">{{ t('ecran.prise-en-charge.ouvrir') }}</button>
            </div>
          </form>
        }
      }
    </section>
  `,
})
export class PriseEnCharge {
  protected readonly t = libellesDeLEcran(LIBELLES_PRISE_EN_CHARGE);
  readonly usager = input.required<string>();
  /** Émis après l'ouverture, avec le message annoncé. */
  readonly ouverte = output<string>();

  private readonly http = inject(HttpClient);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);

  protected readonly priseEnCharge = signal<VuePriseEnCharge | null>(null);
  protected readonly lue = signal(false);
  protected readonly equipes = signal<readonly EquipeProposee[]>([]);
  protected readonly equipe = signal('');
  protected readonly erreur = signal(false);

  /** Même permission qu'OuvrirUnePriseEnCharge (DYN-09). */
  protected readonly peutOuvrir = computed(() =>
    this.contexte.possedeLaPermission('prise-en-charge.suivis.gerer', 'ROLE_TS_INSCRIPTION', 'ROLE_TS_INTERVENANT'),
  );

  constructor() {
    effect(() => {
      void this.lire(this.usager());
    });
  }

  private async lire(usager: string): Promise<void> {
    try {
      this.priseEnCharge.set(
        await firstValueFrom(this.http.get<VuePriseEnCharge | null>(urlApi(`/api/suivis/${usager}/prise-en-charge`))),
      );
    } catch {
      // L'intercepteur l'a dit; rien n'est montré.
      this.priseEnCharge.set(null);
    }
    this.lue.set(true);
    if (!this.priseEnCharge() && this.peutOuvrir()) {
      await this.chargerLesEquipes();
    }
  }

  private async chargerLesEquipes(): Promise<void> {
    try {
      this.equipes.set(await firstValueFrom(this.http.get<EquipeProposee[]>(urlApi('/api/organisation/equipes'))));
    } catch {
      // L'intercepteur l'a dit; la liste reste vide.
    }
  }

  protected valeur(evenement: Event): string {
    return (evenement.target as HTMLSelectElement).value;
  }

  protected async ouvrir(evenement: Event): Promise<void> {
    evenement.preventDefault();
    const choisie = this.equipes().find((une) => une.identifiant === this.equipe());
    this.erreur.set(!choisie);
    if (!choisie) {
      return;
    }
    try {
      await firstValueFrom(this.http.post(urlApi(`/api/suivis/${this.usager()}/prise-en-charge`),
        { equipe: choisie.identifiant }));
      const message = this.t('ecran.prise-en-charge.ouverte', { equipe: choisie.libelle });
      this.notifications.succes(message);
      this.ouverte.emit(message);
      await this.lire(this.usager());
    } catch {
      // Présenté par l'intercepteur : déjà prise en charge, équipe inactive, ou droit retiré.
    }
  }
}
