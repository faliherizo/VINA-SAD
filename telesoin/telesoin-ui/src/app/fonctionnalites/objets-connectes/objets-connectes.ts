import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, ElementRef, OnInit, computed, inject, signal, viewChild } from '@angular/core';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { ChargeurProgressif } from '../../partage/chargeur-progressif';
import { SelecteurUsager } from '../../partage/selecteur-usager';
import { TuileIndicateur } from '../../partage/tuile-indicateur';
import { ServiceObjetsConnectes, VueAppairage, VueModele } from './service-objets-connectes';

/**
 * Objets connectés — section 9 de l'avis.
 *
 * <p>Trois choses coexistent sur cet écran, et chacune répond à une question que l'avis pose :
 *
 * <ul>
 *   <li>le <strong>catalogue</strong>, avec la fiche complète de chaque modèle — fabricant, statut
 *       d'homologation, précision, désinfection, cybersécurité. Elle vient du serveur, non d'une
 *       liste recopiée ici : c'est la fiche déclarée à côté du décodeur qui fait foi ;</li>
 *   <li>les <strong>appairages</strong>, qui décident au dossier de quel usager va une mesure ;</li>
 *   <li>le <strong>simulateur</strong>, qui produit la trame qu'émettrait l'appareil. Devant un
 *       domicile silencieux, c'est ce qui permet de dire si le défaut vient de l'appareil, du
 *       réseau ou de la plateforme — sans déplacer personne.</li>
 * </ul>
 */
