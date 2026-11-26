import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { LIBELLES_GESTION_DU_SUIVI } from './libelles-gestion-du-suivi';

/** Une équipe de l'établissement, telle que l'organisation la liste. */
export interface EquipeProposee {
  readonly identifiant: string;
  readonly libelle: string;
}

/**
 * Transférer l'épisode de suivi d'un usager à une autre équipe, nommée directement (FONC-P10, ADR-0119) : le geste du
 * pilotage clinique quand le suivi change d'équipe sans qu'un intervenant le porte. Le motif est exigé, et dit en clair
 * s'il manque; le serveur refuse l'équipe déjà responsable ou dissoute, et l'intercepteur le dit.
 */
@Component({
  selector: 'ts-transfert-de-suivi',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    form {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-4);
    }

    .erreur {
      margin: 0;
      color: var(--ts-critique);
    }
  `,
  template: `
    @if (peutTransferer()) {
      <form novalidate (submit)="transferer($event)" [attr.aria-describedby]="erreur() ? 'erreur-transfert' : null">
        <h3>{{ t('ecran.gestion-du-suivi.transferer-a-une-autre-equipe') }}</h3>
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="equipe-transfert">{{ t('ecran.gestion-du-suivi.equipe-qui-recoit') }}</label>
          <select id="equipe-transfert" class="ts-champ__controle" (change)="equipe.set(valeur($event))">
            <option value="">{{ t('ecran.gestion-du-suivi.choisir-une-equipe') }}</option>
            @for (une of equipes(); track une.identifiant) {
              <option [value]="une.identifiant" [selected]="une.identifiant === equipe()">{{ une.libelle }}</option>
            }
          </select>
        </div>
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="motif-transfert">{{ t('ecran.gestion-du-suivi.motif-du-transfert') }}</label>
          <textarea id="motif-transfert" class="ts-champ__controle" rows="2" maxlength="900" required
                    [value]="motif()" (input)="motif.set(valeur($event))"></textarea>
        </div>
        @if (erreur()) {
          <p id="erreur-transfert" class="erreur" role="alert">{{ t('ecran.gestion-du-suivi.choisissez-l-equipe-et-le-motif') }}</p>
        }
        <div>
          <button type="submit" class="ts-bouton ts-bouton--compact">{{ t('ecran.gestion-du-suivi.transferer') }}</button>
        </div>
      </form>
    }
  `,
})
export class TransfertDeSuivi {
  protected readonly t = libellesDeLEcran(LIBELLES_GESTION_DU_SUIVI);
  readonly usager = input.required<string>();
  /** Émis après le transfert, avec le message annoncé. */
  readonly transfere = output<string>();

  private readonly http = inject(HttpClient);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);

  protected readonly equipes = signal<readonly EquipeProposee[]>([]);
  protected readonly equipe = signal('');
  protected readonly motif = signal('');
  protected readonly erreur = signal(false);

  /** Même permission que ConfierLesSuivis (DYN-09). */
  protected readonly peutTransferer = computed(() =>
    this.contexte.possedeLaPermission('telesurveillance.suivis.reattribuer', 'ROLE_TS_PILOTAGE'),
  );

  constructor() {
    effect(() => {
      if (this.peutTransferer()) {
        void this.chargerLesEquipes();
      }
    });
  }

  private async chargerLesEquipes(): Promise<void> {
    try {
      this.equipes.set(await firstValueFrom(this.http.get<EquipeProposee[]>(urlApi('/api/organisation/equipes'))));
    } catch {
      // L'intercepteur l'a dit; la liste reste vide.
    }
  }

  protected valeur(evenement: Event): string {
    return (evenement.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected async transferer(evenement: Event): Promise<void> {
    evenement.preventDefault();
    const choisie = this.equipes().find((une) => une.identifiant === this.equipe());
    const motif = this.motif().trim();
    this.erreur.set(!choisie || !motif);
    if (!choisie || !motif) {
      return;
    }
    try {
      await firstValueFrom(this.http.post(urlApi(`/api/suivis/${this.usager()}/equipe`),
        { equipe: choisie.identifiant, motif }));
      const message = this.t('ecran.gestion-du-suivi.suivi-transfere', { equipe: choisie.libelle });
      this.notifications.succes(message);
      this.equipe.set('');
      this.motif.set('');
      this.transfere.emit(message);
    } catch {
      // Présenté par l'intercepteur : équipe déjà responsable, dissoute, ou droit retiré.
    }
  }
}
