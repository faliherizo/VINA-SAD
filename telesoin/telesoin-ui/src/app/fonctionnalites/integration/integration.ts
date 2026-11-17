import { ChangeDetectionStrategy, Component, OnInit, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { urlApi } from '../../noyau/configuration';
import { ServiceIntegration } from './service-integration';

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
        <h1>Connecter un appareil</h1>
        <p class="ts-entete-page__precision">
          Comment une mesure part d'un appareil et arrive au dossier : protocole, format, adresse et
          authentification. Pour installer un modèle précis chez quelqu'un, la marche à suivre est
          sur sa fiche, à l'écran
          <a routerLink="/objets-connectes">Objets connectés</a>.
        </p>
      </div>
    </header>

    <!--
      « routerLink » avec fragment, jamais « href="#…" » seul.
      Une ancre nue se résout contre la balise « base » du document — « /#chemins », c'est-à-dire
      la racine — et éjecte donc vers la page publique au lieu de défiler dans la page courante.
    -->
    <nav class="sommaire" aria-label="Sections de la page">
      <a [routerLink]="[]" fragment="chemins">Les deux chemins</a>
      <a [routerLink]="[]" fragment="appairage">Appairage</a>
      <a [routerLink]="[]" fragment="trame">Déposer une trame</a>
      <a [routerLink]="[]" fragment="lot">Déposer un lot</a>
      <a [routerLink]="[]" fragment="reseau">Réseau d'une passerelle</a>
      <a routerLink="/console-objets">Console d'essai</a>
      <a [routerLink]="[]" fragment="references">Tables de référence</a>
      @if (peutVoirLaDescription()) {
        <a [routerLink]="[]" fragment="description">Description OpenAPI</a>
      }
    </nav>

    <!-- ------------------------------------------------------ Les deux chemins -->
    <section id="chemins" class="ts-carte bloc" aria-labelledby="titre-chemins">
      <div class="ts-carte__entete"><h2 id="titre-chemins">Les deux chemins d'entrée</h2></div>
      <div class="ts-carte__corps">
        <p>
          Une mesure entre par l'une de deux adresses, et le choix n'est pas indifférent : il décide
          de qui affirme l'identité de la personne mesurée.
        </p>

        <div class="tableau-defilant">

        <table>
          <caption class="ts-lecteur-ecran">Comparaison des deux adresses d'entrée</caption>
          <thead>
            <tr>
              <th scope="col">Adresse</th>
              <th scope="col">Qui l'appelle</th>
              <th scope="col">Qui désigne l'usager</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td><code>POST /api/objets-connectes/trames</code></td>
              <td>Un appareil, une passerelle, un relais de fabricant</td>
              <td>
                <strong>L'appairage</strong>, à partir du numéro de série. L'appelant ne fournit
                jamais l'usager — il ne le connaît pas, et ne doit pas pouvoir l'affirmer.
              </td>
            </tr>
            <tr>
              <td><code>POST /api/ingestion/mesures</code></td>
              <td>
                Un système déjà autorisé : application de l'usager, saisie assistée en RI ou RPA,
                report de carnet, relais téléphonique
              </td>
              <td>
                <strong>L'appelant</strong>, qui porte la responsabilité de l'identité transmise.
              </td>
            </tr>
          </tbody>
        </table>
          </div>

        <p class="avertissement">
          <strong>Pourquoi cette séparation.</strong> Un appareil qui pourrait nommer la personne
          mesurée permettrait, en changeant un identifiant dans une trame, d'écrire une saturation
          au dossier de quelqu'un d'autre. Le numéro de série, lui, ne vaut que ce que l'appairage
          en dit — et l'appairage est un geste tracé, fait par une personne habilitée.
        </p>
      </div>
    </section>

    <!-- ------------------------------------------------------------ Appairage -->
    <section id="appairage" class="ts-carte bloc" aria-labelledby="titre-appairage">
      <div class="ts-carte__entete"><h2 id="titre-appairage">1. Apparier l'appareil</h2></div>
      <div class="ts-carte__corps">
        <p>
          L'appairage lie un numéro de série à une personne. Sans lui, une trame est reçue puis
          <strong>écartée</strong> : le serveur ne devine pas à qui elle appartient.
        </p>
        <pre><code>POST /api/objets-connectes/appairages
Content-Type: application/json
X-XSRF-TOKEN: &lt;jeton d'anti-rejeu&gt;

{{ '{' }}
  "numeroDeSerie": "OXY-4417-002931",
  "codeModele": "NONIN-3230",
  "usager": "11111111-1111-4111-8111-111111111111"
{{ '}' }}</code></pre>
        <p>
          Réservé aux habilitations <em>parc</em>, <em>intervenant</em>, <em>pilotage</em> et
          <em>inscription</em>. La clôture d'un appairage exige un motif — un appareil qui cesse
          d'émettre sans qu'on sache pourquoi est indiscernable d'un appareil en panne.
        </p>
      </div>
    </section>

    <!-- --------------------------------------------------------- Déposer une trame -->
    <section id="trame" class="ts-carte bloc" aria-labelledby="titre-trame">
      <div class="ts-carte__entete"><h2 id="titre-trame">2. Déposer une trame</h2></div>
      <div class="ts-carte__corps">
        <p>
          <strong>Transport</strong> : HTTPS, port 443, sur le domaine de l'établissement. Aucun
          autre port n'est ouvert — ni MQTT direct, ni port propriétaire. Une passerelle cellulaire
          ou un relais de fabricant traduit son protocole radio en cet appel.
        </p>
        <pre><code>POST /api/objets-connectes/trames
Content-Type: application/json

{{ '{' }}
  "numeroDeSerie": "OXY-4417-002931",
  "codeModele": "NONIN-3230",
  "chargeHexadecimale": "0217A4015F",
  "champs": {{ '{' }} "batterie": "84" {{ '}' }},
  "recueA": "2026-08-20T14:31:07Z"
{{ '}' }}</code></pre>
        <p>
          La charge utile est transmise en <strong>hexadécimal</strong>, non en base64 : elle se
          relit octet par octet quand on cherche pourquoi une trame n'a pas été décodée, ce que le
          base64 interdit. Les appareils qui n'émettent pas de binaire renseignent
          <code>champs</code> à la place.
        </p>
        <p>
          <strong>Horodatage</strong> : <code>recueA</code> est l'heure de réception. L'heure de
          <em>prise</em> est déduite du décodage. C'est elle qui gouverne le rapprochement et
          l'évaluation des seuils — une passerelle qui revient en ligne après trois jours de
          coupure retransmet son tampon, et ses mesures s'inscrivent aux heures où elles ont
          réellement été prises.
        </p>
      </div>
    </section>

    <!-- ------------------------------------------------------------- Déposer un lot -->
    <section id="lot" class="ts-carte bloc" aria-labelledby="titre-lot">
      <div class="ts-carte__entete"><h2 id="titre-lot">Déposer un lot de mesures déjà décodées</h2></div>
      <div class="ts-carte__corps">
        <pre><code>POST /api/ingestion/mesures
Content-Type: application/json

[
  {{ '{' }}
    "usager": "11111111-1111-4111-8111-111111111111",
    "parametre": "SATURATION_OXYGENE",
    "valeur": 94,
    "priseA": "2026-08-20T13:05:00Z",
    "numeroSerieAppareil": "OXY-4417-002931",
    "modeCollecte": "AUTOMATIQUE"
  {{ '}' }}
]</code></pre>
        <p>
          Cinq cents mesures au plus par lot. La réponse est <code>202 Accepted</code> et rend, pour
          chaque mesure, l'occurrence rapprochée, le nombre d'alertes engendrées et le délai de
          transmission — de quoi diagnostiquer une passerelle qui accumule du retard.
        </p>
      </div>
    </section>

    <!-- ------------------------------------------------------- Tables de référence -->
    <section id="reseau" class="ts-carte bloc" aria-labelledby="titre-reseau">
      <div class="ts-carte__entete">
        <h2 id="titre-reseau">Configurer le réseau d'une passerelle</h2>
      </div>

      <div class="ts-carte__corps">
        <p>
          Un capteur Bluetooth, Zigbee ou LoRaWAN ne joint jamais le serveur lui-même : il parle à
          une <strong>passerelle</strong>, et c'est elle qu'on configure. Un appareil cellulaire ou
          un relais de fabricant, lui, se configure directement.
        </p>

        <h3>Adresse du serveur — un nom, jamais une adresse IP</h3>
        <div class="tableau-defilant">
          <table>
            <caption class="ts-lecteur-ecran">Paramètres réseau à saisir sur la passerelle</caption>
            <thead>
              <tr>
                <th scope="col">Paramètre</th>
                <th scope="col">Valeur</th>
                <th scope="col">Pourquoi</th>
              </tr>
            </thead>
            <tbody>
              <tr>
                <td>Adresse de dépôt</td>
                <td><code>https://{{ hote() }}/api/objets-connectes/trames</code></td>
                <td>
                  Le certificat est délivré au <strong>nom</strong> : saisir une adresse IP fait
                  échouer la validation TLS, et l'adresse change à chaque redéploiement.
                </td>
              </tr>
              <tr>
                <td>Port</td>
                <td>443 (HTTPS)</td>
                <td>Aucun autre port n'est ouvert vers la plateforme.</td>
              </tr>
              <tr>
                <td>Sortie réseau</td>
                <td>443/TCP autorisé vers l'extérieur</td>
                <td>
                  Aucune entrée n'est requise : la passerelle appelle, elle n'est jamais appelée.
                  Elle n'a donc besoin d'aucune redirection de port ni d'adresse IP publique.
                </td>
              </tr>
              <tr>
                <td>Résolution de noms (DNS)</td>
                <td>Celui de la résidence, ou 9.9.9.9</td>
                <td>Sans résolution, le nom du serveur ne mène nulle part.</td>
              </tr>
              <tr>
                <td>Horloge (NTP)</td>
                <td>Synchronisée — <code>pool.ntp.org</code></td>
                <td>
                  <strong>Le point le plus souvent négligé.</strong> Une mesure porte son heure de
                  prise, et le serveur <strong>refuse</strong> une heure située dans le futur : une
                  passerelle dont l'horloge avance voit ses mesures rejetées. Une horloge en retard,
                  elle, les inscrit au mauvais moment — et les seuils sont évalués sur ces heures-là.
                </td>
              </tr>
              <tr>
                <td>Mandataire (proxy)</td>
                <td>Selon l'établissement</td>
                <td>
                  En résidence ou en CHSLD, la sortie passe souvent par un mandataire : il doit
                  laisser passer le nom du serveur sans interception TLS, faute de quoi la
                  passerelle refuse un certificat qu'elle ne reconnaît pas.
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <h3>Adresse fixe sur le réseau local</h3>
        <p>
          Elle n'est <strong>jamais nécessaire pour joindre la plateforme</strong> — la passerelle
          sort, elle n'entre pas. Elle ne se justifie qu'à l'intérieur du domicile ou de
          l'établissement : réserver son adresse au routeur (bail statique par adresse MAC) évite
          qu'un technicien la cherche à chaque intervention. Le choix appartient au réseau hôte, non
          à la plateforme.
        </p>

        <h3>Vérifier depuis la passerelle</h3>
        <pre class="exemple"><code>{{ verification() }}</code></pre>
        <p class="precision">
          Une réponse <code>401</code> est un bon signe : le nom se résout, le certificat est
          accepté, le serveur répond — il ne manque que l'authentification. Une erreur de résolution
          ou de certificat se distingue ainsi d'un identifiant refusé.
        </p>
      </div>
    </section>

    <section id="references" class="ts-carte bloc" aria-labelledby="titre-references">
      <div class="ts-carte__entete">
        <h2 id="titre-references">Tables de référence</h2>
        <span class="ts-etiquette">lues depuis le serveur</span>
      </div>
      <div class="ts-carte__corps">
        @if (service.enChargement()) {
          <div class="ts-squelette squelette"></div>
        } @else if (service.contrat(); as contrat) {
          <h3>Protocoles de transport reconnus</h3>
          <div class="tableau-defilant">
          <table>
            <caption class="ts-lecteur-ecran">Protocoles de transport et besoin de passerelle</caption>
            <thead>
              <tr>
                <th scope="col">Code</th>
                <th scope="col">Protocole</th>
                <th scope="col">Passerelle requise</th>
              </tr>
            </thead>
            <tbody>
              @for (protocole of contrat.protocoles; track protocole.code) {
                <tr>
                  <td><code>{{ protocole.code }}</code></td>
                  <td>{{ protocole.libelle }}</td>
                  <td>{{ protocole.exigeUnePasserelle ? 'Oui' : 'Non' }}</td>
                </tr>
              }
            </tbody>
          </table>
          </div>

          <h3>Formats de message décodés</h3>
          <div class="tableau-defilant">
          <table>
            <caption class="ts-lecteur-ecran">Formats de message</caption>
            <thead>
              <tr>
                <th scope="col">Code</th>
                <th scope="col">Format</th>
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

          <h3>Paramètres mesurables</h3>
          <p class="precision">
            Le code LOINC accompagne chaque paramètre : c'est lui qui fait foi hors de la
            plateforme, lorsqu'une mesure part vers un dossier clinique.
          </p>
          <div class="tableau-defilant">
          <table>
            <caption class="ts-lecteur-ecran">Paramètres, unités et codes LOINC</caption>
            <thead>
              <tr>
                <th scope="col">Code</th>
                <th scope="col">Paramètre</th>
                <th scope="col">Unité</th>
                <th scope="col">LOINC</th>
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

          <h3>Familles d'appareils</h3>
          <div class="tableau-defilant">
          <table>
            <caption class="ts-lecteur-ecran">Familles d'appareils et paramètres produits</caption>
            <thead>
              <tr>
                <th scope="col">Famille</th>
                <th scope="col">Paramètres produits</th>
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

          <h3>Modes de collecte</h3>
          <div class="tableau-defilant">
          <table>
            <caption class="ts-lecteur-ecran">Modes de collecte</caption>
            <thead>
              <tr>
                <th scope="col">Code</th>
                <th scope="col">Mode</th>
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
          <p class="precision">Contrat d'intégration indisponible pour l'instant.</p>
        }
      </div>
    </section>

    <!-- ------------------------------------------------------- Description OpenAPI -->
    @if (peutVoirLaDescription()) {
      <section id="description" class="ts-carte bloc" aria-labelledby="titre-description">
        <div class="ts-carte__entete"><h2 id="titre-description">Description OpenAPI</h2></div>
        <div class="ts-carte__corps">
          <p>
            La description complète de l'interface de programmation est engendrée depuis les
            contrôleurs — elle ne peut donc pas dériver du code.
          </p>
          <ul class="liens">
            <li>
              <a [href]="adresseSwagger()" target="_blank" rel="noopener">
                Explorateur Swagger UI
              </a>
              <span class="precision">— essayer les adresses depuis le navigateur</span>
            </li>
            <li>
              <a [href]="adresseOpenApi()" target="_blank" rel="noopener">
                Description OpenAPI (JSON)
              </a>
              <span class="precision">— à charger dans Postman, Insomnia ou un générateur de client</span>
            </li>
          </ul>
          <p class="avertissement">
            Elle n'est pas publique : elle cartographie des adresses qui manipulent des
            renseignements de santé. Seules les habilitations <em>pilotage</em> et <em>parc</em> y
            accèdent — celles qui intègrent.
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

  /** Commande de vérification, avec le nom réel du serveur déjà en place. */
  protected readonly verification = computed(
    () =>
      `curl -sS -o /dev/null -w '%{http_code}\\n' \\
` +
      `  https://${this.hote()}/api/objets-connectes/trames \\
` +
      `  -X POST -H 'Content-Type: application/json' -d '[]'`,
  );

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
