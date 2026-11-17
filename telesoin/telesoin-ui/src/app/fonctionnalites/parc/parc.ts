import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  OnInit,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';

import { RouterLink } from '@angular/router';

import { ChargeurProgressif } from '../../partage/chargeur-progressif';
import { Dialogue } from '../../partage/dialogue';
import { SelecteurUsager } from '../../partage/selecteur-usager';
import { TuileIndicateur } from '../../partage/tuile-indicateur';
import {
  EtatAppareil,
  FAMILLES,
  FamilleAppareil,
  LigneParc,
  ModeleDuCatalogue,
  ServiceParc,
} from './service-parc';

/** Actions logistiques proposées pour un état donné — miroir du cycle de vie côté domaine. */
type Action =
  'attribution' | 'activation' | 'recuperation' | 'desinfection' | 'remise-en-stock' | 'defaut';

/**
 * Parc d'appareils — sections 9, 11 et 12 de l'avis (lot E).
 *
 * <p>L'écran n'offre jamais qu'une action possible depuis l'état courant. Un appareil actif au
 * domicile ne propose pas « Remettre en réserve » : le domaine refuserait la transition, et
 * présenter un bouton qui échoue systématiquement enseigne à ignorer les messages d'erreur.
 *
 * <p>La liste n'est pas chargée intégralement : le serveur pagine, l'écran accumule à la demande.
 */
