import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { LIBELLES_GRILLE_TARIFAIRE } from './libelles-grille-tarifaire';

export interface VueEssaiDeGrille {
  readonly acceptees: number;
  readonly refus: readonly { readonly ligne: number; readonly motif: string }[];
  readonly applicable: boolean;
}

export interface VueGrille {
  readonly identifiant: string;
  readonly numero: number;
  readonly tarifs: number;
  readonly empreinte: string;
  readonly motif: string;
  readonly par: string;
  readonly le: string;
}

/**
 * La grille tarifaire d'un prestataire importée en CSV (critère 9.1, US-469) : essayée à blanc — chaque ligne refusée
 * avec son numéro et sa raison —, puis mise en vigueur avec un motif. Chaque mise en vigueur est une version datée.
 */
@Component({
  selector: 'ts-grille-tarifaire',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h3 class="titre">{{ t('ecran.grille-tarifaire.titre') }}</h3>
    <p class="precision" id="grille-aide">{{ t('ecran.grille-tarifaire.aide') }}</p>
    <div class="grille">
      <div class="ts-champ">
        <label class="ts-champ__intitule" for="grille-fichier">{{ t('ecran.grille-tarifaire.fichier') }}</label>
        <input id="grille-fichier" type="file" accept=".csv,text/csv" class="ts-champ__controle"
               aria-describedby="grille-aide" (change)="lire($any($event.target).files)" />
      </div>
      <div class="actions">
        <button type="button" class="ts-bouton" [disabled]="!contenu()" (click)="essayer()">
          {{ t('ecran.grille-tarifaire.essayer') }}
        </button>
      </div>
    </div>
    @if (essai(); as resultat) {
      <p role="status">{{ t('ecran.grille-tarifaire.resultat', { acceptees: resultat.acceptees, refusees: resultat.refus.length }) }}</p>
      @if (resultat.refus.length > 0) {
        <ul class="refus">
          @for (refus of resultat.refus; track refus.ligne) {
            <li>{{ t('ecran.grille-tarifaire.ligne-refusee', { ligne: refus.ligne, motif: refus.motif }) }}</li>
          }
        </ul>
      }
      @if (resultat.applicable) {
        <form class="grille" (submit)="$event.preventDefault(); mettreEnVigueur()">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="grille-motif">{{ t('ecran.grille-tarifaire.motif') }}</label>
            <input id="grille-motif" class="ts-champ__controle" maxlength="300" [value]="motif()"
                   (input)="motif.set($any($event.target).value)" />
          </div>
          <div class="actions">
            <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!motif().trim()">
              {{ t('ecran.grille-tarifaire.mettre-en-vigueur') }}
            </button>
          </div>
        </form>
      }
    }
    @if (versions().length > 0) {
      <h4 class="titre">{{ t('ecran.grille-tarifaire.versions') }}</h4>
      <ul class="versions">
        @for (version of versions(); track version.identifiant) {
          <li>{{ t('ecran.grille-tarifaire.version', { numero: version.numero, tarifs: version.tarifs, par: version.par, le: version.le, motif: version.motif }) }}</li>
        }
      </ul>
    }
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: var(--ts-espace-2); margin-top: var(--ts-espace-4); }
    .titre { margin: 0; font-size: var(--ts-taille-m); }
    .precision { margin: 0; color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); }
    .grille { display: grid; grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr)); gap: var(--ts-espace-3);
      align-items: end; }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .refus, .versions { margin: 0; padding-inline-start: var(--ts-espace-4); overflow-wrap: anywhere; }
  `,
})
export class GrilleTarifaire implements OnInit {
  /** Le prestataire dont on importe la grille. */
  readonly partenaire = input.required<string>();
  /** Une grille vient d'entrer en vigueur : les tarifs sont à relire. */
  readonly appliquee = output<void>();

  protected readonly t = libellesDeLEcran(LIBELLES_GRILLE_TARIFAIRE);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly contenu = signal('');
  protected readonly motif = signal('');
  protected readonly essai = signal<VueEssaiDeGrille | null>(null);
  protected readonly versions = signal<readonly VueGrille[]>([]);

  ngOnInit(): void {
    void this.chargerLesVersions();
  }

  protected async lire(fichiers: FileList | null): Promise<void> {
    this.essai.set(null);
    this.contenu.set(fichiers?.[0] ? await fichiers[0].text() : '');
  }

  protected async essayer(): Promise<void> {
    try {
      this.essai.set(await firstValueFrom(this.http.post<VueEssaiDeGrille>(
        urlApi(`/api/facturation/partenaires/${encodeURIComponent(this.partenaire())}/grilles/essai`),
        { contenu: this.contenu() })));
    } catch {
      // Le refus du serveur (en-tête, fichier vide) est affiché par l'intercepteur.
    }
  }

  protected async mettreEnVigueur(): Promise<void> {
    try {
      const grille = await firstValueFrom(this.http.post<VueGrille>(this.grilles(),
        { contenu: this.contenu(), motif: this.motif().trim() }));
      this.notifications.succes(this.t('ecran.grille-tarifaire.en-vigueur'),
        this.t('ecran.grille-tarifaire.version-numero', { numero: grille.numero }));
      this.essai.set(null);
      this.motif.set('');
      this.appliquee.emit();
      await this.chargerLesVersions();
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  private async chargerLesVersions(): Promise<void> {
    try {
      this.versions.set(await firstValueFrom(this.http.get<VueGrille[]>(this.grilles())));
    } catch {
      this.versions.set([]);
    }
  }

  private grilles(): string {
    return urlApi(`/api/facturation/partenaires/${encodeURIComponent(this.partenaire())}/grilles`);
  }
}
