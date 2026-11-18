import { DatePipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';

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

const ISSUES: Readonly<Record<Ligne['issue'], string>> = {
  AJOUTE: 'Ajouté',
  DEJA_PRESENT: 'Déjà présent',
  ALIGNE: 'Aligné',
  REFUSE: 'Refusé',
};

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
  imports: [DatePipe],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Modèles de paramétrage</h1>
        <p class="ts-entete-page__precision">
          Capturez le paramétrage d'un établissement pilote — listes de valeurs, rôles, paramètres, formulaires
          publiés, cycles de vie configurés — puis appliquez-le aux suivants. Une application ajoute ce qui manque
          et ne défait rien, sauf alignement.
        </p>
        <p class="ts-entete-page__precision">
          Les formulaires arrivent en <strong>brouillon</strong> : leur publication reste au pilotage clinique de
          l'établissement, qui confirme aussi son propre droit d'usage d'un instrument sous licence. Les cycles de vie
          sont publiés, après validation, si l'établissement n'a pas déjà configuré le sien.
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-capture">
      <div class="ts-carte__entete"><h2 id="titre-capture">Capturer un modèle</h2></div>
      <form class="ts-carte__corps grille" (submit)="$event.preventDefault(); capturer()">
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="modele-code">Code</label>
          <input id="modele-code" class="ts-champ__controle" required pattern="[a-z][a-z0-9]*(-[a-z0-9]+)*"
                 aria-describedby="modele-code-aide" [value]="code()" (input)="code.set($any($event.target).value)" />
          <p id="modele-code-aide" class="precision">Minuscules, chiffres et tirets, par exemple « est-du-quebec ».</p>
        </div>
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="modele-libelle">Libellé</label>
          <input id="modele-libelle" class="ts-champ__controle" required [value]="libelle()"
                 (input)="libelle.set($any($event.target).value)" />
        </div>
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="modele-source">Depuis l'établissement</label>
          <select id="modele-source" class="ts-champ__controle" (change)="source.set($any($event.target).value)">
            @for (etablissement of etablissements(); track etablissement.code) {
              <option [value]="etablissement.code" [selected]="etablissement.code === source()">
                {{ etablissement.code }} — {{ etablissement.nom }}
              </option>
            }
          </select>
        </div>
        <button type="submit" class="ts-bouton ts-bouton--principal">Capturer</button>
      </form>
    </section>

    <section class="ts-carte" aria-labelledby="titre-modeles">
      <div class="ts-carte__entete"><h2 id="titre-modeles">Modèles</h2></div>
      <div class="ts-carte__corps">
        <ul class="modeles">
          @for (modele of modeles(); track modele.code) {
            <li class="modele">
              <h3>{{ modele.libelle }} <span class="code ts-chiffres">{{ modele.code }}</span></h3>
              <p class="precision">
                {{ modele.valeurs.length }} valeur(s), {{ modele.roles.length }} rôle(s),
                {{ modele.parametres.length }} paramètre(s), {{ modele.formulaires?.length ?? 0 }} formulaire(s),
                {{ modele.cycles?.length ?? 0 }} cycle(s) de vie — capturé par {{ modele.capturePar }} le
                {{ modele.captureA | date: 'mediumDate' }}.
              </p>
              <form class="application" (submit)="$event.preventDefault(); appliquer(modele.code)">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" [for]="'cible-' + modele.code">Appliquer à</label>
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
                  Aligner ce qui existe déjà sur le modèle
                </label>
                <button type="submit" class="ts-bouton">Appliquer<span class="ts-lecteur-ecran"> {{ modele.libelle }}</span></button>
              </form>
            </li>
          } @empty {
            <li class="precision">Aucun modèle. Capturez le paramétrage d'un établissement pilote.</li>
          }
        </ul>
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-historique">
      <div class="ts-carte__entete">
        <h2 id="titre-historique">Rapports précédents</h2>
        <button type="button" class="ts-bouton ts-bouton--compact" (click)="chargerLesRapports()">
          Afficher ceux de {{ cible() }}
        </button>
      </div>
      @if (historique() !== null) {
        <ul class="ts-carte__corps historique">
          @for (precedent of historique(); track precedent.appliqueA) {
            <li>
              <button type="button" class="lien" (click)="rapport.set(precedent)">
                {{ precedent.modele }} — {{ precedent.appliqueA | date: 'medium' }}{{ precedent.aligner ? ' (aligné)' : '' }}
              </button>
              <span class="precision"> {{ resume(precedent) }}</span>
            </li>
          } @empty {
            <li class="precision">Aucun modèle appliqué à {{ cible() }}.</li>
          }
        </ul>
      }
    </section>

    @if (rapport(); as r) {
      <section class="ts-carte" aria-labelledby="titre-rapport">
        <div class="ts-carte__entete">
          <h2 id="titre-rapport" tabindex="-1">Rapport d'application — {{ r.modele }}</h2>
        </div>
        <div class="ts-carte__corps tableau-defilant">
          <p role="status">{{ resume(r) }}</p>
          <table>
            <caption class="ts-lecteur-ecran">Éléments du modèle et ce qu'il en est advenu</caption>
            <thead>
              <tr><th scope="col">Élément</th><th scope="col">Nature</th><th scope="col">Issue</th><th scope="col">Motif</th></tr>
            </thead>
            <tbody>
              @for (ligne of r.lignes; track ligne.categorie + ligne.element) {
                <tr>
                  <th scope="row" class="ts-chiffres">{{ ligne.element }}</th>
                  <td>{{ ligne.categorie }}</td>
                  <td><span class="ts-badge" [class.ts-badge--urgente]="ligne.issue === 'REFUSE'">{{ issue(ligne) }}</span></td>
                  <td>{{ ligne.motif }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </section>
    }
  `,
  styles: `
    .ts-carte + .ts-carte {
      margin-top: var(--ts-espace-3);
    }

    .grille,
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
    return ISSUES[ligne.issue];
  }

  protected resume(rapport: Rapport): string {
    const compte = (issue: Ligne['issue']) => rapport.lignes.filter((ligne) => ligne.issue === issue).length;
    return `${compte('AJOUTE')} ajouté(s), ${compte('ALIGNE')} aligné(s), ${compte('DEJA_PRESENT')} déjà présent(s), ${compte('REFUSE')} refusé(s).`;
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
      this.notifications.succes('Modèle capturé', `« ${this.libelle()} » reprend le paramétrage de ${this.source()}.`);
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
      this.notifications.succes('Modèle appliqué', this.resume(rapport));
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
