import { HttpClient, HttpParams } from '@angular/common/http';
import { KeyValuePipe } from '@angular/common';
import { DateRegionale, regionDuDocument } from '../../noyau/formats-regionaux';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import {
  FormulaireDynamique,
  FormulairePublie,
  OrigineAffichee,
} from '../../partage/formulaire-dynamique';
import { PanneauDeSignature } from '../../partage/panneau-de-signature';
import { ValeurDeReferentiel } from '../../partage/selection-referentiel';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_FORMULAIRES_CLINIQUES } from './libelles-formulaires-cliniques';

/** Fiche remplie, relue avec la version qui l'a recueillie. */
export interface VueFiche {
  readonly identifiant: string;
  readonly codeFormulaire: string;
  readonly numeroVersion: number;
  readonly titre: string;
  readonly rempliA: string;
  readonly auteur: string;
  readonly reponses: Readonly<Record<string, string>>;
  /** La fiche que celle-ci corrige (Devis 4.6); absente d'une fiche originale. */
  readonly ficheCorrigee?: string | null;
  /** Pourquoi elle corrige (Devis 4.7); absent si la règle du formulaire le rendait facultatif. */
  readonly motifCorrection?: string | null;
  /** La fiche la plus récente qui corrige celle-ci; absente si aucune. */
  readonly corrigeePar?: string | null;
  /** La règle du formulaire exige-t-elle un motif de correction? */
  readonly motifDeCorrectionExige?: boolean;
}

/** Une saisie progressive (critère 4.5) : brouillon enregistré, repris, puis finalisé en fiche. */
export interface VueSaisie {
  readonly identifiant: string;
  readonly formulaire: FormulairePublie;
  readonly statut: string;
  readonly reponses: Readonly<Record<string, string>>;
  readonly origines: Readonly<Record<string, OrigineAffichee>>;
  readonly contexte: string | null;
  readonly ouverteA: string;
  readonly modifieeA: string;
  readonly aujourdhui: string;
}

export interface VueResumeSaisie {
  readonly identifiant: string;
  readonly codeFormulaire: string;
  readonly numeroVersion: number;
  readonly ouverteA: string;
  readonly modifieeA: string;
  readonly nombreDeReponses: number;
}

/** Une version de formulaire, par son code et son numéro. */
function cleDeVersion(fiche: VueFiche): string {
  return `${fiche.codeFormulaire}@${fiche.numeroVersion}`;
}

/** Délai d'inactivité avant la sauvegarde automatique : assez court pour ne rien perdre. */
export const DELAI_DE_SAUVEGARDE_MS = 1500;

/**
 * Formulaires de l'intervenant au dossier de l'usager (DYN-07, lot A3) : les formulaires applicables
 * à la situation (critère 4.9), l'ouverture préremplie depuis le dossier avec la provenance (4.4), la
 * sauvegarde automatique et la reprise d'un brouillon (4.5), puis la finalisation en fiche, relue avec
 * sa version.
 *
 * <p>La sauvegarde automatique s'annonce dans une région polie : elle ne déplace jamais le focus et
 * n'interrompt pas la frappe.
 */
