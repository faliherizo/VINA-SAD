import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { Router } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Session } from '../../noyau/session';
import { SecondFacteur } from './second-facteur';
import { ServiceSecondFacteur } from './service-second-facteur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SECOND_FACTEUR_REQUIS } from './libelles-second-facteur-requis';

/**
 * Second facteur imposé, à enrôler avant toute autre chose (devis 18.5; ADR-0025) — et enrôlement guidé de la
 * première connexion d'un partenaire externe, à qui l'authentification multifacteur est obligatoire (addenda no 3,
 * Q16; ADR-0234).
 *
 * <p>Écran à part, plutôt que « Mon compte » : la session ne permet rien d'autre tant que le facteur n'est pas actif,
 * et « Mon compte » interroge des adresses que le serveur refuserait — la personne verrait une pluie de refus au lieu
 * de la seule chose à faire.
 *
 * <p>Les étapes sont numérotées et dites avant le geste : la personne d'un partenaire n'a souvent jamais vu de second
 * facteur. « Continuer » n'apparaît qu'une fois le facteur actif et les codes de secours notés : il n'y a pas de
 * raccourci à offrir, le serveur refuserait toute autre page.
 */
@Component({
  selector: 'ts-second-facteur-requis',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [SecondFacteur],
  template: `
    <section class="entete">
      <h1>{{ t('ecran.second-facteur-requis.activez-votre-second-facteur') }}</h1>
      <p class="explication">
        @if (estPartenaire()) {
          {{ t('ecran.second-facteur-requis.partenaire.obligatoire') }}
        } @else {
          {{ t('ecran.second-facteur-requis.votre-compte-donne-des-droits-etendus-ou-vous') }}
        }
      </p>
    </section>

    <section class="ts-carte etapes" aria-labelledby="titre-etapes">
      <div class="ts-carte__corps">
        <h2 id="titre-etapes">{{ t('ecran.second-facteur-requis.etapes') }}</h2>
        <ol>
          <li>{{ t('ecran.second-facteur-requis.etape.installer') }}</li>
          <li>{{ t('ecran.second-facteur-requis.etape.activer') }}</li>
          <li>{{ t('ecran.second-facteur-requis.etape.confirmer') }}</li>
          <li>{{ t('ecran.second-facteur-requis.etape.noter') }}</li>
        </ol>
      </div>
    </section>

    <ts-second-facteur [impose]="true" />

    @if (enrole()) {
      <button type="button" class="ts-bouton ts-bouton--principal continuer" (click)="continuer()">
        {{ t('ecran.second-facteur-requis.continuer-vers-l-application') }}
      </button>
    } @else {
      <p class="attente" role="note">{{ t('ecran.second-facteur-requis.continuer-apres-activation') }}</p>
    }
  `,
  styles: `
    .entete h1 {
      margin: 0 0 var(--ts-espace-2);
    }

    .explication,
    .attente {
      max-width: 65ch;
      color: var(--ts-texte-attenue);
    }

    .etapes {
      margin-bottom: var(--ts-espace-4);
    }

    .etapes h2 {
      margin: 0 0 var(--ts-espace-2);
      font-size: var(--ts-taille-l);
    }

    .etapes ol {
      margin: 0;
      padding-left: var(--ts-espace-5);
      max-width: 70ch;
      display: grid;
      gap: var(--ts-espace-2);
    }

    .continuer {
      margin-top: var(--ts-espace-4);
      min-height: 44px;
    }

    .attente {
      margin-top: var(--ts-espace-4);
    }
  `,
})
export class SecondFacteurRequis {
  protected readonly t = libellesDeLEcran(LIBELLES_SECOND_FACTEUR_REQUIS);
  private readonly session = inject(Session);
  private readonly routeur = inject(Router);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly facteur = inject(ServiceSecondFacteur);

  /** Le compte d'un partenaire externe : l'obligation se dit dans ses mots à lui (Q16). */
  protected readonly estPartenaire = computed(
    () => this.contexte.utilisateur() !== null && this.contexte.possedeUnDes('ROLE_TS_PARTENAIRE'),
  );

  /** Facteur actif et codes de secours notés : la seule porte vers la suite. */
  protected readonly enrole = computed(
    () => this.facteur.etat()?.actif === true && this.facteur.codesDeSecours() === null,
  );

  /**
   * La session est relue : le serveur a levé la limite à la confirmation du facteur, et l'identité relue la porte
   * désormais.
   */
  protected async continuer(): Promise<void> {
    await this.session.reprendreDepuisLeServeur();
    await this.routeur.navigate(['/accueil']);
  }
}
