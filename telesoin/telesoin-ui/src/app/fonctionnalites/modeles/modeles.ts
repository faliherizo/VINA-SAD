import { DateRegionale } from '../../noyau/formats-regionaux';
import { HttpClient, HttpParams } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran, Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_MODELES } from './libelles-modeles';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

interface VueModele {
  readonly code: string;
  readonly libelle: string;
  readonly valeurs: readonly unknown[];
  readonly roles: readonly unknown[];
  readonly parametres: readonly unknown[];
  readonly formulaires?: readonly unknown[];
  readonly cycles?: readonly unknown[];
  readonly capturePar: string;
  readonly captureA: string;
}

interface Ligne {
  readonly categorie: string;
  readonly element: string;
  readonly issue: 'AJOUTE' | 'DEJA_PRESENT' | 'ALIGNE' | 'REFUSE';
  readonly motif: string;
}

interface Rapport {
  readonly modele: string;
  readonly aligner: boolean;
  readonly appliqueA: string;
  readonly lignes: readonly Ligne[];
}

interface Etablissement {
  readonly code: string;
  readonly nom: string;
}

export const ISSUES = (traduire: Traduction<keyof typeof LIBELLES_MODELES> = livre(LIBELLES_MODELES)): Readonly<Record<Ligne['issue'], string>> => ({
  get AJOUTE() { return traduire('ecran.modeles.ajoute'); },
  get DEJA_PRESENT() { return traduire('ecran.modeles.deja-present'); },
  get ALIGNE() { return traduire('ecran.modeles.aligne-2'); },
  get REFUSE() { return traduire('ecran.modeles.refuse'); },
});

/**
 * Modèles de paramétrage (DYN-06, US-106) — capturer le paramétrage d'un établissement pilote et
 * l'appliquer à d'autres.
 *
 * <p>Appliquer n'écrase rien de ce que l'établissement a déjà, sauf si l'on choisit d'aligner : un
 * établissement qui a renommé une valeur ne voit pas son choix défait par une seconde application.
 * Le rapport dit, ligne par ligne, ce qui a été fait.
 */
