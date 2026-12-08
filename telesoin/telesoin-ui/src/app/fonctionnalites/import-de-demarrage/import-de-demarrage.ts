import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, Injector, OnInit, afterNextRender, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { LIBELLES_IMPORT_DE_DEMARRAGE } from './libelles-import-de-demarrage';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

type Cle = keyof typeof LIBELLES_IMPORT_DE_DEMARRAGE;

export interface Colonne {
  readonly nom: string;
  readonly requise: boolean;
}

export interface Comptes {
  readonly lues: number;
  readonly nouveaux: number;
  readonly existants: number;
  readonly aTrancher: number;
  readonly refusees: number;
  readonly suivisOuverts: number;
  readonly suivisDejaOuverts: number;
}

export interface LigneDuRapport {
  readonly numero: number;
  readonly issue: 'NOUVEL_USAGER' | 'USAGER_EXISTANT' | 'A_TRANCHER' | 'REFUSEE';
  readonly suivi: 'AUCUN' | 'OUVERTURE' | 'DEJA_OUVERT';
  readonly usager: string | null;
  readonly raison: string | null;
  readonly ecarts: readonly string[];
}

export interface Rapport {
  readonly identifiant: string;
  readonly auteur: string;
  readonly le: string;
  readonly nomFichier: string;
  readonly empreinte: string;
  readonly simulation: boolean;
  readonly comptes: Comptes;
  readonly lignes: readonly LigneDuRapport[];
}

export interface Resume {
  readonly identifiant: string;
  readonly auteur: string;
  readonly le: string;
  readonly nomFichier: string;
  readonly empreinte: string;
  readonly comptes: Comptes;
}

/** Ce que contient chaque colonne, dans la langue de l'écran. */
const CONTENUS: Readonly<Record<string, Cle>> = {
  nam: 'ecran.import-de-demarrage.colonne-nam',
  nom: 'ecran.import-de-demarrage.colonne-nom',
  prenom: 'ecran.import-de-demarrage.colonne-prenom',
  date_de_naissance: 'ecran.import-de-demarrage.colonne-date-de-naissance',
  telephone: 'ecran.import-de-demarrage.colonne-telephone',
  courriel: 'ecran.import-de-demarrage.colonne-courriel',
  protocole: 'ecran.import-de-demarrage.colonne-protocole',
  version_protocole: 'ecran.import-de-demarrage.colonne-version-protocole',
  equipe: 'ecran.import-de-demarrage.colonne-equipe',
};

/** Les colonnes du suivi deviennent requises dès qu'un protocole est donné. */
const COLONNES_DU_SUIVI = new Set(['version_protocole', 'equipe']);

const ISSUES: Readonly<Record<LigneDuRapport['issue'], Cle>> = {
  NOUVEL_USAGER: 'ecran.import-de-demarrage.issue-nouvel-usager',
  USAGER_EXISTANT: 'ecran.import-de-demarrage.issue-usager-existant',
  A_TRANCHER: 'ecran.import-de-demarrage.issue-a-trancher',
  REFUSEE: 'ecran.import-de-demarrage.issue-refusee',
};

const CHAMPS: Readonly<Record<string, Cle>> = {
  nom: 'ecran.import-de-demarrage.champ-nom',
  prenom: 'ecran.import-de-demarrage.champ-prenom',
  dateDeNaissance: 'ecran.import-de-demarrage.champ-date-de-naissance',
  telephone: 'ecran.import-de-demarrage.champ-telephone',
  courriel: 'ecran.import-de-demarrage.champ-courriel',
};

/**
 * Import des dossiers de démarrage (critère 19.13, ADR-0128) — l'administration dépose un fichier au format de
 * Télésoin, le simule, puis l'exécute; les rapports d'exécution se relisent et se téléchargent.
 *
 * <p>L'écran ne contrôle rien lui-même : le serveur refuse le fichier mal formé (la raison s'affiche dans la région
 * « Messages ») et rend, ligne par ligne, ce qu'il ferait ou a fait. L'exécution n'est offerte qu'après la simulation
 * du même fichier : on n'écrit pas ce qu'on n'a pas lu.
 */
