import {
  ChangeDetectionStrategy,
  Component,
  Injector,
  afterNextRender,
  computed,
  inject,
  signal,
} from '@angular/core';
import { ViewportScroller } from '@angular/common';
import { Router, RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_VITRINE } from './libelles-vitrine';

/** Un moment de la démonstration, tel que la suite d'essais l'a horodaté. */
interface Chapitre {
  readonly seconde: number;
  readonly titre: string;
  /**
   * Ce que la voix dit à cet instant.
   *
   * <p>Repris ici en toutes lettres : c'est la transcription du film. Une personne sourde, une
   * personne qui regarde sans le son dans un bureau partagé, et un moteur de recherche y trouvent
   * la même chose — ce que le sous-titrage seul ne donne qu'en cours de lecture.
   */
  readonly narration?: string;
}

/**
 * Page de présentation du produit.
 *
 * <p>Publique : c'est la première chose qu'on voit, avant toute connexion. Elle présente
 * <strong>le produit</strong> — ce qu'il fait, pour qui, et ce qui se passe quand on l'utilise —
 * et non la démarche commerciale qui l'a fait naître. Un visiteur qui arrive ici cherche à
 * comprendre l'outil, pas à lire une réponse à un appel d'offres.
 *
 * <p>Intégrée à l'application plutôt que déployée à côté : les jetons de conception, les
 * composants et les contrôles d'accessibilité sont les mêmes, et une vitrine qui dériverait du
 * produit finirait par annoncer autre chose que ce qu'on ouvre ensuite.
 *
 * <p>La vidéo est l'enregistrement de scénarios d'essai <em>exécutés</em> : ils inscrivent un
 * usager, installent un appareil, lui font transmettre une mesure, attendent l'alerte, passent un
 * appel vidéo entre deux personnes, inscrivent un second facteur dont le code est calculé
 * indépendamment du serveur, et interrogent le guide d'usage — y compris sur une question de soin,
 * qu'il doit refuser. Une
 * démonstration montée à la main vieillit en silence — celle-ci échoue si le produit régresse.
 */
