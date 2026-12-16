/**
 * Rubriques de la coquille (US-568, ADR-0181) : l'organisation du rail de navigation selon la maquette du
 * SAD (§ 3), posée sur le plan de navigation sans le remplacer.
 *
 * <p>Le plan dit <strong>ce qui existe</strong> et le serveur (`/api/navigation`) <strong>ce qui est
 * offert</strong>; ce fichier ne dit que <strong>où on le range</strong>. Une rubrique n'a pas de droits à
 * elle : elle apparaît dès qu'une de ses destinations est offerte, et disparaît avec la dernière. C'est ce qui
 * garde le serveur maître de l'offre — un module retiré vide la rubrique sans qu'on touche à ce fichier.
 */

/**
 * Où la coquille présente une rubrique : dans le rail, en bas du rail, dans le panneau du compte, ou dans la barre
 * supérieure (l'entrée « Messages », US-580), hors du rail.
 */
export type PlaceDeLaRubrique = 'rail' | 'administration' | 'compte' | 'barre';

export interface Rubrique {
  /** Nom stable : il forme la clé de son libellé (`coquille.rubrique.<cle>`) et l'adresse de sa page. */
  readonly cle: string;
  readonly place: PlaceDeLaRubrique;
  /** Chemins du plan rangés ici, dans l'ordre où la rubrique les présente. */
  readonly chemins: readonly string[];
  /**
   * Page propre de la rubrique, ouverte à toute personne connectée : la rubrique s'affiche alors même sans
   * destination offerte. Sans elle, la rubrique mène à sa destination unique, ou à sa page d'atterrissage.
   */
  readonly atterrissage?: string;
  /** Adresses hors plan qui relèvent de la rubrique (l'espace d'un usager, ouvert depuis la recherche). */
  readonly prefixes?: readonly string[];
  /**
   * L'adresse où la rubrique s'ouvre quand la destination `si` est offerte, plutôt que sur sa page d'atterrissage :
   * les indicateurs s'ouvrent sur les cibles de Santé Québec (US-579), qui se lisent sous la permission des rapports.
   */
  readonly ouverture?: { readonly chemin: string; readonly si: string };
}

/**
 * Le rangement, rubrique par rubrique.
 *
 * <p>Au plus sept rubriques dans le rail pour un même rôle : la plus chargée, la coordination, en voit sept
 * (de « Coordination » à « Indicateurs »). Les fonctions rares — paramétrage, outils cliniques, équipement,
 * exploitation — vont à « Administration », en bas du rail; ce qu'on vient lire plutôt que faire
 * (« Nouveautés », « Demandes de soutien ») va au panneau du compte. Les messages et les avis vont à l'entrée
 * « Messages » de la barre supérieure (US-580, maquette E16 : « rail sans entrée active »), qui suit la personne sur
 * tout écran : les ranger aussi dans le rail aurait offert deux chemins vers la même page.
 */
