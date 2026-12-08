import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { DateRegionale, regionDe } from '../../noyau/formats-regionaux';
import { LibellesDeLInterface, libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { Choix } from '../organisation/service-organisation';
import { LIBELLES_CIBLES_D_INDICATEURS } from './libelles-cibles-d-indicateurs';
import {
  CiblesDIndicateurs,
  JOURS_DE_L_ATTENTE_ECOULEE,
  LigneDIndicateur,
  SaisieDeCible,
  ServiceCiblesDIndicateurs,
  SuiviALaDate,
  VersionDeCible,
} from './service-cibles-d-indicateurs';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

type Cle = keyof typeof LIBELLES_CIBLES_D_INDICATEURS;

/** Une ligne du suivi à la date : l'indicateur, sa mesure en clair, et sa comparaison à la cible. */
interface LigneDuSuivi {
  readonly indicateur: string;
  readonly mesure: string;
  readonly cible: string;
  readonly ecart: string;
  readonly statut: string;
}

const STATUTS = new Set(['A_FIXER', 'ATTEINTE', 'NON_ATTEINTE', 'SANS_MESURE']);

/** Un code du serveur (« NON_ATTEINTE ») en segment de clé de libellé (« non-atteinte »). */
function enCle(code: string): string {
  return code.toLowerCase().replace(/_/g, '-');
}

/**
 * Cibles de Santé Québec applicables au SAD (addenda 1, Q33; ADR-0175), premier onglet de la page « Indicateurs et
 * rapports » (US-579, maquette E14) : le suivi des indicateurs de l'établissement à une date, une carte par indicateur
 * — mesure, cible, écart dit en mots, statut —, puis les versions des cibles que l'établissement a fixées, et, pour le
 * pilotage, la déclaration d'une nouvelle version.
 *
 * <p>Le statut se lit dans le texte et dans un symbole; la couleur ne fait que le redoubler (WCAG 2.2, 1.4.1). La
 * ventilation et le détail par usager restent aux rapports du catalogue, filtrables et exportables (critère 11.2).
 *
 * <p>Rendue seulement dans son onglet (`onglet`) : l'écran des rapports, sans essai Karma, l'inclut encore à son pied;
 * là, elle ne lit ni n'affiche rien (ADR-0181, note 12).
 */
@Component({
  selector: 'ts-cibles-d-indicateurs',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, DateRegionale, FormsModule, RouterLink],
  template: `
    @if (cibles(); as lues) {
      <header class="ts-entete-page">
        <div class="ts-entete-page__titre">
          <h1>{{ t('ecran.cibles-d-indicateurs.titre') }}</h1>
          <p class="ts-entete-page__precision">{{ t('ecran.cibles-d-indicateurs.precision') }}</p>
        </div>
      </header>
      <div class="corps">
          <p class="aide">{{ t('ecran.cibles-d-indicateurs.definition') }}</p>

          <form class="formulaire" aria-labelledby="titre-suivi" (ngSubmit)="suivre()">
            <h2 id="titre-suivi">{{ t('ecran.cibles-d-indicateurs.suivi') }}</h2>
            <div class="champs">
              <div class="champ">
                <label for="cibles-jour">{{ t('ecran.cibles-d-indicateurs.date-du-suivi') }}</label>
                <input id="cibles-jour" class="ts-champ__controle" type="date" name="jour" required [(ngModel)]="jour" />
              </div>
              <button type="submit" class="ts-bouton">{{ t('ecran.cibles-d-indicateurs.afficher-le-suivi') }}</button>
            </div>
          </form>

          @if (lignesDuSuivi().length > 0) {
            <!-- Une carte par indicateur : mesure, cible, écart et statut écrits; la couleur ne fait que redoubler le statut. -->
            <ul class="cartes" [attr.aria-label]="t('ecran.cibles-d-indicateurs.tableau-du-suivi', { jour: jourSuivi() })">
              @for (ligne of pagesDuSuivi.elements(); track ligne.indicateur; let rang = $index) {
                <li>
                  <article class="carte-indicateur" [attr.data-statut]="ligne.statut" [attr.aria-labelledby]="'indicateur-' + rang">
                    <h3 [id]="'indicateur-' + rang">{{ ligne.indicateur }}</h3>
                    <dl>
                      <dt>{{ t('ecran.cibles-d-indicateurs.mesure') }}</dt>
                      <dd>{{ ligne.mesure }}</dd>
                      <dt>{{ t('ecran.cibles-d-indicateurs.cible') }}</dt>
                      <dd>{{ ligne.cible }}</dd>
                      <dt>{{ t('ecran.cibles-d-indicateurs.ecart') }}</dt>
                      <dd class="ecart">{{ ligne.ecart }}</dd>
                      <dt>{{ t('ecran.cibles-d-indicateurs.statut') }}</dt>
                      <dd>
                        <span class="statut" [attr.data-statut]="ligne.statut">
                          <span aria-hidden="true">{{ symbole(ligne.statut) }}</span>
                          {{ statutEnClair(ligne.statut) }}
                        </span>
                      </dd>
                    </dl>
                  </article>
                </li>
              }
            </ul>
            <ts-pagination [pagination]="pagesDuSuivi" [objet]="t('ecran.cibles-d-indicateurs.suivi')" />
            <p class="aide">
              {{ t('ecran.cibles-d-indicateurs.ventilation') }}
              <a routerLink="/rapports">{{ t('ecran.cibles-d-indicateurs.ouvrir-les-rapports') }}</a>
            </p>
          } @else if (suiviIndisponible()) {
            <p class="aide" role="status">{{ t('ecran.cibles-d-indicateurs.suivi-indisponible') }}</p>
          }

          <h2 id="titre-cibles-fixees">{{ t('ecran.cibles-d-indicateurs.cibles-fixees') }}</h2>
          @if (lues.versions.length === 0) {
            <p class="aide">{{ t('ecran.cibles-d-indicateurs.aucune-cible-fixee') }}</p>
          } @else {
            <div class="tableau-defilant" tabindex="0" role="region"
                 [attr.aria-label]="t('ecran.cibles-d-indicateurs.tableau-des-cibles')">
              <table>
                <caption class="ts-lecteur-ecran">{{ t('ecran.cibles-d-indicateurs.tableau-des-cibles') }}</caption>
                <thead>
                  <tr>
                    <th scope="col">{{ t('ecran.cibles-d-indicateurs.indicateur') }}</th>
                    <th scope="col">{{ t('ecran.cibles-d-indicateurs.statistique') }}</th>
                    <th scope="col">{{ t('ecran.cibles-d-indicateurs.portee') }}</th>
                    <th scope="col">{{ t('ecran.cibles-d-indicateurs.cible') }}</th>
                    <th scope="col">{{ t('ecran.cibles-d-indicateurs.validite') }}</th>
                    <th scope="col">{{ t('ecran.cibles-d-indicateurs.etat') }}</th>
                    <th scope="col">{{ t('ecran.cibles-d-indicateurs.source') }}</th>
                    <th scope="col">{{ t('ecran.cibles-d-indicateurs.declaree') }}</th>
                  </tr>
                </thead>
                <tbody>
                  @for (version of lues.versions; track version.identifiant) {
                    <tr>
                      <td>{{ code('indicateur', version.indicateur) }}</td>
                      <td>{{ code('statistique', version.statistique) }}</td>
                      <td>{{ portee(version) }}</td>
                      <td>{{ valeur(version) }}</td>
                      <td>{{ validite(version) }}</td>
                      <td>{{ code('etat', version.etat) }}</td>
                      <td>{{ version.source ?? '' }}</td>
                      <td>{{ t('ecran.cibles-d-indicateurs.par-le', { par: version.declareePar, le: (version.declareeLe | date: 'medium') }) }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }

          @if (lues.peutDeclarer) {
            <form class="formulaire declarer" aria-labelledby="titre-declarer" (ngSubmit)="declarer()">
              <h2 id="titre-declarer">{{ t('ecran.cibles-d-indicateurs.declarer') }}</h2>
              <p class="aide">{{ t('ecran.cibles-d-indicateurs.aide-declarer') }}</p>
              <div class="champs">
                <div class="champ">
                  <label for="cible-indicateur">{{ t('ecran.cibles-d-indicateurs.indicateur') }}</label>
                  <select id="cible-indicateur" class="ts-champ__controle" name="indicateur" [(ngModel)]="saisie.indicateur"
                          (ngModelChange)="choisirLIndicateur($event)">
                    @for (indicateur of lues.indicateurs; track indicateur.code) {
                      <option [value]="indicateur.code">{{ code('indicateur', indicateur.code) }}</option>
                    }
                  </select>
                </div>
                <div class="champ">
                  <label for="cible-statistique">{{ t('ecran.cibles-d-indicateurs.statistique') }}</label>
                  <select id="cible-statistique" class="ts-champ__controle" name="statistique" [(ngModel)]="saisie.statistique">
                    @for (statistique of statistiques(); track statistique) {
                      <option [value]="statistique">{{ code('statistique', statistique) }}</option>
                    }
                  </select>
                </div>
                <div class="champ">
                  <label for="cible-niveau">{{ t('ecran.cibles-d-indicateurs.portee') }}</label>
                  <select id="cible-niveau" class="ts-champ__controle" name="niveau" [(ngModel)]="saisie.niveau"
                          (ngModelChange)="choisirLeNiveau($event)">
                    @for (niveau of niveaux; track niveau) {
                      <option [value]="niveau">{{ code('niveau', niveau) }}</option>
                    }
                  </select>
                </div>
                @if (saisie.niveau !== 'ETABLISSEMENT') {
                  <div class="champ">
                    <label for="cible-regroupement">{{ t('ecran.cibles-d-indicateurs.regroupement') }}</label>
                    <select id="cible-regroupement" class="ts-champ__controle" name="regroupement" required
                            [(ngModel)]="saisie.regroupement">
                      <option value="">{{ t('ecran.cibles-d-indicateurs.choisir') }}</option>
                      @for (choix of regroupements(); track choix.id) {
                        <option [value]="choix.id">{{ choix.libelle }}</option>
                      }
                    </select>
                  </div>
                }
                <div class="champ">
                  <label for="cible-valeur">{{ t('ecran.cibles-d-indicateurs.valeur-de-la-cible') }}</label>
                  <input id="cible-valeur" class="ts-champ__controle" name="cible" type="number" min="0" step="0.1"
                         inputmode="decimal" aria-describedby="cible-valeur-aide" [(ngModel)]="saisie.cible" />
                  <span id="cible-valeur-aide" class="aide">{{ t('ecran.cibles-d-indicateurs.aide-valeur') }}</span>
                </div>
                <div class="champ">
                  <label for="cible-du">{{ t('ecran.cibles-d-indicateurs.valide-du') }}</label>
                  <input id="cible-du" class="ts-champ__controle" name="du" type="date" required [(ngModel)]="saisie.du" />
                </div>
                <div class="champ">
                  <label for="cible-au">{{ t('ecran.cibles-d-indicateurs.valide-au') }}</label>
                  <input id="cible-au" class="ts-champ__controle" name="au" type="date" [(ngModel)]="saisie.au" />
                </div>
                <div class="champ">
                  <label for="cible-source">{{ t('ecran.cibles-d-indicateurs.source') }}</label>
                  <input id="cible-source" class="ts-champ__controle" name="source" maxlength="200"
                         aria-describedby="cible-source-aide" [(ngModel)]="saisie.source" />
                  <span id="cible-source-aide" class="aide">{{ t('ecran.cibles-d-indicateurs.aide-source') }}</span>
                </div>
              </div>
              <button type="submit" class="ts-bouton ts-bouton--principal">
                {{ t('ecran.cibles-d-indicateurs.declarer-la-cible') }}
              </button>
            </form>
          }
      </div>
    }
  `,
  styles: `
    :host {
      display: block;
    }

    .corps {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      margin-top: var(--ts-espace-4);
    }

    h2 {
      margin: var(--ts-espace-4) 0 var(--ts-espace-2);
      font-size: var(--ts-taille-l);
    }

    /* Cartes d'indicateur : une par rangée sur téléphone, deux à 768 px, trois ou quatre au-delà; jamais superposées. */
    .cartes {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(100%, 18rem), 1fr));
      gap: var(--ts-espace-3);
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .carte-indicateur {
      height: 100%;
      padding: var(--ts-espace-3) var(--ts-espace-4);
      background: var(--ts-surface);
      border: 1px solid var(--ts-bordure-forte);
      border-left-width: 4px;
      border-radius: var(--ts-rayon-m);
      box-sizing: border-box;
    }

    .carte-indicateur[data-statut='NON_ATTEINTE'] {
      border-left-color: var(--ts-critique);
    }

    .carte-indicateur[data-statut='ATTEINTE'] {
      border-left-color: var(--ts-succes);
    }

    .carte-indicateur h3 {
      margin: 0 0 var(--ts-espace-2);
      font-size: var(--ts-taille-m);
    }

    dl {
      display: grid;
      grid-template-columns: max-content minmax(0, 1fr);
      gap: var(--ts-espace-1) var(--ts-espace-3);
      margin: 0;
    }

    dt {
      font-weight: var(--ts-graisse-moyenne);
    }

    dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      margin: 0 0 var(--ts-espace-3);
    }

    .formulaire h2 {
      margin: 0;
    }

    .declarer {
      margin-top: var(--ts-espace-5);
      padding-top: var(--ts-espace-4);
      border-top: 1px solid var(--ts-bordure);
      align-items: flex-start;
    }

    .champs {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
      width: 100%;
    }

    .champ {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      flex: 1 1 12rem;
      min-width: 0;
    }

    .champ > label {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .ts-champ__controle,
    .ts-bouton {
      min-height: 44px;
    }

    .aide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      max-width: 70ch;
    }

    /* Le tableau défile dans son cadre, peinture confinée : la page ne défile jamais latéralement (voir rapports.ts). */
    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
      margin: 0 0 var(--ts-espace-2);
    }

    .tableau-defilant:focus-visible {
      outline: 3px solid var(--ts-accent);
      outline-offset: 2px;
    }

    table {
      width: 100%;
      border-collapse: collapse;
      font-size: var(--ts-taille-s);
    }

    th,
    td {
      padding: var(--ts-espace-2) var(--ts-espace-3);
      text-align: left;
      vertical-align: top;
      border-bottom: 1px solid var(--ts-bordure);
    }

    thead th {
      white-space: nowrap;
    }

    .statut {
      display: inline-flex;
      gap: var(--ts-espace-1);
      font-weight: var(--ts-graisse-moyenne);
    }

    .statut[data-statut='ATTEINTE'] {
      color: var(--ts-succes);
    }

    .statut[data-statut='NON_ATTEINTE'] {
      color: var(--ts-critique);
    }
  `,
})
export class CiblesDeSanteQuebec implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_CIBLES_D_INDICATEURS);
  protected readonly pagesDuSuivi = new PaginationLocale(() => this.lignesDuSuivi());
  private readonly service = inject(ServiceCiblesDIndicateurs);
  private readonly notifications = inject(Notifications);
  private readonly libelles = inject(LibellesDeLInterface);

  /** Vrai dans l'onglet « Cibles de Santé Québec »; faux à l'ancienne place, au pied des rapports. */
  readonly onglet = input(false);

  protected readonly niveaux = ['ETABLISSEMENT', 'PROGRAMME', 'SERVICE', 'PRIORITE'] as const;
  protected readonly cibles = signal<CiblesDIndicateurs | null>(null);
  protected readonly suivi = signal<SuiviALaDate | null>(null);
  protected readonly jourSuivi = signal('');
  protected readonly suiviIndisponible = signal(false);
  private readonly indicateurChoisi = signal('USAGERS_EN_ATTENTE');
  private readonly niveauChoisi = signal('ETABLISSEMENT');

  protected jour = '';
  protected saisie: SaisieDeCible = CiblesDeSanteQuebec.vierge('');

  protected readonly statistiques = computed(() =>
    this.cibles()?.indicateurs.find((indicateur) => indicateur.code === this.indicateurChoisi())?.statistiques ?? [],
  );
  protected readonly regroupements = computed<readonly Choix[]>(() =>
    this.cibles()?.regroupements[this.niveauChoisi()] ?? [],
  );
  protected readonly lignesDuSuivi = computed<LigneDuSuivi[]>(() => {
    const suivi = this.suivi();
    if (suivi === null) return [];
    const lignes: LigneDuSuivi[] = [];
    if (suivi.usagers) {
      lignes.push(this.ligne('ecran.cibles-d-indicateurs.indicateur.usagers-en-attente', 'usagers', suivi.usagers,
        this.t('ecran.cibles-d-indicateurs.mesure-des-usagers', { usagers: suivi.usagers['usagers_en_attente'],
          demandes: suivi.usagers['demandes_en_attente'], inscrites: suivi.usagers['inscrites_en_liste'] })));
    }
    for (const [ligne, cle] of [[suivi.enCours, 'ecran.cibles-d-indicateurs.attente-en-cours'],
      [suivi.ecoulee, 'ecran.cibles-d-indicateurs.attente-ecoulee']] as const) {
      if (ligne) {
        lignes.push(this.ligne(cle, 'jours', ligne, this.t('ecran.cibles-d-indicateurs.mesure-de-la-duree', {
          demandes: ligne['demandes'], mediane: ligne['mediane_jours'], moyenne: ligne['moyenne_jours'],
          percentile: ligne['percentile_90_jours'] })));
      }
    }
    return lignes;
  });

  /** Une saisie vierge : la première cible d'un établissement vise le plus souvent l'établissement entier. */
  private static vierge(du: string): SaisieDeCible {
    return { indicateur: 'USAGERS_EN_ATTENTE', statistique: 'NOMBRE', niveau: 'ETABLISSEMENT', regroupement: '',
      cible: '', du, au: '', source: '' };
  }

  async ngOnInit(): Promise<void> {
    if (!this.onglet()) return;
    try {
      const lues = await this.service.lire();
      this.cibles.set(lues);
      this.jour = lues.aujourdHui;
      this.saisie = CiblesDeSanteQuebec.vierge(lues.aujourdHui);
      await this.suivre();
    } catch {
      // Sans le droit de lire les rapports, ou sans le module, la carte ne paraît pas : rien à montrer.
    }
  }

  protected async suivre(): Promise<void> {
    if (!this.jour) return;
    try {
      this.suivi.set(await this.service.suivre(this.jour));
      this.jourSuivi.set(this.jour);
      this.suiviIndisponible.set(false);
    } catch {
      this.suivi.set(null);
      this.suiviIndisponible.set(true);
    }
  }

  protected choisirLIndicateur(indicateur: string): void {
    this.indicateurChoisi.set(indicateur);
    this.saisie.statistique = this.statistiques()[0] ?? '';
  }

  protected choisirLeNiveau(niveau: string): void {
    this.niveauChoisi.set(niveau);
    this.saisie.regroupement = '';
  }

  protected async declarer(): Promise<void> {
    if (!this.saisie.du) {
      this.notifications.erreur(this.t('ecran.cibles-d-indicateurs.precisez-le-debut'));
      return;
    }
    if (this.saisie.niveau !== 'ETABLISSEMENT' && !this.saisie.regroupement) {
      this.notifications.erreur(this.t('ecran.cibles-d-indicateurs.choisissez-le-regroupement'));
      return;
    }
    try {
      const lues = await this.service.declarer(this.saisie);
      this.cibles.set(lues);
      this.notifications.succes(this.t('ecran.cibles-d-indicateurs.cible-declaree'));
      this.saisie = CiblesDeSanteQuebec.vierge(lues.aujourdHui);
      this.indicateurChoisi.set(this.saisie.indicateur);
      this.niveauChoisi.set(this.saisie.niveau);
      await this.suivre();
    } catch {
      // Le refus du serveur — valeur négative, statistique hors indicateur — est présenté par l'intercepteur.
    }
  }

  /** Un code du serveur en clair : indicateur, statistique, niveau, unité, état ou statut. */
  protected code(famille: 'indicateur' | 'statistique' | 'niveau' | 'unite' | 'etat', valeur: string): string {
    const cle = `ecran.cibles-d-indicateurs.${famille}.${enCle(valeur)}`;
    return cle in LIBELLES_CIBLES_D_INDICATEURS ? this.t(cle as Cle) : valeur;
  }

  protected statutEnClair(statut: string): string {
    return STATUTS.has(statut) ? this.t(`ecran.cibles-d-indicateurs.statut.${enCle(statut)}` as Cle) : statut;
  }

  /** Le symbole redouble le texte du statut, pour qui ne distingue pas les couleurs; il est tu aux lecteurs d'écran. */
  protected symbole(statut: string): string {
    switch (statut) {
      case 'ATTEINTE':
        return '✓';
      case 'NON_ATTEINTE':
        return '✗';
      default:
        return '–';
    }
  }

  protected portee(version: VersionDeCible): string {
    if (version.niveau === 'ETABLISSEMENT' || !version.regroupement) return this.code('niveau', version.niveau);
    return version.regroupement.libelle || this.t('ecran.cibles-d-indicateurs.valeur-retiree');
  }

  protected valeur(version: VersionDeCible): string {
    if (version.valeur === null || version.valeur === undefined) return this.t('ecran.cibles-d-indicateurs.a-fixer');
    return `${version.valeur} ${this.code('unite', version.unite)}`;
  }

  protected validite(version: VersionDeCible): string {
    return version.au
      ? this.t('ecran.cibles-d-indicateurs.du-au', { du: version.du, au: version.au })
      : this.t('ecran.cibles-d-indicateurs.depuis-le', { du: version.du });
  }

  private ligne(cle: Cle, unite: 'usagers' | 'jours', ligne: LigneDIndicateur, mesure: string): LigneDuSuivi {
    const cible = ligne['cible'] ?? '';
    const statut = ligne['statut_cible'] ?? 'A_FIXER';
    return {
      indicateur: this.t(cle, { jours: JOURS_DE_L_ATTENTE_ECOULEE }),
      mesure,
      cible: cible === '' ? this.t('ecran.cibles-d-indicateurs.a-fixer')
        : this.t('ecran.cibles-d-indicateurs.cible-et-statistique', { cible,
          statistique: this.code('statistique', ligne['statistique_ciblee'] ?? '') }),
      ecart: this.ecartEnMots(ligne['ecart'] ?? '', unite, statut),
      statut,
    };
  }

  /**
   * L'écart signé du serveur (« +3 », « -10.0 ») dit en mots : « 3 usager(s) au-dessus de la cible », « 10 jour(s)
   * sous la cible », « Exactement à la cible »; sans écart, ce qui l'empêche — la cible à fixer, ou rien à mesurer.
   */
  private ecartEnMots(ecart: string, unite: 'usagers' | 'jours', statut: string): string {
    const valeur = Number.parseFloat(ecart);
    if (ecart.trim() === '' || Number.isNaN(valeur)) {
      return statut === 'SANS_MESURE'
        ? this.t('ecran.cibles-d-indicateurs.ecart.sans-mesure')
        : this.t('ecran.cibles-d-indicateurs.ecart.sans-cible');
    }
    if (valeur === 0) return this.t('ecran.cibles-d-indicateurs.ecart.nul');
    const nombre = new Intl.NumberFormat(regionDe(this.libelles.langueServie()), { maximumFractionDigits: 1 })
      .format(Math.abs(valeur));
    const parametres = { valeur: nombre, unite: this.t(`ecran.cibles-d-indicateurs.unite.${unite}`) };
    return valeur > 0
      ? this.t('ecran.cibles-d-indicateurs.ecart.au-dessus', parametres)
      : this.t('ecran.cibles-d-indicateurs.ecart.sous', parametres);
  }
}
