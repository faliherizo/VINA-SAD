import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { EtatDAnalyse, libelleDAnalyse } from '../../partage/analyse-antivirus';
import { libellesDeLEcran, Traduction } from '../../noyau/libelles';
import { LIBELLES_PIECES_DEPOSEES } from './libelles-pieces-deposees';
import { LIBELLES_ANALYSE_ANTIVIRUS } from '../../partage/libelles-analyse-antivirus';
import { regionDuDocument } from '../../noyau/formats-regionaux';

export interface VueDepot {
  readonly identifiant: string;
  readonly mandat: string;
  readonly titre: string;
  readonly nomDuFichier: string;
  readonly typeDuContenu: string;
  readonly taille: number;
  readonly empreinte: string;
  readonly analyse: EtatDAnalyse;
  readonly detailDeLAnalyse: string | null;
  readonly deposePar: string;
  readonly deposeLe: string;
  readonly etat: 'EN_QUARANTAINE' | 'ACCEPTEE' | 'REFUSEE';
  readonly motif: string | null;
  readonly decidePar: string | null;
  readonly decideLe: string | null;
}

export interface CategorieDeVersement {
  readonly identifiant: string;
  readonly libelle: string;
}

export interface VueDepotsDuMandat {
  readonly mandat: string;
  readonly depots: readonly VueDepot[];
  readonly categories: readonly CategorieDeVersement[];
}

const ETATS = (traduire: Traduction<keyof typeof LIBELLES_PIECES_DEPOSEES>): Record<VueDepot['etat'], string> => ({
  get EN_QUARANTAINE() { return traduire('ecran.pieces-deposees.en-quarantaine'); },
  get ACCEPTEE() { return traduire('ecran.pieces-deposees.acceptee-et-versee-au-dossier'); },
  get REFUSEE() { return traduire('ecran.pieces-deposees.refusee'); },
});

/** Le geste ouvert sur une pièce en quarantaine : la verser au dossier, ou la refuser. */
type Geste = 'accepter' | 'refuser';

/**
 * Les pièces déposées par le partenaire, en quarantaine (critère 8.4, ADR-0089). Au portail, le partenaire dépose un
 * fichier sur son mandat en cours et suit l'état de ses dépôts; sur le mandat, l'équipe télécharge la pièce, puis
 * l'accepte — elle est versée au dossier dans une catégorie — ou la refuse avec un motif. L'état de l'analyse
 * antivirus s'affiche tel quel (ADR-0094) : « non analysé » tant qu'aucun analyseur n'est branché ou quand le service
 * n'a pas répondu; une menace est refusée dès le dépôt.
 */
