import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

/** Une personne accompagnée, telle qu'un proche aidant ou un milieu de vie la voit. */
export interface UsagerAccessible {
  readonly usager: string;
  readonly etablissement: string;
  /** Identifiant de la valeur du référentiel « type-de-beneficiaire »; seul le libellé s'affiche. */
  readonly typeDeLien: string;
  readonly libelleLien: string;
  readonly peutSaisir: boolean;
  readonly recoitDesNotifications: boolean;
  readonly suiviOuvert: boolean;
  readonly codeProtocole: string | null;
  readonly consentementDepuis: string;
}

/**
 * Espace du proche aidant et du personnel de milieu de vie (sections 10.5 et 10.6 de l'avis).
 *
 * <p>Ces deux profils avaient un accès réel mais inutilisable : ils pouvaient ouvrir un dossier
 * <em>à condition d'en connaître l'adresse</em>. Un proche aidant ne retient pas un identifiant de
 * trente-six caractères, et une préposée en résidence en suit plusieurs.
 *
 * <p>L'écran répond à la seule question qu'ils se posent en ouvrant l'application : de qui suis-je
 * responsable, et que puis-je faire pour chacun ?
 *
 * <p>Il dit aussi ce qu'il ne permet pas. Un consentement de consultation seule n'ouvre pas la
 * saisie, et l'écran l'annonce plutôt que de laisser découvrir le refus au moment d'envoyer une
 * mesure — quand la personne a déjà fait l'effort de la prendre.
 */
@Component({
  selector: 'ts-mes-acces',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, DatePipe],
  template: `
    <section class="entete">
      <div>
        <h1>Les personnes que j'accompagne</h1>
        <p class="sous-titre">
          Ce que chaque personne vous a autorisé à voir et à faire. Elle peut le retirer à tout
          moment, et le changement s'applique aussitôt.
        </p>
      </div>
    </section>

    @if (enChargement()) {
      <div class="ts-squelette squelette"></div>
    } @else if (usagers().length === 0) {
      <div class="ts-carte ts-etat-vide">
        <strong>Aucun accès pour l'instant</strong>
        <span>
          Personne ne vous a encore autorisé à consulter son suivi. C'est l'équipe clinique qui
          recueille cette autorisation, avec la personne concernée.
        </span>
      </div>
    } @else {
      <ul class="usagers">
        @for (acces of usagers(); track acces.usager) {
          <li class="ts-carte usager">
            <div class="usager__entete">
              <div>
                <strong>{{ abreger(acces.usager) }}</strong>
                <span class="meta">
                  {{ acces.libelleLien }} · autorisé depuis le
                  {{ acces.consentementDepuis | date: 'longDate' }}
                </span>
              </div>
              @if (acces.suiviOuvert) {
                <span class="ts-badge ts-badge--succes">Suivi en cours</span>
              } @else {
                <span class="ts-badge ts-badge--neutre">Suivi terminé</span>
              }
            </div>

            <ul class="droits">
              <li>Consulter les mesures et les tâches</li>
              <li [class.droits--absent]="!acces.peutSaisir">
                {{
                  acces.peutSaisir
                    ? 'Transmettre une mesure à sa place'
                    : 'Transmettre une mesure — non autorisé'
                }}
              </li>
              <li [class.droits--absent]="!acces.recoitDesNotifications">
                {{
                  acces.recoitDesNotifications
                    ? 'Être prévenu de ce qui la concerne'
                    : 'Être prévenu — non autorisé'
                }}
              </li>
            </ul>

            @if (acces.suiviOuvert) {
              <a class="ts-bouton ts-bouton--principal" [routerLink]="['/mon-espace', acces.usager]">
                Ouvrir son suivi
              </a>
            } @else {
              <p class="clos">
                Le suivi est terminé. Vous gardez l'accès à ce qui a été transmis, mais il n'y a
                plus rien à faire aujourd'hui.
              </p>
            }
          </li>
        }
      </ul>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .sous-titre {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      max-width: 62ch;
    }

    .usagers {
      list-style: none;
      margin: 0;
      padding: 0;
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(20rem, 100%), 1fr));
      gap: var(--ts-espace-3);
    }

    .usager {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-5);
    }

    .usager__entete {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: var(--ts-espace-3);
    }

    .meta {
      display: block;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .droits {
      margin: 0;
      padding-left: var(--ts-espace-4);
      font-size: var(--ts-taille-s);
    }

    /* Ce qui n'est pas autorisé se lit, mais se distingue : le masquer laisserait croire que la
       question ne s'est pas posée. */
    .droits--absent {
      color: var(--ts-texte-attenue);
      text-decoration: line-through;
    }

    .clos {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .usager .ts-bouton {
      align-self: flex-start;
      min-height: 44px;
    }

    .squelette {
      height: 12rem;
    }
  `,
})
export class MesAcces implements OnInit {
  private readonly http = inject(HttpClient);

  private readonly liste = signal<readonly UsagerAccessible[]>([]);
  private readonly chargement = signal(true);

  protected readonly usagers = this.liste.asReadonly();
  protected readonly enChargement = this.chargement.asReadonly();

  async ngOnInit(): Promise<void> {
    try {
      this.liste.set(
        await firstValueFrom(
          this.http.get<UsagerAccessible[]>(urlApi('/api/espace-usager/mes-acces')),
        ),
      );
    } catch {
      // L'intercepteur d'erreurs a déjà informé ; l'état vide explicite prend le relais.
      this.liste.set([]);
    } finally {
      this.chargement.set(false);
    }
  }

  /** L'identifiant complet n'apporte rien et écrase la mise en page sur un téléphone. */
  protected abreger(identifiant: string): string {
    return identifiant.length > 8 ? `Usager ${identifiant.slice(0, 8)}` : identifiant;
  }
}
