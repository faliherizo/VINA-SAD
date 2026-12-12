import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { ChampAutocompletion, Suggestion } from '../../partage/champ-autocompletion';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';
import { LIBELLES_PORTAIL_DE_L_USAGER } from './libelles-portail-de-l-usager';
import { ServiceFicheUsager } from './service-fiche-usager';
import {
  EtatDInvitation,
  InvitationAuPortail,
  InvitationRemise,
  PorteeDuProche,
  ProcheLie,
  ServicePortailDeLUsager,
  VuePortail,
} from './service-portail-de-l-usager';

/** La classe que porte le document pendant l'impression du code : seule la lettre s'imprime (styles/base.css). */
export const CLASSE_D_IMPRESSION = 'ts-impression-du-code';

/** Un code remis, et à qui : il ne vit que dans ce signal, le temps de le remettre. */
interface CodeAffiche {
  readonly remise: InvitationRemise;
  readonly qui: string;
}

/** Le geste qui attend sa confirmation, dans le flux de la carte : aucune fenêtre ne recouvre la fiche. */
type Confirmation =
  | { readonly geste: 'revoquer'; readonly invitation: InvitationAuPortail; readonly qui: string }
  | { readonly geste: 'delier'; readonly proche: ProcheLie };

type Formulaire = 'lier' | 'inviter-proche';

const PORTEE_PAR_DEFAUT: PorteeDuProche = { consultation: true, saisie: false, notifications: true };

/**
 * L'accès au portail, à la fiche de l'usager (US-642, ADR-0244) : inviter l'usager, révoquer son invitation, lier le
 * compte d'un proche déjà inscrit ou inviter un nouveau proche, délier un proche.
 *
 * <p>Le code de remise s'affiche <strong>une seule fois</strong>, au retour de l'émission : il n'est rangé ni dans le
 * service, ni dans le stockage du navigateur, et disparaît dès que la personne dit l'avoir remis ou quitte l'écran.
 * Les confirmations s'ouvrent dans le flux de la carte, et chaque résultat s'annonce dans une région polie.
 */
