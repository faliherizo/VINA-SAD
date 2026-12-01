import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { libellesDeLEcran, Traduction } from '../noyau/libelles';
import { Notifications } from '../noyau/notifications';
import { CleDeLaVerification, LIBELLES_DE_LA_VERIFICATION } from './libelles-de-la-verification';
import {
  ActionDeSignature,
  ETAPES_EN_CLAIR,
  ETATS_EN_CLAIR,
  EtapeDeSignature,
  ServiceSignatures,
  VueActe,
  VueEtapeDuCircuit,
  etapeEnClair,
  VueDeLaSession,
  VueDeLaVerification,
  VueDuDocument,
  VueDuSceau,
  regleEnClair,
} from './service-signatures';
import { LIBELLES_PANNEAU_DE_SIGNATURE } from './libelles-panneau-de-signature';
import { LIBELLES_SERVICE_SIGNATURES } from './libelles-service-signatures';
import { AnnonceDuRefus } from '../noyau/annonce-du-refus';
import { FenetreDeSignaturePersonnelle } from './fenetre-de-signature-personnelle';
import { LIBELLES_SIGNATURE_PERSONNELLE } from './libelles-signature-personnelle';

const MESSAGES = (traduire: Traduction<keyof typeof LIBELLES_PANNEAU_DE_SIGNATURE>): Readonly<Record<ActionDeSignature, string>> => ({
  get SIGNER() { return traduire('ecran.panneau-de-signature.document-signe-son-contenu-est-fige'); },
  get COSIGNER() { return traduire('ecran.panneau-de-signature.document-cosigne'); },
  get APPROUVER() { return traduire('ecran.panneau-de-signature.document-approuve'); },
});

const ACTION_DE_L_ETAPE: Readonly<Record<EtapeDeSignature, ActionDeSignature>> = {
  SIGNATURE: 'SIGNER', COSIGNATURE: 'COSIGNER', APPROBATION: 'APPROUVER',
};

/**
 * Le panneau « Signature » d'un document clinique (critère 4.8, ADR-0041) : où en est sa signature, ce
 * que la règle exige, les actes faits, et les gestes ouverts à la personne — signer son document,
 * cosigner ou approuver celui d'un autre, ou refuser en donnant un motif. Chaque acte passe par la
 * confirmation d'identité, que l'intercepteur ouvre lorsque le serveur l'exige, puis rejoue. Un document signé se
 * vérifie : l'empreinte est recalculée et chaque sceau électronique vérifié par son fournisseur (ADR-0093).
 */
