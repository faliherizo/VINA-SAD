import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { LIBELLES_MES_CONSENTEMENTS } from './libelles-mes-consentements';
import { DateRegionale } from '../../noyau/formats-regionaux';

/** Une finalité et la position de l'usager, telles que le serveur les rend (Devis 16.18, US-472). */
export interface FinaliteDeLUsager {
  readonly identifiant: string;
  readonly libelle: string;
  readonly active: boolean;
  readonly etat: 'NON_DECLARE' | 'ACCORDE' | 'REFUSE' | 'REVOQUE';
  readonly historique: readonly { readonly survenueA: string }[];
}

type Nature = 'ACCORD' | 'REFUS' | 'REVOCATION';

const ETATS = {
  ACCORDE: 'ecran.mes-consentements.etat-accorde',
  REFUSE: 'ecran.mes-consentements.etat-refuse',
  REVOQUE: 'ecran.mes-consentements.etat-revoque',
  NON_DECLARE: 'ecran.mes-consentements.etat-non-declare',
} as const;

/**
 * « Mes consentements » — l'usager se prononce lui-même, depuis son espace, sur chaque usage de ses renseignements
 * (Devis 16.18, US-472). Réservé à l'usager : pour toute autre personne (proche, milieu de vie), le bloc ne s'affiche pas
 * et rien n'est demandé au serveur, qui refuserait.
 *
 * <p>Chaque choix est une déclaration de plus, datée — jamais une case qu'on décoche : retirer un accord n'efface pas
 * l'accord. Le moyen et le texte de référence sont fixés par le serveur.
 */