@Component({
  selector: 'ts-portail-de-l-usager',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ChampAutocompletion, DateRegionale, FormsModule, NgTemplateOutlet, Pagination],
  styles: `
    :host {
      display: block;
    }

    h3 {
      margin: var(--ts-espace-4) 0 var(--ts-espace-2);
      font-size: var(--ts-taille-m);
    }

    .aide,
    .vide,
    .ligne__meta {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
      overflow-wrap: anywhere;
    }

    .proprietes {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(14rem, 1fr));
      gap: var(--ts-espace-3) var(--ts-espace-5);
      margin: var(--ts-espace-2) 0;
    }

    .proprietes div {
      min-width: 0;
    }

    .proprietes dt {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .proprietes dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .liste {
      list-style: none;
      margin: 0 0 var(--ts-espace-3);
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .ligne {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      align-items: center;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }

    .ligne__principal {
      min-width: 0;
      flex: 1 1 14rem;
      overflow-wrap: anywhere;
    }

    .ligne__principal p {
      margin: var(--ts-espace-1) 0 0;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-3);
    }

    .ts-bouton {
      min-height: 44px;
    }

    .encadre {
      display: grid;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-4);
      margin: var(--ts-espace-3) 0;
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .encadre h3,
    .encadre p {
      margin: 0;
    }

    .code {
      margin: 0;
      font-family: var(--ts-police-chasse-fixe, ui-monospace, monospace);
      font-size: 1.75rem;
      font-weight: 700;
      letter-spacing: 0.2em;
      color: var(--ts-texte);
      overflow-wrap: anywhere;
    }

    .lien {
      font-family: var(--ts-police-chasse-fixe, ui-monospace, monospace);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
      word-break: break-all;
    }

    fieldset {
      margin: 0;
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      min-width: 0;
    }

    legend {
      padding: 0 var(--ts-espace-1);
      font-weight: 600;
    }

    .case {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 44px;
    }

    .case input {
      width: 24px;
      height: 24px;
      margin: 0;
      flex: none;
    }

    .erreur {
      margin: 0;
      color: var(--ts-critique);
    }

    .annonce:empty {
      display: none;
    }

    .annonce {
      margin: 0 0 var(--ts-espace-3);
    }

    .a-imprimer {
      display: none;
    }
  `,
  template: `
    <section class="ts-carte" aria-labelledby="titre-portail">
      <div class="ts-carte__entete">
        <h2 id="titre-portail" tabindex="-1">{{ t('ecran.portail-de-l-usager.titre') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="aide">{{ t('ecran.portail-de-l-usager.precision-du-titre') }}</p>
        <p class="annonce" role="status" aria-live="polite">{{ annonce() }}</p>

        @if (indisponible()) {
          <p class="vide">{{ t('ecran.portail-de-l-usager.indisponible') }}</p>
        } @else if (vue(); as portail) {
          @if (code(); as affiche) {
            <div class="encadre" role="region" aria-labelledby="titre-code">
              <h3 id="titre-code" tabindex="-1">{{ t('ecran.portail-de-l-usager.titre-code') }}</h3>
              <p>{{ t('ecran.portail-de-l-usager.code-pour', { qui: affiche.qui }) }}</p>
              <p class="aide">{{ t('ecran.portail-de-l-usager.consigne-code') }}</p>
              <dl class="proprietes">
                <div>
                  <dt>{{ t('ecran.portail-de-l-usager.code') }}</dt>
                  <dd><p class="code" data-code>{{ enGroupes(affiche.remise.codeDeRemise) }}</p></dd>
                </div>
                <div>
                  <dt>{{ t('ecran.portail-de-l-usager.lien') }}</dt>
                  <dd class="lien">{{ lienComplet(affiche.remise.lienDActivation) }}</dd>
                </div>
              </dl>
              <p class="ligne__meta">
                {{ t('ecran.portail-de-l-usager.echeance-code', { le: (affiche.remise.invitation.echeance | date: 'medium') }) }}
              </p>
              <div class="actions">
                <button type="button" class="ts-bouton" (click)="copier()">{{ t('ecran.portail-de-l-usager.copier') }}</button>
                <button type="button" class="ts-bouton" (click)="imprimer()">{{ t('ecran.portail-de-l-usager.imprimer') }}</button>
                <button type="button" class="ts-bouton ts-bouton--principal" (click)="retirerLeCode()">
                  {{ t('ecran.portail-de-l-usager.code-remis') }}
                </button>
              </div>
              <div class="a-imprimer ts-a-imprimer">
                <h1>{{ t('ecran.portail-de-l-usager.impression-titre') }}</h1>
                <p>{{ t('ecran.portail-de-l-usager.impression-consigne') }}</p>
                <p>{{ t('ecran.portail-de-l-usager.lien') }} : {{ lienComplet(affiche.remise.lienDActivation) }}</p>
                <p>{{ t('ecran.portail-de-l-usager.code') }} : {{ enGroupes(affiche.remise.codeDeRemise) }}</p>
                <p>{{ t('ecran.portail-de-l-usager.echeance-code', { le: (affiche.remise.invitation.echeance | date: 'medium') }) }}</p>
              </div>
            </div>
          }

          <h3 id="titre-invitation-usager">{{ t('ecran.portail-de-l-usager.titre-usager') }}</h3>
          @if (portail.invitationDeLUsager; as invitation) {
            <dl class="proprietes">
              <div>
                <dt>{{ t('ecran.portail-de-l-usager.etat') }}</dt>
                <dd><span [class]="'ts-badge ' + badge(invitation)">{{ etatEnClair(invitation) }}</span></dd>
              </div>
              <div>
                <dt>{{ t('ecran.portail-de-l-usager.echeance') }}</dt>
                <dd>{{ invitation.echeance | date: 'medium' }}</dd>
              </div>
            </dl>
            <p class="ligne__meta">{{ emise(invitation) }}</p>
            @if (invitation.revoqueeA) {
              <p class="ligne__meta">{{ t('ecran.portail-de-l-usager.revoquee-le', { le: (invitation.revoqueeA | date: 'medium') }) }}</p>
            }
          } @else {
            <p class="vide">{{ t('ecran.portail-de-l-usager.aucune-invitation') }}</p>
          }
          @if (aConfirmerPour(portail.invitationDeLUsager)) {
            <ng-container [ngTemplateOutlet]="confirmer" />
          } @else {
            <div class="actions">
              @if (portail.invitationDeLUsager?.etat === 'ACTIVE') {
                <button type="button" class="ts-bouton ts-bouton--danger"
                        (click)="demanderLaRevocation(portail.invitationDeLUsager!, t('ecran.portail-de-l-usager.l-usager'))">
                  {{ t('ecran.portail-de-l-usager.revoquer') }}
                </button>
              } @else {
                <button id="portail-inviter" type="button" class="ts-bouton ts-bouton--principal"
                        aria-describedby="aide-portail-inviter" [disabled]="enCours()" (click)="inviterLUsager()">
                  {{ t('ecran.portail-de-l-usager.inviter') }}
                </button>
              }
            </div>
            @if (portail.invitationDeLUsager?.etat !== 'ACTIVE') {
              <p id="aide-portail-inviter" class="aide">{{ t('ecran.portail-de-l-usager.aide-inviter') }}</p>
            }
          }

          <h3 id="titre-proches-lies">{{ t('ecran.portail-de-l-usager.titre-proches') }}</h3>
          <p class="aide">{{ t('ecran.portail-de-l-usager.precision-proches') }}</p>
          @if (portail.prochesLies.length > 0) {
            <ul class="liste" aria-labelledby="titre-proches-lies">
              @for (proche of pagesDesProches.elements(); track proche.consentement) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <strong>{{ proche.nom }}</strong>
                    <p class="ligne__meta">
                      {{ t('ecran.portail-de-l-usager.proche-meta', { identifiant: proche.identifiant, le: (proche.accordeA | date: 'longDate') }) }}
                    </p>
                    <p>{{ t('ecran.portail-de-l-usager.portee', { portee: porteeEnClair(proche) }) }}</p>
                  </div>
                  @if (!confirmation()) {
                    <button type="button" class="ts-bouton ts-bouton--danger" (click)="demanderDeDelier(proche)">
                      {{ t('ecran.portail-de-l-usager.delier', { nom: proche.nom }) }}
                    </button>
                  }
                </li>
              }
            </ul>
            <ts-pagination [pagination]="pagesDesProches" [objet]="t('ecran.portail-de-l-usager.proches')" />
          } @else {
            <p class="vide">{{ t('ecran.portail-de-l-usager.aucun-proche') }}</p>
          }
          @if (confirmation()?.geste === 'delier') {
            <ng-container [ngTemplateOutlet]="confirmer" />
          }

          @if (formulaire(); as ouvert) {
            <form class="encadre" novalidate (ngSubmit)="soumettre(ouvert)"
                  [attr.aria-labelledby]="'titre-formulaire-proche'"
                  [attr.aria-describedby]="erreur() ? 'erreur-formulaire-proche' : null">
              <h3 id="titre-formulaire-proche" tabindex="-1">
                {{ ouvert === 'lier' ? t('ecran.portail-de-l-usager.titre-lier') : t('ecran.portail-de-l-usager.titre-inviter-proche') }}
              </h3>
              @if (ouvert === 'lier') {
                <ts-champ-autocompletion
                  identifiant="portail-proche"
                  nom="portail-proche"
                  [intitule]="t('ecran.portail-de-l-usager.proche-a-lier')"
                  [indication]="t('ecran.portail-de-l-usager.indication-proche')"
                  [aide]="t('ecran.portail-de-l-usager.aide-proche')"
                  [requis]="true"
                  [afficherLeLibelle]="true"
                  [rechercher]="chercherDesProches"
                  [(valeur)]="procheSaisi"
                  (choisie)="retenirLeProche($event)"
                />
              } @else {
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="portail-nom-du-proche">{{ t('ecran.portail-de-l-usager.nom-du-proche') }}</label>
                  <input id="portail-nom-du-proche" class="ts-champ__controle" name="nomDuProche" maxlength="200" required
                         autocomplete="off" aria-describedby="aide-portail-nom-du-proche" [(ngModel)]="nomDuProche" />
                  <span id="aide-portail-nom-du-proche" class="ts-champ__aide">{{ t('ecran.portail-de-l-usager.aide-nom-du-proche') }}</span>
                </div>
              }
              <fieldset>
                <legend>{{ t('ecran.portail-de-l-usager.legende-portee') }}</legend>
                <label class="case">
                  <input type="checkbox" name="consultation" [(ngModel)]="portee.consultation" />
                  {{ t('ecran.portail-de-l-usager.consultation') }}
                </label>
                <label class="case">
                  <input type="checkbox" name="saisie" [(ngModel)]="portee.saisie" />
                  {{ t('ecran.portail-de-l-usager.saisie') }}
                </label>
                <label class="case">
                  <input type="checkbox" name="notifications" [(ngModel)]="portee.notifications" />
                  {{ t('ecran.portail-de-l-usager.notifications') }}
                </label>
              </fieldset>
              @if (erreur(); as message) {
                <p id="erreur-formulaire-proche" class="erreur" role="alert">{{ message }}</p>
              }
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="enCours()">
                  {{ ouvert === 'lier' ? t('ecran.portail-de-l-usager.confirmer-lier') : t('ecran.portail-de-l-usager.emettre-invitation-proche') }}
                </button>
                <button type="button" class="ts-bouton" (click)="fermerLeFormulaire()">{{ t('ecran.portail-de-l-usager.annuler') }}</button>
              </div>
            </form>
          } @else {
            <div class="actions">
              <button id="portail-lier" type="button" class="ts-bouton" (click)="ouvrir('lier')">
                {{ t('ecran.portail-de-l-usager.lier') }}
              </button>
              <button id="portail-inviter-proche" type="button" class="ts-bouton" (click)="ouvrir('inviter-proche')">
                {{ t('ecran.portail-de-l-usager.inviter-un-proche') }}
              </button>
            </div>
          }

          <h3 id="titre-invitations-proches">{{ t('ecran.portail-de-l-usager.titre-invitations-proches') }}</h3>
          @if (portail.invitationsDeProches.length > 0) {
            <ul class="liste" aria-labelledby="titre-invitations-proches">
              @for (invitation of pagesDesInvitations.elements(); track invitation.identifiant) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <strong>{{ invitation.nomDuProche }}</strong>
                    <p><span [class]="'ts-badge ' + badge(invitation)">{{ etatEnClair(invitation) }}</span></p>
                    <p class="ligne__meta">{{ emise(invitation) }} · {{ t('ecran.portail-de-l-usager.echeance') }} : {{ invitation.echeance | date: 'medium' }}</p>
                  </div>
                  @if (invitation.etat === 'ACTIVE' && !confirmation()) {
                    <button type="button" class="ts-bouton ts-bouton--danger"
                            (click)="demanderLaRevocation(invitation, invitation.nomDuProche ?? '')">
                      {{ t('ecran.portail-de-l-usager.revoquer') }}
                    </button>
                  }
                </li>
              }
            </ul>
            <ts-pagination [pagination]="pagesDesInvitations" [objet]="t('ecran.portail-de-l-usager.invitations-proches')" />
          } @else {
            <p class="vide">{{ t('ecran.portail-de-l-usager.aucune-invitation-proche') }}</p>
          }
          @if (aConfirmerPourUnProche()) {
            <ng-container [ngTemplateOutlet]="confirmer" />
          }
        } @else {
          <p class="vide">{{ t('ecran.portail-de-l-usager.chargement') }}</p>
        }
      </div>
    </section>

    <ng-template #confirmer>
      @if (confirmation(); as attente) {
        <div class="encadre" role="group" aria-labelledby="question-portail">
          <p id="question-portail" tabindex="-1">{{ question(attente) }}</p>
          <div class="actions">
            <button type="button" class="ts-bouton ts-bouton--danger" [disabled]="enCours()" (click)="confirmerLeGeste(attente)">
              {{ attente.geste === 'delier' ? t('ecran.portail-de-l-usager.oui-delier') : t('ecran.portail-de-l-usager.oui-revoquer') }}
            </button>
            <button type="button" class="ts-bouton" (click)="annulerLeGeste()">{{ t('ecran.portail-de-l-usager.annuler') }}</button>
          </div>
        </div>
      }
    </ng-template>
  `,
})
export class PortailDeLUsager {
  protected readonly t = libellesDeLEcran(LIBELLES_PORTAIL_DE_L_USAGER);
  private readonly service = inject(ServicePortailDeLUsager);
  private readonly fiches = inject(ServiceFicheUsager);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injecteur = inject(Injector);
  private readonly dates = new DateRegionale();

