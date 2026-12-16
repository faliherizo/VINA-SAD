import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { EcransOuverts } from '../../noyau/ecrans-ouverts';
import { libellesDeLEcran } from '../../noyau/libelles';
import { CleDeLAccueil, LIBELLES_DE_L_ACCUEIL } from './libelles-de-l-accueil';
import { MaJournee } from './ma-journee';
import { TableauDeCoordination } from './tableau-de-coordination';

/** Un espace de travail, tel qu'il est présenté à qui y a droit; titre et description sont des clés (ADR-0108). */
interface Espace {
  readonly titre: CleDeLAccueil;
  readonly description: CleDeLAccueil;
  readonly chemin: string;
  readonly roles: readonly Role[];
}

/** Ce que l'accueil montre : la journée de l'intervenante, le tableau de la coordination, ou les espaces. */
export type VarianteDeLAccueil = 'journee' | 'coordination' | 'espaces';

/**
 * Accueil : oriente chacun vers son espace.
 *
 * <p>Accueil par rôle (US-573, maquette E01; ADR-0181, note 6) : l'intervenante ouvre sur « Ma journée », la
 * coordination sur le tableau de coordination — la page que la rubrique « Ma journée » / « Coordination » du rail
 * désigne (`noyau/rubriques.ts`), choisie selon les mêmes rôles que son libellé. Les autres publics gardent la
 * liste de leurs espaces.
 *
 * <p>Huit rôles cohabitent dans la plateforme, et jusqu'ici tous atterrissaient sur le tableau de
 * bord — écran conçu pour une intervenante. Un proche aidant y voyait une file d'alertes vide et
 * une navigation dont aucune entrée ne lui était accessible : l'application lui paraissait cassée
 * alors qu'elle refusait simplement des accès qu'il n'avait pas.
 *
 * <p>Deux règles gouvernent cet écran :
 *
 * <ul>
 *   <li><strong>redirection immédiate quand il n'y a qu'un espace</strong>. Un usager n'a rien à
 *       choisir : lui présenter un menu d'un seul élément est une étape de plus, pas une clarté de
 *       plus ;</li>
 *   <li><strong>aucun espace inaccessible n'est montré</strong>, même grisé. Afficher ce qu'on ne
 *       peut pas ouvrir enseigne à ignorer l'interface.</li>
 * </ul>
 */
@Component({
  selector: 'ts-accueil',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, MaJournee, TableauDeCoordination],
  template: `
    @switch (variante()) {
      @case ('journee') {
        <ts-ma-journee />
      }
      @case ('coordination') {
        <ts-tableau-de-coordination />
      }
      @default {
        <section class="entete">
          <h1>{{ t('ecran.accueil.titre') }}</h1>
          <p class="sous-titre">{{ presentation() }}</p>
        </section>

        @if (espacesAccessibles().length === 0) {
          <div class="ts-carte ts-etat-vide">
            <strong>{{ t('ecran.accueil.aucun-espace') }}</strong>
            <span>{{ t('ecran.accueil.aucun-espace.precision') }}</span>
          </div>
        } @else {
          <nav class="espaces" [attr.aria-label]="t('ecran.accueil.espaces')">
            @for (espace of espacesAccessibles(); track espace.chemin) {
              <a class="ts-carte espace" [routerLink]="espace.chemin">
                <strong>{{ t(espace.titre) }}</strong>
                <span>{{ t(espace.description) }}</span>
              </a>
            }
          </nav>
        }
      }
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
      max-width: 60ch;
    }

    .espaces {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(16rem, 100%), 1fr));
      gap: var(--ts-espace-3);
    }

    .espace {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-5);
      color: inherit;
      text-decoration: none;
      /* Cible confortable : cet écran est le premier que voit un proche aidant âgé. */
      min-height: 44px;
    }

    .espace:hover {
      border-color: var(--ts-accent);
    }

    .espace span {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }
  `,
})
export class Accueil {
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly routeur = inject(Router);
  private readonly ecransOuverts = inject(EcransOuverts);
  protected readonly t = libellesDeLEcran(LIBELLES_DE_L_ACCUEIL);

