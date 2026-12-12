import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import {
  ServiceInterfaces, Statut, VueDetail, VueMessage, VueTableau, delaiEnClair,
} from './service-interfaces';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SUIVI_DES_INTERFACES } from './libelles-suivi-des-interfaces';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

/**
 * Tableau de suivi des interfaces (critère 19.12, ADR-0063) : par flux, les volumes, succès, erreurs, rejets,
 * doublons, reprises et délais; les alertes qui en découlent, en texte et non en couleur; puis les messages, le
 * diagnostic de chaque traitement, la reprise d'un message non traité et — journalisée — la lecture de son contenu.
 */
@Component({
  selector: 'ts-suivi-des-interfaces',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, DateRegionale],
  template: `
    <h1>{{ t('ecran.suivi-des-interfaces.suivi-des-interfaces') }}</h1>
    <p class="introduction">
      {{ t('ecran.suivi-des-interfaces.messages-hl7-v2-recus-des-systemes-du-reseau') }}
    </p>

    <section class="ts-carte" aria-labelledby="titre-periode">
      <div class="ts-carte__entete"><h2 id="titre-periode">{{ t('ecran.suivi-des-interfaces.periode') }}</h2></div>
      <form class="ts-carte__corps grille" (submit)="$event.preventDefault(); charger()">
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="interfaces-jours">{{ t('ecran.suivi-des-interfaces.derniers-jours') }}</label>
          <select id="interfaces-jours" class="ts-champ__controle" (change)="jours.set(+$any($event.target).value)">
            @for (choix of periodes; track choix) {
              <option [value]="choix" [selected]="choix === jours()">{{ t('ecran.suivi-des-interfaces.jour', { choix }) }}</option>
            }
          </select>
        </div>
        <div class="actions"><button type="submit" class="ts-bouton">{{ t('ecran.suivi-des-interfaces.actualiser') }}</button></div>
      </form>
    </section>

    @if (tableau(); as bilan) {
      <section class="ts-carte" aria-labelledby="titre-alertes">
        <div class="ts-carte__entete"><h2 id="titre-alertes">{{ t('ecran.suivi-des-interfaces.alertes') }}</h2></div>
        <div class="ts-carte__corps">
          @if (bilan.alertes.length === 0) {
            <p role="status">{{ t('ecran.suivi-des-interfaces.aucune-alerte-chaque-flux-recoit-et-traite-ses') }}</p>
          } @else {
            <ul class="alertes" role="list">
              @for (alerte of pagesDesAlertes.elements(); track $index) {
                <li><strong>{{ t('ecran.suivi-des-interfaces.flux', { nature: natures[alerte.nature], flux: alerte.flux }) }}</strong> : {{ alerte.texte }}</li>
              }
            </ul>
            <ts-pagination [pagination]="pagesDesAlertes" [objet]="t('ecran.suivi-des-interfaces.alertes')" />
          }
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-flux">
        <div class="ts-carte__entete"><h2 id="titre-flux">{{ t('ecran.suivi-des-interfaces.flux-2') }}</h2></div>
        <div class="ts-carte__corps">
          <table class="tableau">
            <caption class="precision">{{ t('ecran.suivi-des-interfaces.du', { du: (bilan.du | date: 'medium'), au: (bilan.au | date: 'medium') }) }}</caption>
            <thead>
              <tr>
                <th scope="col">{{ t('ecran.suivi-des-interfaces.flux-2') }}</th><th scope="col">{{ t('ecran.suivi-des-interfaces.sens') }}</th><th scope="col">{{ t('ecran.suivi-des-interfaces.sources-ou-emetteur') }}</th>
                <th scope="col">{{ t('ecran.suivi-des-interfaces.recus-ou-emis') }}</th>
                <th scope="col">{{ t('ecran.suivi-des-interfaces.traites') }}</th><th scope="col">{{ t('ecran.suivi-des-interfaces.en-erreur') }}</th><th scope="col">{{ t('ecran.suivi-des-interfaces.rejetes') }}</th>
                <th scope="col">{{ t('ecran.suivi-des-interfaces.doublons') }}</th><th scope="col">{{ t('ecran.suivi-des-interfaces.reprises') }}</th><th scope="col">{{ t('ecran.suivi-des-interfaces.delai-moyen') }}</th>
                <th scope="col">{{ t('ecran.suivi-des-interfaces.delai-maximal') }}</th><th scope="col">{{ t('ecran.suivi-des-interfaces.dernier-recu') }}</th>
              </tr>
            </thead>
            <tbody>
              @for (flux of bilan.flux; track flux.code) {
                <tr>
                  <td data-intitule="Flux">{{ flux.code }}</td>
                  <td data-intitule="Sens">{{ t(flux.direction === 'SORTANT' ? 'ecran.suivi-des-interfaces.sortant' : 'ecran.suivi-des-interfaces.entrant') }}</td>
                  <td data-intitule="Sources ou émetteur">{{ flux.sources.join(', ') }}</td>
                  <td data-intitule="Reçus ou émis">{{ flux.recus }}</td>
                  <td data-intitule="Traités">{{ flux.traites }}</td>
                  <td data-intitule="En erreur">{{ flux.enErreur }}</td>
                  <td data-intitule="Rejetés">{{ flux.rejetes }}</td>
                  <td data-intitule="Doublons">{{ flux.doublons }}</td>
                  <td data-intitule="Reprises">{{ flux.reprises }}</td>
                  <td data-intitule="Délai moyen">{{ delai(flux.delaiMoyenMs) }}</td>
                  <td data-intitule="Délai maximal">{{ delai(flux.delaiMaximalMs) }}</td>
                  <td data-intitule="Dernier reçu">{{ flux.dernierRecu ? (flux.dernierRecu | date: 'medium') : t('ecran.suivi-des-interfaces.aucun') }}</td>
                </tr>
              } @empty {
                <tr><td colspan="12">{{ t('ecran.suivi-des-interfaces.aucun-flux-n-est-declare-pour-l-etablissement') }}</td></tr>
              }
            </tbody>
          </table>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-messages">
        <div class="ts-carte__entete"><h2 id="titre-messages">{{ t('ecran.suivi-des-interfaces.messages') }}</h2></div>
        <form class="ts-carte__corps grille" (submit)="$event.preventDefault(); chargerLesMessages()">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="interfaces-flux">{{ t('ecran.suivi-des-interfaces.flux-2') }}</label>
            <select id="interfaces-flux" class="ts-champ__controle" (change)="flux.set($any($event.target).value)">
              <option value="">{{ t('ecran.suivi-des-interfaces.tous-les-flux') }}</option>
              @for (f of bilan.flux; track f.code) {
                <option [value]="f.code" [selected]="f.code === flux()">{{ f.code }}</option>
              }
            </select>
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="interfaces-statut">{{ t('ecran.suivi-des-interfaces.statut') }}</label>
            <select id="interfaces-statut" class="ts-champ__controle" (change)="statut.set($any($event.target).value)">
              <option value="">{{ t('ecran.suivi-des-interfaces.tous-les-statuts') }}</option>
              <option value="EN_ERREUR" [selected]="statut() === 'EN_ERREUR'">{{ t('ecran.suivi-des-interfaces.en-erreur') }}</option>
              <option value="REJETE" [selected]="statut() === 'REJETE'">{{ t('ecran.suivi-des-interfaces.rejetes') }}</option>
              <option value="TRAITE" [selected]="statut() === 'TRAITE'">{{ t('ecran.suivi-des-interfaces.traites') }}</option>
            </select>
          </div>
          <div class="actions"><button type="submit" class="ts-bouton">{{ t('ecran.suivi-des-interfaces.afficher-les-messages') }}</button></div>
        </form>
        @if (messages(); as liste) {
          <div class="ts-carte__corps">
            @if (liste.length === 0) {
              <p role="status">{{ t('ecran.suivi-des-interfaces.aucun-message-pour-ces-criteres') }}</p>
            }
            <ul class="messages" role="list">
              @for (message of pagesDesMessages.elements(); track message.identifiant) {
                <li class="message">
                  <p class="message__titre">
                    <strong>{{ message.type || t('ecran.suivi-des-interfaces.illisible') }}</strong> {{ t('ecran.suivi-des-interfaces.n-de-accuse', { identifiantDeMessage: message.identifiantDeMessage, source: message.source, libelleStatut: message.libelleStatut, accuse: message.accuse, codeDErreur: message.codeDErreur ? t('ecran.suivi-des-interfaces.erreur', { codeDErreur: message.codeDErreur }) : '' }) }}
                  </p>
                  <p class="precision">
                    {{ t('ecran.suivi-des-interfaces.flux-recu-le-delai-doublon-s-reprise', { flux: message.flux, recuLe: (message.recuLe | date: 'medium'), delai: delai(message.delaiMs), doublons: message.doublons, reprises: message.reprises }) }}
                  </p>
                  <p class="message__description">{{ message.description }}</p>
                  <div class="actions">
                    <button type="button" class="ts-bouton" (click)="ouvrir(message)"
                            [attr.aria-expanded]="detail()?.message?.identifiant === message.identifiant">
                      {{ t('ecran.suivi-des-interfaces.diagnostic') }}
                    </button>
                    @if (peutLire()) {
                      <button type="button" class="ts-bouton" (click)="lire(message)">{{ t('ecran.suivi-des-interfaces.lire-le-contenu') }}</button>
                    }
                    @if (message.peutEtreRepris && peutReprendre()) {
                      <button type="button" class="ts-bouton ts-bouton--principal" (click)="reprendre(message)">
                        {{ t('ecran.suivi-des-interfaces.reprendre') }}
                      </button>
                    }
                  </div>
                  @if (detail(); as d) {
                    @if (d.message.identifiant === message.identifiant) {
                      <ol class="traitements" [attr.aria-label]="t('ecran.suivi-des-interfaces.traitements-du-message', { identifiantDeMessage: message.identifiantDeMessage })">
                        @for (traitement of d.traitements; track $index) {
                          <li>
                            <strong>{{ traitement.libelleStatut }}</strong> {{ t('ecran.suivi-des-interfaces.accuse', { accuse: traitement.accuse, le: (traitement.le | date: 'medium'), par: traitement.par }) }}
                            @if (traitement.codeDErreur) {
                              {{ t('ecran.suivi-des-interfaces.erreur-2', { codeDErreur: traitement.codeDErreur, libelleDErreur: traitement.libelleDErreur, segment: traitement.segment ? t('ecran.suivi-des-interfaces.segment', { segment: traitement.segment }) : '' }) }}
                            }
                            <span class="precision bloc">{{ traitement.description }}</span>
                          </li>
                        }
                      </ol>
                    }
                  }
                  @if (contenu(); as c) {
                    @if (c.identifiant === message.identifiant) {
                      <pre class="contenu" tabindex="0" [attr.aria-label]="t('ecran.suivi-des-interfaces.contenu-du-message', { identifiantDeMessage: message.identifiantDeMessage })">{{ c.segments.join('\n') }}</pre>
                    }
                  }
                </li>
              }
            </ul>
            <ts-pagination [pagination]="pagesDesMessages" [objet]="t('ecran.suivi-des-interfaces.afficher-les-messages')" />
          </div>
        }
      </section>
    } @else {
      <p role="status">{{ t('ecran.suivi-des-interfaces.chargement-du-suivi-des-interfaces') }}</p>
    }
  `,
  styles: `
    .introduction, .precision { color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); margin: 0; }
    .bloc { display: block; }
    .grille { display: grid; grid-template-columns: repeat(auto-fit, minmax(13rem, 1fr)); gap: var(--ts-espace-3); align-items: end; }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .alertes, .messages { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--ts-espace-2); }
    .message { border-bottom: 1px solid var(--ts-bordure); padding-bottom: var(--ts-espace-3); }
    .message__titre, .message__description { margin: 0 0 var(--ts-espace-1); overflow-wrap: anywhere; }
    .traitements { margin: var(--ts-espace-2) 0 0; padding-left: var(--ts-espace-4); display: grid; gap: var(--ts-espace-1); }
    .contenu { margin: var(--ts-espace-2) 0 0; padding: var(--ts-espace-2); overflow-x: auto; white-space: pre-wrap;
      overflow-wrap: anywhere; border: 1px solid var(--ts-bordure); font-size: var(--ts-taille-s); }
    .tableau { width: 100%; border-collapse: collapse; }
    .tableau caption { text-align: left; caption-side: top; padding-bottom: var(--ts-espace-1); }
    .tableau th, .tableau td { text-align: left; padding: var(--ts-espace-1) var(--ts-espace-2); border-bottom: 1px solid var(--ts-bordure); }
    /* Sur un écran étroit, chaque flux devient une fiche : aucun défilement horizontal, chaque valeur dit sa colonne. */
    @media (max-width: 60rem) {
      .tableau, .tableau tbody, .tableau tr, .tableau td { display: block; width: 100%; }
      .tableau thead { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); }
      .tableau tr { border-bottom: 1px solid var(--ts-bordure); padding: var(--ts-espace-2) 0; }
      .tableau td { border: 0; }
      .tableau td::before { content: attr(data-intitule) " : "; font-weight: 600; }
    }
    section { margin: var(--ts-espace-3) 0; }
  `,
})
export class SuiviDesInterfaces implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_SUIVI_DES_INTERFACES);
  protected readonly pagesDesAlertes = new PaginationLocale(() => this.tableau()?.alertes);
  protected readonly pagesDesMessages = new PaginationLocale(() => this.messages());
  private readonly interfaces = inject(ServiceInterfaces);
  private readonly notifications = inject(Notifications);
  private readonly contexte = inject(ContexteUtilisateur);

  /**
   * US-635 (ADR-0240) : le contenu d'un message nomme des usagers — sa lecture a sa propre permission, que
   * l'administration de l'établissement n'a pas; elle suit les flux et reprend un message sans le lire.
   */
  protected readonly peutLire = computed(() => this.contexte.possedeLaPermission('interfaces.messages.lire', 'ROLE_TS_PILOTAGE'));
  protected readonly peutReprendre = computed(() =>
    this.contexte.possedeLaPermission('interfaces.messages.reprendre', 'ROLE_TS_PILOTAGE', 'ROLE_TS_ADMINISTRATION'));

  protected readonly periodes = [1, 7, 31];
  protected readonly natures = ((t) => ({ get ERREURS() { return t('ecran.suivi-des-interfaces.erreurs'); }, get REJETS() { return t('ecran.suivi-des-interfaces.rejets'); }, get SILENCE() { return t('ecran.suivi-des-interfaces.silence'); } }))(this.t);
  protected readonly jours = signal(7);
  protected readonly flux = signal('');
  protected readonly statut = signal<Statut | ''>('');
  protected readonly tableau = signal<VueTableau | null>(null);
  protected readonly messages = signal<readonly VueMessage[] | null>(null);
  protected readonly detail = signal<VueDetail | null>(null);
  protected readonly contenu = signal<{ identifiant: string; segments: string[] } | null>(null);

  ngOnInit(): void {
    void this.charger();
  }

  protected delai(millisecondes: number | null): string {
    return delaiEnClair(millisecondes);
  }

  protected async charger(): Promise<void> {
    try {
      this.tableau.set(await this.interfaces.tableau(this.jours()));
      await this.chargerLesMessages();
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  protected async chargerLesMessages(): Promise<void> {
    try {
      this.messages.set(await this.interfaces.messages(this.jours(), this.flux(), this.statut()));
    } catch {
      this.messages.set([]);
    }
  }

  protected async ouvrir(message: VueMessage): Promise<void> {
    if (this.detail()?.message.identifiant === message.identifiant) {
      this.detail.set(null);
      return;
    }
    try {
      this.detail.set(await this.interfaces.detail(message.identifiant));
    } catch {
      this.detail.set(null);
    }
  }

  protected async lire(message: VueMessage): Promise<void> {
    try {
      this.contenu.set(await this.interfaces.contenu(message.identifiant));
    } catch {
      this.contenu.set(null);
    }
  }

  protected async reprendre(message: VueMessage): Promise<void> {
    try {
      const repris = await this.interfaces.reprendre(message.identifiant);
      this.notifications.succes(this.t('ecran.suivi-des-interfaces.message-repris'), `${message.identifiantDeMessage} : ${repris.message.libelleStatut}.`);
      this.detail.set(repris);
      await this.charger();
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }
}