@Component({
  selector: 'ts-parc',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [TuileIndicateur, ChargeurProgressif, DatePipe, RouterLink, SelecteurUsager, Dialogue],
  template: `
    <section class="entete">
      <div>
        <h1>Parc d'appareils</h1>
        <p class="sous-titre">
          Quel appareil est chez qui, depuis quand, et ce qui doit être récupéré.
          <!--
            Le lien manquait, et la question revenait par courriel : le parc dit où sont les
            appareils, jamais par où leurs mesures arrivent. Un magasinier qui constate qu'un
            oxymètre n'émet rien cherche d'abord le protocole et l'adresse.
          -->
          <a routerLink="/integration">Comment connecter un appareil</a> — protocole, format et
          adresse d'envoi.
        </p>
      </div>

      @if (service.compteurs(); as compteurs) {
        <div class="indicateurs">
          <ts-tuile-indicateur intitule="Appareils au parc" [valeur]="compteurs.total" />
          <ts-tuile-indicateur
            intitule="Actifs au domicile"
            [valeur]="compteurs.actifs"
            precision="section 12"
          />
          <ts-tuile-indicateur intitule="En réserve" [valeur]="compteurs.enReserve" />
          <ts-tuile-indicateur
            intitule="Indisponibles"
            [valeur]="compteurs.enDefautOuPerdus"
            precision="défaut ou perte"
            [saillante]="compteurs.enDefautOuPerdus > 0"
          />
        </div>
      }
    </section>

    <section class="barre-outils" aria-label="Filtres du parc">
      <label class="ts-champ">
        <span class="ts-champ__intitule">État</span>
        <select
          class="ts-champ__controle"
          [value]="service.etat() ?? ''"
          (change)="filtrerParEtat($event)"
        >
          <option value="">Tous les états</option>
          @for (etat of etats; track etat.code) {
            <option [value]="etat.code">{{ etat.libelle }}</option>
          }
        </select>
      </label>

      <label class="ts-champ">
        <span class="ts-champ__intitule">Famille</span>
        <select
          class="ts-champ__controle"
          [value]="service.famille() ?? ''"
          (change)="filtrerParFamille($event)"
        >
          <option value="">Toutes les familles</option>
          @for (famille of familles; track famille.code) {
            <option [value]="famille.code">{{ famille.libelle }}</option>
          }
        </select>
      </label>

      <button
        type="button"
        class="ts-bouton ts-bouton--principal"
        [attr.aria-expanded]="formulaireOuvert()"
        aria-controls="formulaire-entree"
        (click)="basculerLeFormulaire()"
      >
        Entrer un appareil
      </button>
    </section>

    @if (formulaireOuvert()) {
      <section id="formulaire-entree" class="ts-carte formulaire" aria-label="Entrée d'un appareil">
        <h2>Entrée en parc</h2>
        <div class="formulaire__champs">
          <label class="ts-champ">
            <span class="ts-champ__intitule">Numéro de série</span>
            <input
              #numero
              type="text"
              class="ts-champ__controle"
              autocomplete="off"
              required
              aria-describedby="aide-numero"
            />
            <span id="aide-numero" class="ts-champ__aide">
              Identifiant porté par l'appareil, unique dans l'établissement.
            </span>
          </label>

          <!-- Le modèle d'abord, la famille ensuite : c'est le modèle qui décide de la famille,
               et laisser les deux se saisir séparément permettait d'entrer une balance déclarée
               « oxymètre ». L'inventaire s'en accommodait ; le décodeur, non. -->
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="entree-modele">Modèle</label>
            <select
              id="entree-modele"
              class="ts-champ__controle"
              aria-describedby="aide-modele"
              [value]="codeModele()"
              (change)="choisirLeModele($event)"
            >
              <option value="">Choisir un modèle…</option>
              <!-- Groupés par famille : c'est ce que le magasinier cherche d'abord — « il me faut
                   un oxymètre » —, et le modèle précis ensuite. Une liste plate de dix libellés
                   commençant tous par « Conforme au profil Bluetooth SIG » ne se parcourt pas. -->
              @for (groupe of modelesParFamille(); track groupe.famille) {
                <optgroup [label]="groupe.libelle">
                  @for (modele of groupe.modeles; track modele.code) {
                    <option [value]="modele.code">{{ modele.modele }}</option>
                  }
                </optgroup>
              }
              <option [value]="HORS_CATALOGUE">Autre modèle (hors catalogue)</option>
            </select>
            <span id="aide-modele" class="ts-champ__aide">
              @if (codeModele() === '') {
                Le protocole et le format du modèle choisi s'afficheront ici : ce sont eux que la
                plateforme saura décoder.
              } @else if (modeleChoisi(); as choisi) {
                <!-- Le protocole et le format sont dits ici parce que c'est le moment où ils
                     comptent : ce sont eux que la plateforme saura décoder, et le magasinier
                     n'aura pas à le vérifier chez l'usager. -->
                {{ choisi.libelleProtocole }} · {{ choisi.libelleFormat }}
                @if (choisi.exigeUnePasserelle) {
                  · exige une passerelle au domicile
                }
              } @else {
                Un modèle hors catalogue s'inventorie, mais la plateforme ne saura pas décoder ses
                trames : ses mesures devront être saisies à la main.
              }
            </span>
          </div>

          <div class="ts-champ">
            <label class="ts-champ__intitule" for="entree-famille">Famille</label>
            <select
              #famille
              id="entree-famille"
              class="ts-champ__controle"
              aria-describedby="aide-famille"
              [disabled]="modeleChoisi() !== null"
            >
              @for (option of familles; track option.code) {
                <option [value]="option.code" [selected]="option.code === familleAttendue()">
                  {{ option.libelle }}
                </option>
              }
            </select>
            <span id="aide-famille" class="ts-champ__aide">
              {{
                modeleChoisi()
                  ? 'Imposée par le modèle choisi.'
                  : 'À indiquer, faute de modèle au catalogue.'
              }}
            </span>
          </div>

          @if (codeModele() === HORS_CATALOGUE) {
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="entree-modele-libre">
                Désignation du modèle
              </label>
              <input
                #modele
                id="entree-modele-libre"
                type="text"
                class="ts-champ__controle"
                autocomplete="off"
              />
            </div>
          }
        </div>

        <div class="formulaire__actions">
          <button type="button" class="ts-bouton" (click)="basculerLeFormulaire()">Annuler</button>
          <button
            type="button"
            class="ts-bouton ts-bouton--principal"
            [disabled]="codeModele() === ''"
            (click)="entrer(numero, famille)"
          >
            Enregistrer
          </button>
        </div>
      </section>
    }

    <section aria-label="Inventaire du parc">
      @if (service.enChargement() && service.elements().length === 0) {
        @for (rang of squelettes; track rang) {
          <div class="ts-squelette squelette-ligne"></div>
        }
      } @else if (service.elements().length === 0) {
        <div class="ts-carte ts-etat-vide">
          <strong>Aucun appareil</strong>
          <span>Aucun appareil ne correspond aux critères appliqués.</span>
        </div>
      } @else {
        <div class="ts-carte">
          <div class="tableau-defilant">
            <table>
              <caption class="ts-lecteur-ecran">
                Appareils du parc,
                {{
                  service.nombreCharges()
                }}
                lignes chargées sur
                {{
                  service.total()
                }}
              </caption>
              <thead>
                <tr>
                  <th scope="col">Numéro de série</th>
                  <th scope="col">Famille</th>
                  <th scope="col">État</th>
                  <th scope="col">Usager</th>
                  <th scope="col">Attribué le</th>
                  <th scope="col" class="numerique">Cycles</th>
                  <th scope="col">
                    <span class="ts-lecteur-ecran">Actions</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                @for (ligne of service.elements(); track ligne.numeroDeSerie) {
                  <tr>
                    <td class="ts-chiffres">{{ ligne.numeroDeSerie }}</td>
                    <td>
                      {{ ligne.libelleFamille }}
                      @if (ligne.modele) {
                        <span class="modele">{{ ligne.modele }}</span>
                      }
                    </td>
                    <td>
                      <span class="ts-badge" [class]="classeEtat(ligne.etat)">
                        {{ ligne.libelleEtat }}
                      </span>
                    </td>
                    <td class="ts-chiffres identifiant">
                      {{ ligne.usager ? abreger(ligne.usager) : '—' }}
                    </td>
                    <td>
                      {{ ligne.attribueA ? (ligne.attribueA | date: 'mediumDate') : '—' }}
                    </td>
                    <td class="ts-chiffres numerique">
                      {{ ligne.reattributions }}
                    </td>
                    <td class="actions">
                      @for (action of actionsPour(ligne.etat); track action) {
                        <button
                          type="button"
                          class="ts-bouton ts-bouton--compact"
                          (click)="executer(action, ligne)"
                        >
                          {{ libelleAction(action) }}
                          <span class="ts-lecteur-ecran">
                            — appareil {{ ligne.numeroDeSerie }}
                          </span>
                        </button>
                      } @empty {
                        <span class="aucune-action">—</span>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>

            <!--
      L'attribution quitte le tableau.

      Elle s'ouvrait dans une ligne insérée sous l'appareil, ce qui poussait la suite du tableau
      vers le bas — au point qu'il avait fallu rappeler le numéro de série dans le formulaire,
      la ligne d'origine ayant défilé hors de vue. Le rappel demeure, mais il n'est plus un
      pansement : dans une boîte centrée, il dit simplement de quel appareil on parle.
    -->
            <ts-dialogue
              titre="Attribuer l'appareil"
              [ouvert]="attributionOuverte() !== null"
              (ferme)="fermerLAttribution()"
            >
              @if (appareilAAttribuer(); as ligne) {
                <form class="attribution__forme" (submit)="attribuer($event, ligne)">
                  <ts-selecteur-usager [(usager)]="usagerChoisi" intitule="Confier l'appareil à" />
                  <p class="attribution__rappel">
                    Appareil
                    <strong class="ts-chiffres">{{ ligne.numeroDeSerie }}</strong>
                    — {{ ligne.modele }}
                  </p>
                  <button
                    type="submit"
                    class="ts-bouton ts-bouton--principal"
                    [disabled]="usagerChoisi().length === 0"
                  >
                    Attribuer
                  </button>
                </form>
              }
            </ts-dialogue>
          </div>

          <ts-chargeur-progressif
            [charges]="service.nombreCharges()"
            [total]="service.total()"
            libelle="appareils"
            [resteACharger]="service.resteACharger()"
            [enChargement]="service.enChargement()"
            (chargerLaSuite)="service.chargerLaSuite()"
          />
        </div>
      }
    </section>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    /* Chaque section doit pouvoir descendre sous la largeur de son contenu. Un enfant de conteneur
       flexible a « min-width: auto » par défaut : la section s'élargissait donc jusqu'à la table,
       et le cadre défilant intérieur ne servait à rien puisqu'il n'avait rien à contenir. */
    :host > * {
      min-width: 0;
    }

    .entete {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: var(--ts-espace-5);
    }

    .sous-titre {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
    }

    .indicateurs {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    .barre-outils {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
    }

    .barre-outils .ts-bouton {
      margin-left: auto;
    }

    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
      padding: var(--ts-espace-5);
    }

    .formulaire h2 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .formulaire__champs {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(14rem, 100%), 1fr));
      gap: var(--ts-espace-4);
    }

    .formulaire__actions {
      display: flex;
      justify-content: flex-end;
      gap: var(--ts-espace-3);
    }

    .ts-carte {
      padding: var(--ts-espace-4) var(--ts-espace-5);
      min-width: 0;
    }

    /* Le tableau défile dans son propre cadre : la page ne défile jamais latéralement.

       « contain: paint » est indispensable, et non décoratif : avec « overflow-x: auto » seul, le
       débordement du tableau remontait jusqu'à la racine du document, qui se mettait à défiler
       horizontalement — 458 px de dérive sur un téléphone, alors que le cadre, lui, était bien
       dimensionné. Déclarer que la peinture est confinée à la boîte supprime cette propagation
       sans rien retirer au défilement intérieur. */
    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
    }

    table {
      width: 100%;
      border-collapse: collapse;
      font-size: var(--ts-taille-s);
    }

    th {
      padding: var(--ts-espace-2) var(--ts-espace-3);
      text-align: left;
      font-size: var(--ts-taille-xs);
      font-weight: var(--ts-graisse-moyenne);
      color: var(--ts-texte-discret);
      text-transform: uppercase;
      letter-spacing: 0.04em;
      border-bottom: 1px solid var(--ts-bordure);
      white-space: nowrap;
    }

    td {
      padding: var(--ts-espace-3);
      border-bottom: 1px solid var(--ts-bordure);
      vertical-align: middle;
    }

    tbody tr:last-child td {
      border-bottom: none;
    }

    .modele {
      display: block;
      font-size: var(--ts-taille-xs);
      color: var(--ts-texte-discret);
    }

    .numerique {
      text-align: right;
    }

    .identifiant {
      font-size: var(--ts-taille-xs);
      color: var(--ts-texte-attenue);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .attribution__forme {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-3) 0;
    }

    .attribution__rappel {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .aucune-action {
      color: var(--ts-texte-discret);
    }

    .squelette-ligne {
      height: 3rem;
      margin-bottom: var(--ts-espace-2);
    }

    @media (max-width: 48rem) {
      .barre-outils .ts-bouton {
        margin-left: 0;
        width: 100%;
      }
    }
  `,
})
export class Parc implements OnInit {
  protected readonly service = inject(ServiceParc);

