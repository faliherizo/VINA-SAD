import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { CLE_RETOUR_APRES_REAUTHENTIFICATION, Reauthentification } from '../noyau/reauthentification';
import { Session } from '../noyau/session';
import { SortieVersLeFournisseur } from '../noyau/sortie-vers-le-fournisseur';
import { Dialogue } from './dialogue';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_DIALOGUE_REAUTHENTIFICATION } from './libelles-dialogue-reauthentification';
import { AnnonceDuRefus } from '../noyau/annonce-du-refus';

/**
 * Confirmation d'identité avant une action sensible (devis 18.9; ADR-0025).
 *
 * <p>Deux voies, selon la façon dont la session a été ouverte. Par mot de passe : le mot de passe,
 * et le code du second facteur s'il est actif. Par le fournisseur de l'établissement : un détour
 * par ce fournisseur, qui exige une authentification fraîche — demander ici un mot de passe local à
 * qui n'est pas censé en gérer un contredirait le devis 18.1. Ce détour quitte l'application;
 * l'action est à refaire au retour, et l'écran le dit.
 */
@Component({
  selector: 'ts-dialogue-reauthentification',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, Dialogue, FormsModule],
  template: `
    <ts-dialogue [titre]="t('ecran.dialogue-reauthentification.confirmez-votre-identite')" [ouvert]="reauthentification.ouverte()" (ferme)="abandonner()">
      <!--
        Contenu rendu seulement à l'ouverture : la boîte est montée sur tous les écrans, et ses
        champs « Mot de passe » et « Code », même masqués, doubleraient ceux de l'écran de connexion
        ou d'un formulaire pour qui cherche un champ par son libellé.
      -->
      @if (reauthentification.ouverte()) {
      <p class="explication">
        {{ t('ecran.dialogue-reauthentification.cette-action-est-protegee-elle-exige') }}
      </p>
      @if (etablissementFederation(); as etablissement) {
        <p class="explication">
          {{ t('ecran.dialogue-reauthentification.vous-serez-conduit-chez-le-service-d-identites') }}
        </p>
        <button type="button" class="ts-bouton ts-bouton--principal action" (click)="parLeFournisseur(etablissement)">
          {{ t('ecran.dialogue-reauthentification.confirmer-aupres-du-service-d-identites') }}
        </button>
      } @else {
        <form class="formulaire" (ngSubmit)="confirmer()">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="reauthentification-mot-de-passe">{{ t('ecran.dialogue-reauthentification.mot-de-passe') }}</label>
            <input id="reauthentification-mot-de-passe" name="motDePasse" type="password" class="ts-champ__controle"
                   autocomplete="current-password" required [(ngModel)]="motDePasse" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="reauthentification-code">
              {{ t('ecran.dialogue-reauthentification.code-du-second-facteur-s-il-est-active') }}
            </label>
            <input id="reauthentification-code" name="code" class="ts-champ__controle" inputmode="numeric"
                   autocomplete="one-time-code" [(ngModel)]="code" />
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal action"
                  [disabled]="enCours() || motDePasse.length === 0">
            {{ t(enCours() ? 'ecran.dialogue-reauthentification.verification' : 'ecran.dialogue-reauthentification.confirmer') }}
          </button>
        </form>
      }
      @if (echec()) {
        <p class="echec" role="alert" [tsRefusDuServeur]="echec()">{{ echec() }}</p>
      }
      }
    </ts-dialogue>
  `,
  styles: `
    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .explication {
      margin: 0 0 var(--ts-espace-3);
      max-width: 60ch;
    }

    .action {
      min-height: 44px;
    }

    .echec {
      margin: var(--ts-espace-3) 0 0;
      padding: var(--ts-espace-3);
      color: var(--ts-critique);
      background: var(--ts-critique-fond);
      border-radius: var(--ts-rayon-m);
    }
  `,
})
export class DialogueReauthentification {
  protected readonly t = libellesDeLEcran(LIBELLES_DIALOGUE_REAUTHENTIFICATION);
  protected readonly reauthentification = inject(Reauthentification);
  private readonly session = inject(Session);
  private readonly sortie = inject(SortieVersLeFournisseur);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly routeur = inject(Router);

  protected motDePasse = '';
  protected code = '';
  protected readonly enCours = signal(false);
  protected readonly echec = signal<string | null>(null);
  protected readonly etablissementFederation = computed(
    () => this.contexte.utilisateur()?.etablissementFederation ?? null,
  );

  protected async confirmer(): Promise<void> {
    this.enCours.set(true);
    this.echec.set(null);
    try {
      await this.session.reauthentifier(this.motDePasse, this.code);
      this.effacer();
      this.reauthentification.conclure(true);
    } catch {
      this.echec.set(this.t('ecran.dialogue-reauthentification.mot-de-passe-ou-code-incorrect-verifiez'));
    } finally {
      this.enCours.set(false);
    }
  }

  protected async parLeFournisseur(etablissement: string): Promise<void> {
    try {
      sessionStorage.setItem(CLE_RETOUR_APRES_REAUTHENTIFICATION, this.routeur.url);
      this.sortie.vers(await this.session.adresseDeFederation(etablissement, true));
    } catch {
      this.echec.set(this.t('ecran.dialogue-reauthentification.le-service-d-identites-de-votre-etablissement'));
    }
  }

  protected abandonner(): void {
    this.effacer();
    if (this.reauthentification.ouverte()) {
      this.reauthentification.conclure(false);
    }
  }

  private effacer(): void {
    this.motDePasse = '';
    this.code = '';
    this.echec.set(null);
  }
}
