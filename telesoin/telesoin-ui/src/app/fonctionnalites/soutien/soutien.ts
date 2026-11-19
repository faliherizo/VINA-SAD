import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import {
  AccesDeSoutien,
  ActeDuSoutien,
  ServiceSoutien,
  echeanceEnClair,
  porteesEnClair,
} from './service-soutien';
import { STYLES_SOUTIEN } from './styles-soutien';

type Geste = 'APPROUVER' | 'REFUSER' | 'REVOQUER';

/**
 * Accès de soutien, vus par l'établissement (critère 16.7 du Devis, ADR-0037).
 *
 * <p>L'établissement voit chaque demande du soutien de la plateforme — motif, billet, portée, durée —,
 * l'approuve (pour la durée demandée ou moins), la refuse ou révoque l'accès en cours, et voit ce qui a
 * été lu sous lui. Rien n'est ouvert sans son approbation; l'échéance est dite à son heure.
 */
@Component({
  selector: 'ts-soutien',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, FormsModule],
  styles: STYLES_SOUTIEN,
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Accès de soutien</h1>
        <p class="ts-entete-page__precision">
          Les accès que le soutien de la plateforme demande à votre établissement : rien n’est ouvert
          sans votre approbation, tout accès s’éteint à son échéance, et chaque lecture faite sous lui
          vous est montrée.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-acces">
      <div class="ts-carte__entete">
        <h2 id="titre-acces">Demandes et accès</h2>
      </div>
      <div class="ts-carte__corps">
        <ul class="liste">
          @for (acces of liste(); track acces.identifiant) {
            <li class="ligne" [class.ligne--attenuee]="acces.situation !== 'EN_ATTENTE' && acces.situation !== 'EN_COURS'">
              <div class="ligne__principal">
                <h3 class="ligne__titre">{{ acces.situationEnClair }} — demandé par {{ acces.demandeur }}</h3>
                <p class="ligne__meta">Motif : {{ acces.motif }} · billet {{ acces.referenceDuBillet }}</p>
                <p class="ligne__meta">Peut lire : {{ portees(acces) }}</p>
                <p class="ligne__meta">
                  Demandé le {{ acces.demandeLe | date: 'medium' }} pour {{ acces.heuresDemandees }} h
                </p>
                @if (acces.echeanceLocale) {
                  <p class="ligne__meta">Échéance : {{ echeance(acces) }}</p>
                }
                @for (decision of acces.decisions; track decision.le) {
                  <p class="ligne__meta">
                    {{ natureEnClair(decision.nature) }} par {{ decision.par }} le {{ decision.le | date: 'medium' }}
                    @if (decision.motif) {
                      · motif : {{ decision.motif }}
                    }
                  </p>
                }
              </div>
              <div class="actions">
                @if (peutDecider() && acces.situation === 'EN_ATTENTE') {
                  <button
                    type="button"
                    class="ts-bouton ts-bouton--principal"
                    [attr.aria-expanded]="ouvert() === cle(acces, 'APPROUVER')"
                    [attr.aria-label]="'Approuver l’accès demandé par ' + acces.demandeur"
                    (click)="ouvrir(acces, 'APPROUVER')"
                  >
                    Approuver
                  </button>
                  <button
                    type="button"
                    class="ts-bouton"
                    [attr.aria-expanded]="ouvert() === cle(acces, 'REFUSER')"
                    [attr.aria-label]="'Refuser l’accès demandé par ' + acces.demandeur"
                    (click)="ouvrir(acces, 'REFUSER')"
                  >
                    Refuser
                  </button>
                }
                @if (peutDecider() && acces.situation === 'EN_COURS') {
                  <button
                    type="button"
                    class="ts-bouton"
                    [attr.aria-expanded]="ouvert() === cle(acces, 'REVOQUER')"
                    [attr.aria-label]="'Révoquer l’accès de ' + acces.demandeur"
                    (click)="ouvrir(acces, 'REVOQUER')"
                  >
                    Révoquer
                  </button>
                }
                <button
                  type="button"
                  class="ts-bouton ts-bouton--discret"
                  [attr.aria-label]="'Voir les actes faits sous l’accès de ' + acces.demandeur"
                  (click)="voirLesActes(acces)"
                >
                  Voir les actes
                </button>
              </div>

              @if (ouvert() === cle(acces, 'APPROUVER')) {
                <form class="formulaire" novalidate (ngSubmit)="approuver(acces)">
                  <div class="champ">
                    <label for="duree-accordee">Durée accordée (heures)</label>
                    <input
                      id="duree-accordee"
                      class="ts-champ__controle"
                      type="number"
                      name="heures"
                      min="1"
                      [max]="acces.heuresDemandees"
                      aria-describedby="duree-accordee-aide"
                      [(ngModel)]="saisie.heures"
                    />
                    <p class="aide" id="duree-accordee-aide">
                      Laissez vide pour accorder les {{ acces.heuresDemandees }} h demandées; l’accès court à partir de maintenant.
                    </p>
                  </div>
                  @if (erreur()) {
                    <p class="erreur" role="alert">{{ erreur() }}</p>
                  }
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--principal">Confirmer l’approbation</button>
                    <button type="button" class="ts-bouton ts-bouton--discret" (click)="fermer()">Annuler</button>
                  </div>
                </form>
              }
              @if (ouvert() === cle(acces, 'REFUSER') || ouvert() === cle(acces, 'REVOQUER')) {
                <form class="formulaire" novalidate (ngSubmit)="motiver(acces)">
                  <div class="champ">
                    <label for="motif-decision">{{ ouvert() === cle(acces, 'REFUSER') ? 'Motif du refus' : 'Motif de la révocation' }}</label>
                    <textarea
                      id="motif-decision"
                      class="ts-champ__controle"
                      name="motif"
                      rows="2"
                      maxlength="1000"
                      [(ngModel)]="saisie.motif"
                    ></textarea>
                  </div>
                  @if (erreur()) {
                    <p class="erreur" role="alert">{{ erreur() }}</p>
                  }
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--principal">
                      {{ ouvert() === cle(acces, 'REFUSER') ? 'Confirmer le refus' : 'Confirmer la révocation' }}
                    </button>
                    <button type="button" class="ts-bouton ts-bouton--discret" (click)="fermer()">Annuler</button>
                  </div>
                </form>
              }
              @if (actesDe() === acces.identifiant) {
                <div class="resultat">
                  <h4 class="ligne__titre">Actes faits sous cet accès</h4>
                  <ol class="historique">
                    @for (acte of actes(); track acte.identifiant) {
                      <li>{{ acte.libelle }} — {{ acte.auteur }}, le {{ acte.survenuLe | date: 'medium' }}</li>
                    } @empty {
                      <li class="vide">Aucune lecture faite sous cet accès.</li>
                    }
                  </ol>
                </div>
              }
            </li>
          } @empty {
            <li class="vide">Aucune demande d’accès de soutien pour votre établissement.</li>
          }
        </ul>
      </div>
    </section>
  `,
})
export class Soutien {
  private readonly service = inject(ServiceSoutien);
  private readonly notifications = inject(Notifications);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly liste = signal<readonly AccesDeSoutien[]>([]);
  protected readonly actes = signal<readonly ActeDuSoutien[]>([]);
  protected readonly actesDe = signal<string | null>(null);
  protected readonly ouvert = signal<string | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly annonce = signal('');
  protected readonly peutDecider = computed(() =>
    this.contexte.possedeLaPermission('plateforme.soutien.decider', 'ROLE_TS_ADMINISTRATION'),
  );

  protected saisie: { heures: number | null; motif: string } = { heures: null, motif: '' };

  constructor() {
    void this.charger();
  }

  protected cle(acces: AccesDeSoutien, geste: Geste): string {
    return `${acces.identifiant}:${geste}`;
  }

  protected echeance(acces: AccesDeSoutien): string {
    return echeanceEnClair(acces);
  }

  protected portees(acces: AccesDeSoutien): string {
    return porteesEnClair(acces);
  }

  protected natureEnClair(nature: string): string {
    return { APPROBATION: 'Approuvé', REFUS: 'Refusé', REVOCATION: 'Révoqué' }[nature] ?? nature;
  }

  protected ouvrir(acces: AccesDeSoutien, geste: Geste): void {
    const cle = this.cle(acces, geste);
    this.saisie = { heures: null, motif: '' };
    this.erreur.set(null);
    this.ouvert.set(this.ouvert() === cle ? null : cle);
  }

  protected fermer(): void {
    this.ouvert.set(null);
  }

  protected async approuver(acces: AccesDeSoutien): Promise<void> {
    const heures = this.saisie.heures === null || `${this.saisie.heures}` === '' ? null : Number(this.saisie.heures);
    if (heures !== null && (!Number.isInteger(heures) || heures < 1 || heures > acces.heuresDemandees)) {
      this.erreur.set(`Indiquez une durée entière de 1 à ${acces.heuresDemandees} heures, ou laissez vide.`);
      return;
    }
    await this.decider(() => this.service.approuver(acces.identifiant, heures), 'Accès approuvé : il court jusqu’à son échéance.');
  }

  protected async motiver(acces: AccesDeSoutien): Promise<void> {
    const motif = this.saisie.motif.trim();
    const refus = this.ouvert() === this.cle(acces, 'REFUSER');
    if (!motif) {
      this.erreur.set(refus ? 'Indiquez le motif du refus.' : 'Indiquez le motif de la révocation.');
      return;
    }
    await this.decider(
      () => (refus ? this.service.refuser(acces.identifiant, motif) : this.service.revoquer(acces.identifiant, motif)),
      refus ? 'Demande refusée : rien n’est ouvert.' : 'Accès révoqué : la lecture suivante du soutien sera refusée.',
    );
  }

  protected async voirLesActes(acces: AccesDeSoutien): Promise<void> {
    if (this.actesDe() === acces.identifiant) {
      this.actesDe.set(null);
      return;
    }
    try {
      this.actes.set(await this.service.actes(acces.identifiant));
    } catch {
      return;
    }
    this.actesDe.set(acces.identifiant);
  }

  private async decider(geste: () => Promise<AccesDeSoutien>, message: string): Promise<void> {
    this.erreur.set(null);
    try {
      await geste();
    } catch {
      // « Déjà décidée » ou la réauthentification exigée : l'intercepteur le présente.
      return;
    }
    this.ouvert.set(null);
    this.notifications.succes(message);
    this.annonce.set(message);
    await this.charger();
  }

  private async charger(): Promise<void> {
    try {
      this.liste.set(await this.service.acces());
    } catch {
      this.liste.set([]);
    }
  }
}