  protected readonly squelettes = [1, 2, 3, 4, 5, 6] as const;
  protected readonly familles = FAMILLES;

  protected readonly etats: readonly { code: EtatAppareil; libelle: string }[] = [
    { code: 'EN_STOCK', libelle: 'En réserve' },
    { code: 'ATTRIBUE', libelle: 'Attribué' },
    { code: 'ACTIF', libelle: 'Actif au domicile' },
    { code: 'EN_RECUPERATION', libelle: 'Récupération demandée' },
    { code: 'EN_DESINFECTION', libelle: 'En désinfection' },
    { code: 'EN_DEFAUT', libelle: 'Défaut signalé' },
    { code: 'PERDU', libelle: 'Perdu' },
    { code: 'RETIRE', libelle: 'Retiré' },
  ];

  private readonly attributionEnCours = signal<string | null>(null);
  protected readonly attributionOuverte = this.attributionEnCours.asReadonly();

  /**
   * L'appareil visé par le dialogue, relu dans la liste plutôt que recopié à l'ouverture.
   *
   * <p>Le parc se rafraîchit ; un instantané pris à l'ouverture montrerait un état qui n'est plus
   * celui de l'inventaire. Si l'appareil quitte la liste — un collègue l'a attribué entre-temps —
   * le dialogue se vide au lieu de proposer une attribution devenue impossible.
   */
  protected readonly appareilAAttribuer = computed(
    () =>
      this.service.elements().find((ligne) => ligne.numeroDeSerie === this.attributionEnCours()) ??
      null,
  );

