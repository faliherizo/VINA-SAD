import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { Notifications } from '../../noyau/notifications';
import {
  AU_PLUS_D_ETAPES,
  AU_PLUS_DE_SIGNATURES,
  ETAPES_EN_CLAIR,
  NatureDeLEtape,
  NatureDuGroupe,
  NouvelleEtape,
  ServiceSignatures,
  VueDeLaDeclinaison,
  VueDesRegles,
  VueDuType,
  VueRegle,
  regleEnClair,
} from '../../partage/service-signatures';
import { STYLES_SIGNATURES } from './styles-signatures';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_REGLES_DE_SIGNATURE } from './libelles-regles-de-signature';
import { LIBELLES_SERVICE_SIGNATURES } from '../../partage/libelles-service-signatures';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';

/** Une étape du circuit en cours de saisie; `cle` ne sert qu'à suivre la ligne quand elle change de rang. */
interface SaisieDEtape {
  readonly cle: number;
  nature: NatureDeLEtape;
  /** Le groupe, sous la forme « ROLE:code » ou « EQUIPE:identifiant »; vide tant qu'il n'est pas choisi. */
  groupe: string;
  signaturesRequises: number;
}

interface Saisie {
  type: string;
  /** « * » pour la règle générale du type, ou le code d'une déclinaison (type de plan). */
  declinaison: string;
  enVigueurLe: string;
  signatureRequise: boolean;
  etapes: SaisieDEtape[];
  motif: string;
}

const GENERALE = '*';

/**
 * La matrice des signatures de l'établissement (critère 4.8 du Devis, ADR-0041; addenda 1 Q18 et Q25, ADR-0173) :
 * pour chaque type de document, la règle générale et, pour une version de plan, une règle par type de plan (PI, PSI,
 * PTI…), chacune avec sa version en vigueur et ses versions datées; et la publication d'une version nouvelle — un
 * circuit d'étapes ordonnées, confiées chacune à un rôle ou à une équipe, avec le nombre de signatures attendues.
 * Rien ne se modifie; une version ne s'applique jamais avant aujourd'hui.
 */
