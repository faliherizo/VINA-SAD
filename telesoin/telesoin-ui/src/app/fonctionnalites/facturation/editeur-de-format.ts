import { ChangeDetectionStrategy, Component, computed, input, linkedSignal, output, signal } from '@angular/core';

import { libellesDeLEcran } from '../../noyau/libelles';
import { Partenaire } from '../partenaires/service-partenaires';
import { LIBELLES_DES_FORMATS_DE_FACTURES } from './libelles-des-formats';
import {
  CHAMPS,
  Champ,
  DECIMALES,
  DescriptionDeFormat,
  ENCODAGES,
  MILLIERS,
  MONTANTS,
  SEPARATEURS,
  UNITES,
  ecrireLaColonne,
  ecrireLaCorrespondance,
  lireLaColonne,
  lireLaCorrespondance,
} from './modele-de-format';

type Cle = keyof typeof LIBELLES_DES_FORMATS_DE_FACTURES;

/** Le modèle dont part la saisie : une version reprise, ou le format livré. */
export interface ModeleDeSaisie {
  readonly nom: string;
  readonly prestataire: string | null;
  readonly description: DescriptionDeFormat;
}

/** Une liste fermée de la description, et l'attribut qu'elle règle. */
interface Liste {
  readonly attribut: 'encodage' | 'separateur' | 'decimale' | 'milliers' | 'montant' | 'quantite';
  readonly libelles: string;
  readonly valeurs: readonly string[];
}

/**
 * Description d'une nouvelle version de format (critère 9.1, ADR-0110). L'écran ne valide que ce qu'il doit comprendre
 * (les correspondances saisies ligne par ligne); le serveur refuse le reste et dit pourquoi.
 */
