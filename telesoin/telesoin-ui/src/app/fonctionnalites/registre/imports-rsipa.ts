import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { LIBELLES_IMPORTS_RSIPA } from './libelles-imports-rsipa';
import {
  ChampRsipa,
  EcritureDesDatesRsipa,
  EncodageRsipa,
  FichierChoisi,
  FormatRsipa,
  IssueRsipa,
  LigneDuRapport,
  RapportRsipa,
  SaisieDeFormat,
  SeparateurRsipa,
  ServiceImportsRsipa,
  TAILLE_MAXIMALE_RSIPA,
  UsagerApparie,
  VersionDuFormat,
  enBase64,
} from './service-imports-rsipa';

type Cle = keyof typeof LIBELLES_IMPORTS_RSIPA;

/** La clé du libellé d'une valeur codée : « A_VERSER » se lit « a-verser » (CleDeLibelle, ADR-0108). */
function cle(prefixe: string, valeur: string): Cle {
  return `ecran.imports-rsipa.${prefixe}.${valeur.toLowerCase().replaceAll('_', '-')}` as Cle;
}

/** La couleur double toujours le texte de l'issue, jamais seule (WCAG 1.4.1). */
const BADGES: Readonly<Record<IssueRsipa, string>> = {
  A_VERSER: 'ts-badge--succes',
  DEJA_VERSEE: 'ts-badge--neutre',
  AMBIGUE: 'ts-badge--vigilance',
  REJETEE: 'ts-badge--critique',
};

const ENCODAGES: readonly EncodageRsipa[] = ['UTF_8', 'WINDOWS_1252', 'ISO_8859_1'];
const SEPARATEURS: readonly SeparateurRsipa[] = ['POINT_VIRGULE', 'VIRGULE', 'TABULATION', 'BARRE_VERTICALE'];
const DATES: readonly EcritureDesDatesRsipa[] = ['AAAA_MM_JJ', 'JJ_MM_AAAA'];

/**
 * Évaluations du RSIPA lues d'un fichier CSV (addenda 1, Q13; critères 4.4 et 3.2; ADR-0177). L'OEMC et le profil
 * ISO-SMAF restent au RSIPA : on en choisit l'export, on l'essaie à blanc — chaque ligne dit ce qu'il en adviendra —,
 * on tranche les lignes ambiguës, puis on verse. Le format du fichier se décrit ici, en versions.
 *
 * <p>Les formulaires s'ouvrent dans le flux de la page; rien ne recouvre le compte rendu.
 */
