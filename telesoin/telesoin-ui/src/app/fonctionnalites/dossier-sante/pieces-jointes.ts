import { DateRegionale, regionDuDocument } from '../../noyau/formats-regionaux';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { EtatDAnalyse, libelleDAnalyse } from '../../partage/analyse-antivirus';
import { ValeurDeReferentiel } from '../../partage/selection-referentiel';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_PIECES_JOINTES } from './libelles-pieces-jointes';
import { LIBELLES_ANALYSE_ANTIVIRUS } from '../../partage/libelles-analyse-antivirus';

export interface VuePiece {
  readonly identifiant: string;
  readonly categorie: string;
  readonly libelleCategorie: string;
  readonly titre: string;
  readonly nomDuFichier: string;
  readonly typeDuContenu: string;
  readonly taille: number;
  readonly deposeePar: string;
  readonly deposeeLe: string;
  readonly analyse: EtatDAnalyse;
  readonly detailDeLAnalyse: string | null;
  readonly retiree: boolean;
  readonly retireePar: string | null;
  readonly retireeLe: string | null;
  readonly motifRetrait: string | null;
}

/** Les extensions qu'une famille de formats accepte, pour guider le choix du fichier (le serveur vérifie le contenu). */
const EXTENSIONS: Readonly<Record<string, string>> = {
  DOCUMENTS: '.pdf',
  PHOTOS: '.jpg,.jpeg,.png',
  MEDIAS: '.mp3,.mp4',
  TOUS: '.pdf,.jpg,.jpeg,.png,.mp3,.mp4',
};

/**
 * Pièces jointes au dossier (critère 3.7, ADR-0061) : documents, photos et médias, par catégorie de l'établissement.
 * Le contenu est chiffré au serveur; il se télécharge sans s'afficher en ligne. Une pièce se retire avec un motif et
 * reste listée, retirée. Chaque pièce dit le verdict de l'antivirus à sa réception (ADR-0094) : un fichier infecté
 * est refusé au dépôt; une pièce admise sans analyse le signale, en texte et non par la seule couleur.
 */