@Component({
  selector: 'ts-formulaires-cliniques',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormulaireDynamique, DateRegionale, KeyValuePipe, PanneauDeSignature],
  template: `
    <section class="ts-carte" aria-labelledby="titre-formulaires">
      <div class="ts-carte__entete">
        <h2 id="titre-formulaires">{{ t('ecran.formulaires-cliniques.formulaires-cliniques') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

        @if (enCours().length > 0) {
          <h3>{{ t('ecran.formulaires-cliniques.saisies-en-cours') }}</h3>
          <ul class="brouillons">
            @for (brouillon of enCours(); track brouillon.identifiant) {
              <li>
                <span>
                  {{ t('ecran.formulaires-cliniques.version-enregistree-le-reponse', { titreDe: titreDe(brouillon.codeFormulaire), numeroVersion: brouillon.numeroVersion, modifieeA: (brouillon.modifieeA | date: 'd MMM y, HH:mm'), nombreDeReponses: brouillon.nombreDeReponses }) }}
                </span>
                <button
                  type="button"
                  class="ts-bouton"
                  [attr.aria-label]="t('ecran.formulaires-cliniques.reprendre-la-saisie', { titreDe: titreDe(brouillon.codeFormulaire) })"
                  (click)="reprendre(brouillon.identifiant)"
                >
                  {{ t('ecran.formulaires-cliniques.reprendre') }}
                </button>
              </li>
            }
          </ul>
        }

        @if (saisie(); as courante) {
          <div class="saisie">
            <h3>{{ t('ecran.formulaires-cliniques.version', { formulaire: courante.formulaire.titre, numeroVersion: courante.formulaire.numeroVersion }) }}</h3>
            <p class="sauvegarde" role="status" aria-live="polite">{{ etatDeSauvegarde() }}</p>
            <ts-formulaire-dynamique
              [formulaire]="courante.formulaire"
              [reponsesInitiales]="courante.reponses"
              [origines]="courante.origines"
              [aujourdhui]="courante.aujourdhui"
              [libelleEnvoi]="t('ecran.formulaires-cliniques.finaliser-la-fiche')"
              (modifie)="programmerLaSauvegarde(courante, $event)"
              (soumis)="finaliser(courante, $event)"
            />
            <div class="actions">
              <button
                id="enregistrer-brouillon"
                type="button"
                class="ts-bouton"
                (click)="enregistrerMaintenant(courante)"
              >
                {{ t('ecran.formulaires-cliniques.enregistrer-le-brouillon') }}
              </button>
              <button
                id="abandonner-saisie"
                type="button"
                class="ts-bouton"
                (click)="abandonner(courante)"
              >
                {{ t('ecran.formulaires-cliniques.abandonner-la-saisie') }}
              </button>
            </div>
          </div>
        } @else {
          <div class="choix">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="contexte-intervention">{{ t('ecran.formulaires-cliniques.contexte-d-intervention') }}</label>
              <select id="contexte-intervention" class="ts-champ__controle" (change)="choisirLeContexte($event)">
                <option value="">{{ t('ecran.formulaires-cliniques.non-precise') }}</option>
                @for (contexte of contextes(); track contexte.code) {
                  <option [value]="contexte.code" [selected]="contexte.code === contexteChoisi()">
                    {{ contexte.libelle }}
                  </option>
                }
              </select>
            </div>
            @if (applicables().length === 0) {
              <p class="vide">
                {{ t('ecran.formulaires-cliniques.aucun-formulaire-de-l-intervenant') }}
              </p>
            } @else {
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="formulaire-choisi">{{ t('ecran.formulaires-cliniques.formulaire-a-remplir') }}</label>
                <select id="formulaire-choisi" class="ts-champ__controle" (change)="choisir($event)">
                  <option value="">{{ t('ecran.formulaires-cliniques.choisir') }}</option>
                  @for (formulaire of applicables(); track formulaire.code) {
                    <option [value]="formulaire.code" [selected]="formulaire.code === codeChoisi()">
                      {{ t('ecran.formulaires-cliniques.version', { formulaire: formulaire.titre, numeroVersion: formulaire.numeroVersion }) }}
                    </option>
                  }
                </select>
              </div>
              <button
                id="ouvrir-saisie"
                type="button"
                class="ts-bouton ts-bouton--principal"
                [disabled]="!codeChoisi()"
                (click)="ouvrir()"
              >
                {{ t('ecran.formulaires-cliniques.ouvrir-la-saisie') }}
              </button>
            }
          </div>
        }

        <h3>{{ t('ecran.formulaires-cliniques.fiches-remplies') }}</h3>
        @if (fiches().length === 0) {
          <p class="vide">{{ t('ecran.formulaires-cliniques.aucune-fiche-remplie-pour-cette-personne') }}</p>
        } @else {
          <ul class="fiches">
            @for (fiche of fiches(); track fiche.identifiant) {
              <li>
                <strong>{{ fiche.titre }}</strong>
                <span class="meta">
                  {{ t('ecran.formulaires-cliniques.version-2', { numeroVersion: fiche.numeroVersion, rempliA: (fiche.rempliA | date: 'd MMM y, HH:mm'), auteur: fiche.auteur }) }}
                </span>
                <dl>
                  @for (reponse of fiche.reponses | keyvalue; track reponse.key) {
                    <div>
                      <dt>{{ libelle(fiche, reponse.key) }}</dt>
                      <dd>
                        {{ valeur(fiche, reponse.key, reponse.value) }}
                        @if (provenanceDe(fiche, reponse.key); as origine) {
                          <span class="meta">{{ t('ecran.formulaires-cliniques.prerempli-depuis', { origine: origine.libelle }) }}</span>
                        }
                      </dd>
                    </div>
                  }
                </dl>
                <!-- Devis 4.6, 4.7 : une fiche se corrige par une fiche nouvelle; l'originale reste lisible. -->
                @if (fiche.ficheCorrigee) {
                  <p class="mention">
                    {{ t('ecran.formulaires-cliniques.corrige-une-fiche-anterieure-qui-demeure', { motifCorrection: fiche.motifCorrection || t('ecran.formulaires-cliniques.non-precise-facultatif-pour-ce-formulaire') }) }}
                  </p>
                }
                @if (fiche.corrigeePar) {
                  <p class="mention">{{ t('ecran.formulaires-cliniques.corrigee-par-une-fiche-plus-recente-elle') }}</p>
                }
                @if (!fiche.corrigeePar) {
                  @if (ficheACorriger() === fiche.identifiant && formulaireDe(fiche); as formulaire) {
                    <div class="correction">
                      <h4>{{ t('ecran.formulaires-cliniques.corriger', { fiche: fiche.titre }) }}</h4>
                      @if (!estOfferte(fiche)) {
                        <!-- US-620 (Devis 4.6) : on corrige ce qui a été consigné, sur la version d'alors. -->
                        <p class="mention">
                          {{ t('ecran.formulaires-cliniques.version-retiree-la-correction-garde-la-version', { numeroVersion: fiche.numeroVersion }) }}
                        </p>
                      }
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'motif-correction-' + fiche.identifiant">
                          {{ t(motifExige(fiche) ? 'ecran.formulaires-cliniques.motif-de-la-correction-obligatoire' : 'ecran.formulaires-cliniques.motif-de-la-correction-facultatif') }}
                        </label>
                        <textarea
                          [id]="'motif-correction-' + fiche.identifiant"
                          class="ts-champ__controle"
                          rows="2"
                          maxlength="512"
                          [required]="motifExige(fiche)"
                          [attr.aria-describedby]="'aide-correction-' + fiche.identifiant"
                          [value]="motifDeCorrection()"
                          (input)="changerLeMotif($event)"
                        ></textarea>
                        <p class="meta" [id]="'aide-correction-' + fiche.identifiant">
                          {{ t('ecran.formulaires-cliniques.la-correction-est-une-fiche-nouvelle-liee') }}
                        </p>
                      </div>
                      <ts-formulaire-dynamique
                        [formulaire]="formulaire"
                        [reponsesInitiales]="fiche.reponses"
                        [libelleEnvoi]="t('ecran.formulaires-cliniques.enregistrer-la-correction')"
                        (soumis)="corriger(fiche, $event)"
                      />
                      <button type="button" class="ts-bouton" (click)="fermerLaCorrection()">
                        {{ t('ecran.formulaires-cliniques.renoncer-a-la-correction') }}
                      </button>
                    </div>
                  } @else {
                    <button
                      type="button"
                      class="ts-bouton"
                      [attr.aria-label]="t('ecran.formulaires-cliniques.corriger-la-fiche', { fiche: fiche.titre, rempliA: (fiche.rempliA | date: 'd MMM y, HH:mm') })"
                      (click)="ouvrirLaCorrection(fiche)"
                    >
                      {{ t('ecran.formulaires-cliniques.corriger-cette-fiche') }}
                    </button>
                  }
                }
                <button
                  type="button"
                  class="ts-bouton ts-bouton--discret"
                  [attr.aria-expanded]="signatureOuverte() === fiche.identifiant"
                  [attr.aria-label]="t('ecran.formulaires-cliniques.signature-de-la-fiche', { fiche: fiche.titre, rempliA: (fiche.rempliA | date: 'd MMM y, HH:mm') })"
                  (click)="basculerLaSignature(fiche.identifiant)"
                >
                  {{ t('ecran.formulaires-cliniques.signature') }}
                </button>
                @if (signatureOuverte() === fiche.identifiant) {
                  <ts-panneau-de-signature
                    [usager]="identifiantUsager()"
                    type="fiche-de-formulaire"
                    [document]="fiche.identifiant"
                  />
                }
              </li>
            }
          </ul>
        }
      </div>
    </section>
  `,
  styles: `
    /* Un titre se détache de ce qui le précède : « Fiches remplies » touchait « Ouvrir la saisie »
       (marge nulle des titres, base.css; ADR-0146). */
    h3 {
      margin: var(--ts-espace-5) 0 var(--ts-espace-2);
    }
    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
    }
    .choix,
    .saisie {
      display: grid;
      gap: var(--ts-espace-3);
      min-width: 0;
    }
    /* Un titre de formulaire long élargirait la liste au-delà d'un petit téléphone. */
    .choix .ts-champ {
      min-width: 0;
    }
    .choix select {
      inline-size: 100%;
      max-inline-size: 100%;
      min-inline-size: 0;
    }
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }
    button {
      min-height: 2.75rem;
      justify-self: start;
      max-width: 100%;
      white-space: normal;
    }
    .sauvegarde {
      margin: 0;
      color: var(--ts-texte-attenue);
      min-height: 1.5rem;
    }
    .brouillons,
    .fiches {
      list-style: none;
      margin: 0;
      padding: 0;
      display: grid;
      gap: var(--ts-espace-3);
    }
    .brouillons li {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
      justify-content: space-between;
      overflow-wrap: anywhere;
    }
    .fiches li {
      border-top: 1px solid var(--ts-bordure);
      padding-top: var(--ts-espace-2);
      overflow-wrap: anywhere;
    }
    .meta {
      display: block;
      color: var(--ts-texte-attenue);
    }
    dl {
      margin: var(--ts-espace-2) 0 0;
      display: grid;
      gap: var(--ts-espace-1);
    }
    dl div {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }
    dt {
      font-weight: 600;
    }
    dd {
      margin: 0;
    }
    .mention {
      margin: var(--ts-espace-2) 0 0;
    }
    .correction {
      display: grid;
      gap: var(--ts-espace-3);
      margin-top: var(--ts-espace-3);
      padding-left: var(--ts-espace-3);
      border-left: 2px solid var(--ts-bordure);
      min-width: 0;
    }
    .correction h4 {
      margin: 0;
    }
  `,
})
export class FormulairesCliniques implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_FORMULAIRES_CLINIQUES);
  readonly identifiantUsager = input.required<string>();

  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);
  private readonly rendu = viewChild(FormulaireDynamique);

  /** Versions en vigueur : servent à relire les fiches avec leurs libellés. */
  protected readonly offerts = signal<readonly FormulairePublie[]>([]);
  protected readonly applicables = signal<readonly FormulairePublie[]>([]);
  protected readonly contextes = signal<readonly ValeurDeReferentiel[]>([]);
  protected readonly enCours = signal<readonly VueResumeSaisie[]>([]);
  protected readonly fiches = signal<readonly VueFiche[]>([]);
  /** La fiche dont le panneau de signature est ouvert (critère 4.8, ADR-0041). */
  protected readonly signatureOuverte = signal<string | null>(null);
  protected readonly provenances = signal<Readonly<Record<string, Readonly<Record<string, OrigineAffichee>>>>>({});
  protected readonly saisie = signal<VueSaisie | null>(null);
  protected readonly codeChoisi = signal('');
  protected readonly contexteChoisi = signal('');
  protected readonly annonce = signal('');
  protected readonly etatDeSauvegarde = signal('');
  private readonly enAttente = signal<Record<string, string> | null>(null);
  private minuterie: ReturnType<typeof setTimeout> | null = null;

  protected readonly titres = computed(() => {
    const titres = new Map<string, string>();
    for (const formulaire of [...this.offerts(), ...this.applicables()]) {
      titres.set(formulaire.code, formulaire.titre);
    }
    return titres;
  });

  constructor() {
    inject(DestroyRef).onDestroy(() => this.annulerLaMinuterie());
  }

  async ngOnInit(): Promise<void> {
    await Promise.all([
      this.chargerLesOfferts(),
      this.chargerLesApplicables(),
      this.chargerLesContextes(),
      this.chargerLesFiches(),
      this.chargerLesSaisiesEnCours(),
      this.chargerLesProvenances(),
    ]);
  }

  protected titreDe(code: string): string {
    return this.titres().get(code) ?? code;
  }

  protected choisir(evenement: Event): void {
    this.codeChoisi.set((evenement.target as HTMLSelectElement).value);
  }

  protected async choisirLeContexte(evenement: Event): Promise<void> {
    this.contexteChoisi.set((evenement.target as HTMLSelectElement).value);
    this.codeChoisi.set('');
    await this.chargerLesApplicables();
  }

  /** Ouvre une saisie préremplie depuis le dossier (critère 4.4). */
  protected async ouvrir(): Promise<void> {
    const code = this.codeChoisi();
    if (!code) {
      return;
    }
    try {
      const ouverte = await firstValueFrom(
        this.http.post<VueSaisie>(
          urlApi(`/api/formulaires/${encodeURIComponent(code)}/usagers/${this.usager()}/saisies`),
          { contexte: this.contexteChoisi() || null },
        ),
      );
      this.saisie.set(ouverte);
      this.etatDeSauvegarde.set(this.t('ecran.formulaires-cliniques.brouillon-ouvert-il-s-enregistre-au-fil'));
      this.annonce.set(this.t('ecran.formulaires-cliniques.saisie-ouverte', { formulaire: ouverte.formulaire.titre }));
      await this.chargerLesSaisiesEnCours();
    } catch {
      // Le refus (formulaire non applicable, retiré) est expliqué par l'intercepteur.
    }
  }

  protected async reprendre(identifiant: string): Promise<void> {
    try {
      const reprise = await firstValueFrom(
        this.http.get<VueSaisie>(urlApi(`/api/formulaires/usagers/${this.usager()}/saisies/${identifiant}`)),
      );
      this.saisie.set(reprise);
      this.etatDeSauvegarde.set(this.t('ecran.formulaires-cliniques.brouillon-repris-il-s-enregistre-au-fil'));
      this.annonce.set(this.t('ecran.formulaires-cliniques.saisie-reprise', { formulaire: reprise.formulaire.titre }));
    } catch {
      // L'intercepteur explique le refus.
    }
  }

  /** Sauvegarde automatique : après un court silence de frappe, sans jamais déplacer le focus. */
  protected programmerLaSauvegarde(saisie: VueSaisie, reponses: Record<string, string>): void {
    this.enAttente.set(reponses);
    this.etatDeSauvegarde.set(this.t('ecran.formulaires-cliniques.modifications-non-enregistrees'));
    this.annulerLaMinuterie();
    this.minuterie = setTimeout(() => void this.sauvegarder(saisie), DELAI_DE_SAUVEGARDE_MS);
  }

  protected async enregistrerMaintenant(saisie: VueSaisie): Promise<void> {
    this.annulerLaMinuterie();
    await this.sauvegarder(saisie);
  }

  protected async finaliser(saisie: VueSaisie, reponses: Record<string, string>): Promise<void> {
    this.annulerLaMinuterie();
    try {
      await firstValueFrom(
        this.http.post(
          urlApi(`/api/formulaires/usagers/${this.usager()}/saisies/${saisie.identifiant}/finalisation`),
          { reponses },
        ),
      );
    } catch {
      // Refusée, la saisie reste en cours et à l'écran : rien n'est perdu.
      return;
    }
    this.notifications.succes(this.t('ecran.formulaires-cliniques.fiche-enregistree', { formulaire: saisie.formulaire.titre }));
    this.annonce.set(this.t('ecran.formulaires-cliniques.fiche-enregistree', { formulaire: saisie.formulaire.titre }));
    this.fermer();
    await Promise.all([this.chargerLesFiches(), this.chargerLesSaisiesEnCours(), this.chargerLesProvenances()]);
  }

  protected async abandonner(saisie: VueSaisie): Promise<void> {
    this.annulerLaMinuterie();
    try {
      await firstValueFrom(
        this.http.delete(urlApi(`/api/formulaires/usagers/${this.usager()}/saisies/${saisie.identifiant}`)),
      );
    } catch {
      return;
    }
    this.annonce.set(this.t('ecran.formulaires-cliniques.saisie-abandonnee', { formulaire: saisie.formulaire.titre }));
    this.fermer();
    await this.chargerLesSaisiesEnCours();
  }

  /** Libellé tel que la version remplie le présentait, si elle est offerte ou déjà lue (US-620). */
  protected libelle(fiche: VueFiche, code: string): string {
    return this.questionDe(fiche, code)?.libelle ?? code;
  }

  protected valeur(fiche: VueFiche, code: string, valeur: string): string {
    const question = this.questionDe(fiche, code);
    if (question?.type === 'OUI_NON') {
      return this.t(valeur === 'OUI' ? 'ecran.formulaires-cliniques.oui' : 'ecran.formulaires-cliniques.non');
    }
    return question?.choix.find((option) => option.code === valeur)?.libelle ?? valeur;
  }

  protected provenanceDe(fiche: VueFiche, code: string): OrigineAffichee | null {
    return this.provenances()[fiche.identifiant]?.[code] ?? null;
  }

  /** Fiche dont la correction est ouverte; une seule à la fois (Devis 4.6). */
  protected readonly ficheACorriger = signal<string | null>(null);
  protected readonly motifDeCorrection = signal('');

  /**
   * Versions qui ont recueilli des fiches et ne sont plus offertes, lues à la demande (US-620, Devis 4.6), par
   * code et numéro de version.
   */
  private readonly versionsRetirees = signal<Readonly<Record<string, FormulairePublie>>>({});

  /**
   * La version qui a recueilli la fiche : offerte, ou retirée depuis et déjà lue. La correction s'y remplit, et les
   * libellés de la fiche s'y lisent.
   */
  protected formulaireDe(fiche: VueFiche): FormulairePublie | null {
    return this.offerts().find(
      (offert) => offert.code === fiche.codeFormulaire && offert.numeroVersion === fiche.numeroVersion,
    ) ?? this.versionsRetirees()[cleDeVersion(fiche)] ?? null;
  }

  /** La version de la fiche est-elle encore offerte? */
  protected estOfferte(fiche: VueFiche): boolean {
    return this.offerts().some(
      (offert) => offert.code === fiche.codeFormulaire && offert.numeroVersion === fiche.numeroVersion,
    );
  }

  /** Le motif est exigé sauf si la règle du formulaire le rend facultatif (Devis 4.7). */
  protected motifExige(fiche: VueFiche): boolean {
    return fiche.motifDeCorrectionExige !== false;
  }

  /** Ouvre la correction; la version d'une fiche qui n'est plus offerte est d'abord lue au serveur (US-620). */
  protected async ouvrirLaCorrection(fiche: VueFiche): Promise<void> {
    if (!this.formulaireDe(fiche)) {
      try {
        const version = await firstValueFrom(this.http.get<FormulairePublie>(
          urlApi(`/api/formulaires/usagers/${this.usager()}/fiches/${encodeURIComponent(fiche.identifiant)}/version`),
        ));
        this.versionsRetirees.update((lues) => ({ ...lues, [cleDeVersion(fiche)]: version }));
      } catch {
        // L'intercepteur explique le refus (formulaire réservé à un autre champ d'exercice, fiche introuvable).
        return;
      }
    }
    this.ficheACorriger.set(fiche.identifiant);
    this.motifDeCorrection.set('');
  }

  protected fermerLaCorrection(): void {
    this.ficheACorriger.set(null);
  }

  protected changerLeMotif(evenement: Event): void {
    this.motifDeCorrection.set((evenement.target as HTMLTextAreaElement).value);
  }

  /** Corrige par une fiche nouvelle, liée; le serveur refuse un motif manquant quand la règle l'exige. */
  protected async corriger(fiche: VueFiche, reponses: Record<string, string>): Promise<void> {
    const motif = this.motifDeCorrection().trim();
    if (!motif && this.motifExige(fiche)) {
      this.annonce.set(this.t('ecran.formulaires-cliniques.le-motif-de-la-correction-est-obligatoire'));
      return;
    }
    try {
      await firstValueFrom(
        this.http.post(
          urlApi(`/api/formulaires/usagers/${this.usager()}/fiches/${encodeURIComponent(fiche.identifiant)}/correction`),
          { reponses, motif: motif || null },
        ),
      );
    } catch {
      return;
    }
    this.notifications.succes(this.t('ecran.formulaires-cliniques.fiche-corrigee-la-fiche-d-origine-demeure', { fiche: fiche.titre }));
    this.annonce.set(this.t('ecran.formulaires-cliniques.fiche-corrigee', { fiche: fiche.titre }));
    this.ficheACorriger.set(null);
    await this.chargerLesFiches();
  }

  private async sauvegarder(saisie: VueSaisie): Promise<void> {
    const reponses = this.enAttente();
    if (reponses === null) {
      this.etatDeSauvegarde.set(this.t('ecran.formulaires-cliniques.aucune-modification-a-enregistrer'));
      return;
    }
    try {
      const retenu = await firstValueFrom(
        this.http.put<{ modifieeA: string }>(
          urlApi(`/api/formulaires/usagers/${this.usager()}/saisies/${saisie.identifiant}`),
          { reponses },
        ),
      );
      this.enAttente.set(null);
      const heure = new Date(retenu.modifieeA).toLocaleTimeString(regionDuDocument(), {
        hour: '2-digit',
        minute: '2-digit',
      });
      this.etatDeSauvegarde.set(this.t('ecran.formulaires-cliniques.brouillon-enregistre', { heure }));
    } catch {
      this.etatDeSauvegarde.set(
        this.t('ecran.formulaires-cliniques.le-brouillon-n-a-pas-pu-etre-enregistre-vos'),
      );
    }
  }

  private fermer(): void {
    this.saisie.set(null);
    this.enAttente.set(null);
    this.codeChoisi.set('');
    this.etatDeSauvegarde.set('');
    this.rendu()?.reinitialiser();
  }

  private annulerLaMinuterie(): void {
    if (this.minuterie !== null) {
      clearTimeout(this.minuterie);
      this.minuterie = null;
    }
  }

  protected basculerLaSignature(fiche: string): void {
    this.signatureOuverte.set(this.signatureOuverte() === fiche ? null : fiche);
  }

  private usager(): string {
    return encodeURIComponent(this.identifiantUsager());
  }

  private questionDe(fiche: VueFiche, code: string) {
    return this.formulaireDe(fiche)?.questions.find((question) => question.code === code) ?? null;
  }

  private async chargerLesOfferts(): Promise<void> {
    this.offerts.set(await this.lire<FormulairePublie[]>(urlApi('/api/formulaires'), []));
  }

  private async chargerLesApplicables(): Promise<void> {
    const contexte = this.contexteChoisi();
    try {
      this.applicables.set(
        await firstValueFrom(
          this.http.get<FormulairePublie[]>(urlApi(`/api/formulaires/usagers/${this.usager()}/applicables`), {
            params: contexte ? new HttpParams().set('contexte', contexte) : undefined,
          }),
        ),
      );
    } catch {
      this.applicables.set([]);
    }
  }

  private async chargerLesContextes(): Promise<void> {
    const valeurs = await this.lire<ValeurDeReferentiel[]>(
      urlApi('/api/referentiels/contexte-d-intervention'),
      [],
    );
    this.contextes.set(valeurs.filter((valeur) => valeur.active));
  }

  private async chargerLesFiches(): Promise<void> {
    this.fiches.set(await this.lire<VueFiche[]>(urlApi(`/api/formulaires/usagers/${this.usager()}/fiches`), []));
  }

  private async chargerLesSaisiesEnCours(): Promise<void> {
    this.enCours.set(
      await this.lire<VueResumeSaisie[]>(urlApi(`/api/formulaires/usagers/${this.usager()}/saisies`), []),
    );
  }

  private async chargerLesProvenances(): Promise<void> {
    this.provenances.set(
      await this.lire<Record<string, Record<string, OrigineAffichee>>>(
        urlApi(`/api/formulaires/usagers/${this.usager()}/provenances`),
        {},
      ),
    );
  }

  private async lire<T>(adresse: string, defaut: T): Promise<T> {
    try {
      return await firstValueFrom(this.http.get<T>(adresse));
    } catch {
      return defaut;
    }
  }
}