  protected fermerLAttribution(): void {
    this.attributionEnCours.set(null);
  }
  private readonly usagerRetenu = signal('');
  protected readonly usagerChoisi = this.usagerRetenu;

  private readonly formulaire = signal(false);
  protected readonly formulaireOuvert = computed(() => this.formulaire());

  ngOnInit(): void {
    void this.service.rafraichir();
    // Le catalogue alimente le choix du modèle : chargé à l'ouverture de l'écran, il est prêt
    // avant que le formulaire ne s'ouvre.
    void this.service.chargerLesModeles();
  }

  protected basculerLeFormulaire(): void {
    this.formulaire.update((ouvert) => !ouvert);
  }

  protected filtrerParEtat(evenement: Event): void {
    const valeur = (evenement.target as HTMLSelectElement).value;
    this.service.filtrerParEtat(valeur === '' ? null : (valeur as EtatAppareil));
  }

  protected filtrerParFamille(evenement: Event): void {
    const valeur = (evenement.target as HTMLSelectElement).value;
    this.service.filtrerParFamille(valeur === '' ? null : (valeur as FamilleAppareil));
  }

  /**
   * Modèle choisi au catalogue, ou {@code null} pour un appareil hors catalogue.
   *
   * <p>Le code vide désigne délibérément « hors catalogue » : un parc contient aussi des objets
   * que la plateforme ne décode pas — une tablette, un socle de recharge —, et les interdire aurait
   * remplacé une imprécision par un manque.
   */
  /**
   * Sentinelle du choix « hors catalogue ».
   *
   * <p>Distincte de la valeur vide, qui désigne l'absence de choix : sans cette distinction, le
   * formulaire s'ouvrait déjà en saisie libre, et le magasinier n'avait aucune raison de
   * déplier une liste qu'il ne voyait pas.
   */
  protected readonly HORS_CATALOGUE = 'hors-catalogue';

