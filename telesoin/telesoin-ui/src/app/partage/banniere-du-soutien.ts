import { ChangeDetectionStrategy, Component, effect, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { EcransOuverts } from '../noyau/ecrans-ouverts';
import { AccesDeSoutien, ServiceSoutien, echeanceEnClair } from '../fonctionnalites/soutien/service-soutien';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_BANNIERE_DU_SOUTIEN } from './libelles-banniere-du-soutien';
import { LIBELLES_SERVICE_SOUTIEN } from '../fonctionnalites/soutien/libelles-service-soutien';

/**
 * Bandeau « accès de soutien en cours » (critère 16.7 du Devis : « signalé à l'utilisateur lorsque
 * pertinent », ADR-0037).
 *
 * <p>Montré à qui l'écran des accès de soutien est ouvert — l'administration de l'établissement —, en
 * haut de chaque page, tant qu'un accès est en cours. Lu à la connexion et à chaque changement
 * d'identité; la requête est d'arrière-plan et ne prolonge pas la session. Sans réponse, rien ne
 * s'affiche : un bandeau d'erreur sur chaque page n'aiderait personne.
 */
@Component({
  selector: 'ts-banniere-du-soutien',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  styles: `
    .banniere {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      margin: 0;
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border-bottom: 1px solid var(--ts-bordure-forte);
      background: var(--ts-surface-attenuee);
      color: var(--ts-texte);
      font-size: var(--ts-taille-s);
    }

    .banniere__texte {
      flex: 1 1 18rem;
      min-width: 0;
      margin: 0;
      overflow-wrap: anywhere;
    }

    .banniere a {
      display: inline-flex;
      align-items: center;
      min-height: 44px;
      font-weight: var(--ts-graisse-moyenne);
    }
  `,
  template: `
    @if (enCours().length > 0) {
      <div class="banniere" role="status">
        <p class="banniere__texte">
          <strong>{{ t('ecran.banniere-du-soutien.acces-de-soutien-en-cours') }}</strong> :
          @for (acces of enCours(); track acces.identifiant; let dernier = $last) {
            {{ t('ecran.banniere-du-soutien.jusqu', { demandeur: acces.demandeur, echeance: echeance(acces), dernier: dernier ? '.' : ';' }) }}
          }
        </p>
        <a routerLink="/soutien">{{ t('ecran.banniere-du-soutien.voir-les-acces-de-soutien') }}</a>
      </div>
    }
  `,
})
export class BanniereDuSoutien {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_BANNIERE_DU_SOUTIEN, ...LIBELLES_SERVICE_SOUTIEN });
  private readonly service = inject(ServiceSoutien);
  private readonly ecrans = inject(EcransOuverts);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly enCours = signal<readonly AccesDeSoutien[]>([]);

  private readonly suivi = effect(() => {
    const utilisateur = this.contexte.utilisateur();
    this.enCours.set([]);
    if (utilisateur) {
      void this.charger();
    }
  });

  protected echeance(acces: AccesDeSoutien): string {
    return echeanceEnClair(acces, this.t);
  }

  private async charger(): Promise<void> {
    await this.ecrans.charger();
    if (this.ecrans.ouvertParLeServeur('/soutien') !== true) {
      return;
    }
    try {
      this.enCours.set(await this.service.enCours());
    } catch {
      this.enCours.set([]);
    }
  }
}
