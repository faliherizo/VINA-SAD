import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { EcransOuverts } from '../../noyau/ecrans-ouverts';

/** Un espace de travail, tel qu'il est présenté à qui y a droit. */
interface Espace {
  readonly titre: string;
  readonly description: string;
  readonly chemin: string;
  readonly roles: readonly Role[];
}

/**
 * Accueil : oriente chacun vers son espace.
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
  imports: [RouterLink],
  template: `
    <section class="entete">
      <h1>Bonjour</h1>
      <p class="sous-titre">{{ presentation() }}</p>
    </section>

    @if (espacesAccessibles().length === 0) {
      <div class="ts-carte ts-etat-vide">
        <strong>Aucun espace ne vous est ouvert</strong>
        <span>
          Votre compte n'a pas encore reçu d'habilitation. Adressez-vous à la personne qui vous a
          inscrit : c'est elle qui peut vous en accorder une.
        </span>
      </div>
    } @else {
      <nav class="espaces" aria-label="Vos espaces">
        @for (espace of espacesAccessibles(); track espace.chemin) {
          <a class="ts-carte espace" [routerLink]="espace.chemin">
            <strong>{{ espace.titre }}</strong>
            <span>{{ espace.description }}</span>
          </a>
        }
      </nav>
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

  private readonly espaces: readonly Espace[] = [
    {
      titre: 'Ma journée',
      description: 'Les alertes à traiter, les tâches du jour et la cohorte suivie.',
      chemin: '/tableau-bord',
      roles: ['ROLE_TS_INTERVENANT'],
    },
    {
      titre: 'Pilotage clinique',
      description: 'Protocoles, questionnaires, contenu éducatif et rapports.',
      chemin: '/protocoles',
      roles: ['ROLE_TS_PILOTAGE'],
    },
    {
      titre: 'Inscription au suivi',
      description:
        "Inscrire une personne à la main, rapatrier son identité du dossier clinique, "
        + 'ou importer un fichier.',
      // Vers le registre, non vers la cohorte : celle-ci liste les personnes *déjà* inscrites, et
      // c'est là que l'accueil envoyait l'agent d'inscription — devant le résultat de son travail
      // plutôt que devant l'outil qui le fait.
      chemin: '/registre-usagers',
      roles: ['ROLE_TS_INSCRIPTION'],
    },
    {
      titre: "Parc d'appareils",
      description: 'Inventaire, attribution, récupération et désinfection.',
      chemin: '/parc',
      roles: ['ROLE_TS_PARC'],
    },
    {
      titre: 'Objets connectés',
      description: 'Modèles pris en charge, appairages et diagnostic des trames.',
      chemin: '/objets-connectes',
      roles: ['ROLE_TS_PARC', 'ROLE_TS_INTERVENANT'],
    },
    {
      titre: 'Extraction des données',
      description: "Jeux de données d'évaluation et dictionnaire.",
      chemin: '/extraction',
      roles: ['ROLE_TS_EXTRACTION'],
    },
    {
      // Première carte pour l'usagère, et seule carte qu'elle voit : l'accueil ne lui proposait
      // rien du tout, alors que tout le reste de la plateforme existe pour son suivi.
      titre: 'Mon suivi',
      description:
        'Vos mesures à prendre, vos fiches, vos messages, et un assistant qui répond à vos '
        + 'questions ou les transmet à votre équipe.',
      chemin: '/mon-suivi',
      roles: ['ROLE_TS_USAGER'],
    },
    {
      titre: 'Les personnes que j’accompagne',
      description: 'Ce que vous pouvez consulter, et pour qui vous pouvez transmettre.',
      chemin: '/mes-acces',
      roles: ['ROLE_TS_PROCHE', 'ROLE_TS_MILIEU_VIE'],
    },
    {
      // ADR-0047 : la personne d'un partenaire n'a que son portail.
      titre: 'Portail partenaire',
      description: 'Les demandes que l’établissement vous oriente, vos mandats, vos échanges et vos avis.',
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
      return 'Vous n’êtes pas identifié.';
    }
    const espaces = this.espacesAccessibles();
    return espaces.length === 1
      ? `${utilisateur.nomAffichage} — ${espaces[0].description}`
      : `${utilisateur.nomAffichage}, voici ce qui vous est ouvert.`;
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
