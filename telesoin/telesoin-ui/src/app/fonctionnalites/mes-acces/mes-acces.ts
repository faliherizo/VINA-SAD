import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_MES_ACCES } from './libelles-mes-acces';

/** Une personne accompagnée, telle qu'un proche aidant ou un milieu de vie la voit. */
export interface UsagerAccessible {
  readonly usager: string;
  /** « Nom, Prénom » de la fiche; nul quand elle n'est pas lisible (US-610). */
  readonly nomUsager: string | null;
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
  imports: [RouterLink, DateRegionale],
  template: `
    <section class="entete">
      <div>
        <h1>{{ t('ecran.mes-acces.les-personnes-que-j-accompagne') }}</h1>
        <p class="sous-titre">
          {{ t('ecran.mes-acces.ce-que-chaque-personne-vous-a-autorise-a-voir') }}
        </p>
      </div>
    </section>

    @if (enChargement()) {
      <div class="ts-squelette squelette"></div>
    } @else if (usagers().length === 0) {
      <div class="ts-carte ts-etat-vide">
        <strong>{{ t('ecran.mes-acces.aucun-acces-pour-l-instant') }}</strong>
        <span>
          {{ t('ecran.mes-acces.personne-ne-vous-a-encore-autorise-a-consulter') }}
        </span>
      </div>
    } @else {
      <ul class="usagers">
        @for (acces of usagers(); track acces.usager) {
          <li class="ts-carte usager">
            <div class="usager__entete">
              <div>
                <strong>{{ acces.nomUsager ?? abreger(acces.usager) }}</strong>
                <span class="meta">
                  {{ t('ecran.mes-acces.autorise-depuis', { libelleLien: acces.libelleLien, consentementDepuis: (acces.consentementDepuis | date: 'longDate') }) }}
                </span>
              </div>
              @if (acces.suiviOuvert) {
                <span class="ts-badge ts-badge--succes">{{ t('ecran.mes-acces.suivi-en-cours') }}</span>
              } @else {
                <span class="ts-badge ts-badge--neutre">{{ t('ecran.mes-acces.suivi-termine') }}</span>
              }
            </div>

            <ul class="droits">
              <li>{{ t('ecran.mes-acces.consulter-les-mesures-et-les-taches') }}</li>
              <li [class.droits--absent]="!acces.peutSaisir">
                {{ t(acces.peutSaisir ? 'ecran.mes-acces.transmettre-une-mesure-a-sa-place' : 'ecran.mes-acces.transmettre-une-mesure-non-autorise') }}
              </li>
              <li [class.droits--absent]="!acces.recoitDesNotifications">
                {{ t(acces.recoitDesNotifications ? 'ecran.mes-acces.etre-prevenu-de-ce-qui-la-concerne' : 'ecran.mes-acces.etre-prevenu-non-autorise') }}
              </li>
            </ul>

            @if (acces.suiviOuvert) {
              <a class="ts-bouton ts-bouton--principal" [routerLink]="['/mon-espace', acces.usager]">
                {{ t('ecran.mes-acces.ouvrir-son-suivi') }}
              </a>
            } @else {
              <p class="clos">
                {{ t('ecran.mes-acces.le-suivi-est-termine-vous-gardez-l-acces') }}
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
  protected readonly t = libellesDeLEcran(LIBELLES_MES_ACCES);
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

  /** Faute de nom : l'identifiant complet n'apporte rien et écrase la mise en page sur un téléphone. */
  protected abreger(identifiant: string): string {
    return identifiant.length > 8 ? this.t('ecran.mes-acces.usager', { slice: identifiant.slice(0, 8) }) : identifiant;
  }
}