@Component({
  selector: 'ts-pieces-deposees',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="depots">
      <p class="sous-titre" [id]="'titre-depots-' + mandat()">{{ t('ecran.pieces-deposees.pieces-deposees-par-le-partenaire') }}</p>
      <ul class="liste" [attr.aria-labelledby]="'titre-depots-' + mandat()">
        @for (un of duMandat(); track un.identifiant) {
          <li class="depot">
            <p class="ligne-texte">
              <strong>{{ un.titre }}</strong> {{ t('ecran.pieces-deposees.deposee', { nomDuFichier: un.nomDuFichier, taille: taille(un.taille), slice: un.deposeLe.slice(0, 10), etat: etat(un) }) }}@if (un.motif) { : {{ un.motif }}})
            </p>
            <p class="precision">{{ analyse(un) }}</p>
            @if (mode() === 'mandat') {
              <div class="boutons">
                <button type="button" class="ts-bouton" [attr.aria-label]="t('ecran.pieces-deposees.telecharger-la-piece-deposee', { un: un.titre })"
                        (click)="telecharger(un)">{{ t('ecran.pieces-deposees.telecharger') }}</button>
                @if (un.etat === 'EN_QUARANTAINE') {
                  <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('accepter', un)"
                          [attr.aria-label]="t('ecran.pieces-deposees.accepter-la-piece-deposee', { un: un.titre })"
                          (click)="ouvrir('accepter', un)">{{ t('ecran.pieces-deposees.accepter') }}</button>
                  <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('refuser', un)"
                          [attr.aria-label]="t('ecran.pieces-deposees.refuser-la-piece-deposee', { un: un.titre })"
                          (click)="ouvrir('refuser', un)">{{ t('ecran.pieces-deposees.refuser') }}</button>
                }
              </div>
              @if (estOuvert('accepter', un)) {
                <form class="formulaire" novalidate (submit)="$event.preventDefault(); accepter(un)">
                  @if (un.analyse === 'NON_ANALYSE') {
                    <p class="avertissement" [id]="'depot-avertissement-' + un.identifiant">
                      {{ t('ecran.pieces-deposees.cette-piece-n-a-pas-ete-analysee') }}
                    </p>
                  }
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" [for]="'depot-categorie-' + un.identifiant">{{ t('ecran.pieces-deposees.categorie-au-dossier') }}</label>
                    <select [id]="'depot-categorie-' + un.identifiant" class="ts-champ__controle" [value]="categorie()"
                            [attr.aria-describedby]="un.analyse === 'NON_ANALYSE' ? 'depot-avertissement-' + un.identifiant : null"
                            (change)="categorie.set($any($event.target).value)">
                      <option value="">{{ t('ecran.pieces-deposees.choisir-une-categorie') }}</option>
                      @for (choix of categories(); track choix.identifiant) {
                        <option [value]="choix.identifiant">{{ choix.libelle }}</option>
                      }
                    </select>
                  </div>
                  <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!categorie()">
                    {{ t('ecran.pieces-deposees.verser-au-dossier') }}
                  </button>
                </form>
              }
              @if (estOuvert('refuser', un)) {
                <form class="formulaire" novalidate (submit)="$event.preventDefault(); refuser(un)">
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" [for]="'depot-motif-' + un.identifiant">{{ t('ecran.pieces-deposees.motif-du-refus') }}</label>
                    <input [id]="'depot-motif-' + un.identifiant" class="ts-champ__controle" maxlength="500"
                           [value]="motif()" (input)="motif.set($any($event.target).value)" />
                  </div>
                  <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!motif().trim()">
                    {{ t('ecran.pieces-deposees.refuser-la-piece') }}
                  </button>
                </form>
              }
            }
          </li>
        } @empty {
          <li>{{ t('ecran.pieces-deposees.aucune-piece-deposee-par-le-partenaire') }}</li>
        }
      </ul>
      @if (mode() === 'portail' && enCours()) {
        <form class="formulaire" novalidate (submit)="$event.preventDefault(); deposer()">
          <div class="ts-champ">
            <label class="ts-champ__intitule" [for]="'depot-titre-' + mandat()">{{ t('ecran.pieces-deposees.titre-de-la-piece') }}</label>
            <input [id]="'depot-titre-' + mandat()" class="ts-champ__controle" maxlength="200" [value]="titre()"
                   (input)="titre.set($any($event.target).value)" />
          </div>
          <div class="ts-champ ts-champ--large">
            <label class="ts-champ__intitule" [for]="'depot-fichier-' + mandat()">{{ t('ecran.pieces-deposees.fichier-a-deposer') }}</label>
            <input [id]="'depot-fichier-' + mandat()" type="file" class="ts-champ__controle" accept=".pdf,.jpg,.jpeg,.png"
                   [attr.aria-describedby]="'depot-aide-' + mandat()" (change)="choisir($any($event.target).files)" />
            <p class="precision" [id]="'depot-aide-' + mandat()">
              {{ t('ecran.pieces-deposees.pdf-jpeg-ou-png-8-mo-au-plus-la-piece-attend') }}
            </p>
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal"
                  [disabled]="!titre().trim() || !fichier() || envoi()">{{ t('ecran.pieces-deposees.deposer-la-piece') }}</button>
        </form>
      }
    </div>
  `,
  styles: `
    :host { display: block; min-width: 0; grid-column: 1 / -1; }
    .sous-titre { font-weight: 600; margin: var(--ts-espace-2) 0; }
    .liste { list-style: none; margin: 0; padding: 0; min-width: 0; display: grid; gap: var(--ts-espace-2); }
    .liste > li { min-width: 0; overflow-wrap: anywhere; }
    .ligne-texte, .precision, .avertissement { margin: 0 0 var(--ts-espace-1); overflow-wrap: anywhere; }
    .precision { font-size: var(--ts-taille-s); color: var(--ts-texte-attenue); }
    .avertissement { flex: 1 1 100%; font-weight: 600; }
    .boutons { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .ts-bouton { min-height: 44px; }
    .formulaire { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: end; margin-top: var(--ts-espace-2); width: 100%; }
    .formulaire .ts-champ { flex: 1 1 12rem; min-width: 0; }
    .formulaire .ts-champ--large { flex: 2 1 14rem; }
    .formulaire input, .formulaire select { width: 100%; max-width: 100%; min-width: 0; }
    /* Le sélecteur de fichier a une largeur intrinsèque qui déborde sur un téléphone. */
    .formulaire input[type='file'] { inline-size: 100%; max-inline-size: 100%; }
  `,
})
export class PiecesDeposees implements OnInit {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_PIECES_DEPOSEES, ...LIBELLES_ANALYSE_ANTIVIRUS });
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  /** « portail » : le partenaire dépose; « mandat » : l'équipe télécharge, accepte ou refuse. */
  readonly mode = input<'portail' | 'mandat'>('mandat');
  readonly mandat = input<string>('');
  readonly enCours = input<boolean>(false);

  protected readonly depots = signal<readonly VueDepot[]>([]);
  protected readonly categories = signal<readonly CategorieDeVersement[]>([]);
  protected readonly duMandat = computed(() => this.depots().filter((un) => un.mandat === this.mandat()));
  protected readonly titre = signal('');
  protected readonly fichier = signal<File | null>(null);
  protected readonly envoi = signal(false);
  protected readonly ouvert = signal('');
  protected readonly categorie = signal('');
  protected readonly motif = signal('');

  private urlDuMandat(): string {
    return urlApi(`/api/mandats-partenaires/${encodeURIComponent(this.mandat())}/pieces-deposees`);
  }

  async ngOnInit(): Promise<void> {
    try {
      if (this.mode() === 'portail') {
        this.depots.set(await firstValueFrom(this.http.get<VueDepot[]>(urlApi('/api/portail-partenaire/pieces-deposees'))));
      } else {
        this.afficher(await firstValueFrom(this.http.get<VueDepotsDuMandat>(this.urlDuMandat())));
      }
    } catch {
      // Sans droit sur le mandat ni portail, la liste reste vide.
      this.depots.set([]);
    }
  }

  protected etat(un: VueDepot): string {
    return ETATS(this.t)[un.etat];
  }

  protected analyse(un: VueDepot): string {
    return libelleDAnalyse(un.analyse, un.detailDeLAnalyse, this.t);
  }

  protected taille(octets: number): string {
    return octets < 1024 * 1024 ? this.t('ecran.pieces-deposees.ko', { max: Math.max(1, Math.round(octets / 1024)) }) : this.t('ecran.pieces-deposees.mo', { octets: new Intl.NumberFormat(regionDuDocument(), { minimumFractionDigits: 1, maximumFractionDigits: 1 }).format(octets / (1024 * 1024)) });
  }

  protected choisir(fichiers: FileList | null): void {
    this.fichier.set(fichiers?.item(0) ?? null);
  }

  protected estOuvert(geste: Geste, un: VueDepot): boolean {
    return this.ouvert() === `${geste}:${un.identifiant}`;
  }

  protected ouvrir(geste: Geste, un: VueDepot): void {
    this.categorie.set('');
    this.motif.set('');
    this.ouvert.set(this.estOuvert(geste, un) ? '' : `${geste}:${un.identifiant}`);
  }

  protected async deposer(): Promise<void> {
    const fichier = this.fichier();
    if (!fichier) {
      return;
    }
    const formulaire = new FormData();
    formulaire.append('titre', this.titre().trim());
    formulaire.append('fichier', fichier, fichier.name);
    this.envoi.set(true);
    try {
      this.depots.set(await firstValueFrom(this.http.post<VueDepot[]>(
        urlApi(`/api/portail-partenaire/mandats/${encodeURIComponent(this.mandat())}/pieces-deposees`), formulaire)));
      this.notifications.succes(this.t('ecran.pieces-deposees.piece-deposee'), this.t('ecran.pieces-deposees.attend-que-l-etablissement-l-accepte', { trim: this.titre().trim() }));
      this.titre.set('');
      this.fichier.set(null);
    } catch {
      // Le refus du serveur (format, type déclaré, taille, mandat terminé) est affiché par l'intercepteur.
    } finally {
      this.envoi.set(false);
    }
  }

  protected async telecharger(un: VueDepot): Promise<void> {
    try {
      const contenu = await firstValueFrom(this.http.get(
        `${this.urlDuMandat()}/${encodeURIComponent(un.identifiant)}/contenu`, { responseType: 'blob' }));
      const url = URL.createObjectURL(contenu);
      try {
        const lien = document.createElement('a');
        lien.href = url;
        lien.download = un.nomDuFichier;
        lien.click();
      } finally {
        URL.revokeObjectURL(url);
      }
    } catch {
      // Pièce introuvable ou altérée : l'intercepteur le dit.
    }
  }

  protected async accepter(un: VueDepot): Promise<void> {
    try {
      const acceptation = await firstValueFrom(this.http.post<{ file: VueDepotsDuMandat }>(
        `${this.urlDuMandat()}/${encodeURIComponent(un.identifiant)}/acceptation`, { categorie: this.categorie() }));
      this.afficher(acceptation.file);
      this.ouvert.set('');
      this.notifications.succes(this.t('ecran.pieces-deposees.piece-versee-au-dossier'), this.t('ecran.pieces-deposees.est-jointe-au-dossier-de-l-usager', { un: un.titre }));
    } catch {
      // Le refus du serveur (catégorie qui n'accepte pas le format, menace détectée) est affiché par l'intercepteur.
    }
  }

  protected async refuser(un: VueDepot): Promise<void> {
    try {
      this.afficher(await firstValueFrom(this.http.post<VueDepotsDuMandat>(
        `${this.urlDuMandat()}/${encodeURIComponent(un.identifiant)}/refus`, { motif: this.motif().trim() })));
      this.ouvert.set('');
      this.notifications.succes(this.t('ecran.pieces-deposees.piece-refusee'), this.t('ecran.pieces-deposees.le-partenaire-lira-le-motif-du-refus', { un: un.titre }));
    } catch {
      // L'intercepteur d'erreurs a déjà dit pourquoi.
    }
  }

  private afficher(file: VueDepotsDuMandat): void {
    this.depots.set(file.depots);
    this.categories.set(file.categories);
  }
}