export const RUBRIQUES: readonly Rubrique[] = [
  {
    // Libellée selon le rôle : « Ma journée », « Coordination » ou « Accueil » (voir libelleDeLaJournee).
    cle: 'journee',
    place: 'rail',
    atterrissage: '/accueil',
    chemins: ['/mon-suivi', '/mes-acces', '/tableau-bord', '/taches', '/signatures', '/interpretations'],
  },
  {
    cle: 'demandes',
    place: 'rail',
    chemins: ['/demandes', '/listes-d-attente'],
  },
  {
    cle: 'usagers',
    place: 'rail',
    chemins: [
      '/registre-usagers',
      '/cohorte',
      '/plans-d-intervention',
      '/consentements',
      '/objets-connectes',
      '/integration',
      '/doublons-d-usagers',
      '/demandes-d-acces-au-portail',
      '/imports-rsipa',
    ],
    prefixes: ['/usagers/'],
  },
  {
    cle: 'agenda',
    place: 'rail',
    chemins: [
      '/agenda',
      '/mon-horaire',
      '/disponibilites-de-l-equipe',
      '/horaires',
      '/routes',
      '/continuite',
      // US-576 : décidés depuis l'onglet « Continuité » de la page des horaires, des charges et de la continuité (E10).
      '/changements-de-situation',
      '/charge-de-travail',
      '/charges-de-cas',
    ],
  },
  {
    cle: 'services-rendus',
    place: 'rail',
    chemins: [
      '/services-rendus',
      '/suivi-des-interventions',
      '/factures-des-prestataires',
      '/formats-de-factures',
      '/faits-iclsc',
    ],
  },
  {
    cle: 'partenaires',
    place: 'rail',
    chemins: ['/portail-partenaire', '/partenaires', '/mandats-partenaires'],
  },
  {
    cle: 'indicateurs',
    place: 'rail',
    ouverture: { chemin: '/rapports/cibles', si: '/rapports' },
    chemins: [
      '/utilisation',
      '/rapports',
      '/tableaux-de-bord',
      '/constructeur-de-rapports',
      '/extraction',
      '/dictionnaire-de-donnees',
    ],
  },
  {
    cle: 'administration',
    place: 'administration',
    // US-579 : le paramétrage sorti d'un écran transversal (types et gabarits de plan) a son adresse sous « /parametrage/ ».
    prefixes: ['/parametrage/'],
    chemins: [
      '/organisation',
      '/rattachements',
      '/protocoles',
      '/questionnaires',
      '/horaire-des-rappels',
      '/dictionnaire-des-interventions',
      '/parc',
      '/console-objets',
      '/interfaces',
      // ADR-0204 : l'espace de super-administration de l'établissement, en tête de ce qu'administre l'établissement.
      '/super-administration',
      '/facturation-des-usagers',
      '/administration',
      '/roles',
      '/journal',
      '/parametres',
      '/parametres-locaux',
      '/referentiels',
      '/libelles-de-l-interface',
      '/import-de-demarrage',
      '/cycles-de-vie',
      '/regles-de-consignation',
      '/signatures/regles',
      '/parametrage/types-de-plan',
      '/regles-des-types-de-partenaires',
      '/clients-externes',
      '/donnees',
      '/conservation',
      '/destructions',
      '/gouvernance-ia',
      '/evenements-de-securite',
      '/soutien',
      '/exploitation',
      '/exploitation/vue-d-ensemble',
      '/exploitation/facturation-des-usagers',
      '/exploitation/modeles-de-parametrage',
      '/exploitation/modules',
      '/exploitation/notes-de-version',
      '/exploitation/travaux-planifies',
      '/exploitation/jours-feries',
      '/exploitation/incidents',
      '/exploitation/tentatives-sur-compte-inconnu',
      '/exploitation/journal',
      '/exploitation/billetterie',
      '/exploitation/evenements-de-securite',
      '/exploitation/destructions',
      '/exploitation/soutien',
      '/exploitation/lecture-analytique',
    ],
  },
  {
    cle: 'a-propos',
    place: 'compte',
    chemins: ['/nouveautes', '/demandes-de-soutien'],
  },
  {
    // US-580 : la page « Messages » (/messages, les avis) et les deux écrans qu'elle réunit, à leur adresse.
    cle: 'messages',
    place: 'barre',
    atterrissage: '/messages',
    chemins: ['/echanges', '/messagerie'],
  },
];

/** Préfixe des pages d'atterrissage : `/rubriques/<cle>`. */
export const ADRESSE_DES_RUBRIQUES = '/rubriques/';

/** Une destination offerte, avec les libellés qu'elle affiche. */
export interface DestinationOfferte {
  readonly chemin: string;
  readonly libelle: string;
  readonly precision: string;
  /** Le groupe du plan d'où elle vient : il sous-titre la page d'atterrissage d'une rubrique hétérogène. */
  readonly groupe: string;
}

/** Une rubrique telle que la coquille la montre. */
export interface RubriqueOfferte {
  readonly cle: string;
  readonly place: PlaceDeLaRubrique;
  readonly libelle: string;
  readonly precision: string;
  /** Où mène son entrée du rail. */
  readonly lien: string;
  readonly destinations: readonly DestinationOfferte[];
  readonly prefixes: readonly string[];
}

/** Le libellé et la précision d'une rubrique, servis par les libellés de l'interface. */
export type LibellesDUneRubrique = (cle: string) => { readonly libelle: string; readonly precision: string };

/**
 * Les rubriques offertes, dans l'ordre du rangement : une rubrique sans destination offerte disparaît, sauf
 * si elle a sa propre page.
 */