  /** Identifiant de l'usager. */
  readonly usager = input.required<string>();

  protected readonly vue = signal<VuePortail | null>(null);
  protected readonly indisponible = signal(false);
  protected readonly code = signal<CodeAffiche | null>(null);
  protected readonly confirmation = signal<Confirmation | null>(null);
  protected readonly formulaire = signal<Formulaire | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly annonce = signal('');
  protected readonly enCours = signal(false);

  protected procheSaisi = '';
  protected nomDuProche = '';
  protected portee: PorteeDuProche = { ...PORTEE_PAR_DEFAUT };
  private procheChoisi: Suggestion | null = null;

  protected readonly pagesDesProches = new PaginationLocale(() => this.vue()?.prochesLies);
  protected readonly pagesDesInvitations = new PaginationLocale(() => this.vue()?.invitationsDeProches);

  /** La confirmation qui vise une invitation de proche se montre sous leur liste, non sous celle de l'usager. */
  protected readonly aConfirmerPourUnProche = computed(() => {
    const attente = this.confirmation();
    return attente?.geste === 'revoquer' && attente.invitation.nature === 'PROCHE';
  });

  constructor() {
    effect(() => {
      void this.lire(this.usager());
    });
    // Quitter l'écran efface le code : il ne survit pas au composant qui l'a montré.
    inject(DestroyRef).onDestroy(() => this.code.set(null));
  }