@Component({
  selector: 'ts-panneau-de-signature',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, FormsModule, FenetreDeSignaturePersonnelle],
  template: `
    <section class="panneau" [attr.aria-labelledby]="identifiantDuTitre()">
      <h4 [id]="identifiantDuTitre()">{{ t('ecran.panneau-de-signature.signature') }}</h4>
      <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
      @if (vue(); as lue) {
        <p class="etat"><strong>{{ etatEnClair(lue) }}</strong></p>
        <p class="meta">{{ regle(lue) }}</p>
        @if (lue.integre === false) {
          <p class="erreur" role="alert">
            {{ t('ecran.panneau-de-signature.le-contenu-relu-n-a-plus-l-empreinte-signee') }}
          </p>
        }
        @if (lue.circuit; as circuit) {
          @if (circuit.etapes.length > 0) {
            <ol class="actes circuit" [attr.aria-label]="t('ecran.panneau-de-signature.circuit-de-signatures')">
              @for (etape of circuit.etapes; track etape.rang) {
                <li>{{ etapeDuCircuitEnClair(etape) }}</li>
              }
            </ol>
          }
          @if (circuit.remplace) {
            <p class="meta remplace">{{ t('ecran.panneau-de-signature.version-remplacee-circuit-interrompu') }}</p>
          }
        }
        @if (lue.actes.length > 0) {
          <ol class="actes">
            @for (acte of lue.actes; track $index) {
              <li>{{ acteEnClair(acte) }}</li>
            }
          </ol>
        }
        @if (lue.empreinte) {
          <p class="meta empreinte">{{ t('ecran.panneau-de-signature.empreinte-sha-256-du-contenu-signe', { empreinte: lue.empreinte }) }}</p>
          <div class="actions">
            <button type="button" class="ts-bouton" [disabled]="enVerification()" (click)="verifier(lue)">
              {{ t('signature.verification.bouton') }}
            </button>
          </div>
        }
        @if (verification(); as rapport) {
          <div class="verification">
            <h5 [id]="identifiantDeLaVerification()">{{ t('signature.verification.titre') }}</h5>
            <p [class.erreur]="!rapport.contenuIntegre">
              <strong>{{ t(rapport.contenuIntegre ? 'signature.verification.integre' : 'signature.verification.modifie') }}</strong>
            </p>
            <p class="meta empreinte">
              {{ t('signature.verification.empreinte', { empreinte: rapport.empreinteRecalculee }) }}
            </p>
            <ul class="actes">
              @for (sceau of rapport.sceaux; track $index) {
                <li>{{ sceauEnClair(sceau) }}</li>
              }
            </ul>
          </div>
        } @else if (verificationEchouee()) {
          <p class="erreur">{{ t('signature.verification.indisponible') }}</p>
        }
        @if (lue.signaturePersonnelle?.exigee) {
          <p class="meta">{{ t('signature.personnelle.exigee', { niveau: lue.signaturePersonnelle?.niveau ?? '' }) }}</p>
        }
        @if (lue.signaturePersonnelle?.derniere?.etat === 'SIGNEE') {
          <div class="actions">
            <p class="meta">{{ t('signature.personnelle.a-consigner') }}</p>
            <button type="button" class="ts-bouton ts-bouton--principal" (click)="consignerLaSignaturePersonnelle(lue)">
              {{ t('signature.personnelle.consigner') }}
            </button>
          </div>
        }
        @if (lue.actions.length > 0) {
          <div class="actions">
            @for (action of lue.actions; track action) {
              <button type="button" class="ts-bouton ts-bouton--principal" (click)="agir(lue, action)">
                {{ libelle(action) }}
              </button>
            }
            @if (etapeRefusable(lue); as etape) {
              <button
                type="button"
                class="ts-bouton"
                [attr.aria-expanded]="refusOuvert()"
                (click)="basculerLeRefus()"
              >
                {{ t(etape === 'COSIGNATURE' ? 'ecran.panneau-de-signature.refuser-la-cosignature' : 'ecran.panneau-de-signature.refuser-l-approbation') }}
              </button>
            }
          </div>
        }
        @if (refusOuvert()) {
          <form class="formulaire" novalidate (ngSubmit)="refuser(lue)">
            <label [for]="identifiantDuMotif()">{{ t('ecran.panneau-de-signature.motif-du-refus') }}</label>
            <textarea
              [id]="identifiantDuMotif()"
              class="ts-champ__controle"
              name="motif"
              rows="2"
              maxlength="1000"
              [attr.aria-describedby]="erreur() ? identifiantDuMotif() + '-erreur' : null"
              [(ngModel)]="motif"
            ></textarea>
            @if (erreur()) {
              <p class="erreur" role="alert" [id]="identifiantDuMotif() + '-erreur'" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.panneau-de-signature.confirmer-le-refus') }}</button>
              <button type="button" class="ts-bouton ts-bouton--discret" (click)="basculerLeRefus()">{{ t('ecran.panneau-de-signature.annuler') }}</button>
            </div>
          </form>
        }
        @if (sessionPersonnelle(); as session) {
          <ts-fenetre-de-signature-personnelle
            [usager]="usager()"
            [type]="lue.type"
            [document]="lue.document"
            [session]="session"
            (conclue)="signatureConclue($event, session)"
            (abandonnee)="signatureAbandonnee()"
          />
        }
      } @else if (indisponible()) {
        <p class="meta">{{ t('ecran.panneau-de-signature.l-etat-de-signature-de-ce-document-n-a-pas-pu') }}</p>
      } @else {
        <p class="meta">{{ t('ecran.panneau-de-signature.lecture-de-l-etat-de-signature') }}</p>
      }
    </section>
  `,
  styles: `
    .panneau {
      display: grid;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-4);
      padding: var(--ts-espace-4);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }
    h4 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }
    .etat,
    .meta,
    .erreur {
      margin: 0;
      overflow-wrap: anywhere;
    }
    .meta {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }
    .remplace {
      font-weight: var(--ts-graisse-moyenne);
    }
    .empreinte {
      font-family: var(--ts-police-chiffres);
    }
    .erreur {
      color: var(--ts-critique);
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }
    .actes {
      margin: 0;
      padding-left: var(--ts-espace-5);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }
    .verification {
      display: grid;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
    }
    .verification h5 {
      margin: 0;
      font-size: var(--ts-taille-s);
    }
    .verification p {
      margin: 0;
      overflow-wrap: anywhere;
    }
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }
    .formulaire {
      display: grid;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-3);
      border: 1px dashed var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
    }
    .formulaire label {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }
  `,
})
export class PanneauDeSignature {
  readonly usager = input.required<string>();
  readonly type = input.required<string>();
  readonly document = input.required<string>();