@Component({
  selector: 'ts-objets-connectes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [SelecteurUsager, TuileIndicateur, ChargeurProgressif, DatePipe],
  template: `
    <section class="entete">
      <div>
        <h1>Objets connectés</h1>
        <p class="sous-titre">
          Quel appareil parle quel protocole, à qui il est connecté, et ce qu'il a transmis.
        </p>
      </div>

      <div class="indicateurs">
        <ts-tuile-indicateur intitule="Modèles pris en charge" [valeur]="service.catalogue().length" />
        <ts-tuile-indicateur
          intitule="Appareils connectés"
          [valeur]="service.appareilsActifs()"
          precision="appairages actifs"
        />
      </div>
    </section>

    <section class="ts-carte bloc" aria-label="Catalogue des modèles">
      <div class="bloc__entete">
        <h2>Modèles pris en charge</h2>
        <button
          type="button"
          class="ts-bouton ts-bouton--compact"
          [attr.aria-pressed]="service.sansTelephone()"
          (click)="service.basculerSansTelephone()"
        >
          Sans téléphone ni Internet
        </button>
      </div>

      <p class="precision">
        Le statut d'homologation est déclaratif et doit être confirmé auprès du fabricant avant tout
        déploiement clinique. Un champ affirmant « homologué » sans référence vérifiable
        dispenserait de poser la question.
      </p>

      <ul class="modeles">
        @for (modele of service.catalogue(); track modele.code) {
          <li class="modele">
            <button
              type="button"
              class="modele__resume"
              [attr.aria-expanded]="modeleOuvert() === modele.code"
              [attr.aria-controls]="'fiche-' + modele.code"
              (click)="basculerLaFiche(modele.code)"
            >
              <span>
                <strong>{{ modele.libelleFamille }}</strong>
                <span class="meta">{{ modele.fabricant }} · {{ modele.modele }}</span>
              </span>
              <span class="etiquettes">
                <span class="ts-badge ts-badge--information">{{ modele.libelleProtocole }}</span>
                @if (!modele.exigeUnePasserelle) {
                  <span class="ts-badge ts-badge--succes">Sans passerelle</span>
                }
              </span>
            </button>

            @if (modeleOuvert() === modele.code) {
              <dl [id]="'fiche-' + modele.code" class="fiche">
                <div><dt>Statut commercial</dt><dd>{{ modele.statutCommercial }}</dd></div>
                <div><dt>Homologation Santé Canada</dt><dd>{{ modele.homologationSanteCanada }}</dd></div>
                <div><dt>Paramètres recueillis</dt><dd>{{ modele.parametresRecueillis.join(', ') }}</dd></div>
                <div><dt>Précision et fiabilité</dt><dd>{{ modele.precision }}</dd></div>
                <div><dt>Fréquence de collecte</dt><dd>toutes les {{ modele.frequenceHeures }} h</dd></div>
                <div><dt>Mode de transmission</dt><dd>{{ modele.libelleProtocole }}</dd></div>
                <div><dt>Format de message</dt><dd>{{ modele.libelleFormat }}</dd></div>
                <div><dt>Connectivité requise</dt><dd>{{ modele.connectivite }}</dd></div>
                <div>
                  <dt>Fonctionnement hors connexion</dt>
                  <dd>
                    {{
                      modele.fonctionneHorsConnexion
                        ? modele.mesuresMemorisees + ' mesures mémorisées puis retransmises'
                        : 'Non : la trame est perdue si le réseau manque'
                    }}
                  </dd>
                </div>
                <div><dt>Autonomie énergétique</dt><dd>{{ modele.autonomieJours }} jours</dd></div>
                <div><dt>Exigences d'appariement</dt><dd>{{ modele.appariement }}</dd></div>
                <div><dt>Accessoires et consommables</dt><dd>{{ modele.consommables }}</dd></div>
                <div><dt>Installation</dt><dd>{{ modele.installation }}</dd></div>
                <div><dt>Entretien</dt><dd>{{ modele.entretien }}</dd></div>
                <div><dt>Désinfection et remise en circulation</dt><dd>{{ modele.desinfection }}</dd></div>
                <div><dt>Durée de vie utile</dt><dd>{{ modele.dureeDeVieJours }} jours</dd></div>
                <div><dt>Mises à jour du micrologiciel</dt><dd>{{ modele.miseAJourMicrologiciel }}</dd></div>
                <div><dt>Cybersécurité</dt><dd>{{ modele.cybersecurite }}</dd></div>
                <div class="pleine-largeur">
                  <dt>Usager sans téléphone intelligent ni Internet</dt>
                  <dd>{{ modele.optionSansTelephone }}</dd>
                </div>
                <div class="pleine-largeur">
                  <dt>Contrat de données</dt>
                  <dd><code>{{ modele.contratDeDonnees }}</code></dd>
                </div>
              </dl>

              <!-- La marche à suivre est déduite du modèle, non recopiée : un appareil qui cesse
                   d'exiger une passerelle perd l'étape correspondante le jour même. C'est ici
                   qu'on la cherche — au moment de brancher l'appareil chez quelqu'un. -->
              <section class="mise-en-service" [attr.aria-label]="'Mise en service — ' + modele.modele">
                <h3>Mise en service, pas à pas</h3>
                <ol class="etapes">
                  @for (etape of modele.miseEnService; track etape.rang) {
                    <li class="etape">
                      <span class="etape__rang" aria-hidden="true">{{ etape.rang }}</span>
                      <span class="etape__texte">
                        <strong>{{ etape.intitule }}</strong>
                        <span class="etape__detail">{{ etape.detail }}</span>
                      </span>
                    </li>
                  }
                </ol>
              </section>
            }
          </li>
        } @empty {
          <li class="vide">Aucun modèle ne correspond au filtre appliqué.</li>
        }
      </ul>
    </section>

    <section class="ts-carte bloc" aria-label="Connexion d'un appareil">
      <div class="bloc__entete">
        <h2>Connecter un appareil</h2>
      </div>

      <div class="saisie">
        <label class="ts-champ">
          <span class="ts-champ__intitule">Numéro de série</span>
          <input #numero type="text" class="ts-champ__controle" autocomplete="off" />
        </label>

        <label class="ts-champ">
          <span class="ts-champ__intitule">Modèle</span>
          <select #modeleChoisi class="ts-champ__controle">
            @for (modele of service.catalogue(); track modele.code) {
              <option [value]="modele.code">{{ modele.libelleFamille }} — {{ modele.modele }}</option>
            }
          </select>
        </label>

        @if (peutChercherUnUsager()) {
          <!-- Une recherche, non un identifiant à recopier : personne ne tape trente-six
               caractères sans se tromper, et l'appairage échouait alors sur une adresse illisible
               plutôt que sur une règle. Le choix se fait parmi les usagers en suivi — ce sont les
               seuls que le serveur accepte d'apparier. -->
          <ts-selecteur-usager [(usager)]="usagerChoisi" />
        } @else {
          <label class="ts-champ">
            <span class="ts-champ__intitule">Identifiant de l'usager</span>
            <input
              #usager
              type="text"
              class="ts-champ__controle"
              autocomplete="off"
              aria-describedby="aide-usager-parc"
            />
            <!-- Le magasinier apparie, mais ne parcourt pas la cohorte : savoir qui est suivi est
                 une information clinique, et l'ouvrir pour rendre un formulaire commode
                 élargirait un accès pour une raison d'écran. L'identifiant vient de la demande de
                 livraison. -->
            <span id="aide-usager-parc" class="ts-champ__aide">
              Repris de la demande de livraison. Votre habilitation ne donne pas accès à la liste
              des usagers suivis.
            </span>
          </label>
        }

        <button
          type="button"
          class="ts-bouton ts-bouton--principal"
          [disabled]="peutChercherUnUsager() && usagerChoisi().length === 0"
          (click)="appairer(numero, modeleChoisi)"
        >
          Connecter
        </button>
      </div>

      <div class="saisie">
        <label class="ts-champ">
          <span class="ts-champ__intitule">Valeur à simuler</span>
          <input #valeur type="number" step="0.1" value="94" class="ts-champ__controle" />
        </label>

        <button
          type="button"
          class="ts-bouton"
          (click)="simuler(numero, modeleChoisi, valeur)"
        >
          Simuler une trame
        </button>

        @if (service.simulation(); as trame) {
          <button type="button" class="ts-bouton" (click)="service.deposerLaSimulation()">
            Déposer cette trame
          </button>
        }
      </div>

      @if (service.simulation(); as trame) {
        <div class="trame-simulee">
          <p class="precision">
            Trame que produirait l'appareil. Elle traverse ensuite le décodeur de production, sans
            chemin réservé.
          </p>
          @if (trame.chargeHexadecimale) {
            <code class="ts-chiffres">{{ trame.chargeHexadecimale }}</code>
          } @else {
            <code class="ts-chiffres">{{ champsLisibles(trame.champs) }}</code>
          }
        </div>
      }
    </section>

    <section class="ts-carte bloc" aria-label="Appareils connectés">
      <div class="bloc__entete">
        <h2>Appareils connectés</h2>
        <span class="ts-etiquette">{{ service.total() }}</span>
      </div>

      @if (service.enChargement() && service.elements().length === 0) {
        <div class="ts-squelette squelette-ligne"></div>
      } @else if (service.elements().length === 0) {
        <p class="vide">Aucun appareil n'est connecté au dossier d'un usager.</p>
      } @else {
        <div class="tableau-defilant">
          <table>
            <caption class="ts-lecteur-ecran">
              Appairages, {{ service.nombreCharges() }} lignes chargées sur {{ service.total() }}
            </caption>
            <thead>
              <tr>
                <th scope="col">Appareil</th>
                <th scope="col">Modèle</th>
                <th scope="col">Protocole</th>
                <th scope="col">Usager</th>
                <th scope="col">Depuis le</th>
                <th scope="col">État</th>
                <th scope="col"><span class="ts-lecteur-ecran">Actions</span></th>
              </tr>
            </thead>
            <tbody>
              @for (appairage of service.elements(); track appairage.numeroDeSerie + appairage.appaireA) {
                <tr>
                  <td class="ts-chiffres">{{ appairage.numeroDeSerie }}</td>
                  <td>{{ appairage.modele ?? appairage.codeModele }}</td>
                  <td>{{ appairage.protocole ?? '—' }}</td>
                  <td class="ts-chiffres identifiant">{{ abreger(appairage.usager) }}</td>
                  <td>{{ appairage.appaireA | date: 'mediumDate' }}</td>
                  <td>
                    @if (appairage.actif) {
                      <span class="ts-badge ts-badge--succes">Connecté</span>
                    } @else {
                      <span class="ts-badge ts-badge--neutre">Clos</span>
                      @if (appairage.motifDeFin) {
                        <span class="meta">{{ appairage.motifDeFin }}</span>
                      }
                    }
                  </td>
                  <td class="actions">
                    <button
                      type="button"
                      class="ts-bouton ts-bouton--compact"
                      (click)="service.inspecter(appairage.numeroDeSerie)"
                    >
                      Trames<span class="ts-lecteur-ecran"> de {{ appairage.numeroDeSerie }}</span>
                    </button>
                    @if (appairage.actif) {
                      <button
                        type="button"
                        class="ts-bouton ts-bouton--compact"
                        (click)="clore(appairage)"
                      >
                        Clore<span class="ts-lecteur-ecran"> l'appairage de {{ appairage.numeroDeSerie }}</span>
                      </button>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>

        <ts-chargeur-progressif
          [charges]="service.nombreCharges()"
          [total]="service.total()"
          libelle="appairages"
          [resteACharger]="service.resteACharger()"
          [enChargement]="service.enChargement()"
          (chargerLaSuite)="service.chargerLaSuite()"
        />
      }
    </section>

    @if (service.inspecte(); as appareil) {
      <section class="ts-carte bloc" aria-label="Trames reçues">
        <div class="bloc__entete">
          <h2>Trames de {{ appareil }}</h2>
          <button type="button" class="ts-bouton ts-bouton--compact" (click)="service.inspecter(null)">
            Fermer
          </button>
        </div>

        <p class="precision">
          Toute trame est conservée telle quelle, décodée ou refusée. C'est ce qui permet de rejouer
          un décodage après correction d'un défaut — sans la trame d'origine, une erreur serait
          définitive.
        </p>

        @if (service.trames().length === 0) {
          <p class="vide">Aucune trame reçue de cet appareil.</p>
        } @else {
          <ul class="trames">
            @for (trame of service.trames(); track trame.recueA + trame.charge) {
              <li class="trame" [class.trame--refusee]="!trame.resultat.startsWith('DECODEE')">
                <div class="trame__entete">
                  <strong>{{ trame.recueA | date: 'medium' }}</strong>
                  <span class="ts-badge" [class]="classeResultat(trame.resultat)">
                    {{ trame.resultat.startsWith('DECODEE') ? 'Décodée' : 'Refusée' }}
                  </span>
                </div>
                <code class="ts-chiffres">{{ trame.charge }}</code>
                @if (!trame.resultat.startsWith('DECODEE')) {
                  <p class="trame__motif">{{ trame.resultat }}</p>
                }
              </li>
            }
          </ul>
        }
      </section>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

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

    .bloc {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-4) var(--ts-espace-5);
      min-width: 0;
    }

    .bloc__entete {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-3);
    }

    .bloc__entete h2 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .precision,
    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      max-width: 72ch;
    }

    .modeles,
    .trames {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .modele {
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
    }

    .modele__resume {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-3);
      width: 100%;
      padding: var(--ts-espace-3);
      text-align: left;
      font: inherit;
      color: inherit;
      background: none;
      border: none;
      cursor: pointer;
    }

    .etiquettes {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      min-width: 0;
    }

    /* Le libellé d'un protocole est long — « Bluetooth Low Energy — profils de santé GATT ».
       Un badge qui ne s'enroule pas déborde la fenêtre d'un téléphone : le nom du protocole est
       la seule information de cet écran qu'on ne peut pas abréger sans la rendre ambiguë. */
    .etiquettes .ts-badge {
      white-space: normal;
      text-align: left;
      max-width: 100%;
    }

    .modele__resume > span:first-child {
      min-width: 0;
    }

    .meta {
      display: block;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-xs);
    }

    .fiche {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(18rem, 100%), 1fr));
      gap: var(--ts-espace-3);
      margin: 0;
      padding: var(--ts-espace-3);
      border-top: 1px solid var(--ts-bordure);
    }

    .fiche .pleine-largeur {
      grid-column: 1 / -1;
    }

    .fiche dt {
      font-size: var(--ts-taille-xs);
      text-transform: uppercase;
      letter-spacing: 0.04em;
      color: var(--ts-texte-attenue);
    }

    .fiche dd {
      margin: 2px 0 0;
      font-size: var(--ts-taille-s);
    }

    .saisie {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(11rem, 100%), 1fr));
      /* Alignés par le haut : le sélecteur d'usager est plus haut que les autres champs — il porte
         sa liste de résultats — et un alignement par le bas décalait alors les deux champs voisins
         vers le bas de la rangée, sans rapport les uns avec les autres. */
      align-items: start;
      gap: var(--ts-espace-3);
    }

    /* Le bouton, lui, reste au pied de la rangée : c'est le geste qui clôt la saisie. */
    .saisie > .ts-bouton {
      align-self: end;
    }

    .mise-en-service {
      margin-top: var(--ts-espace-4);
      padding-top: var(--ts-espace-4);
      border-top: 1px solid var(--ts-bordure);
    }

    .mise-en-service h3 {
      margin-bottom: var(--ts-espace-3);
      font-size: var(--ts-taille-m);
      color: var(--ts-accent);
    }

    .etapes {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      margin: 0;
      padding: 0;
      list-style: none;
      counter-reset: etape;
    }

    .etape {
      display: grid;
      grid-template-columns: auto 1fr;
      gap: var(--ts-espace-3);
      align-items: start;
    }

    .etape__rang {
      display: grid;
      place-items: center;
      width: 1.75rem;
      height: 1.75rem;
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-forte);
      color: var(--ts-texte-inverse);
      background: var(--ts-accent);
      border-radius: var(--ts-rayon-rond);
    }

    .etape__texte {
      display: flex;
      flex-direction: column;
      gap: 2px;
      min-width: 0;
    }

    .etape__detail {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .trame-simulee code,
    .trame code {
      display: block;
      overflow-wrap: anywhere;
      padding: var(--ts-espace-2);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-s);
      font-size: var(--ts-taille-xs);
    }

    .trame {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
    }

    .trame--refusee {
      border-left: 3px solid var(--ts-vigilance);
    }

    .trame__entete {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-2);
    }

    .trame__motif {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-xs);
    }

    /* Le tableau défile dans son propre cadre : la page ne défile jamais latéralement. */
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

    th,
    td {
      padding: var(--ts-espace-3);
      text-align: left;
      border-bottom: 1px solid var(--ts-bordure);
      vertical-align: top;
    }

    .identifiant {
      color: var(--ts-texte-attenue);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .squelette-ligne {
      height: 4rem;
    }
  `,
})
export class ObjetsConnectes implements OnInit {
  protected readonly service = inject(ServiceObjetsConnectes);
  private readonly contexte = inject(ContexteUtilisateur);

