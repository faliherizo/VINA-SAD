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
        <h1>Événements de sécurité</h1>
        <p class="ts-entete-page__precision">
          Les événements de sécurité touchant les renseignements de votre établissement, tels que le fournisseur les a
          signalés (Contrat 10.23.05) : rubriques du signalement, mesures, preuves et rapport post-événement.
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-evenements">
      <div class="ts-carte__entete"><h2 id="titre-evenements">Registre ({{ evenements().length }})</h2></div>
      <div class="ts-carte__corps">
        @if (chargement()) {
          <p class="attenue">Chargement…</p>
        } @else if (indisponible()) {
          <p class="attenue">Le registre est indisponible pour le moment.</p>
        } @else {
          <ts-registre-securite [evenements]="evenements()" libelle="Événements de sécurité de l’établissement"
                                (action)="choisir($event)" />
        }
      </div>
    </section>

    <ts-dialogue titre="Ajouter une observation" [ouvert]="aObserver() !== null" (ferme)="aObserver.set(null)">
      @if (aObserver(); as evenement) {
        <ts-formulaire-securite prefixe="observation" envoi="Ajouter l’observation" [champs]="champs"
                                [introduction]="evenement.titre + '. Elle s’ajoute au registre, datée et signée; rien n’y est modifié.'"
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
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly evenements = signal<readonly VueEvenementDeSecurite[]>([]);
  protected readonly chargement = signal(true);
  protected readonly indisponible = signal(false);
  protected readonly aObserver = signal<VueEvenementDeSecurite | null>(null);
  protected readonly champs: readonly ChampDeSaisie[] = [
    { cle: 'texte', libelle: 'Observation', type: 'zone', obligatoire: true },
  ];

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
    this.notifications.succes('Observation ajoutée', `${evenement.titre}.`);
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