@Component({
  selector: 'ts-mes-consentements',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  template: `
    @if (etat() === 'charge') {
      <section class="ts-carte bloc" aria-labelledby="titre-mes-consentements">
        <h2 id="titre-mes-consentements">{{ t('ecran.mes-consentements.titre') }}</h2>
        <p class="texte">{{ t('ecran.mes-consentements.explication') }}</p>
        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
        @if (finalites().length === 0) {
          <p class="texte">{{ t('ecran.mes-consentements.aucune-finalite') }}</p>
        }
        <ul class="liste">
          @for (finalite of finalites(); track finalite.identifiant) {
            <li class="ligne">
              <strong>{{ finalite.libelle }}</strong>
              <p class="ligne__detail">
                {{ t(etats[finalite.etat]) }}
                @if (finalite.historique.length > 0) {
                  {{ t('ecran.mes-consentements.depuis', { date: (finalite.historique[0].survenueA | date: 'd MMMM y') }) }}
                }
              </p>
              @if (finalite.active) {
                <div class="actions">
                  @if (finalite.etat !== 'ACCORDE') {
                    <button type="button" class="gros-bouton" [disabled]="enEnvoi()"
                            [attr.aria-label]="t('ecran.mes-consentements.choix-pour', { action: t('ecran.mes-consentements.j-accepte'), finalite: finalite.libelle })"
                            (click)="declarer(finalite, 'ACCORD')">{{ t('ecran.mes-consentements.j-accepte') }}</button>
                  }
                  @if (finalite.etat === 'ACCORDE') {
                    <button type="button" class="gros-bouton gros-bouton--efface" [disabled]="enEnvoi()"
                            [attr.aria-label]="t('ecran.mes-consentements.choix-pour', { action: t('ecran.mes-consentements.je-retire-mon-accord'), finalite: finalite.libelle })"
                            (click)="declarer(finalite, 'REVOCATION')">{{ t('ecran.mes-consentements.je-retire-mon-accord') }}</button>
                  } @else if (finalite.etat === 'NON_DECLARE') {
                    <button type="button" class="gros-bouton gros-bouton--efface" [disabled]="enEnvoi()"
                            [attr.aria-label]="t('ecran.mes-consentements.choix-pour', { action: t('ecran.mes-consentements.je-refuse'), finalite: finalite.libelle })"
                            (click)="declarer(finalite, 'REFUS')">{{ t('ecran.mes-consentements.je-refuse') }}</button>
                  }
                </div>
              }
            </li>
          }
        </ul>
      </section>
    } @else if (etat() === 'indisponible') {
      <section class="ts-carte bloc" aria-labelledby="titre-mes-consentements">
        <h2 id="titre-mes-consentements">{{ t('ecran.mes-consentements.titre') }}</h2>
        <p class="texte" role="status">{{ t('ecran.mes-consentements.indisponible') }}</p>
      </section>
    }
  `,
  styles: `
    .bloc {
      padding: var(--ts-espace-5);
      margin-bottom: var(--ts-espace-4);
    }

    .texte {
      font-size: var(--ts-taille-l);
      line-height: 1.5;
    }

    .liste {
      list-style: none;
      margin: var(--ts-espace-4) 0 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .ligne {
      padding: var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .ligne strong {
      display: block;
      font-size: var(--ts-taille-l);
    }

    .ligne__detail {
      margin: var(--ts-espace-1) 0 0;
      font-size: var(--ts-taille-m);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
      margin-top: var(--ts-espace-3);
    }

    /* Cible d'au moins 44 px : interface destinée au grand public et à une population âgée. */
    .gros-bouton {
      min-height: 48px;
      padding: 0 var(--ts-espace-5);
      font-size: var(--ts-taille-l);
      font-weight: var(--ts-graisse-forte);
      color: var(--ts-texte-inverse);
      background: var(--ts-accent);
      border: 2px solid var(--ts-accent);
      border-radius: var(--ts-rayon-m);
      cursor: pointer;
    }

    .gros-bouton--efface {
      color: var(--ts-accent-fort);
      background: var(--ts-surface);
    }

    .gros-bouton:disabled {
      opacity: 0.6;
      cursor: not-allowed;
    }
  `,
})
export class MesConsentements {
  protected readonly t = libellesDeLEcran(LIBELLES_MES_CONSENTEMENTS);
  protected readonly etats = ETATS;
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);
  private readonly contexte = inject(ContexteUtilisateur);

  readonly identifiant = input.required<string>();

  protected readonly etat = signal<'en-cours' | 'charge' | 'masque' | 'indisponible'>('en-cours');
  protected readonly finalites = signal<readonly FinaliteDeLUsager[]>([]);
  protected readonly enEnvoi = signal(false);
  protected readonly annonce = signal('');

  constructor() {
    effect(() => void this.charger(this.identifiant()));
  }

  private chemin(identifiant: string): string {
    return urlApi(`/api/registre-usagers/${identifiant}/mes-consentements`);
  }

  /*
   * Un proche ou un milieu de vie ne se prononce pas pour l'usager : on ne demande pas au serveur ce qu'il refusera,
   * le bloc n'est simplement pas le sien.
   */
  private estLUsagerLuiMeme(identifiant: string): boolean {
    return this.contexte.possedeUnDes('ROLE_TS_USAGER') && this.contexte.utilisateur()?.identifiant === identifiant;
  }

  private async charger(identifiant: string): Promise<void> {
    if (!this.estLUsagerLuiMeme(identifiant)) {
      this.etat.set('masque');
      return;
    }
    try {
      const finalites = await firstValueFrom(this.http.get<FinaliteDeLUsager[]>(this.chemin(identifiant)));
      this.finalites.set(finalites.filter((finalite) => finalite.active || finalite.historique.length > 0));
      this.etat.set('charge');
    } catch (erreur) {
      // Un refus du serveur (compte changé depuis) masque le bloc comme pour une autre personne.
      const refuse = erreur instanceof HttpErrorResponse && (erreur.status === 403 || erreur.status === 404);
      this.etat.set(refuse ? 'masque' : 'indisponible');
    }
  }

  protected async declarer(finalite: FinaliteDeLUsager, nature: Nature): Promise<void> {
    this.enEnvoi.set(true);
    try {
      await firstValueFrom(this.http.post(this.chemin(this.identifiant()), { finalite: finalite.identifiant, nature }));
      const inscrit = this.t('ecran.mes-consentements.choix-inscrit');
      this.notifications.succes(inscrit);
      this.annonce.set(inscrit);
      await this.charger(this.identifiant());
    } catch {
      // L'intercepteur d'erreurs a déjà présenté le refus du serveur.
    } finally {
      this.enEnvoi.set(false);
    }
  }
}