  /** Usager retenu par le sélecteur ; vide tant que personne n'est choisi. */
  protected readonly usagerChoisi = signal('');

  /**
   * Cette personne peut-elle chercher un usager ?
   *
   * <p>La liste reproduit celle que le serveur applique à la cohorte. Le magasinier apparie des
   * appareils sans pouvoir parcourir la cohorte : lui offrir une recherche qui répondrait « accès
   * refusé » apprendrait à ignorer les refus.
   */
  protected readonly peutChercherUnUsager = computed(() =>
    // Même permission que ConsulterCohorte (DYN-09).
    this.contexte.possedeLaPermission(
      'telesurveillance.cohorte.consulter',
      'ROLE_TS_INTERVENANT',
      'ROLE_TS_PILOTAGE',
      'ROLE_TS_INSCRIPTION',
    ),
  );

  private readonly champUsager = viewChild<ElementRef<HTMLInputElement>>('usager');

  private readonly ficheOuverte = signal<string | null>(null);
  protected readonly modeleOuvert = this.ficheOuverte.asReadonly();

  ngOnInit(): void {
    void this.service.rafraichir();
  }

  protected basculerLaFiche(code: string): void {
    this.ficheOuverte.update((ouvert) => (ouvert === code ? null : code));
  }

  protected async appairer(numero: HTMLInputElement, modele: HTMLSelectElement): Promise<void> {
    // Le sélecteur quand il est offert, le champ libre sinon. Lu par « viewChild » et non passé en
    // référence de gabarit : celle-ci n'existe pas lorsque le sélecteur occupe sa place, et le
    // gabarit ne compilerait pas.
    const champLibre = this.champUsager()?.nativeElement;
    const identifiant = this.peutChercherUnUsager()
      ? this.usagerChoisi()
      : (champLibre?.value.trim() ?? '');

    if (!numero.value.trim() || !identifiant) {
      return;
    }
    if (await this.service.appairer(numero.value.trim(), modele.value, identifiant)) {
      numero.value = '';
      this.usagerChoisi.set('');
      if (champLibre) {
        champLibre.value = '';
      }
    }
  }