@Component({
  selector: 'ts-pieces-jointes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  template: `
    <section class="ts-carte pieces" aria-labelledby="titre-pieces-jointes">
      <div class="ts-carte__entete">
        <h2 id="titre-pieces-jointes">{{ t('ecran.pieces-jointes.pieces-jointes') }}</h2>
      </div>
      <div class="ts-carte__corps">
        @if (pieces(); as liste) {
          @if (liste.length === 0) {
            <p class="precision">{{ t('ecran.pieces-jointes.aucune-piece-jointe-a-ce-dossier') }}</p>
          } @else {
            <ul class="liste" [attr.aria-label]="t('ecran.pieces-jointes.pieces-jointes-au-dossier')">
              @for (piece of liste; track piece.identifiant) {
                <li class="piece" [class.piece--retiree]="piece.retiree">
                  <p class="piece__titre">
                    <strong>{{ piece.titre }}</strong> — {{ piece.libelleCategorie }}
                    @if (piece.retiree) {
                      <span class="ts-badge">{{ t('ecran.pieces-jointes.retiree') }}</span>
                    }
                    @if (piece.analyse === 'NON_ANALYSE') {
                      <span class="ts-badge">{{ t('ecran.pieces-jointes.non-analysee') }}</span>
                    }
                  </p>
                  <p class="piece__meta">
                    {{ t('ecran.pieces-jointes.deposee', { nomDuFichier: piece.nomDuFichier, taille: taille(piece.taille), deposeePar: piece.deposeePar, deposeeLe: (piece.deposeeLe | date: 'medium') }) }}
                  </p>
                  <p class="piece__meta" [attr.data-analyse]="piece.analyse">{{ analyse(piece) }}</p>
                  @if (piece.retiree) {
                    <p class="piece__meta">
                      {{ t('ecran.pieces-jointes.retiree-2', { retireePar: piece.retireePar, retireeLe: (piece.retireeLe | date: 'medium'), motifRetrait: piece.motifRetrait }) }}
                    </p>
                  } @else {
                    <div class="piece__actions">
                      <button type="button" class="ts-bouton" (click)="telecharger(piece)">
                        {{ t('ecran.pieces-jointes.telecharger') }}<span class="ts-lecteur-ecran"> {{ piece.titre }}</span>
                      </button>
                      @if (peutDeposer()) {
                        <button type="button" class="ts-bouton" [attr.aria-expanded]="enRetrait() === piece.identifiant"
                                [attr.aria-controls]="'retrait-' + piece.identifiant"
                                (click)="ouvrirLeRetrait(piece.identifiant)">
                          {{ t('ecran.pieces-jointes.retirer') }}<span class="ts-lecteur-ecran"> {{ piece.titre }}</span>
                        </button>
                      }
                    </div>
                    @if (enRetrait() === piece.identifiant) {
                      <form id="retrait-{{ piece.identifiant }}" class="formulaire"
                            (submit)="$event.preventDefault(); retirer(piece)">
                        <div class="ts-champ">
                          <label class="ts-champ__intitule" for="motif-{{ piece.identifiant }}">{{ t('ecran.pieces-jointes.motif-du-retrait') }}</label>
                          <input id="motif-{{ piece.identifiant }}" class="ts-champ__controle" required maxlength="500"
                                 [value]="motif()" (input)="motif.set($any($event.target).value)" />
                        </div>
                        <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!motif().trim()">
                          {{ t('ecran.pieces-jointes.retirer-la-piece') }}
                        </button>
                        <button type="button" class="ts-bouton" (click)="enRetrait.set(null)">{{ t('ecran.pieces-jointes.annuler') }}</button>
                      </form>
                    }
                  }
                </li>
              }
            </ul>
          }
        } @else {
          <p role="status">{{ t('ecran.pieces-jointes.chargement-des-pieces-jointes') }}</p>
        }

        @if (peutDeposer()) {
          <form class="formulaire depot" (submit)="$event.preventDefault(); deposer()" [attr.aria-label]="t('ecran.pieces-jointes.joindre-une-piece-au-dossier')">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="piece-categorie">{{ t('ecran.pieces-jointes.type-de-piece') }}</label>
              <select id="piece-categorie" class="ts-champ__controle" required
                      (change)="categorie.set($any($event.target).value)">
                <option value="" [selected]="!categorie()">{{ t('ecran.pieces-jointes.choisir') }}</option>
                @for (choix of categories(); track choix.id) {
                  <option [value]="choix.id" [selected]="choix.id === categorie()">{{ choix.libelle }}</option>
                }
              </select>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="piece-titre">{{ t('ecran.pieces-jointes.titre-de-la-piece') }}</label>
              <input id="piece-titre" class="ts-champ__controle" required maxlength="200" [value]="titre()"
                     (input)="titre.set($any($event.target).value)" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="piece-fichier">{{ t('ecran.pieces-jointes.fichier-a-joindre') }}</label>
              <input id="piece-fichier" type="file" class="ts-champ__controle" required [attr.accept]="extensions()"
                     aria-describedby="piece-fichier-aide" (change)="choisir($any($event.target).files)" />
              <p id="piece-fichier-aide" class="precision">
                {{ t('ecran.pieces-jointes.pdf-jpeg-png-mp3-ou-mp4-selon-la-categorie-8') }}
              </p>
            </div>
            <button type="submit" class="ts-bouton ts-bouton--principal"
                    [disabled]="!categorie() || !titre().trim() || !fichier() || envoi()">
              {{ t('ecran.pieces-jointes.joindre-au-dossier') }}
            </button>
          </form>
        }
      </div>
    </section>
  `,
  styles: `
    .liste {
      list-style: none;
      margin: 0 0 var(--ts-espace-4);
      padding: 0;
      display: grid;
      gap: var(--ts-espace-3);
    }

    .piece {
      border-bottom: 1px solid var(--ts-bordure);
      padding-bottom: var(--ts-espace-3);
    }

    .piece__titre,
    .piece__meta {
      margin: 0 0 var(--ts-espace-1);
      overflow-wrap: anywhere;
    }

    .piece__meta,
    .precision {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .piece__actions,
    .formulaire {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      align-items: end;
      margin-top: var(--ts-espace-2);
    }

    .formulaire .ts-champ {
      flex: 1 1 14rem;
      min-width: 0;
    }

    /* Le sélecteur de fichier a une largeur intrinsèque qui déborde sur un téléphone de 320 px. */
    .formulaire input[type='file'] {
      inline-size: 100%;
      max-inline-size: 100%;
    }

    .depot {
      border-top: 1px solid var(--ts-bordure);
      padding-top: var(--ts-espace-3);
    }
  `,
})
export class PiecesJointes implements OnInit {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_PIECES_JOINTES, ...LIBELLES_ANALYSE_ANTIVIRUS });
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  readonly usager = input.required<string>();
  readonly peutDeposer = input(false);

  protected readonly pieces = signal<readonly VuePiece[] | null>(null);
  protected readonly categories = signal<readonly ValeurDeReferentiel[]>([]);
  protected readonly categorie = signal('');
  protected readonly titre = signal('');
  protected readonly fichier = signal<File | null>(null);
  protected readonly envoi = signal(false);
  protected readonly enRetrait = signal<string | null>(null);
  protected readonly motif = signal('');
  protected readonly extensions = computed(() => {
    const choisie = this.categories().find((valeur) => valeur.id === this.categorie());
    return EXTENSIONS[choisie?.attributs?.['formats'] ?? 'TOUS'] ?? EXTENSIONS['TOUS'];
  });

  ngOnInit(): void {
    void this.charger();
    if (this.peutDeposer()) {
      void this.chargerLesCategories();
    }
  }

  protected analyse(piece: VuePiece): string {
    return libelleDAnalyse(piece.analyse, piece.detailDeLAnalyse, this.t);
  }

  protected taille(octets: number): string {
    return octets < 1024 * 1024 ? this.t('ecran.pieces-jointes.ko', { max: Math.max(1, Math.round(octets / 1024)) }) : this.t('ecran.pieces-jointes.mo', { octets: new Intl.NumberFormat(regionDuDocument(), { minimumFractionDigits: 1, maximumFractionDigits: 1 }).format(octets / (1024 * 1024)) });
  }

  protected choisir(fichiers: FileList | null): void {
    this.fichier.set(fichiers?.item(0) ?? null);
  }

  protected async deposer(): Promise<void> {
    const fichier = this.fichier();
    if (!fichier) {
      return;
    }
    const formulaire = new FormData();
    formulaire.append('categorie', this.categorie());
    formulaire.append('titre', this.titre().trim());
    formulaire.append('fichier', fichier, fichier.name);
    this.envoi.set(true);
    try {
      await firstValueFrom(this.http.post<VuePiece>(this.adresse(''), formulaire));
      this.notifications.succes(this.t('ecran.pieces-jointes.piece-jointe'), this.t('ecran.pieces-jointes.est-jointe-au-dossier', { trim: this.titre().trim() }));
      this.titre.set('');
      this.fichier.set(null);
      await this.charger();
    } catch {
      // Le refus du serveur (menace détectée, format non reconnu, refusé par la catégorie, trop gros) est affiché par
      // l'intercepteur.
    } finally {
      this.envoi.set(false);
    }
  }

  protected async telecharger(piece: VuePiece): Promise<void> {
    try {
      const contenu = await firstValueFrom(
        this.http.get(this.adresse(`/${piece.identifiant}/contenu`), { responseType: 'blob' }),
      );
      const lien = document.createElement('a');
      lien.href = URL.createObjectURL(contenu);
      lien.download = piece.nomDuFichier;
      lien.click();
      URL.revokeObjectURL(lien.href);
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  protected ouvrirLeRetrait(piece: string): void {
    this.motif.set('');
    this.enRetrait.set(this.enRetrait() === piece ? null : piece);
  }

  protected async retirer(piece: VuePiece): Promise<void> {
    try {
      await firstValueFrom(this.http.post<VuePiece>(this.adresse(`/${piece.identifiant}/retrait`),
        { motif: this.motif().trim() }));
      this.enRetrait.set(null);
      this.notifications.succes(this.t('ecran.pieces-jointes.piece-retiree'), this.t('ecran.pieces-jointes.est-retiree-du-dossier', { piece: piece.titre }));
      await this.charger();
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  private async charger(): Promise<void> {
    try {
      this.pieces.set(await firstValueFrom(this.http.get<VuePiece[]>(this.adresse(''))));
    } catch {
      this.pieces.set(null);
    }
  }

  private async chargerLesCategories(): Promise<void> {
    try {
      const valeurs = await firstValueFrom(
        this.http.get<ValeurDeReferentiel[]>(urlApi('/api/referentiels/categorie-de-piece-jointe')),
      );
      this.categories.set(valeurs.filter((valeur) => valeur.active));
    } catch {
      this.categories.set([]);
    }
  }

  private adresse(suite: string): string {
    return urlApi(`/api/dossier-sante/usagers/${encodeURIComponent(this.usager())}/pieces-jointes${suite}`);
  }
}
