import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { LibellesDeLInterface, libellesDeLEcran } from '../../noyau/libelles';
import { ChoixDeLaRemise } from './choix-de-la-remise';
import { LIBELLES_COMPTE_DU_PORTAIL } from './libelles-compte-du-portail';
import {
  CompteDuPortail,
  DemandeDeRemise,
  InvitationAuPortail,
  InvitationRemise,
  MotifDeSuspension,
  ServicePortailDeLUsager,
  VerificationDIdentite,
} from './service-portail-de-l-usager';

type Formulaire = 'reemettre' | 'reinitialiser';

/** Le bouton qui a ouvert chaque formulaire, où le focus revient à sa fermeture. */
const RETOUR_DU_FORMULAIRE: Readonly<Record<Formulaire, string>> = {
  'reemettre': '#compte-reemettre', 'reinitialiser': '#compte-reinitialiser',
};

/** La clé de libellé de chaque motif de suspension. */
const MOTIFS: Readonly<Record<MotifDeSuspension, 'fin-du-suivi' | 'deces' | 'fusion-de-dossiers' | 'inaptitude'>> = {
  FIN_DU_SUIVI: 'fin-du-suivi', DECES: 'deces', FUSION_DE_DOSSIERS: 'fusion-de-dossiers', INAPTITUDE: 'inaptitude',
};

/**
 * Le compte du portail de l'usager, au dossier, pour le personnel (US-645, ADR-0244) : son état, sa suspension et son
 * motif, la réémission de l'invitation — lien échu, code perdu, mot de passe oublié — et la réinitialisation du second
 * facteur, seulement après la vérification de l'identité en personne ou par les questions de récupération.
 *
 * <p>Le code d'une réémission n'est pas montré ici : il remonte au portail, qui le montre une seule fois, comme pour
 * une invitation. Les formulaires s'ouvrent dans le flux de la carte; aucune fenêtre ne recouvre la fiche.
 */