@Component({
  selector: 'ts-editeur-de-format',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="edition" novalidate (submit)="$event.preventDefault(); enregistrer()">
      <div class="grille">
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="format-nom">{{ t('ecran.formats-de-factures.nom') }}</label>
          <input id="format-nom" class="ts-champ__controle" maxlength="80" required [value]="nom()"
                 (input)="nom.set($any($event.target).value)" />
        </div>
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="format-portee">{{ t('ecran.formats-de-factures.portee') }}</label>
          <select id="format-portee" class="ts-champ__controle" (change)="prestataire.set($any($event.target).value)">
            <option value="" [selected]="!prestataire()">{{ t('ecran.formats-de-factures.portee.toutes') }}</option>
            @for (partenaire of partenaires(); track partenaire.identifiant) {
              <option [value]="partenaire.identifiant" [selected]="partenaire.identifiant === prestataire()">{{ partenaire.fiche.nom }}</option>
            }
          </select>
        </div>
      </div>

      <fieldset>
        <legend>{{ t('ecran.formats-de-factures.fichier') }}</legend>
        <div class="grille">
          @for (liste of listesDuFichier; track liste.attribut) {
            <div class="ts-champ">
              <label class="ts-champ__intitule" [for]="'format-' + liste.attribut">{{ tt(liste.attribut) }}</label>
              <select class="ts-champ__controle" [id]="'format-' + liste.attribut" (change)="changer(liste.attribut, $any($event.target).value)">
                @for (valeur of liste.valeurs; track valeur) {
                  <option [value]="valeur" [selected]="valeur === saisie()[liste.attribut]">{{ tt(liste.libelles + '.' + valeur) }}</option>
                }
              </select>
            </div>
          }
          @for (nombre of nombres; track nombre.attribut) {
            <div class="ts-champ">
              <label class="ts-champ__intitule" [for]="'format-' + nombre.attribut">{{ tt(nombre.cle) }}</label>
              <input class="ts-champ__controle" type="number" min="0" max="50" [id]="'format-' + nombre.attribut"
                     [value]="saisie()[nombre.attribut]" (input)="changer(nombre.attribut, +$any($event.target).value)" />
            </div>
          }
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="format-prefixe">{{ t('ecran.formats-de-factures.ignorees-prefixe') }}</label>
            <input id="format-prefixe" class="ts-champ__controle" maxlength="20" [value]="saisie().ignoreesPrefixe"
                   (input)="changer('ignoreesPrefixe', $any($event.target).value)" />
          </div>
        </div>
        <label class="case">
          <input type="checkbox" [checked]="saisie().entete" (change)="changer('entete', $any($event.target).checked)" />
          <span>{{ t('ecran.formats-de-factures.entete') }}</span>
        </label>
        <label class="case">
          <input type="checkbox" [checked]="saisie().guillemets" (change)="changer('guillemets', $any($event.target).checked)" />
          <span>{{ t('ecran.formats-de-factures.guillemets') }}</span>
        </label>
      </fieldset>

      <fieldset aria-describedby="format-colonnes-aide">
        <legend>{{ t('ecran.formats-de-factures.colonnes') }}</legend>
        <p id="format-colonnes-aide" class="precision">{{ t('ecran.formats-de-factures.colonnes.aide') }}</p>
        <div class="grille">
          @for (champ of champs; track champ) {
            <div class="ts-champ">
              <label class="ts-champ__intitule" [for]="'format-colonne-' + champ">{{ tt('champ.' + champ) }}</label>
              <input class="ts-champ__controle" maxlength="60" [id]="'format-colonne-' + champ"
                     [value]="colonnes()[champ]" (input)="changerLaColonne(champ, $any($event.target).value)" />
            </div>
          }
        </div>
      </fieldset>

      <fieldset>
        <legend>{{ t('ecran.formats-de-factures.valeurs') }}</legend>
        <div class="grille">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="format-date">{{ t('ecran.formats-de-factures.date') }}</label>
            <input id="format-date" class="ts-champ__controle" maxlength="10" aria-describedby="format-date-aide"
                   [value]="saisie().date" (input)="changer('date', $any($event.target).value)" />
          </div>
          @for (liste of listesDesValeurs; track liste.attribut) {
            <div class="ts-champ">
              <label class="ts-champ__intitule" [for]="'format-' + liste.attribut">{{ tt(liste.attribut) }}</label>
              <select class="ts-champ__controle" [id]="'format-' + liste.attribut" (change)="changer(liste.attribut, $any($event.target).value)">
                @for (valeur of liste.valeurs; track valeur) {
                  <option [value]="valeur" [selected]="valeur === saisie()[liste.attribut]">{{ tt(liste.libelles + '.' + valeur) }}</option>
                }
              </select>
            </div>
          }
        </div>
        <p id="format-date-aide" class="precision">{{ t('ecran.formats-de-factures.date.aide') }}</p>
        <label class="case">
          <input type="checkbox" [checked]="saisie().dollarTolere" (change)="changer('dollarTolere', $any($event.target).checked)" />
          <span>{{ t('ecran.formats-de-factures.dollar') }}</span>
        </label>
      </fieldset>

      <fieldset aria-describedby="format-codes-aide">
        <legend>{{ t('ecran.formats-de-factures.codes') }}</legend>
        <p id="format-codes-aide" class="precision">{{ t('ecran.formats-de-factures.codes.aide', { unites: nomsDesUnites() }) }}</p>
        <div class="grille">
          @for (table of tables; track table) {
            <div class="ts-champ">
              <label class="ts-champ__intitule" [for]="'format-codes-' + table">{{ tt('codes.' + table) }}</label>
              <textarea class="ts-champ__controle" rows="4" [id]="'format-codes-' + table" [value]="codes()[table]"
                        (input)="changerLesCodes(table, $any($event.target).value)"></textarea>
            </div>
          }
        </div>
      </fieldset>

      @if (fautives().length > 0) {
        <p role="alert" class="refus">{{ t('ecran.formats-de-factures.codes.fautives', { lignes: fautives().join(' ; ') }) }}</p>
      }
      <div class="actions">
        <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!nom().trim()">{{ t('ecran.formats-de-factures.enregistrer') }}</button>
      </div>
    </form>
  `,
  styles: `
    .edition { display: grid; gap: var(--ts-espace-3); }
    .grille { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(13rem, 100%), 1fr)); gap: var(--ts-espace-3); align-items: end; }
    fieldset { border: 1px solid var(--ts-bordure); border-radius: var(--ts-rayon-s); padding: var(--ts-espace-3); margin: 0; min-width: 0;
      display: grid; gap: var(--ts-espace-2); }
    legend { font-weight: 600; padding: 0 var(--ts-espace-1); }
    .precision { color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); margin: 0; }
    .case { display: flex; gap: var(--ts-espace-2); align-items: center; min-height: 2rem; }
    .case input { width: 1.5rem; height: 1.5rem; flex: none; }
    .refus { margin: 0; overflow-wrap: anywhere; }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
  `,
})
export class EditeurDeFormat {
  readonly modele = input.required<ModeleDeSaisie>();
  readonly partenaires = input.required<readonly Partenaire[]>();
  readonly valide = output<ModeleDeSaisie>();

  protected readonly t = libellesDeLEcran(LIBELLES_DES_FORMATS_DE_FACTURES);
  protected readonly champs = CHAMPS;
  protected readonly tables = ['services', 'unites', 'prestataires'] as const;
  protected readonly nombres = [
    { attribut: 'ignoreesDebut', cle: 'ignorees-debut' },
    { attribut: 'ignoreesFin', cle: 'ignorees-fin' },
  ] as const;
  protected readonly listesDuFichier: readonly Liste[] = [
    { attribut: 'encodage', libelles: 'encodage', valeurs: ENCODAGES },
    { attribut: 'separateur', libelles: 'separateur', valeurs: SEPARATEURS },
  ];
  protected readonly listesDesValeurs: readonly Liste[] = [
    { attribut: 'decimale', libelles: 'decimale', valeurs: DECIMALES },
    { attribut: 'milliers', libelles: 'milliers', valeurs: MILLIERS },
    { attribut: 'montant', libelles: 'montant', valeurs: MONTANTS },
    { attribut: 'quantite', libelles: 'unite', valeurs: UNITES },
  ];

  // Chaque reprise d'un modèle repart de lui : la saisie précédente n'a plus d'objet.
  protected readonly nom = linkedSignal(() => this.modele().nom);
  protected readonly prestataire = linkedSignal(() => this.modele().prestataire ?? '');
  protected readonly saisie = linkedSignal(() => this.modele().description);
  protected readonly colonnes = linkedSignal(() => Object.fromEntries(CHAMPS.map((champ) =>
    [champ, ecrireLaColonne(this.modele().description.colonnes, champ)])) as Record<Champ, string>);
  protected readonly codes = linkedSignal(() => ({
    services: ecrireLaCorrespondance(this.modele().description.services, (code) => code),
    unites: ecrireLaCorrespondance(this.modele().description.unites, (unite) => this.tt(`unite.${unite}`)),
    prestataires: ecrireLaCorrespondance(this.modele().description.prestataires, (qui) => this.nomDuPartenaire(qui)),
  }));
  protected readonly fautives = signal<readonly string[]>([]);
  protected readonly nomsDesUnites = computed(() => UNITES.map((unite) => this.tt(`unite.${unite}`)).join(', '));

  /** Le libellé d'une clé composée (une clé est en minuscules) : sa valeur vient d'une liste fermée, dont chaque entrée est livrée. */
  protected tt(suffixe: string): string {
    return this.t(`ecran.formats-de-factures.${suffixe.toLowerCase().replaceAll('_', '-')}` as Cle);
  }

  protected changer<A extends keyof DescriptionDeFormat>(attribut: A, valeur: DescriptionDeFormat[A]): void {
    this.saisie.update((saisie) => ({ ...saisie, [attribut]: valeur }));
  }

  protected changerLaColonne(champ: Champ, valeur: string): void {
    this.colonnes.update((colonnes) => ({ ...colonnes, [champ]: valeur }));
  }

  protected changerLesCodes(table: (typeof this.tables)[number], valeur: string): void {
    this.codes.update((codes) => ({ ...codes, [table]: valeur }));
  }

  protected enregistrer(): void {
    const services = lireLaCorrespondance(this.codes().services, (code) => code || null);
    const unites = lireLaCorrespondance(this.codes().unites, (nom) =>
      UNITES.find((unite) => this.tt(`unite.${unite}`).toLowerCase() === nom.toLowerCase()) ?? null);
    const prestataires = lireLaCorrespondance(this.codes().prestataires, (nom) =>
      this.partenaires().find((partenaire) => partenaire.fiche.nom === nom)?.identifiant ?? null);
    this.fautives.set([...services.fautives, ...unites.fautives, ...prestataires.fautives]);
    if (this.fautives().length > 0) {
      return;
    }
    this.valide.emit({ nom: this.nom().trim(), prestataire: this.prestataire() || null, description: {
      ...this.saisie(), services: services.codes, unites: unites.codes, prestataires: prestataires.codes,
      colonnes: CHAMPS.flatMap((champ) => lireLaColonne(champ, this.colonnes()[champ]) ?? []) } });
  }

  private nomDuPartenaire(identifiant: string): string {
    return this.partenaires().find((partenaire) => partenaire.identifiant === identifiant)?.fiche.nom ?? identifiant;
  }
}
