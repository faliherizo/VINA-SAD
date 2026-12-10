import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { Page, pageVide } from '../../partage/modeles-pagination';
import { Pagination } from '../../partage/pagination';
import { PaginationServeur } from '../../partage/pagination-serveur';
import {
  EtatDuConsentement,
  FinaliteDeLUsager,
  MoyenDeRecueil,
  NatureDeDeclaration,
  ServiceConsentements,
  UsagerTrouve,
  effetEnClair,
  etatEnClair,
  natureEnClair,
  naturesAdmises,
} from './service-consentements';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_CONSENTEMENTS } from './libelles-consentements';
import { LIBELLES_SERVICE_CONSENTEMENTS } from './libelles-service-consentements';

/**
 * Consentements par finalité (critère 16.18 du Devis, ADR-0028) : pour un usager, ce qu'il accepte ou
 * refuse — communications, portail, recherche, objets connectés, partenaires —, la preuve de chaque
 * déclaration et son historique, et ce que cela permet aujourd'hui au traitement concerné.
 *
 * <p>Rien ne se modifie ni ne se retire : une révocation est une déclaration de plus, et l'accord
 * qu'elle retire reste lisible. Le formulaire s'ouvre sous sa finalité, dans le flux de la page.
 */
@Component({
  selector: 'ts-consentements',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule, Pagination],
  styles: `
    .ts-carte + .ts-carte {
      margin-top: var(--ts-espace-5);
    }

    .liste,
    .historique {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .ligne {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      align-items: flex-start;
      justify-content: space-between;
      padding: var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }

    .ligne--inactive {
      background: var(--ts-surface-attenuee);
    }

    .ligne__principal {
      flex: 1 1 16rem;
      min-width: 0;
    }

    .ligne__titre {
      margin: 0 0 var(--ts-espace-1);
      font-weight: var(--ts-graisse-forte);
      overflow-wrap: anywhere;
    }

    .ligne__meta,
    .vide,
    .aide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .etat {
      font-weight: var(--ts-graisse-moyenne);
    }

    .recherche {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      align-items: flex-end;
      margin-bottom: var(--ts-espace-4);
    }

    .champ {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      flex: 1 1 14rem;
      min-width: 0;
    }

    .champ > label {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .formulaire {
      display: grid;
      gap: var(--ts-espace-3);
      flex: 1 1 100%;
      padding: var(--ts-espace-4);
      border: 1px dashed var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
    }

    .cases {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1) var(--ts-espace-3);
      margin: 0;
      padding: 0;
      border: 0;
      min-width: 0;
    }

    .cases legend {
      padding: 0;
      margin-bottom: var(--ts-espace-1);
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .case {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-1);
      min-height: 44px;
      font-size: var(--ts-taille-s);
    }

    /* La pastille garde 24 px; la boîte occupe toute la hauteur de la cible (44 px). */
    .case input {
      width: 24px;
      height: 44px;
      margin: 0;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1);
    }

    .traces {
      flex: 1 1 100%;
      min-width: 0;
    }

    .traces > summary {
      display: flex;
      align-items: center;
      min-height: 44px;
      cursor: pointer;
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .historique > li {
      padding: var(--ts-espace-2) 0;
      border-top: 1px solid var(--ts-bordure);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }
  `,
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.consentements.consentements-par-finalite') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.consentements.ce-que-l-usager-accepte-ou-refuse-pour-chaque') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-usager">
      <div class="ts-carte__entete">
        <h2 id="titre-usager">{{ t('ecran.consentements.usager') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="recherche" role="search" (ngSubmit)="rechercher()">
          <div class="champ">
            <label for="consentements-terme">{{ t('ecran.consentements.nom-prenom-ou-numero-d-assurance-maladie') }}</label>
            <input id="consentements-terme" class="ts-champ__controle" name="terme" [(ngModel)]="terme" />
          </div>
          <button type="submit" class="ts-bouton">{{ t('ecran.consentements.rechercher') }}</button>
        </form>
        <ul class="liste">
          @for (usager of usagers(); track usager.identifiant) {
            <li class="ligne">
              <div class="ligne__principal">
                <p class="ligne__titre">{{ usager.nomAffichage }}</p>
                @if (usager.namFormate) {
                  <p class="ligne__meta">{{ usager.namFormate }}</p>
                }
              </div>
              <button
                type="button"
                class="ts-bouton"
                [attr.aria-pressed]="choisi()?.identifiant === usager.identifiant"
                [attr.aria-label]="t('ecran.consentements.voir-les-consentements', { nomAffichage: usager.nomAffichage })"
                (click)="choisir(usager)"
              >
                {{ t('ecran.consentements.voir-ses-consentements') }}
              </button>
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.consentements.aucun-usager-ne-correspond') }}</li>
          }
        </ul>
        <ts-pagination [pagination]="pages" [objet]="t('ecran.consentements.usager')" />
      </div>
    </section>

    @if (choisi(); as usager) {
      <section class="ts-carte" aria-labelledby="titre-finalites">
        <div class="ts-carte__entete">
          <h2 id="titre-finalites" tabindex="-1">{{ t('ecran.consentements.consentements', { nomAffichage: usager.nomAffichage }) }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste">
            @for (finalite of finalites(); track finalite.identifiant) {
              <li class="ligne" [class.ligne--inactive]="!finalite.active">
                <div class="ligne__principal">
                  <h3 class="ligne__titre">
                    {{ finalite.libelle }}
                    @if (!finalite.active) {
                      <span class="ts-etiquette">{{ t('ecran.consentements.retiree-de-la-liste') }}</span>
                    }
                  </h3>
                  <p class="ligne__meta">
                    <span class="etat">{{ etat(finalite.etat) }}</span>
                    @if (finalite.traitementEnClair) {
                      {{ t('ecran.consentements.encadre', { traitementEnClair: finalite.traitementEnClair }) }}
                    }
                  </p>
                  <p class="ligne__meta">{{ effet(finalite) }}</p>
                </div>
                @if (peutConsigner()) {
                  <button
                    type="button"
                    class="ts-bouton"
                    [attr.aria-expanded]="edition() === finalite.identifiant"
                    [attr.aria-label]="t('ecran.consentements.consigner-une-declaration', { finalite: finalite.libelle })"
                    (click)="ouvrir(finalite)"
                  >
                    {{ t('ecran.consentements.consigner') }}
                  </button>
                }
                @if (edition() === finalite.identifiant) {
                  <form class="formulaire" (ngSubmit)="consigner(finalite)">
                    <fieldset class="cases">
                      <legend>{{ t('ecran.consentements.declaration-de-l-usager') }}</legend>
                      @for (nature of natures(finalite); track nature) {
                        <label class="case">
                          <input type="radio" name="nature" [value]="nature" [(ngModel)]="formulaire.nature" required />
                          {{ libelleNature(nature) }}
                        </label>
                      }
                    </fieldset>
                    <div class="champ">
                      <label [for]="'moyen-' + finalite.identifiant">{{ t('ecran.consentements.moyen-de-recueil') }}</label>
                      <select
                        [id]="'moyen-' + finalite.identifiant"
                        class="ts-champ__controle"
                        name="moyen"
                        [(ngModel)]="formulaire.moyen"
                        required
                      >
                        <option value="">—</option>
                        @for (moyen of moyens(); track moyen.id) {
                          <option [value]="moyen.id">{{ moyen.libelle }}</option>
                        }
                      </select>
                    </div>
                    @if (formulaire.nature !== 'REVOCATION') {
                      <div class="champ">
                        <label [for]="'version-' + finalite.identifiant">{{ t('ecran.consentements.version-du-texte-presente-a-l-usager') }}</label>
                        <input
                          [id]="'version-' + finalite.identifiant"
                          class="ts-champ__controle"
                          name="versionDuTexte"
                          maxlength="64"
                          [(ngModel)]="formulaire.versionDuTexte"
                          [attr.aria-describedby]="'version-aide-' + finalite.identifiant"
                          required
                        />
                        <p class="aide" [id]="'version-aide-' + finalite.identifiant">
                          {{ t('ecran.consentements.reference-du-formulaire-ou-du-depliant-lu') }}
                        </p>
                      </div>
                    }
                    <div class="champ">
                      <label [for]="'motif-' + finalite.identifiant">{{ t('ecran.consentements.motif-donne-par-l-usager-facultatif') }}</label>
                      <textarea
                        [id]="'motif-' + finalite.identifiant"
                        class="ts-champ__controle"
                        name="motif"
                        rows="2"
                        maxlength="512"
                        [(ngModel)]="formulaire.motif"
                      ></textarea>
                    </div>
                    <div class="actions">
                      <button type="submit" class="ts-bouton">{{ t('ecran.consentements.consigner-la-declaration') }}</button>
                      <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">{{ t('ecran.consentements.annuler') }}</button>
                    </div>
                  </form>
                }
                @if (finalite.historique.length > 0) {
                  <details class="traces">
                    <summary>{{ t('ecran.consentements.historique', { finalite: finalite.libelle, historique: finalite.historique.length }) }}</summary>
                    <ol class="historique">
                      @for (ligne of finalite.historique; track ligne.identifiant) {
                        <li>
                          <strong>{{ libelleNature(ligne.nature) }}</strong>
                          {{ t('ecran.consentements.le-recueilli', { survenueA: (ligne.survenueA | date: 'medium'), recueilliPar: ligne.recueilliPar, moyen: ligne.moyen }) }}
                          @if (ligne.versionDuTexte) {
                            {{ t('ecran.consentements.texte', { versionDuTexte: ligne.versionDuTexte }) }}
                          }
                          @if (ligne.motif) {
                            {{ t('ecran.consentements.motif', { motif: ligne.motif }) }}
                          }
                        </li>
                      }
                    </ol>
                  </details>
                }
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.consentements.aucune-finalite-n-est-declaree-completez') }}</li>
            }
          </ul>
        </div>
      </section>
    }
  `,
})
export class Consentements {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_CONSENTEMENTS, ...LIBELLES_SERVICE_CONSENTEMENTS });
  private readonly service = inject(ServiceConsentements);
  private readonly notifications = inject(Notifications);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly usagers = signal<readonly UsagerTrouve[]>([]);
  protected readonly choisi = signal<UsagerTrouve | null>(null);
  protected readonly finalites = signal<readonly FinaliteDeLUsager[]>([]);
  protected readonly moyens = signal<readonly MoyenDeRecueil[]>([]);
  protected readonly edition = signal<string | null>(null);
  protected readonly annonce = signal('');
  protected readonly peutConsigner = computed(() =>
    this.contexte.possedeLaPermission('usager.consentements.gerer', 'ROLE_TS_INSCRIPTION', 'ROLE_TS_INTERVENANT'),
  );
  private readonly dernierePage = signal<Page<UsagerTrouve>>(pageVide());
  /** Dix usagers par page, chacune demandée au serveur (ADR-0205). */
  protected readonly pages = new PaginationServeur(this.dernierePage.asReadonly(), (rang: number) => this.chargerLesUsagers(rang));

  protected terme = '';
  protected formulaire: { nature: NatureDeDeclaration; moyen: string; versionDuTexte: string; motif: string } =
    { nature: 'ACCORD', moyen: '', versionDuTexte: '', motif: '' };

  constructor() {
    void this.chargerLesUsagers(0);
  }

  protected etat(etat: EtatDuConsentement): string {
    return etatEnClair(etat, this.t);
  }

  protected effet(finalite: FinaliteDeLUsager): string {
    return effetEnClair(finalite, this.t);
  }

  protected natures(finalite: FinaliteDeLUsager): NatureDeDeclaration[] {
    return naturesAdmises(finalite.etat);
  }

  protected libelleNature(nature: NatureDeDeclaration): string {
    return natureEnClair(nature, this.t);
  }

  protected async rechercher(): Promise<void> {
    this.usagers.set([]);
    await this.chargerLesUsagers(0);
  }


  protected async choisir(usager: UsagerTrouve): Promise<void> {
    this.choisi.set(usager);
    this.edition.set(null);
    await this.chargerLesFinalites(usager);
    this.annonce.set(this.t('ecran.consentements.consentements-de-affiches', { nomAffichage: usager.nomAffichage }));
  }

  protected async ouvrir(finalite: FinaliteDeLUsager): Promise<void> {
    if (this.edition() === finalite.identifiant) {
      this.edition.set(null);
      return;
    }
    this.formulaire = { nature: naturesAdmises(finalite.etat)[0], moyen: '', versionDuTexte: '', motif: '' };
    this.edition.set(finalite.identifiant);
    if (this.moyens().length === 0) {
      try {
        this.moyens.set(await this.service.moyens());
      } catch {
        // L'intercepteur a présenté la panne; la liste reste vide et le serveur refusera sans moyen.
      }
    }
  }

  protected async consigner(finalite: FinaliteDeLUsager): Promise<void> {
    const usager = this.choisi();
    if (!usager) {
      return;
    }
    const revocation = this.formulaire.nature === 'REVOCATION';
    try {
      await this.service.declarer(usager.identifiant, {
        finalite: finalite.identifiant,
        nature: this.formulaire.nature,
        moyen: this.formulaire.moyen,
        versionDuTexte: revocation ? undefined : this.formulaire.versionDuTexte.trim(),
        motif: this.formulaire.motif.trim() || undefined,
      });
    } catch {
      // Le refus du serveur — enchaînement non admis, version manquante, finalité retirée — est
      // affiché par l'intercepteur; le formulaire reste ouvert pour corriger.
      return;
    }
    const message = this.t('ecran.consentements.declaration-consignee', { finalite: finalite.libelle, nature: natureEnClair(this.formulaire.nature, this.t).toLowerCase() });
    this.edition.set(null);
    this.notifications.succes(message);
    this.annonce.set(message);
    await this.chargerLesFinalites(usager);
  }

  private async chargerLesUsagers(rang: number): Promise<void> {
    try {
      const page = await this.service.usagers(this.terme, rang);
      this.dernierePage.set(page);
      this.usagers.set(page.elements);
    } catch {
      // L'intercepteur a présenté la panne; la page montrée reste.
    }
  }

  private async chargerLesFinalites(usager: UsagerTrouve): Promise<void> {
    try {
      this.finalites.set(await this.service.finalites(usager.identifiant));
    } catch {
      this.finalites.set([]);
    }
  }
}