  /** Les comptes de proche de l'établissement, dès trois lettres (ProchesConnus, ADR-0239); la valeur est le compte. */
  protected readonly chercherDesProches = async (saisie: string): Promise<readonly Suggestion[]> =>
    (await this.fiches.chercherDesProches(saisie)).map((proche) => ({
      valeur: proche.details ?? proche.valeur, libelle: proche.libelle, details: proche.details,
    }));

  protected aConfirmerPour(invitation: InvitationAuPortail | null): boolean {
    const attente = this.confirmation();
    return !!invitation && attente?.geste === 'revoquer' && attente.invitation.identifiant === invitation.identifiant;
  }

  protected etatEnClair(invitation: InvitationAuPortail): string {
    const etat = invitation.etat.toLowerCase() as Lowercase<EtatDInvitation>;
    return this.t(`ecran.portail-de-l-usager.etat.${etat}`);
  }

  protected badge(invitation: InvitationAuPortail): string {
    switch (invitation.etat) {
      case 'ACTIVE':
        return 'ts-badge--information';
      case 'CONSOMMEE':
        return 'ts-badge--succes';
      default:
        return 'ts-badge--neutre';
    }
  }

  protected emise(invitation: InvitationAuPortail): string {
    return this.t('ecran.portail-de-l-usager.emise', {
      par: invitation.emisePar, le: this.dates.transform(invitation.emiseA, 'medium') ?? invitation.emiseA,
    });
  }