@Component({
  selector: 'ts-modeles',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, DateRegionale],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.modeles.modeles-de-parametrage') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.modeles.capturez-le-parametrage-d-un-etablissement') }}
        </p>
        <p class="ts-entete-page__precision">
          {{ t('ecran.modeles.les-formulaires-arrivent') }} <strong>{{ t('ecran.modeles.brouillon') }}</strong> {{ t('ecran.modeles.leur-publication-reste-au-pilotage-clinique') }}
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-capture">
      <div class="ts-carte__entete"><h2 id="titre-capture">{{ t('ecran.modeles.capturer-un-modele') }}</h2></div>
      <form class="ts-carte__corps ts-formulaire" (submit)="$event.preventDefault(); capturer()">
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="modele-code">{{ t('ecran.modeles.code') }}</label>
          <input id="modele-code" class="ts-champ__controle" required pattern="[a-z][a-z0-9]*(-[a-z0-9]+)*"
                 aria-describedby="modele-code-aide" [value]="code()" (input)="code.set($any($event.target).value)" />
          <p id="modele-code-aide" class="precision">{{ t('ecran.modeles.minuscules-chiffres-et-tirets-par-exemple') }}</p>
        </div>
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="modele-libelle">{{ t('ecran.modeles.libelle') }}</label>
          <input id="modele-libelle" class="ts-champ__controle" required [value]="libelle()"
                 (input)="libelle.set($any($event.target).value)" />
        </div>
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="modele-source">{{ t('ecran.modeles.depuis-l-etablissement') }}</label>
          <select id="modele-source" class="ts-champ__controle" (change)="source.set($any($event.target).value)">
            @for (etablissement of etablissements(); track etablissement.code) {
              <option [value]="etablissement.code" [selected]="etablissement.code === source()">
                {{ etablissement.code }} — {{ etablissement.nom }}
              </option>
            }
          </select>
        </div>
        <div class="ts-formulaire__actions">
          <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.modeles.capturer') }}</button>
        </div>
      </form>
    </section>

    <section class="ts-carte" aria-labelledby="titre-modeles">
      <div class="ts-carte__entete"><h2 id="titre-modeles">{{ t('ecran.modeles.modeles') }}</h2></div>
      <div class="ts-carte__corps">
        <ul class="modeles">
          @for (modele of modeles(); track modele.code) {
            <li class="modele">
              <h3>{{ modele.libelle }} <span class="code ts-chiffres">{{ modele.code }}</span></h3>
              <p class="precision">
                {{ t('ecran.modeles.valeur-s-role-s-parametre-s-formulaire-s-cycle', { valeurs: modele.valeurs.length, roles: modele.roles.length, parametres: modele.parametres.length, formulaires: modele.formulaires?.length ?? 0, cycles: modele.cycles?.length ?? 0, capturePar: modele.capturePar, captureA: (modele.captureA | date: 'mediumDate') }) }}
              </p>
              <form class="application" (submit)="$event.preventDefault(); appliquer(modele.code)">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" [for]="'cible-' + modele.code">{{ t('ecran.modeles.appliquer') }}</label>
                  <select class="ts-champ__controle" [id]="'cible-' + modele.code" (change)="cible.set($any($event.target).value)">
                    @for (etablissement of etablissements(); track etablissement.code) {
                      <option [value]="etablissement.code" [selected]="etablissement.code === cible()">
                        {{ etablissement.code }} — {{ etablissement.nom }}
                      </option>
                    }
                  </select>
                </div>
                <label class="case">
                  <input type="checkbox" [checked]="aligner()" (change)="aligner.set($any($event.target).checked)" />
                  {{ t('ecran.modeles.aligner-ce-qui-existe-deja-sur-le-modele') }}
                </label>
                <button type="submit" class="ts-bouton">{{ t('ecran.modeles.appliquer-2') }}<span class="ts-lecteur-ecran"> {{ modele.libelle }}</span></button>
              </form>
            </li>
          } @empty {
            <li class="precision">{{ t('ecran.modeles.aucun-modele-capturez-le-parametrage') }}</li>
          }
        </ul>
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-historique">
      <div class="ts-carte__entete">
        <h2 id="titre-historique">{{ t('ecran.modeles.rapports-precedents') }}</h2>
        <button type="button" class="ts-bouton ts-bouton--compact" (click)="chargerLesRapports()">
          {{ t('ecran.modeles.afficher-ceux', { cible: cible() }) }}
        </button>
      </div>
      @if (historique() !== null) {
        <ul class="ts-carte__corps historique">
          @for (precedent of pagesDeLHistorique.elements(); track precedent.appliqueA) {
            <li>
              <button type="button" class="lien" (click)="rapport.set(precedent)">
                {{ precedent.modele }} — {{ precedent.appliqueA | date: 'medium' }}{{ (precedent.aligner ? ' ' + t('ecran.modeles.aligne') : '') }}
              </button>
              <span class="precision"> {{ resume(precedent) }}</span>
            </li>
          } @empty {
            <li class="precision">{{ t('ecran.modeles.aucun-modele-applique', { cible: cible() }) }}</li>
          }
        </ul>
        <ts-pagination [pagination]="pagesDeLHistorique" [objet]="t('ecran.modeles.rapports-precedents')" />
      }
    </section>

    @if (rapport(); as r) {
      <section class="ts-carte" aria-labelledby="titre-rapport">
        <div class="ts-carte__entete">
          <h2 id="titre-rapport" tabindex="-1">{{ t('ecran.modeles.rapport-d-application', { modele: r.modele }) }}</h2>
        </div>
        <div class="ts-carte__corps tableau-defilant">
          <p role="status">{{ resume(r) }}</p>
          <table>
            <caption class="ts-lecteur-ecran">{{ t('ecran.modeles.elements-du-modele-et-ce-qu-il-en-est-advenu') }}</caption>
            <thead>
              <tr><th scope="col">{{ t('ecran.modeles.element') }}</th><th scope="col">{{ t('ecran.modeles.nature') }}</th><th scope="col">{{ t('ecran.modeles.issue') }}</th><th scope="col">{{ t('ecran.modeles.motif') }}</th></tr>
            </thead>
            <tbody>
              @for (ligne of pagesDuRapport.elements(); track ligne.categorie + ligne.element) {
                <tr>
                  <th scope="row" class="ts-chiffres">{{ ligne.element }}</th>
                  <td>{{ ligne.categorie }}</td>
                  <td><span class="ts-badge" [class.ts-badge--urgente]="ligne.issue === 'REFUSE'">{{ issue(ligne) }}</span></td>
                  <td>{{ ligne.motif }}</td>
                </tr>
              }
            </tbody>
          </table>
          <ts-pagination [pagination]="pagesDuRapport" [objet]="t('ecran.modeles.elements-du-modele-et-ce-qu-il-en-est-advenu')" />
        </div>
      </section>
    }
  `,
  styles: `
    .ts-carte + .ts-carte {
      margin-top: var(--ts-espace-3);
    }

    .application {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
      gap: var(--ts-espace-2);
      align-items: end;
    }

    .modeles {
      list-style: none;
      margin: 0;
      padding: 0;
    }

    .modele {
      padding: var(--ts-espace-3) 0;
      border-bottom: 1px solid var(--ts-bordure);
    }

    .modele h3 {
      margin: 0;
      font-size: var(--ts-taille-m, 1rem);
    }

    .code,
    .precision {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      font-weight: normal;
    }

    .case {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 24px;
    }

    .case input {
      width: 24px;
      height: 24px;
    }

    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      max-width: 100%;
    }

    th[scope='row'] {
      text-align: left;
    }

    .historique {
      list-style: none;
      margin: 0;
    }

    .lien {
      min-height: 24px;
      padding: 0;
      border: 0;
      background: none;
      color: var(--ts-accent);
      font: inherit;
      text-decoration: underline;
      cursor: pointer;
    }
  `,
})
export class Modeles implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_MODELES);
  protected readonly pagesDuRapport = new PaginationLocale(() => this.rapport()?.lignes);
  protected readonly pagesDeLHistorique = new PaginationLocale(() => this.historique());
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly modeles = signal<readonly VueModele[]>([]);
  protected readonly etablissements = signal<readonly Etablissement[]>([]);
  protected readonly rapport = signal<Rapport | null>(null);
  protected readonly code = signal('');
  protected readonly libelle = signal('');
  protected readonly source = signal('');
  protected readonly cible = signal('');
  protected readonly aligner = signal(false);
  protected readonly historique = signal<readonly Rapport[] | null>(null);

  ngOnInit(): void {
    void this.charger();
  }

  protected issue(ligne: Ligne): string {
    return ISSUES(this.t)[ligne.issue];
  }

  protected resume(rapport: Rapport): string {
    const compte = (issue: Ligne['issue']) => rapport.lignes.filter((ligne) => ligne.issue === issue).length;
    return this.t('ecran.modeles.ajoute-s-aligne-s-deja-present-s-refuse', { compte: compte('AJOUTE'), compte2: compte('ALIGNE'), compte3: compte('DEJA_PRESENT'), compte4: compte('REFUSE') });
  }

  protected async capturer(): Promise<void> {
    try {
      await firstValueFrom(
        this.http.post(urlApi('/api/exploitation/modeles-de-parametrage'), {
          code: this.code(),
          libelle: this.libelle(),
          depuis: this.source(),
        }),
      );
      this.notifications.succes(this.t('ecran.modeles.modele-capture'), this.t('ecran.modeles.reprend-le-parametrage', { libelle: this.libelle(), source: this.source() }));
      await this.charger();
    } catch {
      // Le refus du serveur (code invalide) est affiché par l'intercepteur.
    }
  }

  protected async appliquer(modele: string): Promise<void> {
    try {
      const rapport = await firstValueFrom(
        this.http.post<Rapport>(
          urlApi(
            `/api/exploitation/etablissements/${encodeURIComponent(this.cible())}/modeles-de-parametrage/${encodeURIComponent(modele)}/application`,
          ),
          {},
          { params: new HttpParams().set('aligner', String(this.aligner())) },
        ),
      );
      this.rapport.set(rapport);
      this.notifications.succes(this.t('ecran.modeles.modele-applique'), this.resume(rapport));
    } catch {
      // Déjà signalé par l'intercepteur.
    }
  }

  /** Les rapports se conservent pour se relire : d'où vient cette valeur, qui l'a propagée. */
  protected async chargerLesRapports(): Promise<void> {
    this.historique.set(
      await firstValueFrom(
        this.http.get<Rapport[]>(
          urlApi(`/api/exploitation/etablissements/${encodeURIComponent(this.cible())}/modeles-de-parametrage/rapports`),
        ),
      ).catch(() => []),
    );
  }

  private async charger(): Promise<void> {
    const [modeles, etablissements] = await Promise.all([
      firstValueFrom(this.http.get<VueModele[]>(urlApi('/api/exploitation/modeles-de-parametrage'))).catch(() => []),
      firstValueFrom(this.http.get<Etablissement[]>(urlApi('/api/exploitation/etablissements'))).catch(() => []),
    ]);
    this.modeles.set(modeles);
    this.etablissements.set(etablissements);
    this.source.set(this.source() || (etablissements[0]?.code ?? ''));
    this.cible.set(this.cible() || (etablissements[1]?.code ?? etablissements[0]?.code ?? ''));
  }
}