@Component({
  selector: 'ts-compte-du-portail',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ChoixDeLaRemise, DateRegionale, FormsModule],
  styles: `
    :host {
      display: block;
    }

    h3 {
      margin: var(--ts-espace-4) 0 var(--ts-espace-2);
      font-size: var(--ts-taille-m);
    }

    .aide,
    .vide {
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

    .suspension {
      margin: var(--ts-espace-2) 0;
      overflow-wrap: anywhere;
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
  `,
  template: `
    <h3 id="titre-compte-usager">{{ t('ecran.compte-du-portail.titre') }}</h3>
    @if (compte(); as ouvert) {
      <dl class="proprietes">
        <div>
          <dt>{{ t('ecran.compte-du-portail.identifiant') }}</dt>
          <dd>{{ ouvert.identifiant }}</dd>
        </div>
        <div>
          <dt>{{ t('ecran.compte-du-portail.etat') }}</dt>
          <dd><span [class]="'ts-badge ' + (ouvert.actif ? 'ts-badge--succes' : 'ts-badge--neutre')">{{ etatEnClair(ouvert) }}</span></dd>
        </div>
        <div>
          <dt>{{ t('ecran.compte-du-portail.second-facteur') }}</dt>
          <dd>{{ ouvert.secondFacteurConfigure ? t('ecran.compte-du-portail.second-facteur-configure') : t('ecran.compte-du-portail.second-facteur-absent') }}</dd>
        </div>
      </dl>
      @if (ouvert.suspension; as suspension) {
        <p class="suspension">
          <strong>{{ t('ecran.compte-du-portail.suspendu-depuis', { le: (suspension.depuis | date: 'medium'), motif: motifEnClair(suspension.motif) }) }}</strong>
        </p>
        <p class="aide">{{ aideDuMotif(suspension.motif) }}</p>
      }
    } @else {
      <p class="vide">{{ t('ecran.compte-du-portail.aucun-compte') }}</p>
    }

    @if (formulaire() === 'reemettre') {
      <form class="encadre" novalidate (ngSubmit)="reemettre()" aria-labelledby="titre-formulaire-reemettre"
            aria-describedby="precision-reemettre">
        <h3 id="titre-formulaire-reemettre" tabindex="-1">{{ t('ecran.compte-du-portail.titre-reemettre') }}</h3>
        <p id="precision-reemettre" class="aide">{{ t('ecran.compte-du-portail.precision-reemettre') }}</p>
        <ts-choix-de-la-remise identifiant="remise-reemission" [(remise)]="remise" />
        <div class="actions">
          <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="enCours()">
            {{ t('ecran.compte-du-portail.confirmer-reemettre') }}
          </button>
          <button type="button" class="ts-bouton" (click)="fermer()">{{ t('ecran.compte-du-portail.annuler') }}</button>
        </div>
      </form>
    } @else if (formulaire() === 'reinitialiser') {
      <form class="encadre" novalidate (ngSubmit)="reinitialiser()" aria-labelledby="titre-formulaire-reinitialiser"
            [attr.aria-describedby]="erreur() ? 'precision-reinitialiser erreur-reinitialiser' : 'precision-reinitialiser'">
        <h3 id="titre-formulaire-reinitialiser" tabindex="-1">{{ t('ecran.compte-du-portail.titre-reinitialiser') }}</h3>
        <p id="precision-reinitialiser" class="aide">{{ t('ecran.compte-du-portail.precision-reinitialiser') }}</p>
        <fieldset>
          <legend>{{ t('ecran.compte-du-portail.legende-verification') }}</legend>
          <label class="case">
            <input type="radio" name="verification" value="EN_PERSONNE" [checked]="verification() === 'EN_PERSONNE'"
                   (change)="choisir('EN_PERSONNE')" />
            {{ t('ecran.compte-du-portail.verification.en-personne') }}
          </label>
          <label class="case">
            <input type="radio" name="verification" value="QUESTIONS_VERIFIEES"
                   [checked]="verification() === 'QUESTIONS_VERIFIEES'" [disabled]="!compte()?.questionsDefinies"
                   [attr.aria-describedby]="compte()?.questionsDefinies ? null : 'aide-questions-absentes'"
                   (change)="choisir('QUESTIONS_VERIFIEES')" />
            {{ t('ecran.compte-du-portail.verification.questions') }}
          </label>
          @if (!compte()?.questionsDefinies) {
            <p id="aide-questions-absentes" class="aide">{{ t('ecran.compte-du-portail.aide-questions-absentes') }}</p>
          }
        </fieldset>
        @if (verification() === 'EN_PERSONNE') {
          <label class="case">
            <input type="checkbox" name="pieceVerifiee" [(ngModel)]="pieceVerifiee" />
            {{ t('ecran.compte-du-portail.piece-verifiee') }}
          </label>
        } @else {
          @if (enonces(); as lus) {
            @for (enonce of lus; track $index) {
              <div class="ts-champ">
                <label class="ts-champ__intitule" [for]="'reponse-' + $index">{{ enonce }}</label>
                <input [id]="'reponse-' + $index" class="ts-champ__controle" [name]="'reponse-' + $index" maxlength="200"
                       autocomplete="off" required [attr.aria-describedby]="'aide-reponse-' + $index"
                       [(ngModel)]="reponses[$index]" />
                <span [id]="'aide-reponse-' + $index" class="ts-champ__aide">{{ t('ecran.compte-du-portail.reponse') }}</span>
              </div>
            }
          } @else {
            <p class="aide">{{ t('ecran.compte-du-portail.chargement-questions') }}</p>
          }
        }
        @if (erreur(); as message) {
          <p id="erreur-reinitialiser" class="erreur" role="alert">{{ message }}</p>
        }
        <div class="actions">
          <button type="submit" class="ts-bouton ts-bouton--danger" [disabled]="enCours()">
            {{ t('ecran.compte-du-portail.confirmer-reinitialiser') }}
          </button>
          <button type="button" class="ts-bouton" (click)="fermer()">{{ t('ecran.compte-du-portail.annuler') }}</button>
        </div>
      </form>
    } @else if (peutReemettre() || peutReinitialiser()) {
      <div class="actions">
        @if (peutReemettre()) {
          <button id="compte-reemettre" type="button" class="ts-bouton" aria-describedby="aide-compte-reemettre"
                  (click)="ouvrir('reemettre')">
            {{ t('ecran.compte-du-portail.reemettre') }}
          </button>
        }
        @if (peutReinitialiser()) {
          <button id="compte-reinitialiser" type="button" class="ts-bouton" (click)="ouvrir('reinitialiser')">
            {{ t('ecran.compte-du-portail.reinitialiser') }}
          </button>
        }
      </div>
      @if (peutReemettre()) {
        <p id="aide-compte-reemettre" class="aide">{{ t('ecran.compte-du-portail.aide-reemettre') }}</p>
      }
    }
  `,
})
export class CompteDuPortailDeLUsager {
  protected readonly t = libellesDeLEcran(LIBELLES_COMPTE_DU_PORTAIL);
  private readonly service = inject(ServicePortailDeLUsager);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injecteur = inject(Injector);
  private readonly libelles = inject(LibellesDeLInterface);

  /** Identifiant de l'usager. */
  readonly usager = input.required<string>();
  /** Son compte ouvert, nul s'il n'en a pas. */
  readonly compte = input<CompteDuPortail | null>(null);
  /** Sa dernière invitation, nulle s'il n'a jamais été invité. */
  readonly invitation = input<InvitationAuPortail | null>(null);

  /** L'invitation réémise, que le portail montre une seule fois. */
  readonly reemise = output<InvitationRemise>();
  /** Le compte a changé : le portail relit. */
  readonly modifie = output<void>();
  /** Un résultat à annoncer dans la région polie du portail. */
  readonly annonce = output<string>();

  protected readonly formulaire = signal<Formulaire | null>(null);
  protected readonly verification = signal<VerificationDIdentite>('EN_PERSONNE');
  protected readonly enonces = signal<readonly string[] | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly enCours = signal(false);