@Component({
  selector: 'ts-regles-de-signature',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, FormsModule],
  styles: [STYLES_SIGNATURES, `
    .cases {
      list-style: none;
      margin: var(--ts-espace-2) 0 0;
      padding: 0;
      display: grid;
      gap: var(--ts-espace-2);
    }
    .case-de-matrice {
      padding: var(--ts-espace-2) var(--ts-espace-3);
      border-left: 3px solid var(--ts-bordure-forte);
      min-width: 0;
    }
    .case-de-matrice h4 {
      margin: 0;
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-forte);
      overflow-wrap: anywhere;
    }
    .circuit {
      grid-column: 1 / -1;
      margin: 0;
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      min-width: 0;
    }
    .circuit legend {
      padding: 0 var(--ts-espace-1);
      font-weight: var(--ts-graisse-forte);
    }
    .etapes {
      list-style: none;
      margin: var(--ts-espace-3) 0;
      padding: 0;
      display: grid;
      gap: var(--ts-espace-3);
    }
    .etape {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 12rem), 1fr));
      gap: var(--ts-espace-2) var(--ts-espace-3);
      align-items: end;
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
    }
    .etape h4 {
      grid-column: 1 / -1;
      margin: 0;
      font-size: var(--ts-taille-s);
    }
    .etape .actions {
      grid-column: 1 / -1;
    }
    /* « Aucune étape » puis « Ajouter une étape » : le texte touchait le bouton (ADR-0146). */
    .vide + .actions {
      margin-top: var(--ts-espace-3);
    }
    .ts-bouton {
      min-height: 44px;
    }
  `],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.regles-de-signature.regles-de-signature') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.regles-de-signature.ce-que-chaque-type-de-document-exige') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (regles(); as lues) {
      <section class="ts-carte" aria-labelledby="titre-regles">
        <div class="ts-carte__entete">
          <h2 id="titre-regles">{{ t('ecran.regles-de-signature.regles-en-vigueur') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste">
            @for (type of lues.types; track type.code) {
              <li class="ligne">
                <div class="ligne__principal">
                  <h3 class="ligne__titre">{{ type.libelle }}</h3>
                  <ul class="cases" [attr.aria-label]="t('ecran.regles-de-signature.cases-du-type', { type: type.libelle })">
                    <li class="case-de-matrice">
                      <h4>{{ t('ecran.regles-de-signature.regle-generale') }}</h4>
                      <p class="ligne__meta">{{ enClair(type.enVigueur) }}</p>
                      @if (type.versions.length > 0) {
                        <ol class="versions" [attr.aria-label]="t('ecran.regles-de-signature.versions-de-la-regle', { type: type.libelle })">
                          @for (version of type.versions; track version.version) {
                            <li>{{ versionEnClair(version) }}</li>
                          }
                        </ol>
                      }
                    </li>
                    @for (declinaison of type.declinaisons ?? []; track declinaison.code) {
                      <li class="case-de-matrice">
                        <h4>{{ nomDeLaCase(declinaison) }}</h4>
                        <p class="ligne__meta">
                          {{ declinaison.enVigueur ? enClair(declinaison.enVigueur) : t('ecran.regles-de-signature.sans-regle-propre') }}
                        </p>
                        @if (declinaison.versions.length > 0) {
                          <ol class="versions" [attr.aria-label]="t('ecran.regles-de-signature.versions-de-la-regle', { type: declinaison.libelle })">
                            @for (version of declinaison.versions; track version.version) {
                              <li>{{ versionEnClair(version) }}</li>
                            }
                          </ol>
                        }
                      </li>
                    }
                  </ul>
                </div>
              </li>
            }
          </ul>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-publier">
        <div class="ts-carte__entete">
          <h2 id="titre-publier">{{ t('ecran.regles-de-signature.publier-une-version') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <form class="formulaire" novalidate (ngSubmit)="publier()">
            <div class="champ">
              <label for="regle-type">{{ t('ecran.regles-de-signature.type-de-document') }}</label>
              <select id="regle-type" class="ts-champ__controle" name="type" [(ngModel)]="saisie.type"
                      (ngModelChange)="saisie.declinaison = '*'">
                @for (type of lues.types; track type.code) {
                  <option [value]="type.code">{{ type.libelle }}</option>
                }
              </select>
            </div>
            @if (casesActives(lues).length > 0) {
              <div class="champ">
                <label for="regle-case">{{ t('ecran.regles-de-signature.case-de-la-matrice') }}</label>
                <select id="regle-case" class="ts-champ__controle" name="declinaison" aria-describedby="regle-case-aide"
                        [(ngModel)]="saisie.declinaison">
                  <option value="*">{{ t('ecran.regles-de-signature.regle-generale') }}</option>
                  @for (declinaison of casesActives(lues); track declinaison.code) {
                    <option [value]="declinaison.code">{{ declinaison.libelle }}</option>
                  }
                </select>
                <p class="aide" id="regle-case-aide">{{ t('ecran.regles-de-signature.une-regle-propre-l-emporte') }}</p>
              </div>
            }
            <div class="champ">
              <label for="regle-date">{{ t('ecran.regles-de-signature.date-d-entree-en-vigueur') }}</label>
              <input id="regle-date" class="ts-champ__controle" type="date" name="enVigueurLe" [min]="lues.aujourdHui"
                     aria-describedby="regle-date-aide" [(ngModel)]="saisie.enVigueurLe" />
              <p class="aide" id="regle-date-aide">{{ t('ecran.regles-de-signature.aujourd-hui-ou-plus-tard-une-regle') }}</p>
            </div>
            <label class="case champ--large">
              <input type="checkbox" name="signatureRequise" [(ngModel)]="saisie.signatureRequise" />
              {{ t('ecran.regles-de-signature.signature-de-l-auteur-requise') }}
            </label>

            <fieldset class="circuit" aria-describedby="regle-circuit-aide">
              <legend>{{ t('ecran.regles-de-signature.circuit-de-signatures') }}</legend>
              <p class="aide" id="regle-circuit-aide">
                {{ t('ecran.regles-de-signature.les-etapes-se-suivent', { maximum: auPlusDEtapes }) }}
              </p>
              @if (saisie.etapes.length === 0) {
                <p class="vide">{{ t('ecran.regles-de-signature.aucune-etape') }}</p>
              } @else {
                <ol class="etapes">
                  @for (etape of saisie.etapes; track etape.cle; let rang = $index) {
                    <li class="etape" [attr.aria-labelledby]="'etape-' + etape.cle + '-titre'">
                      <h4 [id]="'etape-' + etape.cle + '-titre'">{{ t('ecran.regles-de-signature.etape-n', { rang: rang + 1 }) }}</h4>
                      <div class="champ">
                        <label [for]="'etape-' + etape.cle + '-nature'">{{ t('ecran.regles-de-signature.nature-de-l-etape') }}</label>
                        <select [id]="'etape-' + etape.cle + '-nature'" class="ts-champ__controle"
                                [name]="'nature-' + etape.cle" [(ngModel)]="etape.nature">
                          <option value="COSIGNATURE">{{ natures.COSIGNATURE }}</option>
                          <option value="APPROBATION">{{ natures.APPROBATION }}</option>
                        </select>
                      </div>
                      <div class="champ">
                        <label [for]="'etape-' + etape.cle + '-groupe'">{{ t('ecran.regles-de-signature.role-ou-equipe') }}</label>
                        <select [id]="'etape-' + etape.cle + '-groupe'" class="ts-champ__controle"
                                [name]="'groupe-' + etape.cle" [(ngModel)]="etape.groupe">
                          <option value="">{{ t('ecran.regles-de-signature.choisir') }}</option>
                          <optgroup [label]="t('ecran.regles-de-signature.roles')">
                            @for (role of lues.roles; track role.code) {
                              <option [value]="'ROLE:' + role.code">{{ role.libelle }}</option>
                            }
                          </optgroup>
                          @if ((lues.equipes ?? []).length > 0) {
                            <optgroup [label]="t('ecran.regles-de-signature.equipes')">
                              @for (equipe of lues.equipes ?? []; track equipe.code) {
                                <option [value]="'EQUIPE:' + equipe.code">{{ equipe.libelle }}</option>
                              }
                            </optgroup>
                          }
                        </select>
                      </div>
                      <div class="champ">
                        <label [for]="'etape-' + etape.cle + '-nombre'">{{ t('ecran.regles-de-signature.signatures-requises') }}</label>
                        <input [id]="'etape-' + etape.cle + '-nombre'" class="ts-champ__controle" type="number" min="1"
                               [max]="auPlusDeSignatures" step="1" [name]="'nombre-' + etape.cle"
                               [(ngModel)]="etape.signaturesRequises" />
                      </div>
                      <div class="actions">
                        <button type="button" class="ts-bouton ts-bouton--discret" [disabled]="rang === 0"
                                [attr.aria-label]="t('ecran.regles-de-signature.monter-l-etape', { rang: rang + 1 })"
                                (click)="deplacer(rang, -1)">{{ t('ecran.regles-de-signature.monter') }}</button>
                        <button type="button" class="ts-bouton ts-bouton--discret" [disabled]="rang === saisie.etapes.length - 1"
                                [attr.aria-label]="t('ecran.regles-de-signature.descendre-l-etape', { rang: rang + 1 })"
                                (click)="deplacer(rang, 1)">{{ t('ecran.regles-de-signature.descendre') }}</button>
                        <button type="button" class="ts-bouton ts-bouton--discret"
                                [attr.aria-label]="t('ecran.regles-de-signature.retirer-l-etape', { rang: rang + 1 })"
                                (click)="retirer(rang)">{{ t('ecran.regles-de-signature.retirer') }}</button>
                      </div>
                    </li>
                  }
                </ol>
              }
              <div class="actions">
                <button type="button" class="ts-bouton" [disabled]="saisie.etapes.length >= auPlusDEtapes"
                        (click)="ajouter()">{{ t('ecran.regles-de-signature.ajouter-une-etape') }}</button>
              </div>
            </fieldset>

            <div class="champ champ--large">
              <label for="regle-motif">{{ t('ecran.regles-de-signature.motif-du-changement') }}</label>
              <textarea id="regle-motif" class="ts-champ__controle" name="motif" rows="2" maxlength="500"
                        [attr.aria-describedby]="erreur() ? 'regle-erreur' : null" [(ngModel)]="saisie.motif"></textarea>
            </div>
            @if (erreur()) {
              <p class="erreur champ--large" id="regle-erreur" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
            }
            <div class="actions champ--large">
              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.regles-de-signature.publier-la-version') }}</button>
            </div>
          </form>
        </div>
      </section>
    } @else if (illisibles()) {
      <p class="vide">{{ t('ecran.regles-de-signature.les-regles-de-signature-n-ont-pas-pu-etre-lues') }}</p>
    } @else {
      <p class="vide">{{ t('ecran.regles-de-signature.lecture-des-regles') }}</p>
    }
  `,
})
export class ReglesDeSignature {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_REGLES_DE_SIGNATURE, ...LIBELLES_SERVICE_SIGNATURES });
  private readonly service = inject(ServiceSignatures);
  private readonly notifications = inject(Notifications);

  protected readonly auPlusDEtapes = AU_PLUS_D_ETAPES;
  protected readonly auPlusDeSignatures = AU_PLUS_DE_SIGNATURES;
  protected readonly natures = ETAPES_EN_CLAIR(this.t);
  protected readonly regles = signal<VueDesRegles | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly annonce = signal('');
  protected readonly illisibles = signal(false);
  protected saisie: Saisie = vierge('', '');
  private prochaineCle = 1;

  constructor() {
    void this.charger();
  }

  protected enClair(regle: VueRegle | null): string {
    return regleEnClair(regle, this.t);
  }

  protected versionEnClair(version: VueRegle): string {
    const texte = this.t('ecran.regles-de-signature.version-en-vigueur', {
      version: version.version, enVigueurLe: version.enVigueurLe ?? '', enClair: this.enClair(version),
    });
    const publication = version.publication;
    return publication
      ? `${texte} ${this.t('ecran.regles-de-signature.publiee', { par: publication.par, leLocal: publication.leLocal, motif: publication.motif })}`
      : texte;
  }

  protected nomDeLaCase(declinaison: VueDeLaDeclinaison): string {
    return declinaison.active ? declinaison.libelle
      : this.t('ecran.regles-de-signature.case-inactive', { libelle: declinaison.libelle });
  }

  /** Les déclinaisons actives du type choisi : seules elles reçoivent une version nouvelle. */
  protected casesActives(lues: VueDesRegles): readonly VueDeLaDeclinaison[] {
    const type: VueDuType | undefined = lues.types.find((candidat) => candidat.code === this.saisie.type);
    return (type?.declinaisons ?? []).filter((declinaison) => declinaison.active);
  }

  protected ajouter(): void {
    if (this.saisie.etapes.length >= AU_PLUS_D_ETAPES) {
      return;
    }
    this.saisie.etapes = [...this.saisie.etapes,
      { cle: this.prochaineCle++, nature: 'COSIGNATURE', groupe: '', signaturesRequises: 1 }];
    this.annonce.set(this.t('ecran.regles-de-signature.etape-ajoutee', { rang: this.saisie.etapes.length }));
  }

  protected retirer(rang: number): void {
    this.saisie.etapes = this.saisie.etapes.filter((_, indice) => indice !== rang);
    this.annonce.set(this.t('ecran.regles-de-signature.etape-retiree', { rang: rang + 1 }));
  }

  /** Échange l'étape avec sa voisine (sens −1 : vers le haut, +1 : vers le bas). */
  protected deplacer(rang: number, sens: -1 | 1): void {
    const cible = rang + sens;
    if (cible < 0 || cible >= this.saisie.etapes.length) {
      return;
    }
    const etapes = [...this.saisie.etapes];
    [etapes[rang], etapes[cible]] = [etapes[cible], etapes[rang]];
    this.saisie.etapes = etapes;
    this.annonce.set(this.t('ecran.regles-de-signature.etape-deplacee', { rang: cible + 1 }));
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
        declinaison: this.saisie.declinaison === GENERALE ? null : this.saisie.declinaison,
        enVigueurLe: this.saisie.enVigueurLe,
        signatureRequise: this.saisie.signatureRequise,
        etapes: this.saisie.etapes.map(etapeAPublier),
        motif: this.saisie.motif.trim(),
      }));
    } catch {
      // Confirmation d'identité abandonnée ou règle refusée : l'intercepteur le présente.
      return;
    }
    const publie = this.t('ecran.regles-de-signature.version-publiee-elle-s-appliquera');
    this.notifications.succes(publie);
    this.annonce.set(publie);
    this.saisie = vierge(this.saisie.type, this.regles()?.aujourdHui ?? '');
  }

  private verifier(): string | null {
    if (!this.saisie.enVigueurLe) {
      return this.t('ecran.regles-de-signature.indiquez-la-date-d-entree-en-vigueur');
    }
    if (!this.saisie.signatureRequise && this.saisie.etapes.length > 0) {
      return this.t('ecran.regles-de-signature.une-cosignature-ou-une-approbation-suit');
    }
    if (this.saisie.etapes.length > AU_PLUS_D_ETAPES) {
      return this.t('ecran.regles-de-signature.au-plus-n-etapes', { maximum: AU_PLUS_D_ETAPES });
    }
    const fautive = this.saisie.etapes.map((etape, indice) => this.erreurDeLEtape(etape, indice + 1))
      .find((erreur) => erreur !== null);
    if (fautive) {
      return fautive;
    }
    return this.saisie.motif.trim() ? null : this.t('ecran.regles-de-signature.indiquez-le-motif-du-changement');
  }

  private erreurDeLEtape(etape: SaisieDEtape, rang: number): string | null {
    if (!etape.groupe) {
      return this.t('ecran.regles-de-signature.choisissez-le-groupe-de-l-etape', { rang });
    }
    const nombre = Number(etape.signaturesRequises);
    if (!Number.isInteger(nombre) || nombre < 1 || nombre > AU_PLUS_DE_SIGNATURES) {
      return this.t('ecran.regles-de-signature.nombre-de-signatures-de-l-etape', { rang, maximum: AU_PLUS_DE_SIGNATURES });
    }
    return null;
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

function etapeAPublier(etape: SaisieDEtape): NouvelleEtape {
  const separateur = etape.groupe.indexOf(':');
  return {
    nature: etape.nature,
    groupe: etape.groupe.slice(0, separateur) as NatureDuGroupe,
    code: etape.groupe.slice(separateur + 1),
    signaturesRequises: Number(etape.signaturesRequises),
  };
}

function vierge(type: string, aujourdHui: string): Saisie {
  return { type, declinaison: GENERALE, enVigueurLe: aujourdHui, signatureRequise: true, etapes: [], motif: '' };
}