@Component({
  selector: 'ts-imports-rsipa',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule],
  styles: `
    :host { display: block; }
    .introduction, .precision, .meta { margin: 0; color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); overflow-wrap: anywhere; }
    .ts-carte { margin-top: var(--ts-espace-5); }
    .formulaire { display: grid; gap: var(--ts-espace-3); min-width: 0; }
    .grille { display: grid; grid-template-columns: repeat(auto-fill, minmax(14rem, 1fr)); gap: var(--ts-espace-3); }
    .ts-champ { min-width: 0; }
    .ts-champ__controle { max-width: 100%; }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .alerte { margin: 0; color: var(--ts-critique); }
    .lignes { list-style: none; margin: var(--ts-espace-3) 0 0; padding: 0; display: flex; flex-direction: column; gap: var(--ts-espace-2); }
    .ligne { padding: var(--ts-espace-3) var(--ts-espace-4); border: 1px solid var(--ts-bordure); border-radius: var(--ts-rayon-m); background: var(--ts-surface); min-width: 0; overflow-wrap: anywhere; display: grid; gap: var(--ts-espace-1); }
    .ligne__titre { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: center; }
    .ligne p { margin: 0; }
    .definitions { display: grid; grid-template-columns: minmax(0, max-content) minmax(0, 1fr); gap: var(--ts-espace-1) var(--ts-espace-3); margin: 0; }
    .definitions dt { font-weight: 600; }
    .definitions dd { margin: 0; overflow-wrap: anywhere; }
    h3 { margin: var(--ts-espace-4) 0 var(--ts-espace-2); font-size: var(--ts-taille-m); }
    .versions { margin: 0; padding-inline-start: var(--ts-espace-5); }
    @media (max-width: 30rem) { .definitions { grid-template-columns: minmax(0, 1fr); } }
  `,
  template: `
    <h1>{{ t('ecran.imports-rsipa.titre') }}</h1>
    <p class="introduction">{{ t('ecran.imports-rsipa.introduction') }}</p>

    <section class="ts-carte" aria-labelledby="titre-fichier-rsipa">
      <div class="ts-carte__entete">
        <h2 id="titre-fichier-rsipa">{{ t('ecran.imports-rsipa.fichier.titre') }}</h2>
      </div>
      <div class="ts-carte__corps formulaire">
        @if (format(); as f) {
          <p class="precision">{{ formatQuiLit(f.enVigueur) }}</p>
        }
        <form class="formulaire" novalidate (submit)="$event.preventDefault(); essayer()">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="rsipa-fichier">{{ t('ecran.imports-rsipa.fichier') }}</label>
            <input id="rsipa-fichier" type="file" accept=".csv,.txt,text/csv,text/plain" class="ts-champ__controle"
                   aria-describedby="rsipa-fichier-aide" (change)="choisir($any($event.target).files)" />
            <p id="rsipa-fichier-aide" class="precision">{{ t('ecran.imports-rsipa.fichier.aide') }}</p>
          </div>
          @if (tropGros()) {
            <p class="alerte" role="alert">{{ t('ecran.imports-rsipa.fichier.trop-gros') }}</p>
          }
          <div class="actions">
            <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!fichier()">
              {{ t('ecran.imports-rsipa.essayer') }}
            </button>
          </div>
        </form>
      </div>
    </section>

    @if (rapport(); as r) {
      <section class="ts-carte" aria-labelledby="titre-compte-rendu-rsipa">
        <div class="ts-carte__entete">
          <h2 id="titre-compte-rendu-rsipa">{{ t('ecran.imports-rsipa.rapport.titre', { fichier: r.nomDuFichier }) }}</h2>
        </div>
        <div class="ts-carte__corps">
          <p role="status">
            <strong>{{ bilan(r) }}</strong>
            @if (verse()) {
              {{ t('ecran.imports-rsipa.rapport.versees', { versees: r.comptes.versees }) }}
            }
          </p>
          <h3 id="titre-lignes-rsipa">{{ t('ecran.imports-rsipa.rapport.lignes') }}</h3>
          <ol class="lignes" aria-labelledby="titre-lignes-rsipa">
            @for (ligne of r.lignes; track ligne.numero) {
              <li class="ligne">
                <div class="ligne__titre">
                  <strong>{{ t('ecran.imports-rsipa.colonne.ligne') }} {{ ligne.numero }}</strong>
                  <span class="ts-badge {{ badge(ligne.issue) }}">{{ t(cleDIssue(ligne.issue)) }}</span>
                  @if (ligne.versee) {
                    <span class="ts-badge ts-badge--succes">{{ t('ecran.imports-rsipa.versee') }}</span>
                  }
                </div>
                @if (ligne.usager; as usager) {
                  <p>{{ t('ecran.imports-rsipa.colonne.usager') }} : {{ nommer(usager) }}</p>
                }
                @if (ligne.evaluation; as evaluation) {
                  <p class="meta">{{ t('ecran.imports-rsipa.evaluation', { profil: evaluation.profil, le: jour(evaluation.evalueeLe) }) }}</p>
                }
                @if (ligne.motif) {
                  <p class="meta">{{ t(cleDeMotif(ligne.motif)) }}</p>
                }
                @if (ligne.issue === 'AMBIGUE' && !verse()) {
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" [for]="'decision-' + ligne.numero">
                      {{ t('ecran.imports-rsipa.decision', { ligne: ligne.numero }) }}
                    </label>
                    <select class="ts-champ__controle" [id]="'decision-' + ligne.numero"
                            (change)="decider(ligne, $any($event.target).value)">
                      <option value="">{{ t('ecran.imports-rsipa.ne-pas-verser') }}</option>
                      @for (candidat of ligne.candidats; track candidat.identifiant) {
                        <option [value]="candidat.identifiant" [selected]="decisions().get(ligne.numero) === candidat.identifiant">
                          {{ nommer(candidat) }}
                        </option>
                      }
                    </select>
                  </div>
                }
              </li>
            }
          </ol>
          @if (!verse()) {
            <div class="actions">
              <button type="button" class="ts-bouton ts-bouton--principal" [disabled]="!aVerser()" (click)="verser()">
                {{ t('ecran.imports-rsipa.verser') }}
              </button>
            </div>
          }
        </div>
      </section>
    }

    <section class="ts-carte" aria-labelledby="titre-format-rsipa">
      <div class="ts-carte__entete">
        <h2 id="titre-format-rsipa">{{ t('ecran.imports-rsipa.format.titre') }}</h2>
        @if (format() && !saisie()) {
          <button type="button" class="ts-bouton" (click)="ouvrir()">{{ t('ecran.imports-rsipa.format.decrire') }}</button>
        }
      </div>
      <div class="ts-carte__corps">
        @if (indisponible()) {
          <p class="precision">{{ t('ecran.imports-rsipa.indisponible') }}</p>
        }
        @if (saisie(); as s) {
          <form class="formulaire" novalidate (ngSubmit)="enregistrer()" aria-labelledby="titre-saisie-format"
                [attr.aria-describedby]="incomplet() ? 'erreur-format-rsipa' : null">
            <h3 id="titre-saisie-format">{{ t('ecran.imports-rsipa.format.decrire') }}</h3>
            <div class="grille">
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="format-encodage">{{ t('ecran.imports-rsipa.format.encodage') }}</label>
                <select id="format-encodage" class="ts-champ__controle" name="encodage" [(ngModel)]="s.encodage">
                  @for (valeur of encodages; track valeur) {
                    <option [value]="valeur">{{ t(cleDEncodage(valeur)) }}</option>
                  }
                </select>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="format-separateur">{{ t('ecran.imports-rsipa.format.separateur') }}</label>
                <select id="format-separateur" class="ts-champ__controle" name="separateur" [(ngModel)]="s.separateur">
                  @for (valeur of separateurs; track valeur) {
                    <option [value]="valeur">{{ t(cleDeSeparateur(valeur)) }}</option>
                  }
                </select>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="format-dates">{{ t('ecran.imports-rsipa.format.dates') }}</label>
                <select id="format-dates" class="ts-champ__controle" name="dates" [(ngModel)]="s.dates">
                  @for (valeur of ecritures; track valeur) {
                    <option [value]="valeur">{{ t(cleDEcriture(valeur)) }}</option>
                  }
                </select>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="format-systeme">{{ t('ecran.imports-rsipa.format.systeme') }}</label>
                <input id="format-systeme" class="ts-champ__controle" name="systeme" maxlength="32"
                       aria-describedby="format-systeme-aide" [(ngModel)]="s.systemeSource" />
                <p id="format-systeme-aide" class="precision">{{ t('ecran.imports-rsipa.format.systeme.aide') }}</p>
              </div>
            </div>
            <fieldset class="formulaire">
              <legend>{{ t('ecran.imports-rsipa.format.colonnes') }}</legend>
              <p class="precision" id="format-colonnes-aide">{{ t('ecran.imports-rsipa.format.colonnes.aide') }}</p>
              <div class="grille">
                @for (champ of champs(); track champ) {
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" [for]="'colonne-' + champ">{{ t(cleDeChamp(champ)) }}</label>
                    <input class="ts-champ__controle" [id]="'colonne-' + champ" [name]="'colonne-' + champ" maxlength="60"
                           aria-describedby="format-colonnes-aide" [(ngModel)]="s.colonnes[champ]" />
                  </div>
                }
              </div>
            </fieldset>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="format-motif">{{ t('ecran.imports-rsipa.format.motif') }}</label>
              <textarea id="format-motif" class="ts-champ__controle" name="motif" rows="2" maxlength="500"
                        [(ngModel)]="s.motif"></textarea>
            </div>
            @if (incomplet()) {
              <p id="erreur-format-rsipa" class="alerte" role="alert">{{ t('ecran.imports-rsipa.format.incomplet') }}</p>
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.imports-rsipa.format.enregistrer') }}</button>
              <button type="button" class="ts-bouton" (click)="fermer()">{{ t('ecran.imports-rsipa.format.annuler') }}</button>
            </div>
          </form>
        }
        @if (format(); as f) {
          <h3 id="titre-format-en-vigueur">{{ t('ecran.imports-rsipa.format.en-vigueur') }} :
            {{ f.enVigueur.gabarit ? t('ecran.imports-rsipa.format.gabarit') : t('ecran.imports-rsipa.format.version', { version: f.enVigueur.version }) }}</h3>
          <dl class="definitions" aria-labelledby="titre-format-en-vigueur">
            <dt>{{ t('ecran.imports-rsipa.format.encodage') }}</dt>
            <dd>{{ t(cleDEncodage(f.enVigueur.encodage)) }}</dd>
            <dt>{{ t('ecran.imports-rsipa.format.separateur') }}</dt>
            <dd>{{ t(cleDeSeparateur(f.enVigueur.separateur)) }}</dd>
            <dt>{{ t('ecran.imports-rsipa.format.dates') }}</dt>
            <dd>{{ t(cleDEcriture(f.enVigueur.dates)) }}</dd>
            <dt>{{ t('ecran.imports-rsipa.format.systeme') }}</dt>
            <dd>{{ f.enVigueur.systemeSource }}</dd>
            @for (champ of champs(); track champ) {
              <dt>{{ t(cleDeChamp(champ)) }}</dt>
              <dd>{{ f.enVigueur.colonnes[champ] || t('ecran.imports-rsipa.format.non-lue') }}</dd>
            }
          </dl>
          @if (f.versions.length > 0) {
            <h3 id="titre-versions-rsipa">{{ t('ecran.imports-rsipa.format.versions') }}</h3>
            <ul class="versions" aria-labelledby="titre-versions-rsipa">
              @for (version of f.versions; track version.version) {
                <li class="meta">{{ t('ecran.imports-rsipa.format.declaree', { version: version.version, motif: version.motif ?? '', par: version.declarePar ?? '', le: (version.declareLe | date: 'longDate') }) }}</li>
              }
            </ul>
          }
        }
      </div>
    </section>
  `,
})
export class ImportsRsipa {
  protected readonly t = libellesDeLEcran(LIBELLES_IMPORTS_RSIPA);
  private readonly service = inject(ServiceImportsRsipa);
  private readonly notifications = inject(Notifications);
  private readonly dates = new DateRegionale();

