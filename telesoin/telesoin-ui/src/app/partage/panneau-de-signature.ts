import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { Notifications } from '../noyau/notifications';
import {
  ActionDeSignature,
  ETAPES_EN_CLAIR,
  ETATS_EN_CLAIR,
  ServiceSignatures,
  VueActe,
  VueDuDocument,
  regleEnClair,
} from './service-signatures';

const MESSAGES: Readonly<Record<ActionDeSignature, string>> = {
  SIGNER: 'Document signé : son contenu est figé.',
  COSIGNER: 'Document cosigné.',
  APPROUVER: 'Document approuvé.',
};

/**
 * Le panneau « Signature » d'un document clinique (critère 4.8, ADR-0041) : où en est sa signature, ce
 * que la règle exige, les actes faits, et les gestes ouverts à la personne — signer son document,
 * cosigner ou approuver celui d'un autre, ou refuser en donnant un motif. Chaque acte passe par la
 * confirmation d'identité, que l'intercepteur ouvre lorsque le serveur l'exige, puis rejoue.
 */
@Component({
  selector: 'ts-panneau-de-signature',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  template: `
    <section class="panneau" [attr.aria-labelledby]="identifiantDuTitre()">
      <h4 [id]="identifiantDuTitre()">Signature</h4>
      <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
      @if (vue(); as lue) {
        <p class="etat"><strong>{{ etatEnClair(lue) }}</strong></p>
        <p class="meta">{{ regle(lue) }}</p>
        @if (lue.integre === false) {
          <p class="erreur" role="alert">
            Le contenu relu n’a plus l’empreinte signée : aucune décision ne peut s’y ajouter.
          </p>
        }
        @if (lue.actes.length > 0) {
          <ol class="actes">
            @for (acte of lue.actes; track acte.etape) {
              <li>{{ acteEnClair(acte) }}</li>
            }
          </ol>
        }
        @if (lue.empreinte) {
          <p class="meta empreinte">Empreinte SHA-256 du contenu signé : {{ lue.empreinte }}</p>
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
                {{ etape === 'COSIGNATURE' ? 'Refuser la cosignature' : 'Refuser l’approbation' }}
              </button>
            }
          </div>
        }
        @if (refusOuvert()) {
          <form class="formulaire" novalidate (ngSubmit)="refuser(lue)">
            <label [for]="identifiantDuMotif()">Motif du refus</label>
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
              <p class="erreur" role="alert" [id]="identifiantDuMotif() + '-erreur'">{{ erreur() }}</p>
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">Confirmer le refus</button>
              <button type="button" class="ts-bouton ts-bouton--discret" (click)="basculerLeRefus()">Annuler</button>
            </div>
          </form>
        }
      } @else if (indisponible()) {
        <p class="meta">L’état de signature de ce document n’a pas pu être lu.</p>
      } @else {
        <p class="meta">Lecture de l’état de signature…</p>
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
    .empreinte {
      font-family: var(--ts-police-chasse-fixe, monospace);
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
  private readonly notifications = inject(Notifications);

  protected readonly vue = signal<VueDuDocument | null>(null);
  protected readonly indisponible = signal(false);
  protected readonly refusOuvert = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly annonce = signal('');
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

  protected identifiantDuMotif(): string {
    return `motif-refus-${this.document()}`;
  }

  protected etatEnClair(vue: VueDuDocument): string {
    return ETATS_EN_CLAIR[vue.etat];
  }

  protected regle(vue: VueDuDocument): string {
    return regleEnClair(vue.regle);
  }

  protected acteEnClair(acte: VueActe): string {
    const issue = acte.issue === 'REFUSEE' ? 'refusée' : 'faite';
    const profession = acte.profession ? `, ${acte.profession}` : '';
    const motif = acte.motif ? ` — motif : ${acte.motif}` : '';
    return `${ETAPES_EN_CLAIR[acte.etape]} ${issue} par ${acte.nom} (${acte.qualite.libelle}${profession}), `
      + `le ${acte.leLocal} (heure de l’établissement)${motif}`;
  }

  protected libelle(action: ActionDeSignature): string {
    return { SIGNER: 'Signer le document', COSIGNER: 'Cosigner', APPROUVER: 'Approuver' }[action];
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
    await this.decider(() => this.service.agir(this.usager(), vue.type, vue.document, action), MESSAGES[action]);
  }

  protected async refuser(vue: VueDuDocument): Promise<void> {
    const etape = this.etapeRefusable(vue);
    const motif = this.motif.trim();
    if (!motif) {
      this.erreur.set('Indiquez le motif du refus : il dit à l’auteur quoi corriger.');
      return;
    }
    if (etape) {
      await this.decider(() => this.service.refuser(this.usager(), vue.type, vue.document, etape, motif),
        'Refus consigné : l’auteur corrigera son document par ajout.');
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
    this.notifications.succes(message);
    this.annonce.set(message);
  }

  private async charger(usager: string, type: string, document: string): Promise<void> {
    this.refusOuvert.set(false);
    try {
      this.vue.set(await this.service.document(usager, type, document));
      this.indisponible.set(false);
    } catch {
      this.vue.set(null);
      this.indisponible.set(true);
    }
  }
}
