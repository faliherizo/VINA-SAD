import { ChangeDetectionStrategy, Component, effect, inject, signal } from '@angular/core';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { DateRegionale } from '../noyau/formats-regionaux';
import { LibellesDeLInterface, libellesDeLEcran } from '../noyau/libelles';
import { FRANCAIS } from '../noyau/langues';
import { ServiceTravauxPlanifies, TravauxAnnonces } from '../fonctionnalites/exploitation/service-travaux-planifies';
import { LIBELLES_BANNIERE_DES_TRAVAUX } from './libelles-banniere-des-travaux';

/**
 * Bandeau des travaux planifiés (Devis 14.8, 17.1; US-586) : les fenêtres de maintenance annoncées qui touchent
 * l'établissement de la personne connectée, en haut de chaque page, de leur annonce à leur fin.
 *
 * <p>Lu à la connexion et à chaque changement d'identité, en arrière-plan : la lecture ne prolonge pas la session.
 * Sans réponse, ou sans travaux annoncés, rien ne s'affiche. Le motif anglais, quand l'exploitation l'a rédigé, sert
 * l'interface anglaise (critère 1.2); sinon le motif français, seul texte de foi.
 */
@Component({
  selector: 'ts-banniere-des-travaux',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  styles: `
    .banniere {
      margin: 0;
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border-bottom: 1px solid var(--ts-bordure-forte);
      background: var(--ts-surface-attenuee);
      color: var(--ts-texte);
      font-size: var(--ts-taille-s);
    }

    .banniere__liste {
      list-style: none;
      margin: 0;
      padding: 0;
      display: grid;
      gap: var(--ts-espace-1);
    }

    .banniere__liste li {
      min-width: 0;
      overflow-wrap: anywhere;
    }
  `,
  template: `
    @if (annonces().length > 0) {
      <div class="banniere" role="status">
        <ul class="banniere__liste">
          @for (travaux of annonces(); track travaux.identifiant) {
            <li>
              <strong>{{ t(travaux.enCours ? 'ecran.banniere-des-travaux.maintenance-en-cours' : 'ecran.banniere-des-travaux.travaux-planifies') }}</strong>
              {{ t('ecran.banniere-des-travaux.du-au', { debut: (travaux.debut | date: 'medium'), fin: (travaux.fin | date: 'medium') }) }}
              <span [attr.lang]="langueDuMotif(travaux)">{{ motif(travaux) }}</span>
            </li>
          }
        </ul>
      </div>
    }
  `,
})
export class BanniereDesTravaux {
  protected readonly t = libellesDeLEcran(LIBELLES_BANNIERE_DES_TRAVAUX);
  private readonly service = inject(ServiceTravauxPlanifies);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly libelles = inject(LibellesDeLInterface);

  protected readonly annonces = signal<readonly TravauxAnnonces[]>([]);

  private readonly suivi = effect(() => {
    const utilisateur = this.contexte.utilisateur();
    this.annonces.set([]);
    if (utilisateur) {
      void this.charger();
    }
  });

  protected motif(travaux: TravauxAnnonces): string {
    return this.enAnglais(travaux) ? travaux.motifEnAnglais! : travaux.motif;
  }

  /** La langue du motif, quand elle diffère de celle de la page : le motif français lu dans l'interface anglaise. */
  protected langueDuMotif(travaux: TravauxAnnonces): string | null {
    return this.libelles.langueServie() !== FRANCAIS && !this.enAnglais(travaux) ? FRANCAIS : null;
  }

  private enAnglais(travaux: TravauxAnnonces): boolean {
    return this.libelles.langueServie() !== FRANCAIS && Boolean(travaux.motifEnAnglais);
  }

  private async charger(): Promise<void> {
    try {
      this.annonces.set(await this.service.annonces());
    } catch {
      this.annonces.set([]);
    }
  }
}