  private readonly codeModeleChoisi = signal<string>('');

  protected readonly codeModele = this.codeModeleChoisi.asReadonly();

  /** Modèles du catalogue, groupés par famille, dans l'ordre où les familles sont déclarées. */
  protected readonly modelesParFamille = computed(() => {
    const modeles = this.service.modeles();
    return FAMILLES.map((famille) => ({
      famille: famille.code,
      libelle: famille.libelle,
      modeles: modeles.filter((modele) => modele.famille === famille.code),
    })).filter((groupe) => groupe.modeles.length > 0);
  });

  protected readonly modeleChoisi = computed<ModeleDuCatalogue | null>(
    () => this.service.modeles().find((modele) => modele.code === this.codeModeleChoisi()) ?? null,
  );

  /** Famille imposée par le modèle : c'est elle qui part au serveur, non celle du menu. */
  protected readonly familleAttendue = computed(() => this.modeleChoisi()?.famille ?? null);

  private readonly modeleLibre = viewChild<ElementRef<HTMLInputElement>>('modele');

  protected choisirLeModele(evenement: Event): void {
    this.codeModeleChoisi.set((evenement.target as HTMLSelectElement).value);
  }

  protected async entrer(numero: HTMLInputElement, famille: HTMLSelectElement): Promise<void> {
    if (numero.value.trim().length === 0) {
      numero.focus();
      return;
    }

    const choisi = this.modeleChoisi();
    if (this.codeModeleChoisi() === '') {
      return;
    }
    // Le code du catalogue, non son libellé commercial : c'est lui que l'appairage réclamera, et
    // c'est par lui que le décodeur retrouvera le protocole de l'appareil.
    const modele = choisi ? choisi.code : (this.modeleLibre()?.nativeElement.value.trim() ?? '');
    const familleRetenue = choisi ? choisi.famille : (famille.value as FamilleAppareil);

    const enregistre = await this.service.entrerEnParc(numero.value.trim(), familleRetenue, modele);
    if (enregistre) {
      numero.value = '';
      this.codeModeleChoisi.set('');
      const libre = this.modeleLibre()?.nativeElement;
      if (libre) {
        libre.value = '';
      }
      this.formulaire.set(false);
    }
  }