  private readonly service = inject(ServiceSignatures);
  protected readonly t = libellesDeLEcran({ ...LIBELLES_DE_LA_VERIFICATION, ...LIBELLES_PANNEAU_DE_SIGNATURE,
    ...LIBELLES_SERVICE_SIGNATURES, ...LIBELLES_SIGNATURE_PERSONNELLE });
  private readonly notifications = inject(Notifications);

  protected readonly vue = signal<VueDuDocument | null>(null);
  protected readonly indisponible = signal(false);
  protected readonly refusOuvert = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly annonce = signal('');
  protected readonly verification = signal<VueDeLaVerification | null>(null);
  protected readonly enVerification = signal(false);
  protected readonly verificationEchouee = signal(false);
  /** La session de VinaSign affichée, quand l'établissement exige la signature personnelle (ADR-0126). */
  protected readonly sessionPersonnelle = signal<VueDeLaSession | null>(null);
  protected motif = '';

  constructor() {
    effect(() => {
      const [usager, type, document] = [this.usager(), this.type(), this.document()];
      void this.charger(usager, type, document);
    });
  }

  protected identifiantDuTitre(): string {
    return `signature-${this.type()}-${this.document()}`;
  }

  protected identifiantDeLaVerification(): string {
    return `verification-${this.type()}-${this.document()}`;
  }

  /** Le verdict d'un sceau, dit en clair : valide, invalide, ou absent; puis ce que le fournisseur atteste. */
  protected sceauEnClair(sceau: VueDuSceau): string {
    const parametres = { etape: ETAPES_EN_CLAIR(this.t)[sceau.etape], nom: sceau.nom };
    if (!sceau.fournisseur) {
      return this.t('signature.verification.sans-sceau', parametres);
    }
    const fournisseur = this.fournisseurEnClair(sceau.fournisseur);
    const verdict = sceau.valide
      ? this.t('signature.verification.sceau-valide', { ...parametres, fournisseur, le: sceau.scelleLeLocal ?? '' })
      : this.t('signature.verification.sceau-invalide', { ...parametres, fournisseur });
    const attestations = [
      sceau.horodatageLocal ? this.t('signature.verification.horodatage', { horodatage: sceau.horodatageLocal }) : null,
      sceau.signataire ? this.t('signature.verification.certificat', { signataire: sceau.signataire }) : null,
      sceau.niveau ? this.t('signature.verification.niveau', { niveau: sceau.niveau }) : null,
      sceau.personnelle ? this.t('signature.personnelle.preuve', {
        fournisseur: this.fournisseurEnClair(sceau.personnelle.fournisseur), signeeLe: sceau.personnelle.signeeLeLocal,
        enveloppe: sceau.personnelle.enveloppe, niveau: sceau.personnelle.niveau,
        methodes: sceau.personnelle.methodes.join(' + ') || '—', authentifieeA: sceau.personnelle.authentifieeALocal,
      }) : null,
    ].filter((partie): partie is string => partie !== null);
    return [verdict, ...attestations].join('; ');
  }

