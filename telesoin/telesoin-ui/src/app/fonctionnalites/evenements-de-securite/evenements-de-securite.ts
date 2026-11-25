import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Dialogue } from '../../partage/dialogue';
import { ChampDeSaisie, FormulaireSecurite, ValeursSaisies } from './formulaire-securite';
import { VueEvenementDeSecurite } from './modeles-securite';
import { DemandeDAction, RegistreSecurite } from './registre-securite';
import { texte } from './saisies-securite';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_EVENEMENTS_DE_SECURITE } from './libelles-evenements-de-securite';

/**
 * Événements de sécurité, côté établissement (FONC-S08, Contrat 10.23.05) — ce que le fournisseur a
 * signalé à l'organisme, les mesures et le rapport, avec le délai de signalement mesuré.
 *
 * <p>L'organisme lit et observe; il ne modifie rien : le registre est tenu par le fournisseur, qui
 * s'engage à signaler. Une observation s'ajoute, datée et signée, et l'exploitation la lit au même
 * registre.
 */
@Component({
  selector: 'ts-evenements-de-securite',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Dialogue, FormulaireSecurite, RegistreSecurite],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.evenements-de-securite.evenements-de-securite') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.evenements-de-securite.les-evenements-de-securite-touchant') }}
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-evenements">
      <div class="ts-carte__entete"><h2 id="titre-evenements">{{ t('ecran.evenements-de-securite.registre', { evenements: evenements().length }) }}</h2></div>
      <div class="ts-carte__corps">
        @if (chargement()) {
          <p class="attenue">{{ t('ecran.evenements-de-securite.chargement') }}</p>
        } @else if (indisponible()) {
          <p class="attenue">{{ t('ecran.evenements-de-securite.le-registre-est-indisponible-pour-le-moment') }}</p>
        } @else {
          <ts-registre-securite [evenements]="evenements()" [libelle]="t('ecran.evenements-de-securite.evenements-de-securite-de-l-etablissement')"
                                (action)="choisir($event)" />
        }
      </div>
    </section>

    <ts-dialogue [titre]="t('ecran.evenements-de-securite.ajouter-une-observation')" [ouvert]="aObserver() !== null" (ferme)="aObserver.set(null)">
      @if (aObserver(); as evenement) {
        <ts-formulaire-securite prefixe="observation" [envoi]="t('ecran.evenements-de-securite.ajouter-l-observation')" [champs]="champs"
                                [introduction]="t('ecran.evenements-de-securite.elle-s-ajoute-au-registre-datee-et-signee-rien', { evenement: evenement.titre })"
                                (soumis)="observer(evenement, $event)" (annule)="aObserver.set(null)" />
      }
    </ts-dialogue>
  `,
  styles: `
    .attenue {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }
  `,
})
export class EvenementsDeSecurite implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_EVENEMENTS_DE_SECURITE);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly evenements = signal<readonly VueEvenementDeSecurite[]>([]);
  protected readonly chargement = signal(true);
  protected readonly indisponible = signal(false);
  protected readonly aObserver = signal<VueEvenementDeSecurite | null>(null);
  protected readonly champs: readonly ChampDeSaisie[] = ((t) => ([
    { cle: 'texte', get libelle() { return t('ecran.evenements-de-securite.observation'); }, type: 'zone', obligatoire: true },
  ]))(this.t);

  ngOnInit(): void {
    void this.charger();
  }

  /** Seule action offerte à l'établissement par le registre. */
  protected choisir(demande: DemandeDAction): void {
    this.aObserver.set(demande.evenement);
  }

  protected async observer(evenement: VueEvenementDeSecurite, valeurs: ValeursSaisies): Promise<void> {
    const url = urlApi(`/api/evenements-de-securite/${encodeURIComponent(evenement.identifiant)}/observations`);
    try {
      await firstValueFrom(this.http.post(url, { texte: texte(valeurs, 'texte') }));
    } catch {
      return;
    }
    this.aObserver.set(null);
    this.notifications.succes(this.t('ecran.evenements-de-securite.observation-ajoutee'), `${evenement.titre}.`);
    await this.charger();
  }

  private async charger(): Promise<void> {
    try {
      this.evenements.set(
        await firstValueFrom(this.http.get<VueEvenementDeSecurite[]>(urlApi('/api/evenements-de-securite'))),
      );
      this.indisponible.set(false);
    } catch {
      this.indisponible.set(true);
    } finally {
      this.chargement.set(false);
    }
  }
}