  /**
   * Actions atteignables depuis l'état courant. Attribuer se fait depuis le dossier de l'usager :
   * il faut savoir à qui, ce que l'inventaire ne sait pas.
   */
  protected actionsPour(etat: EtatAppareil): readonly Action[] {
    switch (etat) {
      case 'ATTRIBUE':
        return ['activation', 'defaut'];
      case 'ACTIF':
        return ['recuperation', 'defaut'];
      case 'EN_RECUPERATION':
        return ['desinfection'];
      case 'EN_DESINFECTION':
        return ['remise-en-stock'];
      case 'EN_STOCK':
        // L'attribution ouvre le cycle logistique, et c'est elle qui manquait : le parc savait
        // activer, récupérer, désinfecter et remettre en réserve un appareil, mais pas le confier
        // à quelqu'un. Les appareils entraient donc au parc pour n'en jamais sortir.
        return ['attribution', 'defaut'];
      default:
        return [];
    }
  }

  protected libelleAction(action: Action): string {
    switch (action) {
      case 'attribution':
        return 'Attribuer…';
      case 'activation':
        return 'Activer';
      case 'recuperation':
        return 'Récupérer';
      case 'desinfection':
        return 'Désinfecter';
      case 'remise-en-stock':
        return 'Remettre en réserve';
      case 'defaut':
        return 'Signaler un défaut';
    }
  }

  protected async executer(action: Action, ligne: LigneParc): Promise<void> {
    switch (action) {
      case 'attribution':
        // Seule action qui demande une donnée de plus : elle ouvre un panneau plutôt que d'agir.
        this.attributionEnCours.update((courant) =>
          courant === ligne.numeroDeSerie ? null : ligne.numeroDeSerie,
        );
        this.usagerRetenu.set('');
        return;
      case 'activation':
        await this.service.activer(ligne.numeroDeSerie);
        return;
      case 'recuperation':
        await this.service.recuperer(ligne.numeroDeSerie, 'Récupération demandée depuis le parc');
        return;
      case 'desinfection':
        await this.service.desinfecter(ligne.numeroDeSerie);
        return;
      case 'remise-en-stock':
        await this.service.remettreEnStock(ligne.numeroDeSerie);
        return;
      case 'defaut':
        await this.service.signalerUnDefaut(ligne.numeroDeSerie, 'Défaut signalé depuis le parc');
        return;
    }
  }

  protected async attribuer(evenement: Event, ligne: LigneParc): Promise<void> {
    evenement.preventDefault();
    if (await this.service.attribuer(ligne.numeroDeSerie, this.usagerRetenu())) {
      this.attributionEnCours.set(null);
      this.usagerRetenu.set('');
    }
  }

  protected classeEtat(etat: EtatAppareil): string {
    switch (etat) {
      case 'ACTIF':
        return 'ts-badge--succes';
      case 'EN_DEFAUT':
      case 'PERDU':
        return 'ts-badge--urgente';
      case 'EN_RECUPERATION':
      case 'EN_DESINFECTION':
        return 'ts-badge--vigilance';
      default:
        return 'ts-badge--neutre';
    }
  }

  protected abreger(identifiant: string): string {
    return identifiant.slice(0, 8);
  }
}