  protected async simuler(
    numero: HTMLInputElement,
    modele: HTMLSelectElement,
    valeur: HTMLInputElement,
  ): Promise<void> {
    const nombre = Number.parseFloat(valeur.value);
    if (!numero.value.trim() || !Number.isFinite(nombre)) {
      return;
    }
    await this.service.simuler(numero.value.trim(), modele.value, nombre);
  }

  protected async clore(appairage: VueAppairage): Promise<void> {
    const motif = window.prompt(
      `Pourquoi cet appareil est-il déconnecté ?\n${appairage.numeroDeSerie}`,
      'Récupération de fin de suivi',
    );
    if (motif && motif.trim()) {
      await this.service.clore(appairage.numeroDeSerie, motif.trim());
    }
  }

  /** L'identifiant complet n'apporte rien à l'écran et allonge chaque ligne. */
  protected abreger(identifiant: string): string {
    return identifiant.length > 8 ? `${identifiant.slice(0, 8)}…` : identifiant;
  }

  protected champsLisibles(champs: Readonly<Record<string, string>>): string {
    return Object.entries(champs)
      .map(([cle, valeur]) => `${cle} = ${valeur}`)
      .join(' · ');
  }

  protected classeResultat(resultat: string): string {
    return resultat.startsWith('DECODEE') ? 'ts-badge--succes' : 'ts-badge--vigilance';
  }
}