  private readonly espaces: readonly Espace[] = [
    {
      titre: 'ecran.accueil.espace.ma-journee.titre',
      description: 'ecran.accueil.espace.ma-journee.description',
      chemin: '/tableau-bord',
      roles: ['ROLE_TS_INTERVENANT'],
    },
    {
      titre: 'ecran.accueil.espace.pilotage.titre',
      description: 'ecran.accueil.espace.pilotage.description',
      chemin: '/protocoles',
      roles: ['ROLE_TS_PILOTAGE'],
    },
    {
      titre: 'ecran.accueil.espace.inscription.titre',
      description: 'ecran.accueil.espace.inscription.description',
      // Vers le registre, non vers la cohorte : celle-ci liste les personnes *déjà* inscrites, et
      // c'est là que l'accueil envoyait l'agent d'inscription — devant le résultat de son travail
      // plutôt que devant l'outil qui le fait.
      chemin: '/registre-usagers',
      roles: ['ROLE_TS_INSCRIPTION'],
    },
    {
      titre: 'ecran.accueil.espace.parc.titre',
      description: 'ecran.accueil.espace.parc.description',
      chemin: '/parc',
      roles: ['ROLE_TS_PARC'],
    },
    {
      titre: 'ecran.accueil.espace.objets-connectes.titre',
      description: 'ecran.accueil.espace.objets-connectes.description',
      chemin: '/objets-connectes',
      roles: ['ROLE_TS_PARC', 'ROLE_TS_INTERVENANT'],
    },
    {
      titre: 'ecran.accueil.espace.extraction.titre',
      description: 'ecran.accueil.espace.extraction.description',
      chemin: '/extraction',
      roles: ['ROLE_TS_EXTRACTION'],
    },
    {
      // US-635 (ADR-0240) : l'administration voit son espace, non une carte d'un autre profil que ses écrans ouvrent.
      titre: 'ecran.accueil.espace.administration.titre',
      description: 'ecran.accueil.espace.administration.description',
      chemin: '/administration',
      roles: ['ROLE_TS_ADMINISTRATION'],
    },
    {
      // US-628 : l'exploitant lisait « Aucun espace ne vous est ouvert » alors que ses écrans lui étaient offerts.
      titre: 'ecran.accueil.espace.exploitation.titre',
      description: 'ecran.accueil.espace.exploitation.description',
      chemin: '/exploitation',
      roles: ['ROLE_TS_SUPER_ADMIN'],
    },
    {
      // Première carte pour l'usagère, et seule carte qu'elle voit : l'accueil ne lui proposait
      // rien du tout, alors que tout le reste de la plateforme existe pour son suivi.
      titre: 'ecran.accueil.espace.mon-suivi.titre',
      description: 'ecran.accueil.espace.mon-suivi.description',
      chemin: '/mon-suivi',
      roles: ['ROLE_TS_USAGER'],
    },
    {
      titre: 'ecran.accueil.espace.mes-acces.titre',
      description: 'ecran.accueil.espace.mes-acces.description',
      chemin: '/mes-acces',
      roles: ['ROLE_TS_PROCHE', 'ROLE_TS_MILIEU_VIE'],
    },
    {
      // ADR-0047 : la personne d'un partenaire n'a que son portail.
      titre: 'ecran.accueil.espace.portail-partenaire.titre',
      description: 'ecran.accueil.espace.portail-partenaire.description',
      chemin: '/portail-partenaire',
      roles: ['ROLE_TS_PARTENAIRE'],
    },
  ];

  /**
   * Espaces à présenter, sous la décision du serveur (DYN-09, FONC-T06).
   *
   * <p>Une carte dont le serveur ferme l'écran — module désactivé, permission absente — n'est pas
   * montrée : elle conduirait à « Fonction non offerte ». Pour le reste, le rôle oriente chacun vers
   * <em>son</em> espace, comme avant. Une personne qui ne porte aucun de ces rôles — son rôle
   * personnalisé lui ouvre des écrans par permission — voit les espaces que le serveur lui ouvre,
   * plutôt qu'un « aucun espace » démenti par son propre menu.
   */
  /** La même règle que le libellé de la rubrique (`NavigationOfferte`) : l'intervenante d'abord, puis la coordination. */
  protected readonly variante = computed<VarianteDeLAccueil>(() => {
    this.contexte.utilisateur();
    if (this.contexte.possedeUnDes('ROLE_TS_INTERVENANT')) {
      return 'journee';
    }
    return this.contexte.possedeUnDes('ROLE_TS_PILOTAGE') ? 'coordination' : 'espaces';
  });

  protected readonly espacesAccessibles = computed(() => {
    const nonFermes = this.espaces.filter((espace) => this.ecransOuverts.ouvertParLeServeur(espace.chemin) !== false);
    const parRole = nonFermes.filter((espace) => this.contexte.possedeUnDes(...espace.roles));
    if (parRole.length > 0) {
      return parRole;
    }
    return nonFermes.filter((espace) => this.ecransOuverts.ouvertParLeServeur(espace.chemin) === true);
  });

  protected readonly presentation = computed(() => {
    const utilisateur = this.contexte.utilisateur();
    if (!utilisateur) {
      return this.t('ecran.accueil.non-identifie');
    }
    const espaces = this.espacesAccessibles();
    return espaces.length === 1
      ? this.t('ecran.accueil.un-espace', { nom: utilisateur.nomAffichage, description: this.t(espaces[0].description) })
      : this.t('ecran.accueil.plusieurs-espaces', { nom: utilisateur.nomAffichage });
  });

  constructor() {
    // Un usager n'a rien à choisir : son espace est le seul qui le concerne, et l'y conduire
    // directement lui épargne une page qui ne lui apprendrait rien.
    const utilisateur = this.contexte.utilisateur();
    if (utilisateur && this.contexte.possedeUnDes('ROLE_TS_USAGER')) {
      void this.routeur.navigate(['/mon-espace', utilisateur.identifiant]);
    }
  }
}