  protected remise: DemandeDeRemise = this.remiseParDefaut();
  protected pieceVerifiee = false;
  protected reponses: string[] = [];

  /** Réémettre : un compte actif (mot de passe oublié), ou une invitation active ou échue (lien perdu ou échu). */
  protected readonly peutReemettre = computed(() => {
    const compte = this.compte();
    if (compte) {
      return compte.actif && !compte.suspension;
    }
    const etat = this.invitation()?.etat;
    return etat === 'ACTIVE' || etat === 'ECHUE';
  });

  /** Réinitialiser : un compte actif qui a un second facteur. */
  protected readonly peutReinitialiser = computed(() => {
    const compte = this.compte();
    return !!compte && compte.actif && !compte.suspension && compte.secondFacteurConfigure;
  });

  protected etatEnClair(compte: CompteDuPortail): string {
    if (compte.suspension) {
      return this.t('ecran.compte-du-portail.suspendu');
    }
    return compte.actif ? this.t('ecran.compte-du-portail.actif') : this.t('ecran.compte-du-portail.inactif');
  }

  protected motifEnClair(motif: MotifDeSuspension): string {
    return this.t(`ecran.compte-du-portail.motif.${MOTIFS[motif]}`);
  }

  protected aideDuMotif(motif: MotifDeSuspension): string {
    return this.t(`ecran.compte-du-portail.aide.${MOTIFS[motif]}`);
  }

  protected ouvrir(formulaire: Formulaire): void {
    this.formulaire.set(formulaire);
    this.erreur.set(null);
    this.remise = this.remiseParDefaut();
    this.pieceVerifiee = false;
    this.reponses = [];
    this.enonces.set(null);
    this.verification.set('EN_PERSONNE');
    this.focaliser(formulaire === 'reemettre' ? '#titre-formulaire-reemettre' : '#titre-formulaire-reinitialiser');
  }

  protected fermer(): void {
    const ferme = this.formulaire() ?? 'reemettre';
    this.formulaire.set(null);
    this.erreur.set(null);
    this.focaliser(RETOUR_DU_FORMULAIRE[ferme]);
  }

  /** Choisir les questions les lit, une seule fois par ouverture du formulaire. */
  protected async choisir(verification: VerificationDIdentite): Promise<void> {
    this.verification.set(verification);
    this.erreur.set(null);
    if (verification === 'EN_PERSONNE' || this.enonces()) {
      return;
    }
    try {
      const lus = await this.service.questions(this.usager());
      this.reponses = lus.map(() => '');
      this.enonces.set(lus);
    } catch {
      // L'intercepteur annonce le refus; on revient à la vérification en personne.
      this.verification.set('EN_PERSONNE');
    }
  }

  protected async reemettre(): Promise<void> {
    await this.agir(async () => {
      const remise = await this.service.reemettre(this.usager(), this.remise);
      this.formulaire.set(null);
      this.reemise.emit(remise);
    });
  }

  protected async reinitialiser(): Promise<void> {
    const manque = this.manque();
    this.erreur.set(manque);
    if (manque) {
      return;
    }
    const parQuestions = this.verification() === 'QUESTIONS_VERIFIEES';
    await this.agir(async () => {
      await this.service.reinitialiserLeSecondFacteur(this.usager(), {
        verification: this.verification(),
        pieceVerifiee: !parQuestions && this.pieceVerifiee,
        reponses: parQuestions ? this.reponses.map((reponse) => reponse.trim()) : null,
      });
      this.formulaire.set(null);
      this.annonce.emit(this.t('ecran.compte-du-portail.second-facteur-reinitialise'));
      this.modifie.emit();
      this.focaliser('#titre-compte-usager');
    });
  }

  private manque(): string | null {
    if (this.verification() === 'EN_PERSONNE') {
      return this.pieceVerifiee ? null : this.t('ecran.compte-du-portail.piece-non-attestee');
    }
    const lues = this.enonces();
    return lues && lues.length > 0 && this.reponses.every((reponse) => reponse.trim())
      ? null : this.t('ecran.compte-du-portail.reponses-vides');
  }

  /** Un geste à la fois; un refus est présenté par l'intercepteur, le formulaire reste ouvert. */
  private async agir(geste: () => Promise<void>): Promise<void> {
    this.enCours.set(true);
    try {
      await geste();
    } catch {
      // L'intercepteur annonce le refus traduit : compte suspendu, identité non vérifiée…
    } finally {
      this.enCours.set(false);
    }
  }

  /** À l'écran, messages dans la langue de l'interface : le personnel choisit autrement au besoin. */
  private remiseParDefaut(): DemandeDeRemise {
    return { canalDuLien: 'EN_PERSONNE', canalDuCode: 'EN_PERSONNE',
      langue: this.libelles.langueServie() === 'en' ? 'en-CA' : 'fr-CA' };
  }

  private focaliser(selecteur: string): void {
    afterNextRender(() => this.hote.nativeElement.querySelector<HTMLElement>(selecteur)?.focus(),
      { injector: this.injecteur });
  }
}
