import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { entreeDuPlan } from '../noyau/ecrans-ouverts';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_DE_LA_COQUILLE } from '../noyau/libelles-de-la-coquille';
import { NavigationOfferte } from '../noyau/navigation-offerte';
import { Session } from '../noyau/session';
import { ThemeDeLInterface } from '../noyau/theme-de-l-interface';
import { EtatDeLaCoquille } from './etat-de-la-coquille';

/**
 * Panneau du compte (US-568) : qui est connecté, le profil, le thème, le mode d'emploi de l'écran, ce qu'il y a
 * de nouveau, et la déconnexion.
 *
 * <p>Il s'ouvre sous la barre, dans le flux de l'en-tête — un panneau flottant recouvrirait le haut de la page.
 * Ce n'est pas un `menu` au sens de l'ARIA : il contient des liens et des boutons ordinaires, parcourus à la
 * tabulation comme partout ailleurs.
 */
@Component({
  selector: 'ts-panneau-du-compte',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    <section class="compte" [attr.aria-label]="t('coquille.compte.panneau')">
      @if (contexte.utilisateur(); as utilisateur) {
        <p class="compte__identite">
          <strong>{{ utilisateur.nomAffichage }}</strong>
          <span class="compte__etablissement">{{ utilisateur.nomEtablissement }}</span>
        </p>
      }
      <ul class="compte__gestes">
        <li><a class="ts-bouton ts-bouton--discret" routerLink="/mon-compte">{{ t('coquille.compte.profil') }}</a></li>
        <li>
          <!-- Aide contextuelle (FONC-S10) : le nom accessible commence par le libellé visible (WCAG 2.5.3). -->
          <a
            class="ts-bouton ts-bouton--discret"
            routerLink="/aide"
            [queryParams]="parametresDeLAide()"
            [attr.aria-label]="libelleDeLAide()"
          >{{ t('coquille.aide') }}</a>
        </li>
        @for (destination of navigation.aPropos()?.destinations ?? []; track destination.chemin) {
          <li><a class="ts-bouton ts-bouton--discret" [routerLink]="destination.chemin">{{ destination.libelle }}</a></li>
        }
        <li>
          <button
            type="button"
            class="ts-bouton ts-bouton--discret"
            [attr.aria-label]="t('coquille.theme.changer', { theme: libelleTheme() })"
            (click)="theme.changer()"
          >
            {{ libelleTheme() }}
          </button>
        </li>
        <li>
          <button type="button" class="ts-bouton" (click)="seDeconnecter()">{{ t('coquille.compte.deconnexion') }}</button>
        </li>
      </ul>
    </section>
  `,
  styles: `
    .compte {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: flex-end;
      gap: var(--ts-espace-3) var(--ts-espace-5);
      padding: var(--ts-espace-3) 0 0;
      border-top: 1px solid var(--ts-bordure);
    }

    .compte__identite {
      display: flex;
      flex-direction: column;
      margin: 0 auto 0 0;
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .compte__etablissement {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .compte__gestes {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .compte__gestes a {
      text-decoration: none;
    }
  `,
})
export class PanneauDuCompte {
  protected readonly t = libellesDeLEcran(LIBELLES_DE_LA_COQUILLE);
  protected readonly contexte = inject(ContexteUtilisateur);
  protected readonly navigation = inject(NavigationOfferte);
  protected readonly theme = inject(ThemeDeLInterface);
  private readonly etat = inject(EtatDeLaCoquille);
  private readonly session = inject(Session);
  private readonly routeur = inject(Router);

  /** L'écran du plan où l'on se trouve, transmis à l'aide pour ouvrir sa section (FONC-S10). */
  protected readonly parametresDeLAide = computed<{ ecran?: string }>(() => {
    const ecran = entreeDuPlan(this.navigation.adresse());
    return ecran === null ? {} : { ecran };
  });

  protected readonly libelleDeLAide = computed(() =>
    this.parametresDeLAide().ecran ? this.t('coquille.aide.ecran') : null,
  );

  protected readonly libelleTheme = computed(() => libelleDuTheme(this.t, this.theme.theme()));

  protected seDeconnecter(): void {
    this.etat.fermerTout();
    this.session.terminer();
    void this.routeur.navigate(['/connexion']);
  }
}

/** Le nom du thème en vigueur, que le bouton affiche. */
export function libelleDuTheme(
  t: (cle: 'coquille.theme.clair' | 'coquille.theme.sombre' | 'coquille.theme.systeme') => string,
  theme: 'clair' | 'sombre' | 'systeme',
): string {
  return t(`coquille.theme.${theme}`);
}