export function composerLesRubriques(
  offertes: readonly DestinationOfferte[],
  libelles: LibellesDUneRubrique,
): readonly RubriqueOfferte[] {
  const parChemin = new Map(offertes.map((destination) => [destination.chemin, destination]));
  return RUBRIQUES.flatMap((rubrique) => {
    const destinations = rubrique.chemins.flatMap((chemin) => parChemin.get(chemin) ?? []);
    if (destinations.length === 0 && rubrique.atterrissage === undefined) {
      return [];
    }
    return [{ ...libelles(rubrique.cle), cle: rubrique.cle, place: rubrique.place, lien: lienDe(rubrique, destinations),
      destinations, prefixes: rubrique.prefixes ?? [] }];
  });
}

/**
 * Une destination unique s'ouvre directement : une page d'atterrissage d'un seul lien ne ferait qu'un détour. Une
 * rubrique qui déclare son ouverture s'ouvre là quand sa condition est offerte.
 */
function lienDe(rubrique: Rubrique, destinations: readonly DestinationOfferte[]): string {
  if (rubrique.atterrissage !== undefined) {
    return rubrique.atterrissage;
  }
  const ouverture = rubrique.ouverture;
  if (ouverture !== undefined && destinations.some((destination) => destination.chemin === ouverture.si)) {
    return ouverture.chemin;
  }
  return destinations.length === 1 ? destinations[0].chemin : ADRESSE_DES_RUBRIQUES + rubrique.cle;
}

/** Le chemin d'une adresse, sans paramètres ni fragment. */
export function cheminDe(adresse: string): string {
  return adresse.split(/[?#]/)[0] ?? '';
}

/**
 * La rubrique où mène une adresse : sa page propre, sa page d'atterrissage, une de ses destinations (ou un
 * sous-chemin), ou un de ses préfixes hors plan. La destination la plus longue l'emporte :
 * « /signatures/regles » relève de l'administration, non de « /signatures ».
 */
export function rubriqueDeLAdresse(adresse: string, rubriques: readonly RubriqueOfferte[]): RubriqueOfferte | null {
  const chemin = cheminDe(adresse);
  let retenue: RubriqueOfferte | null = null;
  let longueur = -1;
  for (const rubrique of rubriques) {
    for (const candidat of [rubrique.lien, ...rubrique.destinations.map((destination) => destination.chemin)]) {
      const couvre = chemin === candidat || chemin.startsWith(candidat + '/');
      if (couvre && candidat.length > longueur) {
        retenue = rubrique;
        longueur = candidat.length;
      }
    }
  }
  return retenue ?? rubriques.find((rubrique) => rubrique.prefixes.some((prefixe) => chemin.startsWith(prefixe))) ?? null;
}

/** Un maillon du fil d'Ariane : un lien vers un niveau supérieur, ou la page courante (sans lien). */
export interface Maillon {
  readonly libelle: string;
  readonly lien: string | null;
}

/**
 * Le fil d'Ariane d'une adresse : la rubrique, la destination qui la contient si l'on est plus bas, puis la
 * page courante, nommée par son titre.
 *
 * <p>Vide sur une page de premier niveau — l'accueil, une page d'atterrissage, la destination unique d'une
 * rubrique : un fil qui ne mène qu'à la page où l'on est n'apprend rien.
 */
export function filDAriane(adresse: string, rubrique: RubriqueOfferte | null, titre: string): readonly Maillon[] {
  if (rubrique === null || titre === '') {
    return [];
  }
  const chemin = cheminDe(adresse);
  const ancetres: Maillon[] = [];
  if (rubrique.lien !== chemin) {
    ancetres.push({ libelle: rubrique.libelle, lien: rubrique.lien });
  }
  const destination = destinationContenant(chemin, rubrique);
  if (destination !== null && destination.chemin !== chemin && destination.chemin !== rubrique.lien) {
    // Une rubrique et sa destination de même nom (« Demandes » › « Demandes ») : un seul maillon, le plus précis.
    if (ancetres.at(-1)?.libelle === destination.libelle) {
      ancetres.pop();
    }
    ancetres.push({ libelle: destination.libelle, lien: destination.chemin });
  }
  return ancetres.length === 0 ? [] : [...ancetres, { libelle: titre, lien: null }];
}

export function destinationContenant(chemin: string, rubrique: RubriqueOfferte): DestinationOfferte | null {
  return rubrique.destinations
    .filter((destination) => chemin === destination.chemin || chemin.startsWith(destination.chemin + '/'))
    .reduce<DestinationOfferte | null>(
      (retenue, destination) => (retenue === null || destination.chemin.length > retenue.chemin.length ? destination : retenue),
      null,
    );
}
