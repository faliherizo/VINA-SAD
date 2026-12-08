import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, ElementRef, OnInit, computed, inject, signal, viewChild } from '@angular/core';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { ChargeurProgressif } from '../../partage/chargeur-progressif';
import { SelecteurUsager } from '../../partage/selecteur-usager';
import { TuileIndicateur } from '../../partage/tuile-indicateur';
import { ServiceObjetsConnectes, VueAppairage, VueModele } from './service-objets-connectes';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_OBJETS_CONNECTES } from './libelles-objets-connectes';
import { ChampDeSaisie, SaisieDansLeFlux, ValeursSaisies } from '../../partage/saisie-dans-le-flux';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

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
  imports: [Pagination, SelecteurUsager, TuileIndicateur, ChargeurProgressif, DateRegionale, SaisieDansLeFlux],
  template: `
    <section class="entete">
      <div>
        <h1>{{ t('ecran.objets-connectes.objets-connectes') }}</h1>
        <p class="sous-titre">
          {{ t('ecran.objets-connectes.quel-appareil-parle-quel-protocole-a-qui-il') }}
        </p>
      </div>

      <div class="indicateurs">
        <ts-tuile-indicateur [intitule]="t('ecran.objets-connectes.modeles-pris-en-charge')" [valeur]="service.catalogue().length" />
        <ts-tuile-indicateur
          [intitule]="t('ecran.objets-connectes.appareils-connectes')"
          [valeur]="service.appareilsActifs()"
          [precision]="t('ecran.objets-connectes.appairages-actifs')"
        />
      </div>
    </section>

    <section class="ts-carte bloc" [attr.aria-label]="t('ecran.objets-connectes.catalogue-des-modeles')">
      <div class="bloc__entete">
        <h2>{{ t('ecran.objets-connectes.modeles-pris-en-charge') }}</h2>
        <button
          type="button"
          class="ts-bouton ts-bouton--compact"
          [attr.aria-pressed]="service.sansTelephone()"
          (click)="service.basculerSansTelephone()"
        >
          {{ t('ecran.objets-connectes.sans-telephone-ni-internet') }}
        </button>
      </div>

      <p class="precision">
        {{ t('ecran.objets-connectes.le-statut-d-homologation-est-declaratif') }}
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
                  <span class="ts-badge ts-badge--succes">{{ t('ecran.objets-connectes.sans-passerelle') }}</span>
                }
              </span>
            </button>

            @if (modeleOuvert() === modele.code) {
              <dl [id]="'fiche-' + modele.code" class="fiche">
                <div><dt>{{ t('ecran.objets-connectes.statut-commercial') }}</dt><dd>{{ modele.statutCommercial }}</dd></div>
                <div><dt>{{ t('ecran.objets-connectes.homologation-sante-canada') }}</dt><dd>{{ modele.homologationSanteCanada }}</dd></div>
                <div><dt>{{ t('ecran.objets-connectes.parametres-recueillis') }}</dt><dd>{{ modele.parametresRecueillis.join(', ') }}</dd></div>
                <div><dt>{{ t('ecran.objets-connectes.precision-et-fiabilite') }}</dt><dd>{{ modele.precision }}</dd></div>
                <div><dt>{{ t('ecran.objets-connectes.frequence-de-collecte') }}</dt><dd>{{ t('ecran.objets-connectes.toutes-les-h', { frequenceHeures: modele.frequenceHeures }) }}</dd></div>
                <div><dt>{{ t('ecran.objets-connectes.mode-de-transmission') }}</dt><dd>{{ modele.libelleProtocole }}</dd></div>
                <div><dt>{{ t('ecran.objets-connectes.format-de-message') }}</dt><dd>{{ modele.libelleFormat }}</dd></div>
                <div><dt>{{ t('ecran.objets-connectes.connectivite-requise') }}</dt><dd>{{ modele.connectivite }}</dd></div>
                <div>
                  <dt>{{ t('ecran.objets-connectes.fonctionnement-hors-connexion') }}</dt>
                  <dd>
                    {{ modele.fonctionneHorsConnexion ? t('ecran.objets-connectes.mesures-memorisees-puis-retransmises', { mesuresMemorisees: modele.mesuresMemorisees }) : t('ecran.objets-connectes.non-la-trame-est-perdue-si-le-reseau-manque') }}
                  </dd>
                </div>
                <div><dt>{{ t('ecran.objets-connectes.autonomie-energetique') }}</dt><dd>{{ t('ecran.objets-connectes.jours', { autonomieJours: modele.autonomieJours }) }}</dd></div>
                <div><dt>{{ t('ecran.objets-connectes.exigences-d-appariement') }}</dt><dd>{{ modele.appariement }}</dd></div>
                <div><dt>{{ t('ecran.objets-connectes.accessoires-et-consommables') }}</dt><dd>{{ modele.consommables }}</dd></div>
                <div><dt>{{ t('ecran.objets-connectes.installation') }}</dt><dd>{{ modele.installation }}</dd></div>
                <div><dt>{{ t('ecran.objets-connectes.entretien') }}</dt><dd>{{ modele.entretien }}</dd></div>
                <div><dt>{{ t('ecran.objets-connectes.desinfection-et-remise-en-circulation') }}</dt><dd>{{ modele.desinfection }}</dd></div>
                <div><dt>{{ t('ecran.objets-connectes.duree-de-vie-utile') }}</dt><dd>{{ t('ecran.objets-connectes.jours-2', { dureeDeVieJours: modele.dureeDeVieJours }) }}</dd></div>
                <div><dt>{{ t('ecran.objets-connectes.mises-a-jour-du-micrologiciel') }}</dt><dd>{{ modele.miseAJourMicrologiciel }}</dd></div>
                <div><dt>{{ t('ecran.objets-connectes.cybersecurite') }}</dt><dd>{{ modele.cybersecurite }}</dd></div>
                <div class="pleine-largeur">
                  <dt>{{ t('ecran.objets-connectes.usager-sans-telephone-intelligent-ni-internet') }}</dt>
                  <dd>{{ modele.optionSansTelephone }}</dd>
                </div>
                <div class="pleine-largeur">
                  <dt>{{ t('ecran.objets-connectes.contrat-de-donnees') }}</dt>
                  <dd><code>{{ modele.contratDeDonnees }}</code></dd>
                </div>
              </dl>

              <!-- La marche à suivre est déduite du modèle, non recopiée : un appareil qui cesse
                   d'exiger une passerelle perd l'étape correspondante le jour même. C'est ici
                   qu'on la cherche — au moment de brancher l'appareil chez quelqu'un. -->
              <section class="mise-en-service" [attr.aria-label]="t('ecran.objets-connectes.mise-en-service', { modele: modele.modele })">
                <h3>{{ t('ecran.objets-connectes.mise-en-service-pas-a-pas') }}</h3>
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
          <li class="vide">{{ t('ecran.objets-connectes.aucun-modele-ne-correspond-au-filtre-applique') }}</li>
        }
      </ul>
    </section>

    <section class="ts-carte bloc" [attr.aria-label]="t('ecran.objets-connectes.connexion-d-un-appareil')">
      <div class="bloc__entete">
        <h2>{{ t('ecran.objets-connectes.connecter-un-appareil') }}</h2>
      </div>

      <div class="saisie">
        <label class="ts-champ">
          <span class="ts-champ__intitule">{{ t('ecran.objets-connectes.numero-de-serie') }}</span>
          <input #numero type="text" class="ts-champ__controle" autocomplete="off" />
        </label>

        <label class="ts-champ">
          <span class="ts-champ__intitule">{{ t('ecran.objets-connectes.modele') }}</span>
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
            <span class="ts-champ__intitule">{{ t('ecran.objets-connectes.identifiant-de-l-usager') }}</span>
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
              {{ t('ecran.objets-connectes.repris-de-la-demande-de-livraison-votre') }}
            </span>
          </label>
        }

        <button
          type="button"
          class="ts-bouton ts-bouton--principal"
          [disabled]="peutChercherUnUsager() && usagerChoisi().length === 0"
          (click)="appairer(numero, modeleChoisi)"
        >
          {{ t('ecran.objets-connectes.connecter') }}
        </button>
      </div>

      <div class="saisie">
        <label class="ts-champ">
          <span class="ts-champ__intitule">{{ t('ecran.objets-connectes.valeur-a-simuler') }}</span>
          <input #valeur type="number" step="0.1" value="94" class="ts-champ__controle" />
        </label>

        <button
          type="button"
          class="ts-bouton"
          (click)="simuler(numero, modeleChoisi, valeur)"
        >
          {{ t('ecran.objets-connectes.simuler-une-trame') }}
        </button>

        @if (service.simulation(); as trame) {
          <button type="button" class="ts-bouton" (click)="service.deposerLaSimulation()">
            {{ t('ecran.objets-connectes.deposer-cette-trame') }}
          </button>
        }
      </div>

      @if (service.simulation(); as trame) {
        <div class="trame-simulee">
          <p class="precision">
            {{ t('ecran.objets-connectes.trame-que-produirait-l-appareil-elle-traverse') }}
          </p>
          @if (trame.chargeHexadecimale) {
            <code class="ts-chiffres">{{ trame.chargeHexadecimale }}</code>
          } @else {
            <code class="ts-chiffres">{{ champsLisibles(trame.champs) }}</code>
          }
        </div>
      }
    </section>

    <section class="ts-carte bloc" [attr.aria-label]="t('ecran.objets-connectes.appareils-connectes')">
      <div class="bloc__entete">
        <h2>{{ t('ecran.objets-connectes.appareils-connectes') }}</h2>
        <span class="ts-etiquette">{{ service.total() }}</span>
      </div>

      @if (service.enChargement() && service.elements().length === 0) {
        <div class="ts-squelette squelette-ligne"></div>
      } @else if (service.elements().length === 0) {
        <p class="vide">{{ t('ecran.objets-connectes.aucun-appareil-n-est-connecte-au-dossier') }}</p>
      } @else {
        <div class="tableau-defilant">
          <table>
            <caption class="ts-lecteur-ecran">
              {{ t('ecran.objets-connectes.appairages-lignes-chargees', { nombreCharges: service.nombreCharges(), total: service.total() }) }}
            </caption>
            <thead>
              <tr>
                <th scope="col">{{ t('ecran.objets-connectes.appareil') }}</th>
                <th scope="col">{{ t('ecran.objets-connectes.modele') }}</th>
                <th scope="col">{{ t('ecran.objets-connectes.protocole') }}</th>
                <th scope="col">{{ t('ecran.objets-connectes.usager') }}</th>
                <th scope="col">{{ t('ecran.objets-connectes.depuis') }}</th>
                <th scope="col">{{ t('ecran.objets-connectes.etat') }}</th>
                <th scope="col"><span class="ts-lecteur-ecran">{{ t('ecran.objets-connectes.actions') }}</span></th>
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
                      <span class="ts-badge ts-badge--succes">{{ t('ecran.objets-connectes.connecte') }}</span>
                    } @else {
                      <span class="ts-badge ts-badge--neutre">{{ t('ecran.objets-connectes.clos') }}</span>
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
                      {{ t('ecran.objets-connectes.trames') }}<span class="ts-lecteur-ecran"> {{ t('ecran.objets-connectes.de', { numeroDeSerie: appairage.numeroDeSerie }) }}</span>
                    </button>
                    @if (appairage.actif) {
                      <button
                        #declencheurCloture
                        type="button"
                        class="ts-bouton ts-bouton--compact"
                        [attr.aria-expanded]="clotureOuverte() === appairage.numeroDeSerie"
                        (click)="ouvrirLaCloture(appairage, declencheurCloture)"
                      >
                        {{ t('ecran.objets-connectes.clore') }}<span class="ts-lecteur-ecran"> {{ t('ecran.objets-connectes.l-appairage', { numeroDeSerie: appairage.numeroDeSerie }) }}</span>
                      </button>
                    }
                  </td>
                </tr>
                <!-- Le motif de la clôture se saisit sous la ligne de l'appareil, dans le flux (ADR-0146). -->
                @if (appairage.actif && clotureOuverte() === appairage.numeroDeSerie) {
                  <tr class="saisie-de-cloture">
                    <td colspan="7">
                      <ts-saisie-dans-le-flux
                        [identifiant]="'cloture-' + appairage.numeroDeSerie"
                        [titre]="t('ecran.objets-connectes.clore-l-appairage', { numeroDeSerie: appairage.numeroDeSerie })"
                        [champs]="champsDeLaCloture()"
                        [destructif]="true"
                        [enCours]="clotureEnCours()"
                        [origine]="origineDeLaCloture"
                        (confirme)="clore(appairage, $event)"
                        (annule)="clotureOuverte.set(null)"
                      />
                    </td>
                  </tr>
                }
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
      <section class="ts-carte bloc" [attr.aria-label]="t('ecran.objets-connectes.trames-recues')">
        <div class="bloc__entete">
          <h2>{{ t('ecran.objets-connectes.trames-2', { appareil }) }}</h2>
          <button type="button" class="ts-bouton ts-bouton--compact" (click)="service.inspecter(null)">
            {{ t('ecran.objets-connectes.fermer') }}
          </button>
        </div>

        <p class="precision">
          {{ t('ecran.objets-connectes.toute-trame-est-conservee-telle-quelle-decodee') }}
        </p>

        @if (service.trames().length === 0) {
          <p class="vide">{{ t('ecran.objets-connectes.aucune-trame-recue-de-cet-appareil') }}</p>
        } @else {
          <ul class="trames">
            @for (trame of pagesDesTrames.elements(); track trame.recueA + trame.charge) {
              <li class="trame" [class.trame--refusee]="!trame.resultat.startsWith('DECODEE')">
                <div class="trame__entete">
                  <strong>{{ trame.recueA | date: 'medium' }}</strong>
                  <span class="ts-badge" [class]="classeResultat(trame.resultat)">
                    {{ t(trame.resultat.startsWith('DECODEE') ? 'ecran.objets-connectes.decodee' : 'ecran.objets-connectes.refusee') }}
                  </span>
                </div>
                <code class="ts-chiffres">{{ trame.charge }}</code>
                @if (!trame.resultat.startsWith('DECODEE')) {
                  <p class="trame__motif">{{ trame.resultat }}</p>
                }
              </li>
            }
          </ul>
          <ts-pagination [pagination]="pagesDesTrames" [objet]="t('ecran.objets-connectes.trames-recues')" />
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
      container-type: inline-size;
    }

    /*
     * La saisie ouverte sous une ligne reste dans la partie visible du tableau qui défile : sur téléphone, le
     * tableau est plus large que l'écran, et le champ s'étendait sous le bord, son anneau de focus rogné.
     */
    .saisie-de-cloture ts-saisie-dans-le-flux {
      position: sticky;
      left: var(--ts-espace-3);
      max-width: calc(100cqi - 2 * var(--ts-espace-3));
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
  protected readonly t = libellesDeLEcran(LIBELLES_OBJETS_CONNECTES);
  protected readonly pagesDesTrames = new PaginationLocale(() => this.service.trames());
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

  /** L'appareil dont la clôture attend son motif; une seule à la fois. */
  protected readonly clotureOuverte = signal<string | null>(null);
  protected readonly clotureEnCours = signal(false);
  protected origineDeLaCloture: HTMLElement | null = null;

  /** Le motif courant est proposé : la plupart des clôtures sont des récupérations en fin de suivi. */
  protected readonly champsDeLaCloture = computed<readonly ChampDeSaisie[]>(() => [
    {
      nom: 'motif',
      libelle: this.t('ecran.objets-connectes.pourquoi-cet-appareil-est-il-deconnecte'),
      nature: 'texte',
      obligatoire: true,
      valeurInitiale: this.t('ecran.objets-connectes.recuperation-de-fin-de-suivi'),
      longueurMax: 512,
    },
  ]);

  protected ouvrirLaCloture(appairage: VueAppairage, declencheur: HTMLElement): void {
    this.origineDeLaCloture = declencheur;
    this.clotureOuverte.set(this.clotureOuverte() === appairage.numeroDeSerie ? null : appairage.numeroDeSerie);
  }

  /** Acceptée, la clôture se referme; refusée, elle reste ouverte avec son motif, le refus étant dit par le service. */
  protected async clore(appairage: VueAppairage, saisie: ValeursSaisies): Promise<void> {
    this.clotureEnCours.set(true);
    const fait = await this.service.clore(appairage.numeroDeSerie, saisie['motif']);
    this.clotureEnCours.set(false);
    if (fait) {
      this.clotureOuverte.set(null);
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