  protected readonly encodages = ENCODAGES;
  protected readonly separateurs = SEPARATEURS;
  protected readonly ecritures = DATES;

  protected readonly format = signal<FormatRsipa | null>(null);
  protected readonly indisponible = signal(false);
  protected readonly fichier = signal<FichierChoisi | null>(null);
  protected readonly tropGros = signal(false);
  protected readonly rapport = signal<RapportRsipa | null>(null);
  protected readonly decisions = signal<ReadonlyMap<number, string>>(new Map());
  protected readonly verse = signal(false);
  protected readonly saisie = signal<SaisieDeFormat | null>(null);
  protected readonly incomplet = signal(false);

  protected readonly champs = computed<readonly ChampRsipa[]>(() => (this.format()?.champs ?? []).map((un) => un.champ));

  /** Vrai s'il y a quelque chose à verser : une ligne sûre, ou une ligne ambiguë tranchée. */
  protected readonly aVerser = computed(() => {
    const rapport = this.rapport();
    return !!rapport && (rapport.comptes.aVerser > 0 || [...this.decisions().values()].some((usager) => usager !== ''));
  });

  constructor() {
    void this.lireLeFormat();
  }

  private async lireLeFormat(): Promise<void> {
    try {
      this.format.set(await this.service.format());
      this.indisponible.set(false);
    } catch {
      // L'intercepteur l'a dit; l'écran le redit.
      this.indisponible.set(true);
    }
  }

