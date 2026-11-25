import { ChangeDetectionStrategy, Component, OnInit, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { urlApi } from '../../noyau/configuration';
import { ServiceIntegration } from './service-integration';
import { interpoler, libellesDeLEcran } from '../../noyau/libelles';
import { EXEMPLE_DE_LOT, EXEMPLE_DE_TRAME, EXEMPLE_D_APPAIRAGE, commandeDeVerification } from './exemples-d-integration';
import { LIBELLES_INTEGRATION } from './libelles-integration';

/**
 * Connecter un appareil : le contrat technique, en un seul endroit.
 *
 * <p>Il manquait, et son absence coûtait cher : la fiche d'un modèle dit comment l'installer chez
 * quelqu'un, jamais comment une trame parvient au serveur. Un fabricant qui veut brancher un
 * appareil, un intégrateur qui doit relayer une passerelle, un magasinier qui cherche pourquoi
 * rien n'arrive — tous posaient la question par courriel.
 *
 * <p>Les tableaux de référence sont <strong>lus depuis le serveur</strong>, non recopiés : ce sont
 * des énumérations du domaine, et une documentation recopiée devient fausse sans que rien ne le
 * dise.
 */
@Component({
  selector: 'ts-integration',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.integration.connecter-un-appareil') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.integration.comment-une-mesure-part-d-un-appareil') }}
          <a routerLink="/objets-connectes">{{ t('ecran.integration.objets-connectes') }}</a>.
        </p>
      </div>
    </header>

    <!--
      « routerLink » avec fragment, jamais « href="#…" » seul.
      Une ancre nue se résout contre la balise « base » du document — « /#chemins », c'est-à-dire
      la racine — et éjecte donc vers la page publique au lieu de défiler dans la page courante.
    -->
    <nav class="sommaire" [attr.aria-label]="t('ecran.integration.sections-de-la-page')">
      <a [routerLink]="[]" fragment="chemins">{{ t('ecran.integration.les-deux-chemins') }}</a>
      <a [routerLink]="[]" fragment="appairage">{{ t('ecran.integration.appairage') }}</a>
      <a [routerLink]="[]" fragment="trame">{{ t('ecran.integration.deposer-une-trame') }}</a>
      <a [routerLink]="[]" fragment="lot">{{ t('ecran.integration.deposer-un-lot') }}</a>
      <a [routerLink]="[]" fragment="reseau">{{ t('ecran.integration.reseau-d-une-passerelle') }}</a>
      <a routerLink="/console-objets">{{ t('ecran.integration.console-d-essai') }}</a>
      <a [routerLink]="[]" fragment="references">{{ t('ecran.integration.tables-de-reference') }}</a>
      @if (peutVoirLaDescription()) {
        <a [routerLink]="[]" fragment="description">{{ t('ecran.integration.description-openapi') }}</a>
      }
    </nav>

    <!-- ------------------------------------------------------ Les deux chemins -->
    <section id="chemins" class="ts-carte bloc" aria-labelledby="titre-chemins">
      <div class="ts-carte__entete"><h2 id="titre-chemins">{{ t('ecran.integration.les-deux-chemins-d-entree') }}</h2></div>
      <div class="ts-carte__corps">
        <p>
          {{ t('ecran.integration.une-mesure-entre-par-l-une-de-deux-adresses') }}
        </p>

        <div class="tableau-defilant">

        <table>
          <caption class="ts-lecteur-ecran">{{ t('ecran.integration.comparaison-des-deux-adresses-d-entree') }}</caption>
          <thead>
            <tr>
              <th scope="col">{{ t('ecran.integration.adresse') }}</th>
              <th scope="col">{{ t('ecran.integration.qui-l-appelle') }}</th>
              <th scope="col">{{ t('ecran.integration.qui-designe-l-usager') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td><code>{{ t('ecran.integration.post-api-objets-connectes-trames') }}</code></td>
              <td>{{ t('ecran.integration.un-appareil-une-passerelle-un-relais') }}</td>
              <td>
                <strong>{{ t('ecran.integration.l-appairage') }}</strong>{{ t('ecran.integration.a-partir-du-numero-de-serie-l-appelant') }}
              </td>
            </tr>
            <tr>
              <td><code>{{ t('ecran.integration.post-api-ingestion-mesures') }}</code></td>
              <td>
                {{ t('ecran.integration.un-systeme-deja-autorise-application') }}
              </td>
              <td>
                <strong>{{ t('ecran.integration.l-appelant') }}</strong>{{ t('ecran.integration.qui-porte-la-responsabilite-de-l-identite') }}
              </td>
            </tr>
          </tbody>
        </table>
          </div>

        <p class="avertissement">
          <strong>{{ t('ecran.integration.pourquoi-cette-separation') }}</strong> {{ t('ecran.integration.un-appareil-qui-pourrait-nommer-la-personne') }}
        </p>
      </div>
    </section>

    <!-- ------------------------------------------------------------ Appairage -->
    <section id="appairage" class="ts-carte bloc" aria-labelledby="titre-appairage">
      <div class="ts-carte__entete"><h2 id="titre-appairage">{{ t('ecran.integration.1-apparier-l-appareil') }}</h2></div>
      <div class="ts-carte__corps">
        <p>
          {{ t('ecran.integration.l-appairage-lie-un-numero-de-serie') }}
          <strong>{{ t('ecran.integration.ecartee') }}</strong> {{ t('ecran.integration.le-serveur-ne-devine-pas-a-qui-elle-appartient') }}
        </p>
        <pre><code>{{ exempleDAppairage() }}</code></pre>
        <p>
          {{ t('ecran.integration.reserve-aux-habilitations') }} <em>{{ t('ecran.integration.parc') }}</em>, <em>{{ t('ecran.integration.intervenant') }}</em>, <em>{{ t('ecran.integration.pilotage') }}</em> {{ t('ecran.integration.et') }}
          <em>{{ t('ecran.integration.inscription') }}</em>{{ t('ecran.integration.la-cloture-d-un-appairage-exige-un-motif') }}
        </p>
      </div>
    </section>

    <!-- --------------------------------------------------------- Déposer une trame -->
    <section id="trame" class="ts-carte bloc" aria-labelledby="titre-trame">
      <div class="ts-carte__entete"><h2 id="titre-trame">{{ t('ecran.integration.2-deposer-une-trame') }}</h2></div>
      <div class="ts-carte__corps">
        <p>
          <strong>{{ t('ecran.integration.transport') }}</strong> {{ t('ecran.integration.https-port-443-sur-le-domaine') }}
        </p>
        <pre><code>{{ exempleDeTrame }}</code></pre>
        <p>
          {{ t('ecran.integration.la-charge-utile-est-transmise') }} <strong>{{ t('ecran.integration.hexadecimal') }}</strong>{{ t('ecran.integration.non-en-base64-elle-se-relit-octet-par-octet') }}
          <code>{{ t('ecran.integration.champs') }}</code> {{ t('ecran.integration.a-la-place') }}
        </p>
        <p>
          <strong>{{ t('ecran.integration.horodatage') }}</strong> : <code>{{ t('ecran.integration.recuea') }}</code> {{ t('ecran.integration.est-l-heure-de-reception-l-heure') }}
          <em>{{ t('ecran.integration.prise') }}</em> {{ t('ecran.integration.est-deduite-du-decodage-c-est-elle') }}
        </p>
      </div>
    </section>

    <!-- ------------------------------------------------------------- Déposer un lot -->
    <section id="lot" class="ts-carte bloc" aria-labelledby="titre-lot">
      <div class="ts-carte__entete"><h2 id="titre-lot">{{ t('ecran.integration.deposer-un-lot-de-mesures-deja-decodees') }}</h2></div>
      <div class="ts-carte__corps">
        <pre><code>{{ exempleDeLot }}</code></pre>
        <p>
          {{ t('ecran.integration.cinq-cents-mesures-au-plus-par-lot-la-reponse') }} <code>{{ t('ecran.integration.202-accepted') }}</code> {{ t('ecran.integration.et-rend-pour-chaque-mesure-l-occurrence') }}
        </p>
      </div>
    </section>

    <!-- ------------------------------------------------------- Tables de référence -->
    <section id="reseau" class="ts-carte bloc" aria-labelledby="titre-reseau">
      <div class="ts-carte__entete">
        <h2 id="titre-reseau">{{ t('ecran.integration.configurer-le-reseau-d-une-passerelle') }}</h2>
      </div>

      <div class="ts-carte__corps">
        <p>
          {{ t('ecran.integration.un-capteur-bluetooth-zigbee-ou-lorawan') }} <strong>{{ t('ecran.integration.passerelle') }}</strong>{{ t('ecran.integration.et-c-est-elle-qu-on-configure-un-appareil') }}
        </p>

        <h3>{{ t('ecran.integration.adresse-du-serveur-un-nom-jamais-une-adresse') }}</h3>
        <div class="tableau-defilant">
          <table>
            <caption class="ts-lecteur-ecran">{{ t('ecran.integration.parametres-reseau-a-saisir-sur-la-passerelle') }}</caption>
            <thead>
              <tr>
                <th scope="col">{{ t('ecran.integration.parametre') }}</th>
                <th scope="col">{{ t('ecran.integration.valeur') }}</th>
                <th scope="col">{{ t('ecran.integration.pourquoi') }}</th>
              </tr>
            </thead>
            <tbody>
              <tr>
                <td>{{ t('ecran.integration.adresse-de-depot') }}</td>
                <td><code>{{ t('ecran.integration.https-api-objets-connectes-trames', { hote: hote() }) }}</code></td>
                <td>
                  {{ t('ecran.integration.le-certificat-est-delivre') }} <strong>{{ t('ecran.integration.nom') }}</strong> {{ t('ecran.integration.saisir-une-adresse-ip-fait-echouer') }}
                </td>
              </tr>
              <tr>
                <td>{{ t('ecran.integration.port') }}</td>
                <td>{{ t('ecran.integration.443-https') }}</td>
                <td>{{ t('ecran.integration.aucun-autre-port-n-est-ouvert-vers') }}</td>
              </tr>
              <tr>
                <td>{{ t('ecran.integration.sortie-reseau') }}</td>
                <td>{{ t('ecran.integration.443-tcp-autorise-vers-l-exterieur') }}</td>
                <td>
                  {{ t('ecran.integration.aucune-entree-n-est-requise-la-passerelle') }}
                </td>
              </tr>
              <tr>
                <td>{{ t('ecran.integration.resolution-de-noms-dns') }}</td>
                <td>{{ t('ecran.integration.celui-de-la-residence-ou-9-9-9-9') }}</td>
                <td>{{ t('ecran.integration.sans-resolution-le-nom-du-serveur-ne-mene') }}</td>
              </tr>
              <tr>
                <td>{{ t('ecran.integration.horloge-ntp') }}</td>
                <td>{{ t('ecran.integration.synchronisee') }} <code>{{ t('ecran.integration.pool-ntp-org') }}</code></td>
                <td>
                  <strong>{{ t('ecran.integration.le-point-le-plus-souvent-neglige') }}</strong> {{ t('ecran.integration.une-mesure-porte-son-heure-de-prise') }} <strong>{{ t('ecran.integration.refuse') }}</strong> {{ t('ecran.integration.une-heure-situee-dans-le-futur-une-passerelle') }}
                </td>
              </tr>
              <tr>
                <td>{{ t('ecran.integration.mandataire-proxy') }}</td>
                <td>{{ t('ecran.integration.selon-l-etablissement') }}</td>
                <td>
                  {{ t('ecran.integration.en-residence-ou-en-chsld-la-sortie-passe') }}
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <h3>{{ t('ecran.integration.adresse-fixe-sur-le-reseau-local') }}</h3>
        <p>
          {{ t('ecran.integration.elle') }} <strong>{{ t('ecran.integration.jamais-necessaire-pour-joindre-la-plateforme') }}</strong> {{ t('ecran.integration.la-passerelle-sort-elle-n-entre-pas-elle') }}
        </p>

        <h3>{{ t('ecran.integration.verifier-depuis-la-passerelle') }}</h3>
        <pre class="exemple"><code>{{ verification() }}</code></pre>
        <p class="precision">
          {{ t('ecran.integration.une-reponse') }} <code>401</code> {{ t('ecran.integration.est-un-bon-signe-le-nom-se-resout') }}
        </p>
      </div>
    </section>

    <section id="references" class="ts-carte bloc" aria-labelledby="titre-references">
      <div class="ts-carte__entete">
        <h2 id="titre-references">{{ t('ecran.integration.tables-de-reference') }}</h2>
        <span class="ts-etiquette">{{ t('ecran.integration.lues-depuis-le-serveur') }}</span>
      </div>
      <div class="ts-carte__corps">
        @if (service.enChargement()) {
          <div class="ts-squelette squelette"></div>
        } @else if (service.contrat(); as contrat) {
          <h3>{{ t('ecran.integration.protocoles-de-transport-reconnus') }}</h3>
          <div class="tableau-defilant">
          <table>
            <caption class="ts-lecteur-ecran">{{ t('ecran.integration.protocoles-de-transport-et-besoin') }}</caption>
            <thead>
              <tr>
                <th scope="col">{{ t('ecran.integration.code') }}</th>
                <th scope="col">{{ t('ecran.integration.protocole') }}</th>
                <th scope="col">{{ t('ecran.integration.passerelle-requise') }}</th>
              </tr>
            </thead>
            <tbody>
              @for (protocole of contrat.protocoles; track protocole.code) {
                <tr>
                  <td><code>{{ protocole.code }}</code></td>
                  <td>{{ protocole.libelle }}</td>
                  <td>{{ t(protocole.exigeUnePasserelle ? 'ecran.integration.oui' : 'ecran.integration.non') }}</td>
                </tr>
              }
            </tbody>
          </table>
          </div>

          <h3>{{ t('ecran.integration.formats-de-message-decodes') }}</h3>
          <div class="tableau-defilant">
          <table>
            <caption class="ts-lecteur-ecran">{{ t('ecran.integration.formats-de-message') }}</caption>
            <thead>
              <tr>
                <th scope="col">{{ t('ecran.integration.code') }}</th>
                <th scope="col">{{ t('ecran.integration.format') }}</th>
              </tr>
            </thead>
            <tbody>
              @for (format of contrat.formats; track format.code) {
                <tr>
                  <td><code>{{ format.code }}</code></td>
                  <td>{{ format.libelle }}</td>
                </tr>
              }
            </tbody>
          </table>
          </div>

          <h3>{{ t('ecran.integration.parametres-mesurables') }}</h3>
          <p class="precision">
            {{ t('ecran.integration.le-code-loinc-accompagne-chaque-parametre-c') }}
          </p>
          <div class="tableau-defilant">
          <table>
            <caption class="ts-lecteur-ecran">{{ t('ecran.integration.parametres-unites-et-codes-loinc') }}</caption>
            <thead>
              <tr>
                <th scope="col">{{ t('ecran.integration.code') }}</th>
                <th scope="col">{{ t('ecran.integration.parametre') }}</th>
                <th scope="col">{{ t('ecran.integration.unite') }}</th>
                <th scope="col">{{ t('ecran.integration.loinc') }}</th>
              </tr>
            </thead>
            <tbody>
              @for (parametre of contrat.parametres; track parametre.code) {
                <tr>
                  <td><code>{{ parametre.code }}</code></td>
                  <td>{{ parametre.libelle }}</td>
                  <td>{{ parametre.unite || '—' }}</td>
                  <td class="ts-chiffres">{{ parametre.codeLoinc || '—' }}</td>
                </tr>
              }
            </tbody>
          </table>
          </div>

          <h3>{{ t('ecran.integration.familles-d-appareils') }}</h3>
          <div class="tableau-defilant">
          <table>
            <caption class="ts-lecteur-ecran">{{ t('ecran.integration.familles-d-appareils-et-parametres-produits') }}</caption>
            <thead>
              <tr>
                <th scope="col">{{ t('ecran.integration.famille') }}</th>
                <th scope="col">{{ t('ecran.integration.parametres-produits') }}</th>
              </tr>
            </thead>
            <tbody>
              @for (famille of contrat.familles; track famille.code) {
                <tr>
                  <td>{{ famille.libelle }}</td>
                  <td>{{ famille.parametres.length > 0 ? famille.parametres.join(', ') : '—' }}</td>
                </tr>
              }
            </tbody>
          </table>
          </div>

          <h3>{{ t('ecran.integration.modes-de-collecte') }}</h3>
          <div class="tableau-defilant">
          <table>
            <caption class="ts-lecteur-ecran">{{ t('ecran.integration.modes-de-collecte') }}</caption>
            <thead>
              <tr>
                <th scope="col">{{ t('ecran.integration.code') }}</th>
                <th scope="col">{{ t('ecran.integration.mode') }}</th>
              </tr>
            </thead>
            <tbody>
              @for (mode of contrat.modesDeCollecte; track mode.code) {
                <tr>
                  <td><code>{{ mode.code }}</code></td>
                  <td>{{ mode.libelle }}</td>
                </tr>
              }
            </tbody>
          </table>
          </div>
        } @else {
          <p class="precision">{{ t('ecran.integration.contrat-d-integration-indisponible') }}</p>
        }
      </div>
    </section>

    <!-- ------------------------------------------------------- Description OpenAPI -->
    @if (peutVoirLaDescription()) {
      <section id="description" class="ts-carte bloc" aria-labelledby="titre-description">
        <div class="ts-carte__entete"><h2 id="titre-description">{{ t('ecran.integration.description-openapi') }}</h2></div>
        <div class="ts-carte__corps">
          <p>
            {{ t('ecran.integration.la-description-complete-de-l-interface') }}
          </p>
          <ul class="liens">
            <li>
              <a [href]="adresseSwagger()" target="_blank" rel="noopener">
                {{ t('ecran.integration.explorateur-swagger-ui') }}
              </a>
              <span class="precision">{{ t('ecran.integration.essayer-les-adresses-depuis-le-navigateur') }}</span>
            </li>
            <li>
              <a [href]="adresseOpenApi()" target="_blank" rel="noopener">
                {{ t('ecran.integration.description-openapi-json') }}
              </a>
              <span class="precision">{{ t('ecran.integration.a-charger-dans-postman-insomnia') }}</span>
            </li>
          </ul>
          <p class="avertissement">
            {{ t('ecran.integration.elle-n-est-pas-publique-elle-cartographie') }} <em>{{ t('ecran.integration.pilotage') }}</em> {{ t('ecran.integration.et') }} <em>{{ t('ecran.integration.parc') }}</em> {{ t('ecran.integration.y-accedent-celles-qui-integrent') }}
          </p>
        </div>
      </section>
    }
  `,
  styles: `
    .bloc {
      margin-bottom: var(--ts-espace-5);
    }

    .sommaire {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      margin-bottom: var(--ts-espace-5);
    }

    /*
     * Le sommaire se touche au doigt, pas seulement au curseur.
     *
     * Un lien de texte nu fait la hauteur de sa ligne — vingt-trois pixels ici, soit la moitié du
     * minimum réglementaire (WCAG 2.2, critère 2.5.8). C'est la page qu'un magasinier ouvre debout
     * chez quelqu'un, sur un téléphone, une main occupée par l'appareil.
     */
    .sommaire a {
      display: inline-flex;
      align-items: center;
      min-height: var(--ts-cible-min);
      padding: 0 var(--ts-espace-2);
      border-radius: var(--ts-rayon-s);
    }

    .sommaire a:hover {
      background: var(--ts-surface-attenuee);
    }

    h3 {
      margin: var(--ts-espace-5) 0 var(--ts-espace-2);
      font-size: var(--ts-taille-m);
    }

    h3:first-of-type {
      margin-top: 0;
    }

    /* Une charge utile se relit octet par octet : elle ne doit jamais être coupée par la fenêtre. */
    pre {
      overflow-x: auto;
      padding: var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      font-size: var(--ts-taille-s);
    }

    .avertissement {
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border-left: 3px solid var(--ts-accent-contour);
      background: var(--ts-surface-attenuee);
      border-radius: 0 var(--ts-rayon-s) var(--ts-rayon-s) 0;
    }

    .precision {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .liens {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      margin: var(--ts-espace-4) 0;
      padding: 0;
      list-style: none;
    }

    .squelette {
      height: 12rem;
    }

    /*
     * Un tableau de référence défile dans sa propre boîte plutôt que de pousser la page.
     *
     * Quatre colonnes de codes techniques ne se réduisent pas sous trois cents pixels sans
     * devenir illisibles : c'est le tableau qui doit défiler, jamais le document — une page qui
     * part latéralement sur téléphone est cassée, même si elle paraît correcte ailleurs.
     */
    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
    }
  `,
})
export class Integration implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_INTEGRATION);
  protected readonly service = inject(ServiceIntegration);
  private readonly contexte = inject(ContexteUtilisateur);

  /** Seules les habilitations qui intègrent voient la description : voir ConfigurationSecurite. */
  protected readonly peutVoirLaDescription = computed(() =>
    this.contexte.possedeUnDes('ROLE_TS_PILOTAGE', 'ROLE_TS_PARC'),
  );

  /**
   * Le nom du serveur, lu depuis la page elle-même.
   *
   * <p>Ni écrit en dur, ni tiré d'une configuration : la personne qui lit cette page l'a ouverte
   * sur le serveur qu'elle doit justement inscrire dans la passerelle. Un exemple portant un autre
   * nom se recopie tel quel — et la passerelle reste muette sans qu'on comprenne pourquoi.
   */
  protected readonly hote = computed(() => globalThis.location?.host ?? 'telesoin.votre-etablissement.ca');

  protected readonly exempleDAppairage = computed(() =>
    interpoler(EXEMPLE_D_APPAIRAGE, { jeton: this.t('ecran.integration.jeton-d-anti-rejeu') }),
  );
  protected readonly exempleDeTrame = EXEMPLE_DE_TRAME;
  protected readonly exempleDeLot = EXEMPLE_DE_LOT;

  /** Commande de vérification, avec le nom réel du serveur déjà en place. */
  protected readonly verification = computed(() => commandeDeVerification(this.hote()));

  ngOnInit(): void {
    void this.service.charger();
  }

  protected adresseSwagger(): string {
    return urlApi('/swagger-ui.html');
  }

  protected adresseOpenApi(): string {
    return urlApi('/api/openapi');
  }
}