  private fournisseurEnClair(code: string): string {
    const cle = `signature.verification.fournisseur.${code}`;
    return cle in LIBELLES_DE_LA_VERIFICATION ? this.t(cle as CleDeLaVerification) : code;
  }

  protected async verifier(vue: VueDuDocument): Promise<void> {
    this.enVerification.set(true);
    this.verificationEchouee.set(false);
    this.annonce.set(this.t('signature.verification.en-cours'));
    try {
      const rapport = await this.service.verifier(this.usager(), vue.type, vue.document);
      this.verification.set(rapport);
      this.annonce.set(this.t(rapport.contenuIntegre ? 'signature.verification.annonce-valide'
        : 'signature.verification.annonce-invalide'));
    } catch {
      // Fournisseur injoignable (503) : l'intercepteur l'annonce, le panneau le dit sur place.
      this.verification.set(null);
      this.verificationEchouee.set(true);
      this.annonce.set(this.t('signature.verification.indisponible'));
    } finally {
      this.enVerification.set(false);
    }
  }

  protected identifiantDuMotif(): string {
    return `motif-refus-${this.document()}`;
  }

  protected etatEnClair(vue: VueDuDocument): string {
    return ETATS_EN_CLAIR(this.t)[vue.etat];
  }

  protected regle(vue: VueDuDocument): string {
    return regleEnClair(vue.regle, this.t);
  }

  /** Une étape du circuit du document, son avancement et son état dits en clair, sans dépendre de la couleur. */
  protected etapeDuCircuitEnClair(etape: VueEtapeDuCircuit): string {
    const etat = {
      FAITE: this.t('ecran.panneau-de-signature.etape-faite'),
      OUVERTE: this.t('ecran.panneau-de-signature.etape-ouverte'),
      A_VENIR: this.t('ecran.panneau-de-signature.etape-a-venir'),
      INTERROMPUE: this.t('ecran.panneau-de-signature.etape-interrompue'),
    }[etape.etat];
    return this.t('ecran.panneau-de-signature.etape-du-circuit', {
      etape: etapeEnClair(etape, this.t), obtenues: etape.obtenues, requises: etape.signaturesRequises, etat,
    });
  }

  protected acteEnClair(acte: VueActe): string {
    const issue = this.t(acte.issue === 'REFUSEE' ? 'ecran.panneau-de-signature.refusee' : 'ecran.panneau-de-signature.faite');
    const profession = acte.profession ? `, ${acte.profession}` : '';
    const motif = acte.motif ? (' ' + this.t('ecran.panneau-de-signature.motif', { motif: acte.motif })) : '';
    const texte = this.t('ecran.panneau-de-signature.par-le-heure-de-l-etablissement', { etape: ETAPES_EN_CLAIR(this.t)[acte.etape], issue, acte: acte.nom, qualite: acte.qualite.libelle, profession, leLocal: acte.leLocal, motif });
    return acte.rang ? `${texte} ${this.t('ecran.panneau-de-signature.a-l-etape-du-circuit', { rang: acte.rang })}` : texte;
  }

  protected libelle(action: ActionDeSignature): string {
    return { SIGNER: this.t('ecran.panneau-de-signature.signer-le-document'), COSIGNER: this.t('ecran.panneau-de-signature.cosigner'), APPROUVER: this.t('ecran.panneau-de-signature.approuver') }[action];
  }

  /** La décision qui peut se refuser : celle que la personne peut prendre. */
  protected etapeRefusable(vue: VueDuDocument): 'COSIGNATURE' | 'APPROBATION' | null {
    if (vue.actions.includes('COSIGNER')) {
      return 'COSIGNATURE';
    }
    return vue.actions.includes('APPROUVER') ? 'APPROBATION' : null;
  }