@Component({
  selector: 'ts-import-de-demarrage',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, DateRegionale, RouterLink],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.import-de-demarrage.titre') }}</h1>
        <p class="ts-entete-page__precision">{{ t('ecran.import-de-demarrage.precision') }}</p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-format">
      <div class="ts-carte__entete">
        <h2 id="titre-format">{{ t('ecran.import-de-demarrage.format') }}</h2>
        <button type="button" class="ts-bouton" (click)="telechargerLeGabarit()">
          {{ t('ecran.import-de-demarrage.telecharger-le-gabarit') }}
        </button>
      </div>
      <div class="ts-carte__corps">
        <p>{{ t('ecran.import-de-demarrage.format-precision') }}</p>
        <div class="tableau-defilant">
          <table>
            <caption class="ts-lecteur-ecran">{{ t('ecran.import-de-demarrage.colonnes-du-format') }}</caption>
            <thead>
              <tr>
                <th scope="col">{{ t('ecran.import-de-demarrage.colonne') }}</th>
                <th scope="col">{{ t('ecran.import-de-demarrage.requise') }}</th>
                <th scope="col">{{ t('ecran.import-de-demarrage.contenu') }}</th>
              </tr>
            </thead>
            <tbody>
              @for (colonne of colonnes(); track colonne.nom) {
                <tr>
                  <th scope="row"><code>{{ colonne.nom }}</code></th>
                  <td>{{ requise(colonne) }}</td>
                  <td>{{ contenu(colonne) }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-depot">
      <div class="ts-carte__entete">
        <h2 id="titre-depot">{{ t('ecran.import-de-demarrage.deposer') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="fichier-de-demarrage">{{ t('ecran.import-de-demarrage.fichier') }}</label>
          <input
            id="fichier-de-demarrage"
            class="ts-champ__controle"
            type="file"
            accept=".csv,text/csv"
            aria-describedby="fichier-choisi"
            (change)="choisir($event)"
          />
          <p id="fichier-choisi" class="attenue">
            {{ fichier() ? t('ecran.import-de-demarrage.fichier-choisi', { nom: fichier()!.name }) : t('ecran.import-de-demarrage.aucun-fichier') }}
          </p>
        </div>
        <div class="actions">
          <button type="button" class="ts-bouton ts-bouton--principal" [disabled]="!fichier()" (click)="simuler()">
            {{ t('ecran.import-de-demarrage.simuler') }}
          </button>
          <button
            type="button"
            class="ts-bouton"
            [disabled]="!executable()"
            aria-describedby="condition-d-execution"
            (click)="executer()"
          >
            {{ t('ecran.import-de-demarrage.executer') }}
          </button>
        </div>
        <p id="condition-d-execution" class="attenue">{{ t('ecran.import-de-demarrage.executer-apres-simulation') }}</p>
      </div>
    </section>

    @if (rapport(); as r) {
      <section class="ts-carte rapport" aria-labelledby="titre-rapport">
        <div class="ts-carte__entete">
          <h2 id="titre-rapport" tabindex="-1">
            @if (r.simulation) {
              {{ t('ecran.import-de-demarrage.rapport-de-simulation', { nom: r.nomFichier }) }}
            } @else {
              {{ t('ecran.import-de-demarrage.rapport-d-execution', { nom: r.nomFichier, date: (r.le | date: 'medium'), auteur: r.auteur }) }}
            }
          </h2>
        </div>
        <div class="ts-carte__corps">
          <dl class="comptes">
            @for (compte of comptes(r.comptes); track compte.cle) {
              <div class="compte">
                <dt>{{ t(compte.cle) }}</dt>
                <dd>{{ compte.valeur }}</dd>
              </div>
            }
          </dl>

          <h3>{{ t('ecran.import-de-demarrage.lignes-a-revoir') }}</h3>
          @if (aRevoir().length > 0) {
            <div class="tableau-defilant">
              <table>
                <caption class="ts-lecteur-ecran">{{ t('ecran.import-de-demarrage.lignes-a-revoir') }}</caption>
                <thead>
                  <tr>
                    <th scope="col">{{ t('ecran.import-de-demarrage.ligne') }}</th>
                    <th scope="col">{{ t('ecran.import-de-demarrage.resultat') }}</th>
                    <th scope="col">{{ t('ecran.import-de-demarrage.raison') }}</th>
                    <th scope="col">{{ t('ecran.import-de-demarrage.fiche') }}</th>
                  </tr>
                </thead>
                <tbody>
                  @for (ligne of pagesARevoir.elements(); track ligne.numero) {
                    <tr>
                      <th scope="row">{{ ligne.numero }}</th>
                      <td>{{ t(issue(ligne)) }}</td>
                      <td>
                        {{ ligne.raison }}
                        @if (ligne.ecarts.length > 0) {
                          <br />{{ t('ecran.import-de-demarrage.ecarts', { champs: ecarts(ligne) }) }}
                        }
                      </td>
                      <td>
                        @if (ligne.usager) {
                          <a class="lien" [routerLink]="['/usagers', ligne.usager, 'fiche']"
                            [attr.aria-label]="t('ecran.import-de-demarrage.ouvrir-la-fiche-de-la-ligne', { numero: ligne.numero })"
                            >{{ t('ecran.import-de-demarrage.ouvrir-la-fiche') }}</a
                          >
                        }
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
              <ts-pagination [pagination]="pagesARevoir" [objet]="t('ecran.import-de-demarrage.lignes-a-revoir')" />
            </div>
          } @else {
            <p class="attenue">{{ t('ecran.import-de-demarrage.aucune-ligne-a-revoir') }}</p>
          }

          <div class="actions">
            @if (!r.simulation) {
              <button type="button" class="ts-bouton" (click)="telechargerLeRapport(r.identifiant)">
                {{ t('ecran.import-de-demarrage.telecharger-le-rapport') }}
              </button>
            }
            <button type="button" class="ts-bouton" (click)="fermer()">{{ t('ecran.import-de-demarrage.fermer-le-rapport') }}</button>
          </div>
        </div>
      </section>
    }

    <section class="ts-carte" aria-labelledby="titre-imports">
      <div class="ts-carte__entete">
        <h2 id="titre-imports">{{ t('ecran.import-de-demarrage.imports-executes') }}</h2>
      </div>
      <div class="ts-carte__corps">
        @if (chargement()) {
          <p class="attenue">{{ t('ecran.import-de-demarrage.chargement') }}</p>
        } @else if (rapports().length === 0) {
          <p class="attenue">{{ t('ecran.import-de-demarrage.aucun-import') }}</p>
        } @else {
          <div class="tableau-defilant">
            <table>
              <caption class="ts-lecteur-ecran">{{ t('ecran.import-de-demarrage.imports-executes') }}</caption>
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.import-de-demarrage.date') }}</th>
                  <th scope="col">{{ t('ecran.import-de-demarrage.nom-du-fichier') }}</th>
                  <th scope="col">{{ t('ecran.import-de-demarrage.auteur') }}</th>
                  <th scope="col">{{ t('ecran.import-de-demarrage.comptes') }}</th>
                  <th scope="col">{{ t('ecran.import-de-demarrage.actions') }}</th>
                </tr>
              </thead>
              <tbody>
                @for (resume of pagesDesImports.elements(); track resume.identifiant) {
                  <tr>
                    <th scope="row">{{ resume.le | date: 'medium' }}</th>
                    <td class="fichier">{{ resume.nomFichier }}</td>
                    <td>{{ resume.auteur }}</td>
                    <td>{{ resumer(resume.comptes) }}</td>
                    <td>
                      <div class="actions actions--serrees">
                        <button type="button" class="ts-bouton" [attr.aria-label]="t('ecran.import-de-demarrage.consulter-le-rapport-du', { date: (resume.le | date: 'medium') })" (click)="consulter(resume.identifiant)">
                          {{ t('ecran.import-de-demarrage.consulter') }}
                        </button>
                        <button type="button" class="ts-bouton" [attr.aria-label]="t('ecran.import-de-demarrage.telecharger-le-rapport-du', { date: (resume.le | date: 'medium') })" (click)="telechargerLeRapport(resume.identifiant)">
                          {{ t('ecran.import-de-demarrage.csv') }}
                        </button>
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
            <ts-pagination [pagination]="pagesDesImports" [objet]="t('ecran.import-de-demarrage.imports-executes')" />
          </div>
        }
      </div>
    </section>
  `,
  styles: `
    .ts-carte + .ts-carte {
      margin-top: var(--ts-espace-3);
    }

    .ts-carte__entete {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2) var(--ts-espace-3);
      align-items: center;
      justify-content: space-between;
    }

    .tableau-defilant {
      overflow-x: auto;
    }

    table {
      width: 100%;
      border-collapse: collapse;
    }

    th,
    td {
      padding: var(--ts-espace-1) var(--ts-espace-2);
      text-align: left;
      vertical-align: top;
      border-bottom: 1px solid var(--ts-bordure);
      overflow-wrap: anywhere;
    }

    /* Les gestes entre le fichier choisi et la condition d'exécution : écartés des deux textes (ADR-0146). */
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin-block: var(--ts-espace-3);
    }

    .actions--serrees {
      margin-top: 0;
    }

    .comptes {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(11rem, 1fr));
      gap: var(--ts-espace-2);
      margin: 0 0 var(--ts-espace-3);
    }

    .compte dt {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .compte dd {
      margin: 0;
      font-size: var(--ts-taille-l);
      font-weight: 600;
    }

    .attenue {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .fichier {
      overflow-wrap: anywhere;
    }

    .lien {
      display: inline-block;
      min-height: 24px;
      padding-block: 2px;
    }
  `,
})
export class ImportDeDemarrage implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_IMPORT_DE_DEMARRAGE);
  protected readonly pagesDesImports = new PaginationLocale(() => this.rapports());
  protected readonly pagesARevoir = new PaginationLocale(() => this.aRevoir());
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);
  private readonly injecteur = inject(Injector);

  protected readonly colonnes = signal<readonly Colonne[]>([]);
  protected readonly fichier = signal<File | null>(null);
  /** Le fichier dont la simulation est affichée : l'exécution n'est offerte que pour lui. */
  private readonly simule = signal<File | null>(null);
  protected readonly rapport = signal<Rapport | null>(null);
  protected readonly rapports = signal<readonly Resume[]>([]);
  protected readonly chargement = signal(true);
  protected readonly annonce = signal('');

  protected readonly executable = computed(() => this.fichier() !== null && this.simule() === this.fichier());
  protected readonly aRevoir = computed(() =>
    (this.rapport()?.lignes ?? []).filter((ligne) => ligne.issue === 'REFUSEE' || ligne.issue === 'A_TRANCHER'),
  );

  ngOnInit(): void {
    void this.chargerLeFormat();
    void this.chargerLesRapports();
  }

  protected requise(colonne: Colonne): string {
    if (colonne.requise) {
      return this.t('ecran.import-de-demarrage.oui');
    }
    return COLONNES_DU_SUIVI.has(colonne.nom) ? this.t('ecran.import-de-demarrage.si-protocole') : this.t('ecran.import-de-demarrage.non');
  }

  protected contenu(colonne: Colonne): string {
    const cle = CONTENUS[colonne.nom];
    return cle ? this.t(cle) : '';
  }

  protected issue(ligne: LigneDuRapport): Cle {
    return ISSUES[ligne.issue];
  }

  protected ecarts(ligne: LigneDuRapport): string {
    return ligne.ecarts.map((champ) => (CHAMPS[champ] ? this.t(CHAMPS[champ]) : champ)).join(', ');
  }

  protected comptes(comptes: Comptes): readonly { cle: Cle; valeur: number }[] {
    return [
      { cle: 'ecran.import-de-demarrage.lues', valeur: comptes.lues },
      { cle: 'ecran.import-de-demarrage.nouveaux', valeur: comptes.nouveaux },
      { cle: 'ecran.import-de-demarrage.existants', valeur: comptes.existants },
      { cle: 'ecran.import-de-demarrage.a-trancher', valeur: comptes.aTrancher },
      { cle: 'ecran.import-de-demarrage.refusees', valeur: comptes.refusees },
      { cle: 'ecran.import-de-demarrage.suivis-ouverts', valeur: comptes.suivisOuverts },
      { cle: 'ecran.import-de-demarrage.suivis-deja', valeur: comptes.suivisDejaOuverts },
    ];
  }

  protected resumer(comptes: Comptes): string {
    return this.t('ecran.import-de-demarrage.comptes-resumes', {
      lues: comptes.lues,
      nouveaux: comptes.nouveaux,
      existants: comptes.existants,
      aTrancher: comptes.aTrancher,
      refusees: comptes.refusees,
      suivis: comptes.suivisOuverts,
    });
  }

  protected choisir(evenement: Event): void {
    const fichiers = (evenement.target as HTMLInputElement).files;
    this.fichier.set(fichiers && fichiers.length > 0 ? fichiers[0] : null);
  }

  protected async simuler(): Promise<void> {
    const fichier = this.fichier();
    const rapport = await this.deposer('/api/administration/import-de-demarrage/simulation', fichier);
    if (rapport) {
      this.simule.set(fichier);
      this.annonce.set(
        this.t('ecran.import-de-demarrage.simulation-terminee', {
          lues: rapport.comptes.lues,
          refusees: rapport.comptes.refusees,
          aTrancher: rapport.comptes.aTrancher,
        }),
      );
    }
  }

  protected async executer(): Promise<void> {
    const rapport = await this.deposer('/api/administration/import-de-demarrage/execution', this.fichier());
    if (rapport) {
      this.simule.set(null);
      const detail = this.t('ecran.import-de-demarrage.import-execute-detail', {
        nouveaux: rapport.comptes.nouveaux,
        suivis: rapport.comptes.suivisOuverts,
        refusees: rapport.comptes.refusees,
        aTrancher: rapport.comptes.aTrancher,
      });
      this.notifications.succes(this.t('ecran.import-de-demarrage.import-execute'), detail);
      this.annonce.set(detail);
      await this.chargerLesRapports();
    }
  }

  protected async consulter(identifiant: string): Promise<void> {
    try {
      this.rapport.set(await firstValueFrom(this.http.get<Rapport>(urlApi(`/api/administration/import-de-demarrage/rapports/${encodeURIComponent(identifiant)}`))));
      this.focaliserLeRapport();
    } catch {
      // Le refus est expliqué par l'intercepteur.
    }
  }

  protected fermer(): void {
    this.rapport.set(null);
  }

  protected telechargerLeGabarit(): Promise<void> {
    return this.telecharger('/api/administration/import-de-demarrage/gabarit', 'gabarit-import-de-demarrage.csv', 'ecran.import-de-demarrage.gabarit-telecharge');
  }

  protected telechargerLeRapport(identifiant: string): Promise<void> {
    return this.telecharger(
      `/api/administration/import-de-demarrage/rapports/${encodeURIComponent(identifiant)}/csv`,
      `rapport-import-de-demarrage-${identifiant}.csv`,
      'ecran.import-de-demarrage.rapport-telecharge',
    );
  }

  private async deposer(chemin: string, fichier: File | null): Promise<Rapport | null> {
    if (!fichier) {
      return null;
    }
    const donnees = new FormData();
    donnees.append('fichier', fichier, fichier.name);
    try {
      const rapport = await firstValueFrom(this.http.post<Rapport>(urlApi(chemin), donnees));
      this.rapport.set(rapport);
      this.focaliserLeRapport();
      return rapport;
    } catch {
      // Fichier mal formé ou accès refusé : l'intercepteur en donne la raison; aucun rapport n'est montré.
      this.rapport.set(null);
      return null;
    }
  }

  private async telecharger(chemin: string, parDefaut: string, annonce: Cle): Promise<void> {
    try {
      const reponse = await firstValueFrom(this.http.get(urlApi(chemin), { responseType: 'blob', observe: 'response' }));
      const nom = /filename="([^"]+)"/.exec(reponse.headers.get('Content-Disposition') ?? '')?.[1] ?? parDefaut;
      const url = URL.createObjectURL(reponse.body!);
      try {
        const lien = document.createElement('a');
        lien.href = url;
        lien.download = nom;
        lien.click();
      } finally {
        URL.revokeObjectURL(url);
      }
      this.annonce.set(this.t(annonce, { nom }));
    } catch {
      // Le refus est expliqué par l'intercepteur.
    }
  }

  /** Le rapport affiché reçoit le focus : la personne au clavier ou au lecteur d'écran y arrive sans le chercher. */
  private focaliserLeRapport(): void {
    afterNextRender(() => document.getElementById('titre-rapport')?.focus(), { injector: this.injecteur });
  }

  private async chargerLeFormat(): Promise<void> {
    try {
      const format = await firstValueFrom(this.http.get<{ colonnes: Colonne[] }>(urlApi('/api/administration/import-de-demarrage/format')));
      this.colonnes.set(format.colonnes);
    } catch {
      this.colonnes.set([]);
    }
  }

  private async chargerLesRapports(): Promise<void> {
    this.chargement.set(true);
    try {
      this.rapports.set(await firstValueFrom(this.http.get<Resume[]>(urlApi('/api/administration/import-de-demarrage/rapports'))));
    } catch {
      this.rapports.set([]);
    } finally {
      this.chargement.set(false);
    }
  }
}