  protected async choisir(fichiers: FileList | null): Promise<void> {
    const choisi = fichiers?.item(0) ?? null;
    this.rapport.set(null);
    this.verse.set(false);
    this.decisions.set(new Map());
    this.tropGros.set(!!choisi && choisi.size > TAILLE_MAXIMALE_RSIPA);
    if (!choisi || this.tropGros()) {
      this.fichier.set(null);
      return;
    }
    this.fichier.set({ nom: choisi.name, contenu: await enBase64(choisi) });
  }

  protected async essayer(): Promise<void> {
    const fichier = this.fichier();
    if (!fichier) {
      return;
    }
    try {
      this.rapport.set(await this.service.essayer(fichier));
      this.verse.set(false);
      this.decisions.set(new Map());
    } catch {
      // Présenté par l'intercepteur : encodage étranger, colonnes absentes, fichier trop long.
    }
  }

  protected decider(ligne: LigneDuRapport, usager: string): void {
    const decisions = new Map(this.decisions());
    decisions.set(ligne.numero, usager);
    this.decisions.set(decisions);
  }

  protected async verser(): Promise<void> {
    const fichier = this.fichier();
    if (!fichier) {
      return;
    }
    try {
      const rapport = await this.service.verser(fichier, this.decisions());
      this.rapport.set(rapport);
      this.verse.set(true);
      this.notifications.succes(this.t('ecran.imports-rsipa.rapport.versees', { versees: rapport.comptes.versees }));
    } catch {
      // Présenté par l'intercepteur : décision hors des candidats, droit retiré.
    }
  }

