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
            <span class="marque__sigle" aria-hidden="true">VT</span>
            <span class="marque__nom">
              <strong>VINA&nbsp;TÉLÉSOIN</strong>
              <span>Soins virtuels à domicile</span>
            </span>
          </span>

          <nav class="entete__nav" aria-label="Sections de la page">
            <a [routerLink]="[]" fragment="produit">Le produit</a>
            <a [routerLink]="[]" fragment="demonstration">Démonstration</a>
            <a [routerLink]="[]" fragment="pour-qui">Pour qui</a>
            <a [routerLink]="[]" fragment="confiance">Confiance</a>
          </nav>

          @if (estConnecte()) {
            <a class="ts-bouton ts-bouton--principal" routerLink="/accueil">Ouvrir l'application</a>
          } @else {
            <a class="ts-bouton ts-bouton--principal" routerLink="/connexion">Se connecter</a>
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
            <p class="surtitre">Télésurveillance et soins virtuels</p>
            <h1>Suivre quelqu'un chez lui, sans lui demander de devenir informaticien.</h1>
            <p class="chapeau">
              Les mesures arrivent seules depuis ses appareils. L'équipe voit ce qui change, et
              seulement ce qui change. La personne, elle, voit une chose à faire à la fois.
            </p>
            <div class="heros__actions">
              <a class="ts-bouton ts-bouton--principal ts-bouton--grand" [routerLink]="[]" fragment="demonstration">
                Voir la démonstration
              </a>
              <a class="ts-bouton ts-bouton--grand" routerLink="/connexion">Essayer</a>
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
          <h2>Ce que fait le produit</h2>
          <p class="section__chapeau">
            Un suivi à domicile tient à trois choses : que les mesures arrivent, que l'écart se voie,
            et que la conversation reste possible. Le reste est du confort.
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
          <h2>La démonstration</h2>
          <p class="section__chapeau">
            Ce film n'est pas une maquette. C'est une suite de scénarios d'essai exécutés contre le
            produit complet : un usager est inscrit, un protocole réglé, un appareil installé ; il
            transmet une mesure anormale, l'alerte apparaît, l'équipe appelle la personne en vidéo.
            Le film montre ensuite le second facteur inscrit pour de bon, le guide d'usage qui
            refuse une question de soin, et les écrans qui font tourner la plateforme au quotidien.
            <strong>Si le produit régresse, ces scénarios échouent</strong> et le film ne
            s'assemble pas.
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
                label="Commentaire en français"
              />
              Votre navigateur ne peut pas lire cette vidéo.
              <a href="assets/demonstration.mp4">La télécharger</a>.
            </video>
            <figcaption>
              Enregistré sans montage : les temps d'attente sont ceux du produit. Le commentaire
              est parlé et sous-titré ; la transcription complète figure dans les chapitres
              ci-dessous.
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
          <h2>Pour qui</h2>
          <p class="section__chapeau">
            Cinq métiers, cinq écrans différents. Personne ne voit l'application d'un autre — et
            personne ne se voit proposer une action qui lui sera refusée.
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
          <h2>Ce qui fonde la confiance</h2>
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
          <h2>Ouvrir l'application</h2>
          <p>
            L'environnement de démonstration porte un compte par métier. Les identifiants sont
            proposés sur l'écran de connexion.
          </p>
          <a class="ts-bouton ts-bouton--principal ts-bouton--grand" routerLink="/connexion">
            Se connecter
          </a>
        </section>
      </div>

      <footer class="pied">
        <p>VINA IT Solution — soins virtuels et télésurveillance en soutien à domicile.</p>
      </footer>
    </div>
  `,
  styleUrl: './vitrine.css',
})
export class Vitrine {
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly routeur = inject(Router);
  private readonly defilement = inject(ViewportScroller);
  private readonly injecteur = inject(Injector);

  protected readonly estConnecte = computed(() => this.contexte.utilisateur() !== null);

  private readonly chapitresCharges = signal<readonly Chapitre[]>([]);
  protected readonly chapitres = this.chapitresCharges.asReadonly();

  protected readonly fonctions = [
    {
      icone: '📈',
      titre: 'Les mesures arrivent seules',
      texte:
        "Balance, oxymètre, tensiomètre, glucomètre : l'appareil transmet, la mesure se range au " +
        "dossier. La personne n'a rien à recopier, et rien à ouvrir.",
    },
    {
      icone: '🔔',
      titre: "Seul l'écart remonte",
      texte:
        "Les seuils sont propres à chacun. Une alerte affiche la valeur et le seuil qui " +
        "s'appliquait ce jour-là — sans quoi on relit un chiffre sans savoir ce qu'on attendait.",
    },
    {
      icone: '🤫',
      titre: 'Le silence est un signal',
      texte:
        "La personne dont on n'entend plus parler ne déclenche rien, précisément parce qu'elle ne " +
        'transmet plus. La cohorte la montre quand même.',
    },
    {
      icone: '📝',
      titre: 'Des questions qui s’adaptent',
      texte:
        "La relance n'apparaît que si la réponse l'appelle. Poser vingt questions identiques à " +
        "tout le monde est le meilleur moyen qu'aucune ne soit remplie.",
    },
    {
      icone: '📹',
      titre: 'Un appel, quand il faut',
      texte:
        "Audio ou vidéo, entre l'équipe, la personne et ses proches. Aucun appel n'est jamais " +
        "enregistré : ce n'est pas un réglage, c'est une propriété du produit.",
    },
    {
      icone: '📵',
      titre: 'Le réseau peut manquer',
      texte:
        "Une mesure prise sans couverture est gardée sur le téléphone et repart plus tard, avec " +
        "son heure réelle de prise. Sinon un relevé du mardi compterait pour le jeudi.",
    },
    {
      icone: '🔐',
      titre: 'Un mot de passe ne suffit pas',
      texte:
        "Un code à six chiffres s'ajoute au mot de passe, lu sur le téléphone, sans réseau. " +
        "Chacun l'inscrit pour lui-même ; une administration ne peut que le retirer, et ce geste " +
        'est journalisé.',
    },
    {
      icone: '💬',
      titre: 'Un guide qui refuse de deviner',
      texte:
        "Une question sur l'application reçoit une réponse tirée du mode d'emploi, avec sa " +
        'source. Une question de soin reçoit un refus : un mode d’emploi ne donne pas d’avis ' +
        'clinique.',
    },
    {
      icone: '🏠',
      titre: 'Le modèle reste dans le parc',
      texte:
        "L'aide à l'interprétation tourne par défaut sur un modèle local : rien ne sort de " +
        "l'établissement. Un modèle distant se configure, et chaque personne peut encore le " +
        'refuser pour elle.',
    },
  ] as const;

  protected readonly personnes = [
    {
      role: 'La personne suivie',
      phrase: "Qu'est-ce que j'ai à faire aujourd'hui ?",
      texte:
        'Une action à la fois, en gros caractères. Ni alerte, ni seuil, ni courbe : rien qui ' +
        "inquiète sans l'expliquer.",
    },
    {
      role: 'Le proche aidant',
      phrase: 'Est-ce que tout va bien chez elle ?',
      texte:
        "Il voit ce qu'elle a autorisé, et rien de plus. Elle peut le retirer elle-même, à tout " +
        'moment.',
    },
    {
      role: "L'intervenante",
      phrase: "Qui dois-je rappeler d'abord ?",
      texte:
        'Sa file du jour, ordonnée par ce qui presse. Le dossier complet est à un clic, ' +
        "l'intervention se documente sur place.",
    },
    {
      role: 'Le pilote clinique',
      phrase: 'Est-ce que ce protocole fonctionne ?',
      texte:
        'Il règle les paramètres suivis, les seuils, les questionnaires, et lit ce que la ' +
        'plateforme sert réellement à faire.',
    },
    {
      role: 'Le magasinier',
      phrase: 'Où est cet appareil, et depuis quand ?',
      texte:
        "L'inventaire, les attributions, la désinfection. Un appareil ne revient jamais du " +
        'domicile au stock sans passer par là.',
    },
  ] as const;

  protected readonly garanties = [
    {
      titre: 'Chaque établissement est chez lui',
      texte:
        "Les données d'un établissement ne sortent pas du sien. L'appartenance vient du compte, " +
        'jamais de la requête : personne ne choisit son établissement en se connectant.',
    },
    {
      titre: "C'est la personne qui décide",
      texte:
        'Elle voit qui accède à son dossier et le retire elle-même, avec un motif consigné. Le ' +
        'retrait prend effet à la requête suivante.',
    },
    {
      titre: 'Rien ne disparaît en silence',
      texte:
        "Une note d'intervention ne s'efface pas : une correction est une nouvelle ligne qui " +
        "désigne la précédente. Ce qui était su au moment de la décision reste lisible.",
    },
    {
      titre: 'Le produit est éprouvé, pas seulement écrit',
      texte:
        "Mille soixante-seize essais automatisés, dont l'accessibilité de chaque écran, sa mise " +
        'en page à quatre largeurs, et un balayage qui vérifie que rien n’est proposé qui serait ' +
        'refusé.',
    },
  ] as const;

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
