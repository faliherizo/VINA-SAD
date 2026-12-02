import { DateRegionale } from '../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, effect, inject, input, output, signal } from '@angular/core';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { ConsigneDeSecurite, ServiceConsignes } from './service-consignes';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_BANDEAU_CONSIGNES } from './libelles-bandeau-consignes';

/**
 * Bandeau des consignes de sécurité en vigueur (critère 3.5 du Devis) : ce qu'il faut savoir avant
 * d'entrer chez l'usager, en tête de sa fiche et de ses dossiers.
 *
 * <p>Il ne s'affiche que s'il y a quelque chose à dire : un bandeau vide en permanence apprend à ne
 * plus le lire. Le mot « Attention » et l'icône portent le message autant que la couleur.
 *
 * <p>Sans la permission de lire les consignes, rien n'est demandé au serveur : un refus répété à
 * chaque dossier ouvert ne dirait rien d'utile.
 */
@Component({
  selector: 'ts-bandeau-consignes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  styles: `
    :host {
      display: block;
    }

    .bandeau {
      margin: 0 0 var(--ts-espace-4);
    }

    .titre {
      margin: 0 0 var(--ts-espace-2);
      font-size: var(--ts-taille-m);
      font-weight: var(--ts-graisse-forte);
    }

    .liste {
      margin: 0;
      padding-left: var(--ts-espace-5);
      display: grid;
      gap: var(--ts-espace-1);
    }

    .liste li {
      overflow-wrap: anywhere;
    }

    /* Texte courant, non atténué : le fond d'avertissement ne garantit pas 4,5:1 au gris. */
    .periode {
      font-size: var(--ts-taille-s);
    }
  `,
  template: `
    @if (consignes().length > 0) {
      <section class="ts-avis ts-avis--avertissement bandeau" role="region" aria-labelledby="titre-consignes-en-vigueur">
        <!-- Un paragraphe, non un titre : le bandeau précède le titre du dossier qui l'accueille, et un
             titre de niveau 2 avant le niveau 1 fausserait la hiérarchie que suit un lecteur d'écran. -->
        <p class="titre" id="titre-consignes-en-vigueur">
          <span aria-hidden="true">⚠</span> {{ t('ecran.bandeau-consignes.attention-consignes-de-securite-en-vigueur') }}
        </p>
        <ul class="liste">
          @for (consigne of consignes(); track consigne.identifiant) {
            <li>
              <strong>{{ consigne.categorie.libelle }}</strong> : {{ consigne.texte }}
              <span class="periode">
                {{ t('ecran.bandeau-consignes.depuis', { debut: (consigne.debut | date: 'longDate') }) }}{{ consigne.fin ? t('ecran.bandeau-consignes.jusqu', { fin: (consigne.fin | date: 'longDate') }) : '' }})
              </span>
            </li>
          }
        </ul>
      </section>
    }
  `,
})
export class BandeauConsignes {
  protected readonly t = libellesDeLEcran(LIBELLES_BANDEAU_CONSIGNES);
  private readonly service = inject(ServiceConsignes);
  private readonly contexte = inject(ContexteUtilisateur);

  /** Identifiant de l'usager dont le dossier est ouvert. */
  readonly usager = input.required<string>();
  /** Le nombre de consignes en vigueur, à chaque lecture : l'espace de l'usager le redit sur sa ligne réduite. */
  readonly consignesLues = output<number>();

  protected readonly consignes = signal<readonly ConsigneDeSecurite[]>([]);

  constructor() {
    effect(() => {
      const usager = this.usager();
      // Une consigne ajoutée ou retirée ailleurs (la fiche, dans un onglet de l'espace) se relit ici aussi.
      this.service.modifications();
      void this.charger(usager);
    });
  }

  private async charger(usager: string): Promise<void> {
    const peutLire = this.contexte.possedeLaPermission(
      'usager.consignes.consulter',
      'ROLE_TS_INTERVENANT',
      'ROLE_TS_INSCRIPTION',
      'ROLE_TS_PILOTAGE',
    );
    if (!usager || !peutLire) {
      this.retenir([]);
      return;
    }
    try {
      this.retenir(await this.service.consignes(usager));
    } catch {
      // L'intercepteur a présenté la panne; le dossier reste lisible sans le bandeau.
      this.retenir([]);
    }
  }

  private retenir(consignes: readonly ConsigneDeSecurite[]): void {
    this.consignes.set(consignes);
    this.consignesLues.emit(consignes.length);
  }
}