@Component({
  selector: 'ts-vitrine',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    <div class="vitrine">
      <header class="entete">
        <div class="entete__interieur">
          <span class="marque">
            <span class="marque__sigle" aria-hidden="true">{{ t('ecran.vitrine.vt') }}</span>
            <span class="marque__nom">
              <strong>{{ t('ecran.vitrine.vina-telesoin') }}</strong>
              <span>{{ t('ecran.vitrine.soins-virtuels-a-domicile') }}</span>
            </span>
          </span>

          <nav class="entete__nav" [attr.aria-label]="t('ecran.vitrine.sections-de-la-page')">
            <a [routerLink]="[]" fragment="produit">{{ t('ecran.vitrine.le-produit') }}</a>
            <a [routerLink]="[]" fragment="demonstration">{{ t('ecran.vitrine.demonstration') }}</a>
            <a [routerLink]="[]" fragment="pour-qui">{{ t('ecran.vitrine.pour') }}</a>
            <a [routerLink]="[]" fragment="confiance">{{ t('ecran.vitrine.confiance') }}</a>
          </nav>

          @if (estConnecte()) {
            <a class="ts-bouton ts-bouton--principal" routerLink="/accueil">{{ t('ecran.vitrine.ouvrir-l-application') }}</a>
          } @else {
            <a class="ts-bouton ts-bouton--principal" routerLink="/connexion">{{ t('ecran.vitrine.se-connecter') }}</a>
          }
        </div>
      </header>

      <!--
        Ni « main », ni « id="contenu" » : la coquille de l'application en fournit déjà un, et
        celui-ci s'imbriquait dedans. Deux « main » dans un document sont invalides, et deux
        éléments portant le même identifiant rendaient le lien d'évitement ambigu — « aller au
        contenu principal » ne savait plus auquel des deux aller.
      -->
      <div class="corps">
        <section class="heros">
          <div class="heros__texte">
            <p class="surtitre">{{ t('ecran.vitrine.telesurveillance-et-soins-virtuels') }}</p>
            <h1>{{ t('ecran.vitrine.suivre-quelqu-un-chez-lui-sans-lui-demander') }}</h1>
            <p class="chapeau">
              {{ t('ecran.vitrine.les-mesures-arrivent-seules-depuis-ses') }}
            </p>
            <div class="heros__actions">
              <a class="ts-bouton ts-bouton--principal ts-bouton--grand" [routerLink]="[]" fragment="demonstration">
                {{ t('ecran.vitrine.voir-la-demonstration') }}
              </a>
              <a class="ts-bouton ts-bouton--grand" routerLink="/connexion">{{ t('ecran.vitrine.essayer') }}</a>
            </div>
          </div>

          <!-- Aperçu dessiné, non capturé : une capture d'écran vieillit à chaque changement de
               l'interface, et personne ne s'en aperçoit. Celui-ci ne prétend rien montrer d'exact,
               il donne le ton. -->
          <div class="apercu" aria-hidden="true">
            <div class="apercu__fenetre">
              <span class="apercu__barre"></span>
              <div class="apercu__alerte">
                <span class="apercu__pastille"></span>
                <span class="apercu__ligne apercu__ligne--large"></span>
                <span class="apercu__ligne"></span>
              </div>
              <div class="apercu__grille">
                <span class="apercu__tuile"></span>
                <span class="apercu__tuile"></span>
                <span class="apercu__tuile"></span>
              </div>
              <div class="apercu__courbe">
                <svg viewBox="0 0 240 64" preserveAspectRatio="none">
                  <polyline
                    points="0,44 30,40 60,46 90,30 120,34 150,18 180,26 210,12 240,20"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="3"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                  />
                </svg>
              </div>
            </div>
          </div>
        </section>

        <section id="produit" class="section">
          <h2>{{ t('ecran.vitrine.ce-que-fait-le-produit') }}</h2>
          <p class="section__chapeau">
            {{ t('ecran.vitrine.un-suivi-a-domicile-tient-a-trois-choses') }}
          </p>

          <div class="grille">
            @for (fonction of fonctions; track fonction.titre) {
              <article class="carte">
                <span class="carte__icone" aria-hidden="true">{{ fonction.icone }}</span>
                <h3>{{ fonction.titre }}</h3>
                <p>{{ fonction.texte }}</p>
              </article>
            }
          </div>
        </section>

        <section id="demonstration" class="section section--sombre">
          <h2>{{ t('ecran.vitrine.la-demonstration') }}</h2>
          <p class="section__chapeau">
            {{ t('ecran.vitrine.ce-film-n-est-pas-une-maquette-c-est-une-suite') }}
            <strong>{{ t('ecran.vitrine.si-le-produit-regresse-ces-scenarios-echouent') }}</strong> {{ t('ecran.vitrine.et-le-film-ne-s-assemble-pas') }}
          </p>

          <figure class="video">
            <video
              controls
              preload="metadata"
              poster="assets/affiche-demonstration.png"
              (loadedmetadata)="dureeConnue($event)"
              #film
            >
              <source src="assets/demonstration.mp4" type="video/mp4" />
              <!--
                Le commentaire parlé est sous-titré, et le sous-titrage est actif d'emblée.
                Un film qui porte de la parole sans sous-titres serait moins accessible que le
                même film muet — l'inverse de ce que le commentaire cherche à apporter
                (critère 1.2.2 de la WCAG).
              -->
              <track
                default
                kind="captions"
                src="assets/demonstration.vtt"
                srclang="fr"
                [attr.label]="t('ecran.vitrine.commentaire-en-francais')"
              />
              {{ t('ecran.vitrine.votre-navigateur-ne-peut-pas-lire-cette-video') }}
              <a href="assets/demonstration.mp4">{{ t('ecran.vitrine.la-telecharger') }}</a>.
            </video>
            <figcaption>
              {{ t('ecran.vitrine.enregistre-sans-montage-les-temps-d-attente') }}
            </figcaption>
          </figure>

          @if (chapitres().length > 0) {
            <ol class="chapitres">
              @for (chapitre of chapitres(); track chapitre.seconde) {
                <li>
                  <button type="button" (click)="allerA(film, chapitre.seconde)">
                    <span class="chapitres__temps">{{ formater(chapitre.seconde) }}</span>
                    <span>
                      {{ chapitre.titre }}
                      @if (chapitre.narration && chapitre.narration !== chapitre.titre) {
                        <span class="chapitres__transcription">{{ chapitre.narration }}</span>
                      }
                    </span>
                  </button>
                </li>
              }
            </ol>
          }
        </section>

        <section id="pour-qui" class="section">
          <h2>{{ t('ecran.vitrine.pour') }}</h2>
          <p class="section__chapeau">
            {{ t('ecran.vitrine.cinq-metiers-cinq-ecrans-differents-personne') }}
          </p>

          <div class="grille grille--personnes">
            @for (personne of personnes; track personne.role) {
              <article class="personne">
                <h3>{{ personne.role }}</h3>
                <p class="personne__phrase">« {{ personne.phrase }} »</p>
                <p>{{ personne.texte }}</p>
              </article>
            }
          </div>
        </section>

        <section id="confiance" class="section section--sombre">
          <h2>{{ t('ecran.vitrine.ce-qui-fonde-la-confiance') }}</h2>
          <div class="grille grille--deux">
            @for (garantie of garanties; track garantie.titre) {
              <article class="carte">
                <h3>{{ garantie.titre }}</h3>
                <p>{{ garantie.texte }}</p>
              </article>
            }
          </div>
        </section>

        <section class="appel">
          <h2>{{ t('ecran.vitrine.ouvrir-l-application') }}</h2>
          <p>
            {{ t('ecran.vitrine.l-environnement-de-demonstration-porte') }}
          </p>
          <a class="ts-bouton ts-bouton--principal ts-bouton--grand" routerLink="/connexion">
            {{ t('ecran.vitrine.se-connecter') }}
          </a>
        </section>
      </div>

      <footer class="pied">
        <p>{{ t('ecran.vitrine.vina-it-solution-soins-virtuels') }}</p>
      </footer>
    </div>
  `,
  styleUrl: './vitrine.css',
})
export class Vitrine {
  protected readonly t = libellesDeLEcran(LIBELLES_VITRINE);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly routeur = inject(Router);
  private readonly defilement = inject(ViewportScroller);
  private readonly injecteur = inject(Injector);

  protected readonly estConnecte = computed(() => this.contexte.utilisateur() !== null);

  private readonly chapitresCharges = signal<readonly Chapitre[]>([]);
  protected readonly chapitres = this.chapitresCharges.asReadonly();

  protected readonly fonctions = ((t) => ([
    {
      icone: '📈',
      get titre() { return t('ecran.vitrine.les-mesures-arrivent-seules'); },
      get texte() { return t('ecran.vitrine.balance-oxymetre-tensiometre-glucometre'); },
    },
    {
      icone: '🔔',
      get titre() { return t('ecran.vitrine.seul-l-ecart-remonte'); },
      get texte() { return t('ecran.vitrine.les-seuils-sont-propres-a-chacun-une-alerte'); },
    },
    {
      icone: '🤫',
      get titre() { return t('ecran.vitrine.le-silence-est-un-signal'); },
      get texte() { return t('ecran.vitrine.la-personne-dont-on-n-entend-plus-parler'); },
    },
    {
      icone: '📝',
      get titre() { return t('ecran.vitrine.des-questions-qui-s-adaptent'); },
      get texte() { return t('ecran.vitrine.la-relance-n-apparait-que-si-la-reponse'); },
    },
    {
      icone: '📹',
      get titre() { return t('ecran.vitrine.un-appel-quand-il-faut'); },
      get texte() { return t('ecran.vitrine.audio-ou-video-entre-l-equipe-la-personne'); },
    },
    {
      icone: '📵',
      get titre() { return t('ecran.vitrine.le-reseau-peut-manquer'); },
      get texte() { return t('ecran.vitrine.une-mesure-prise-sans-couverture-est-gardee'); },
    },
    {
      icone: '🔐',
      get titre() { return t('ecran.vitrine.un-mot-de-passe-ne-suffit-pas'); },
      get texte() { return t('ecran.vitrine.un-code-a-six-chiffres-s-ajoute-au-mot'); },
    },
    {
      icone: '💬',
      get titre() { return t('ecran.vitrine.un-guide-qui-refuse-de-deviner'); },
      get texte() { return t('ecran.vitrine.une-question-sur-l-application-recoit'); },
    },
    {
      icone: '🏠',
      get titre() { return t('ecran.vitrine.le-modele-reste-dans-le-parc'); },
      get texte() { return t('ecran.vitrine.l-aide-a-l-interpretation-tourne-par-defaut'); },
    },
  ] as const))(this.t);

  protected readonly personnes = ((t) => ([
    {
      get role() { return t('ecran.vitrine.la-personne-suivie'); },
      get phrase() { return t('ecran.vitrine.qu-est-ce-que-j-ai-a-faire-aujourd-hui'); },
      get texte() { return t('ecran.vitrine.une-action-a-la-fois-en-gros-caracteres-ni'); },
    },
    {
      get role() { return t('ecran.vitrine.le-proche-aidant'); },
      get phrase() { return t('ecran.vitrine.est-ce-que-tout-va-bien-chez-elle'); },
      get texte() { return t('ecran.vitrine.il-voit-ce-qu-elle-a-autorise-et-rien-de-plus'); },
    },
    {
      role: "L'intervenante",
      get phrase() { return t('ecran.vitrine.qui-dois-je-rappeler-d-abord'); },
      get texte() { return t('ecran.vitrine.sa-file-du-jour-ordonnee-par-ce-qui-presse'); },
    },
    {
      get role() { return t('ecran.vitrine.le-pilote-clinique'); },
      get phrase() { return t('ecran.vitrine.est-ce-que-ce-protocole-fonctionne'); },
      get texte() { return t('ecran.vitrine.il-regle-les-parametres-suivis-les-seuils'); },
    },
    {
      get role() { return t('ecran.vitrine.le-magasinier'); },
      get phrase() { return t('ecran.vitrine.ou-est-cet-appareil-et-depuis-quand'); },
      get texte() { return t('ecran.vitrine.l-inventaire-les-attributions-la-desinfection'); },
    },
  ] as const))(this.t);

  protected readonly garanties = ((t) => ([
    {
      get titre() { return t('ecran.vitrine.chaque-etablissement-est-chez-lui'); },
      get texte() { return t('ecran.vitrine.les-donnees-d-un-etablissement-ne-sortent-pas'); },
    },
    {
      get titre() { return t('ecran.vitrine.c-est-la-personne-qui-decide'); },
      get texte() { return t('ecran.vitrine.elle-voit-qui-accede-a-son-dossier'); },
    },
    {
      get titre() { return t('ecran.vitrine.rien-ne-disparait-en-silence'); },
      get texte() { return t('ecran.vitrine.une-note-d-intervention-ne-s-efface-pas'); },
    },
    {
      get titre() { return t('ecran.vitrine.le-produit-est-eprouve-pas-seulement-ecrit'); },
      get texte() { return t('ecran.vitrine.mille-soixante-seize-essais-automatises-dont'); },
    },
  ] as const))(this.t);

  constructor() {
    void this.chargerLesChapitres();
  }

  protected allerA(film: HTMLVideoElement, seconde: number): void {
    film.currentTime = seconde;
    void film.play();
  }

  protected formater(secondes: number): string {
    const minutes = Math.floor(secondes / 60);
    return `${minutes}:${String(Math.floor(secondes % 60)).padStart(2, '0')}`;
  }

  /** Rien ne s'affiche si le fichier manque : des chapitres inventés seraient pires qu'aucun. */
  protected dureeConnue(_evenement: Event): void {
    // La durée n'est pas exploitée pour l'instant ; l'événement sert d'accroche si elle le devient.
  }

  private async chargerLesChapitres(): Promise<void> {
    try {
      const reponse = await fetch('assets/chapitres.json', { cache: 'no-store' });
      if (reponse.ok) {
        this.chapitresCharges.set((await reponse.json()) as Chapitre[]);
        this.retrouverLAncre();
      }
    } catch {
      // Sans chapitres, la vidéo reste regardable.
    }
  }

  /**
   * Rejoue la navigation par ancre une fois les chapitres rendus.
   *
   * <p>Les quatre-vingt-cinq chapitres arrivent après le premier rendu, et ils s'insèrent
   * <strong>au-dessus</strong> de « Pour qui » et de « Confiance ». Le routeur avait déjà défilé
   * vers la bonne position ; ces quelques milliers de pixels l'ont ensuite rendue fausse, et l'on
   * atterrissait cinq mille pixels avant la section demandée.
   *
   * <p>Réserver la place aurait été plus élégant, mais on ne connaît pas le nombre de chapitres
   * avant de les avoir lus. Redéfiler quand la page a fini de grandir est la réponse honnête.
   */
  private retrouverLAncre(): void {
    const ancre = this.routeur.parseUrl(this.routeur.url).fragment;
    if (!ancre) {
      return;
    }
    // Au rendu suivant : le signal vient d'être posé, le gabarit n'a pas encore grandi.
    afterNextRender(() => this.defilement.scrollToAnchor(ancre), { injector: this.injecteur });
  }
}