  protected basculerLeRefus(): void {
    this.motif = '';
    this.erreur.set(null);
    this.refusOuvert.set(!this.refusOuvert());
  }

  protected async agir(vue: VueDuDocument, action: ActionDeSignature): Promise<void> {
    if (vue.signaturePersonnelle?.exigee) {
      await this.ouvrirLaSignaturePersonnelle(vue, action);
      return;
    }
    await this.decider(() => this.service.agir(this.usager(), vue.type, vue.document, action), MESSAGES(this.t)[action]);
  }

  /**
   * L'établissement exige la signature personnelle (ADR-0126) : la session de VinaSign s'ouvre après la confirmation
   * d'identité que l'intercepteur demande — celle que Télésoin atteste à VinaSign —, puis s'affiche en fenêtre.
   */
  private async ouvrirLaSignaturePersonnelle(vue: VueDuDocument, action: ActionDeSignature): Promise<void> {
    const etape: EtapeDeSignature = ({ SIGNER: 'SIGNATURE', COSIGNER: 'COSIGNATURE', APPROUVER: 'APPROBATION' } as const)[action];
    try {
      this.sessionPersonnelle.set(await this.service.ouvrirSignaturePersonnelle(this.usager(), vue.type, vue.document,
        etape));
    } catch {
      // Confirmation d'identité abandonnée, VinaSign injoignable ou attestation refusée : l'intercepteur le présente.
    }
  }

  protected signatureConclue(vue: VueDuDocument, session: VueDeLaSession): void {
    this.sessionPersonnelle.set(null);
    this.verification.set(null);
    this.vue.set(vue);
    const message = MESSAGES(this.t)[ACTION_DE_L_ETAPE[session.etape]];
    this.notifications.succes(message);
    this.annonce.set(message);
  }

  protected async signatureAbandonnee(): Promise<void> {
    this.sessionPersonnelle.set(null);
    await this.charger(this.usager(), this.type(), this.document());
  }

  /** La signature est faite chez VinaSign, la fenêtre a été fermée avant la consignation : on la consigne. */
  protected async consignerLaSignaturePersonnelle(vue: VueDuDocument): Promise<void> {
    const derniere = vue.signaturePersonnelle?.derniere;
    if (derniere) {
      await this.decider(() => this.service.conclureSignaturePersonnelle(this.usager(), vue.type, vue.document,
        derniere.enveloppe), MESSAGES(this.t)[ACTION_DE_L_ETAPE[derniere.etape]]);
    }
  }

  protected async refuser(vue: VueDuDocument): Promise<void> {
    const etape = this.etapeRefusable(vue);
    const motif = this.motif.trim();
    if (!motif) {
      this.erreur.set(this.t('ecran.panneau-de-signature.indiquez-le-motif-du-refus-il-dit-a-l-auteur'));
      return;
    }
    if (etape) {
      await this.decider(() => this.service.refuser(this.usager(), vue.type, vue.document, etape, motif),
        this.t('ecran.panneau-de-signature.refus-consigne-l-auteur-corrigera-son-document'));
    }
  }

  private async decider(geste: () => Promise<VueDuDocument>, message: string): Promise<void> {
    try {
      this.vue.set(await geste());
    } catch {
      // Confirmation d'identité abandonnée, ou document décidé entre-temps : l'intercepteur le présente.
      return;
    }
    this.refusOuvert.set(false);
    this.verification.set(null);
    this.notifications.succes(message);
    this.annonce.set(message);
  }

  private async charger(usager: string, type: string, document: string): Promise<void> {
    this.refusOuvert.set(false);
    this.verification.set(null);
    this.verificationEchouee.set(false);
    try {
      this.vue.set(await this.service.document(usager, type, document));
      this.indisponible.set(false);
    } catch {
      this.vue.set(null);
      this.indisponible.set(true);
    }
  }
}
