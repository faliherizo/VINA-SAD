import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { Notifications } from '../../noyau/notifications';
import { ServiceSignatures, VueDesRegles, VueRegle, regleEnClair } from '../../partage/service-signatures';
import { STYLES_SIGNATURES } from './styles-signatures';

interface Saisie {
  type: string;
  enVigueurLe: string;
  signatureRequise: boolean;
  roleCosignataire: string;
  roleApprobateur: string;
  motif: string;
}

/**
 * Règles de signature de l'établissement (critère 4.8 du Devis, ADR-0041) : pour chaque type de document,
 * la règle en vigueur et ses versions datées, et la publication d'une version nouvelle — signature
 * requise, rôle qui cosigne, rôle qui approuve. Rien ne se modifie; une version ne s'applique jamais
 * avant aujourd'hui.
 */
@Component({
  selector: 'ts-regles-de-signature',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  styles: STYLES_SIGNATURES,
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Règles de signature</h1>
        <p class="ts-entete-page__precision">
          Ce que chaque type de document exige : la signature de son auteur, puis la cosignature et
          l’approbation par un rôle de l’établissement. Chaque publication ajoute une version datée.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (regles(); as lues) {
      <section class="ts-carte" aria-labelledby="titre-regles">
        <div class="ts-carte__entete">
          <h2 id="titre-regles">Règles en vigueur</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste">
            @for (type of lues.types; track type.code) {
              <li class="ligne">
                <div class="ligne__principal">
                  <h3 class="ligne__titre">{{ type.libelle }}</h3>
                  <p class="ligne__meta">{{ enClair(type.enVigueur) }}</p>
                  @if (type.versions.length > 0) {
                    <ol class="versions" [attr.aria-label]="'Versions de la règle — ' + type.libelle">
                      @for (version of type.versions; track version.version) {
                        <li>
                          Version {{ version.version }}, en vigueur le {{ version.enVigueurLe }} — {{ enClair(version) }}
                          @if (version.publication; as publication) {
                            Publiée par {{ publication.par }} le {{ publication.leLocal }} : {{ publication.motif }}
                          }
                        </li>
                      }
                    </ol>
                  }
                </div>
              </li>
            }
          </ul>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-publier">
        <div class="ts-carte__entete">
          <h2 id="titre-publier">Publier une version</h2>
        </div>
        <div class="ts-carte__corps">
          <form class="formulaire" novalidate (ngSubmit)="publier()">
            <div class="champ">
              <label for="regle-type">Type de document</label>
              <select id="regle-type" class="ts-champ__controle" name="type" [(ngModel)]="saisie.type">
                @for (type of lues.types; track type.code) {
                  <option [value]="type.code">{{ type.libelle }}</option>
                }
              </select>
            </div>
            <div class="champ">
              <label for="regle-date">Date d’entrée en vigueur</label>
              <input id="regle-date" class="ts-champ__controle" type="date" name="enVigueurLe" [min]="lues.aujourdHui"
                     aria-describedby="regle-date-aide" [(ngModel)]="saisie.enVigueurLe" />
              <p class="aide" id="regle-date-aide">Aujourd’hui ou plus tard : une règle ne s’applique pas rétroactivement.</p>
            </div>
            <label class="case champ--large">
              <input type="checkbox" name="signatureRequise" [(ngModel)]="saisie.signatureRequise" />
              Signature de l’auteur requise
            </label>
            <div class="champ">
              <label for="regle-cosignataire">Rôle qui cosigne</label>
              <select id="regle-cosignataire" class="ts-champ__controle" name="roleCosignataire"
                      [(ngModel)]="saisie.roleCosignataire">
                <option value="">Aucune cosignature</option>
                @for (role of lues.roles; track role.code) {
                  <option [value]="role.code">{{ role.libelle }}</option>
                }
              </select>
            </div>
            <div class="champ">
              <label for="regle-approbateur">Rôle qui approuve</label>
              <select id="regle-approbateur" class="ts-champ__controle" name="roleApprobateur"
                      [(ngModel)]="saisie.roleApprobateur">
                <option value="">Aucune approbation</option>
                @for (role of lues.roles; track role.code) {
                  <option [value]="role.code">{{ role.libelle }}</option>
                }
              </select>
            </div>
            <div class="champ champ--large">
              <label for="regle-motif">Motif du changement</label>
              <textarea id="regle-motif" class="ts-champ__controle" name="motif" rows="2" maxlength="500"
                        [attr.aria-describedby]="erreur() ? 'regle-erreur' : null" [(ngModel)]="saisie.motif"></textarea>
            </div>
            @if (erreur()) {
              <p class="erreur champ--large" id="regle-erreur" role="alert">{{ erreur() }}</p>
            }
            <div class="actions champ--large">
              <button type="submit" class="ts-bouton ts-bouton--principal">Publier la version</button>
            </div>
          </form>
        </div>
      </section>
    } @else if (illisibles()) {
      <p class="vide">Les règles de signature n’ont pas pu être lues.</p>
    } @else {
      <p class="vide">Lecture des règles…</p>
    }
  `,
})
export class ReglesDeSignature {
  private readonly service = inject(ServiceSignatures);
  private readonly notifications = inject(Notifications);

  protected readonly regles = signal<VueDesRegles | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly annonce = signal('');
  protected readonly illisibles = signal(false);
  protected saisie: Saisie = vierge('', '');

  constructor() {
    void this.charger();
  }

  protected enClair(regle: VueRegle | null): string {
    return regleEnClair(regle);
  }

  protected async publier(): Promise<void> {
    const message = this.verifier();
    if (message) {
      this.erreur.set(message);
      return;
    }
    this.erreur.set(null);
    try {
      this.regles.set(await this.service.publier({
        type: this.saisie.type,
        enVigueurLe: this.saisie.enVigueurLe,
        signatureRequise: this.saisie.signatureRequise,
        roleCosignataire: this.saisie.roleCosignataire || null,
        roleApprobateur: this.saisie.roleApprobateur || null,
        motif: this.saisie.motif.trim(),
      }));
    } catch {
      // Confirmation d'identité abandonnée ou règle refusée : l'intercepteur le présente.
      return;
    }
    const publie = 'Version publiée : elle s’appliquera aux documents signés à compter de sa date.';
    this.notifications.succes(publie);
    this.annonce.set(publie);
    this.saisie = vierge(this.saisie.type, this.regles()?.aujourdHui ?? '');
  }

  private verifier(): string | null {
    if (!this.saisie.enVigueurLe) {
      return 'Indiquez la date d’entrée en vigueur.';
    }
    if (!this.saisie.signatureRequise && (this.saisie.roleCosignataire || this.saisie.roleApprobateur)) {
      return 'Une cosignature ou une approbation suit la signature de l’auteur : cochez « Signature de l’auteur requise ».';
    }
    return this.saisie.motif.trim() ? null : 'Indiquez le motif du changement.';
  }

  private async charger(): Promise<void> {
    try {
      const lues = await this.service.regles();
      this.regles.set(lues);
      this.saisie = vierge(lues.types[0]?.code ?? '', lues.aujourdHui);
    } catch {
      this.illisibles.set(true);
    }
  }
}

function vierge(type: string, aujourdHui: string): Saisie {
  return { type, enVigueurLe: aujourdHui, signatureRequise: true, roleCosignataire: '', roleApprobateur: '', motif: '' };
}