  protected ouvrir(): void {
    const enVigueur = this.format()!.enVigueur;
    this.incomplet.set(false);
    this.saisie.set({
      encodage: enVigueur.encodage, separateur: enVigueur.separateur, dates: enVigueur.dates,
      systemeSource: enVigueur.systemeSource, colonnes: { ...enVigueur.colonnes }, motif: '',
    });
  }

  protected fermer(): void {
    this.saisie.set(null);
    this.incomplet.set(false);
  }

  protected async enregistrer(): Promise<void> {
    const saisie = this.saisie()!;
    const rempli = (champ: ChampRsipa): boolean => !!saisie.colonnes[champ]?.trim();
    this.incomplet.set(!saisie.systemeSource.trim() || !saisie.motif.trim() || !rempli('DATE_EVALUATION')
      || !rempli('PROFIL_ISO_SMAF') || (!rempli('NAM') && !rempli('IDENTIFIANT_SOURCE')));
    if (this.incomplet()) {
      return;
    }
    try {
      const format = await this.service.decrire(saisie);
      this.format.set(format);
      this.fermer();
      this.notifications.succes(this.t('ecran.imports-rsipa.format.enregistre', { version: format.enVigueur.version }));
    } catch {
      // Présenté par l'intercepteur : nom de colonne refusé, version concurrente.
    }
  }

  protected formatQuiLit(version: VersionDuFormat): string {
    return version.gabarit ? this.t('ecran.imports-rsipa.format-gabarit')
      : this.t('ecran.imports-rsipa.format-version', { version: version.version });
  }

  protected bilan(rapport: RapportRsipa): string {
    return this.t('ecran.imports-rsipa.rapport.bilan', { ...rapport.comptes });
  }

  protected badge(issue: IssueRsipa): string {
    return BADGES[issue];
  }

  protected nommer(usager: UsagerApparie): string {
    return this.t('ecran.imports-rsipa.usager', { nom: usager.nom, prenom: usager.prenom,
      naissance: this.jour(usager.naissance) });
  }

  protected jour(jour: string): string {
    return String(this.dates.transform(jour, 'longDate'));
  }

  protected cleDIssue(issue: IssueRsipa): Cle {
    return cle('issue', issue);
  }

  protected cleDeMotif(motif: string): Cle {
    return cle('motif', motif);
  }

  protected cleDeChamp(champ: ChampRsipa): Cle {
    return cle('champ', champ);
  }

  protected cleDEncodage(encodage: EncodageRsipa): Cle {
    return cle('encodage', encodage);
  }

  protected cleDeSeparateur(separateur: SeparateurRsipa): Cle {
    return cle('separateur', separateur);
  }

  protected cleDEcriture(ecriture: EcritureDesDatesRsipa): Cle {
    return cle('dates', ecriture);
  }
}
