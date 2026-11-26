import { DateRegionale } from '../../noyau/formats-regionaux';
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
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SOUTIEN } from './libelles-soutien';
import { LIBELLES_SERVICE_SOUTIEN } from './libelles-service-soutien';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';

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
  imports: [AnnonceDuRefus, DateRegionale, FormsModule],
  styles: STYLES_SOUTIEN,
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.soutien.acces-de-soutien') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.soutien.les-acces-que-le-soutien-de-la-plateforme') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-acces">
      <div class="ts-carte__entete">
        <h2 id="titre-acces">{{ t('ecran.soutien.demandes-et-acces') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <ul class="liste">
          @for (acces of liste(); track acces.identifiant) {
            <li class="ligne" [class.ligne--attenuee]="acces.situation !== 'EN_ATTENTE' && acces.situation !== 'EN_COURS'">
              <div class="ligne__principal">
                <h3 class="ligne__titre">{{ t('ecran.soutien.demande', { situationEnClair: acces.situationEnClair, demandeur: acces.demandeur }) }}</h3>
                <p class="ligne__meta">{{ t('ecran.soutien.motif-billet', { motif: acces.motif, referenceDuBillet: acces.referenceDuBillet }) }}</p>
                <p class="ligne__meta">{{ t('ecran.soutien.peut-lire', { portees: portees(acces) }) }}</p>
                <p class="ligne__meta">
                  {{ t('ecran.soutien.demande-le-pour-h', { demandeLe: (acces.demandeLe | date: 'medium'), heuresDemandees: acces.heuresDemandees }) }}
                </p>
                @if (acces.echeanceLocale) {
                  <p class="ligne__meta">{{ t('ecran.soutien.echeance', { echeance: echeance(acces) }) }}</p>
                }
                @for (decision of acces.decisions; track decision.le) {
                  <p class="ligne__meta">
                    {{ t('ecran.soutien.par', { natureEnClair: natureEnClair(decision.nature), par: decision.par, le: (decision.le | date: 'medium') }) }}
                    @if (decision.motif) {
                      {{ t('ecran.soutien.motif', { motif: decision.motif }) }}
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
                    [attr.aria-label]="t('ecran.soutien.approuver-l-acces-demande', { demandeur: acces.demandeur })"
                    (click)="ouvrir(acces, 'APPROUVER')"
                  >
                    {{ t('ecran.soutien.approuver') }}
                  </button>
                  <button
                    type="button"
                    class="ts-bouton"
                    [attr.aria-expanded]="ouvert() === cle(acces, 'REFUSER')"
                    [attr.aria-label]="t('ecran.soutien.refuser-l-acces-demande', { demandeur: acces.demandeur })"
                    (click)="ouvrir(acces, 'REFUSER')"
                  >
                    {{ t('ecran.soutien.refuser') }}
                  </button>
                }
                @if (peutDecider() && acces.situation === 'EN_COURS') {
                  <button
                    type="button"
                    class="ts-bouton"
                    [attr.aria-expanded]="ouvert() === cle(acces, 'REVOQUER')"
                    [attr.aria-label]="t('ecran.soutien.revoquer-l-acces', { demandeur: acces.demandeur })"
                    (click)="ouvrir(acces, 'REVOQUER')"
                  >
                    {{ t('ecran.soutien.revoquer') }}
                  </button>
                }
                <button
                  type="button"
                  class="ts-bouton ts-bouton--discret"
                  [attr.aria-label]="t('ecran.soutien.voir-les-actes-faits-sous-l-acces', { demandeur: acces.demandeur })"
                  (click)="voirLesActes(acces)"
                >
                  {{ t('ecran.soutien.voir-les-actes') }}
                </button>
              </div>

              @if (ouvert() === cle(acces, 'APPROUVER')) {
                <form class="formulaire" novalidate (ngSubmit)="approuver(acces)">
                  <div class="champ">
                    <label for="duree-accordee">{{ t('ecran.soutien.duree-accordee-heures') }}</label>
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
                      {{ t('ecran.soutien.laissez-vide-pour-accorder-les-h-demandees', { heuresDemandees: acces.heuresDemandees }) }}
                    </p>
                  </div>
                  @if (erreur()) {
                    <p class="erreur" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
                  }
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.soutien.confirmer-l-approbation') }}</button>
                    <button type="button" class="ts-bouton ts-bouton--discret" (click)="fermer()">{{ t('ecran.soutien.annuler') }}</button>
                  </div>
                </form>
              }
              @if (ouvert() === cle(acces, 'REFUSER') || ouvert() === cle(acces, 'REVOQUER')) {
                <form class="formulaire" novalidate (ngSubmit)="motiver(acces)">
                  <div class="champ">
                    <label for="motif-decision">{{ t(ouvert() === cle(acces, 'REFUSER') ? 'ecran.soutien.motif-du-refus' : 'ecran.soutien.motif-de-la-revocation') }}</label>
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
                    <p class="erreur" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
                  }
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--principal">
                      {{ t(ouvert() === cle(acces, 'REFUSER') ? 'ecran.soutien.confirmer-le-refus' : 'ecran.soutien.confirmer-la-revocation') }}
                    </button>
                    <button type="button" class="ts-bouton ts-bouton--discret" (click)="fermer()">{{ t('ecran.soutien.annuler') }}</button>
                  </div>
                </form>
              }
              @if (actesDe() === acces.identifiant) {
                <div class="resultat">
                  <h4 class="ligne__titre">{{ t('ecran.soutien.actes-faits-sous-cet-acces') }}</h4>
                  <ol class="historique">
                    @for (acte of actes(); track acte.identifiant) {
                      <li>{{ t('ecran.soutien.le', { acte: acte.libelle, auteur: acte.auteur, survenuLe: (acte.survenuLe | date: 'medium') }) }}</li>
                    } @empty {
                      <li class="vide">{{ t('ecran.soutien.aucune-lecture-faite-sous-cet-acces') }}</li>
                    }
                  </ol>
                </div>
              }
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.soutien.aucune-demande-d-acces-de-soutien-pour-votre') }}</li>
          }
        </ul>
      </div>
    </section>
  `,
})
export class Soutien {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_SOUTIEN, ...LIBELLES_SERVICE_SOUTIEN });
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
    return echeanceEnClair(acces, this.t);
  }

  protected portees(acces: AccesDeSoutien): string {
    return porteesEnClair(acces);
  }

  protected natureEnClair(nature: string): string {
    return { APPROBATION: this.t('ecran.soutien.approuve'), REFUS: this.t('ecran.soutien.refuse'), REVOCATION: this.t('ecran.soutien.revoque') }[nature] ?? nature;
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
      this.erreur.set(this.t('ecran.soutien.indiquez-une-duree-entiere-de-1-a-heures', { heuresDemandees: acces.heuresDemandees }));
      return;
    }
    await this.decider(() => this.service.approuver(acces.identifiant, heures), this.t('ecran.soutien.acces-approuve-il-court-jusqu-a-son-echeance'));
  }

  protected async motiver(acces: AccesDeSoutien): Promise<void> {
    const motif = this.saisie.motif.trim();
    const refus = this.ouvert() === this.cle(acces, 'REFUSER');
    if (!motif) {
      this.erreur.set(this.t(refus ? 'ecran.soutien.indiquez-le-motif-du-refus' : 'ecran.soutien.indiquez-le-motif-de-la-revocation'));
      return;
    }
    await this.decider(
      () => (refus ? this.service.refuser(acces.identifiant, motif) : this.service.revoquer(acces.identifiant, motif)),
      this.t(refus ? 'ecran.soutien.demande-refusee-rien-n-est-ouvert' : 'ecran.soutien.acces-revoque-la-lecture-suivante-du-soutien'),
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