  protected porteeEnClair(proche: PorteeDuProche): string {
    return (['consultation', 'saisie', 'notifications'] as const)
      .filter((droit) => proche[droit])
      .map((droit) => this.t(`ecran.portail-de-l-usager.portee.${droit}`))
      .join(', ');
  }

  /** Huit caractères se lisent mieux en deux groupes de quatre, au téléphone comme sur une lettre. */
  protected enGroupes(code: string): string {
    return code.length === 8 ? `${code.slice(0, 4)} ${code.slice(4)}` : code;
  }

  protected lienComplet(lien: string): string {
    return lien.startsWith('/') ? `${globalThis.location.origin}${lien}` : lien;
  }

  protected question(attente: Confirmation): string {
    return attente.geste === 'delier'
      ? this.t('ecran.portail-de-l-usager.confirmer-delier', { nom: attente.proche.nom })
      : this.t('ecran.portail-de-l-usager.confirmer-revocation', { qui: attente.qui });
  }

  protected async inviterLUsager(): Promise<void> {
    await this.agir(async () => {
      const remise = await this.service.inviterLUsager(this.usager());
      this.montrerLeCode(remise, this.t('ecran.portail-de-l-usager.l-usager'));
    });
  }

  protected demanderLaRevocation(invitation: InvitationAuPortail, qui: string): void {
    this.confirmation.set({ geste: 'revoquer', invitation, qui });
    this.focaliser('#question-portail');
  }

  protected demanderDeDelier(proche: ProcheLie): void {
    this.confirmation.set({ geste: 'delier', proche });
    this.focaliser('#question-portail');
  }

  protected annulerLeGeste(): void {
    this.confirmation.set(null);
    this.focaliser('#titre-portail');
  }

  protected async confirmerLeGeste(attente: Confirmation): Promise<void> {
    await this.agir(async () => {
      if (attente.geste === 'delier') {
        await this.service.delier(this.usager(), attente.proche.consentement);
        this.annoncer(this.t('ecran.portail-de-l-usager.proche-delie', { nom: attente.proche.nom }));
      } else {
        await this.service.revoquer(this.usager(), attente.invitation.identifiant);
        this.annoncer(this.t('ecran.portail-de-l-usager.invitation-revoquee'));
      }
      this.confirmation.set(null);
      await this.relire();
      this.focaliser('#titre-portail');
    });
  }

  protected ouvrir(formulaire: Formulaire): void {
    this.formulaire.set(formulaire);
    this.erreur.set(null);
    this.procheSaisi = '';
    this.procheChoisi = null;
    this.nomDuProche = '';
    this.portee = { ...PORTEE_PAR_DEFAUT };
    this.focaliser('#titre-formulaire-proche');
  }

  protected fermerLeFormulaire(): void {
    const ferme = this.formulaire();
    this.formulaire.set(null);
    this.erreur.set(null);
    this.focaliser(ferme === 'lier' ? '#portail-lier' : '#portail-inviter-proche');
  }

  protected retenirLeProche(proche: Suggestion): void {
    this.procheChoisi = proche;
    this.erreur.set(null);
  }

  protected async soumettre(formulaire: Formulaire): Promise<void> {
    const manque = this.manque(formulaire);
    this.erreur.set(manque);
    if (manque) {
      return;
    }
    await this.agir(async () => {
      if (formulaire === 'lier') {
        await this.lierLeProche(this.procheChoisi!);
      } else {
        const nom = this.nomDuProche.trim();
        const remise = await this.service.inviterUnProche(this.usager(), nom, { ...this.portee });
        this.formulaire.set(null);
        this.montrerLeCode(remise, nom);
      }
    });
  }

  protected async copier(): Promise<void> {
    const affiche = this.code();
    if (!affiche) {
      return;
    }
    try {
      await navigator.clipboard.writeText(affiche.remise.codeDeRemise);
      this.annoncer(this.t('ecran.portail-de-l-usager.code-copie'));
    } catch {
      this.annoncer(this.t('ecran.portail-de-l-usager.copie-impossible'));
    }
  }

  /** Seule la lettre s'imprime : le document porte la classe d'impression le temps de l'impression. */
  protected imprimer(): void {
    const corps = this.hote.nativeElement.ownerDocument.body;
    corps.classList.add(CLASSE_D_IMPRESSION);
    try {
      globalThis.print();
    } finally {
      corps.classList.remove(CLASSE_D_IMPRESSION);
    }
  }

  protected retirerLeCode(): void {
    this.code.set(null);
    this.annoncer(this.t('ecran.portail-de-l-usager.code-retire'));
    this.focaliser('#titre-portail');
  }

  private manque(formulaire: Formulaire): string | null {
    if (formulaire === 'lier' && (!this.procheChoisi || this.procheChoisi.libelle !== this.procheSaisi)) {
      return this.t('ecran.portail-de-l-usager.choisir-un-proche');
    }
    if (formulaire === 'inviter-proche' && !this.nomDuProche.trim()) {
      return this.t('ecran.portail-de-l-usager.nom-vide');
    }
    const { consultation, saisie, notifications } = this.portee;
    return consultation || saisie || notifications ? null : this.t('ecran.portail-de-l-usager.portee-vide');
  }

  private async lierLeProche(proche: Suggestion): Promise<void> {
    await this.service.lier(this.usager(), proche.valeur, { ...this.portee });
    this.formulaire.set(null);
    this.annoncer(this.t('ecran.portail-de-l-usager.proche-lie', { nom: proche.libelle }));
    await this.relire();
    this.focaliser('#titre-proches-lies');
  }

  private montrerLeCode(remise: InvitationRemise, qui: string): void {
    this.code.set({ remise, qui });
    this.annoncer(this.t('ecran.portail-de-l-usager.invitation-emise'));
    void this.relire();
    this.focaliser('#titre-code');
  }

  /** Un geste à la fois; un refus est présenté par l'intercepteur, la carte reste telle quelle. */
  private async agir(geste: () => Promise<void>): Promise<void> {
    this.enCours.set(true);
    try {
      await geste();
    } catch {
      // L'intercepteur annonce le refus traduit : consentement manquant, fiche archivée, invitation déjà active…
    } finally {
      this.enCours.set(false);
    }
  }

  private annoncer(message: string): void {
    this.annonce.set(message);
  }

  private async relire(): Promise<void> {
    await this.lire(this.usager());
  }

  private async lire(usager: string): Promise<void> {
    try {
      this.vue.set(await this.service.lire(usager));
      this.indisponible.set(false);
    } catch {
      // L'intercepteur l'a dit; la carte le redit sans rien montrer d'autre.
      this.indisponible.set(true);
    }
  }

  private focaliser(selecteur: string): void {
    afterNextRender(() => this.hote.nativeElement.querySelector<HTMLElement>(selecteur)?.focus(),
      { injector: this.injecteur });
  }
}
