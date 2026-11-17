import { ChampDeSaisie, ValeursSaisies } from './formulaire-securite';
import { ActionSurEvenement } from './registre-securite';
import { RUBRIQUES, VueEvenementDeSecurite } from './modeles-securite';

/** Une saisie au registre : ce qu'on demande, où on l'envoie, et sous quelle forme. */
export interface Saisie {
  readonly titre: string;
  readonly envoi: string;
  readonly introduction: string;
  readonly champs: readonly ChampDeSaisie[];
  /** Chemin relatif à l'événement, sous /api/exploitation/etablissements/{code}/evenements-de-securite/{id}. */
  readonly chemin: string;
  readonly corps: (valeurs: ValeursSaisies) => object;
  readonly succes: string;
}

const ETATS_DE_MESURE = [
  { valeur: 'PRISE', libelle: 'Prise' },
  { valeur: 'ENVISAGEE', libelle: 'Envisagée' },
];

/** Texte saisi, sans espaces superflus; {@code null} s'il est vide — le serveur dit alors ce qui manque. */
export function texte(valeurs: ValeursSaisies, cle: string): string | null {
  const valeur = valeurs[cle];
  return typeof valeur === 'string' && valeur.trim() !== '' ? valeur.trim() : null;
}

export function nombre(valeurs: ValeursSaisies, cle: string): number | null {
  const valeur = texte(valeurs, cle);
  return valeur === null ? null : Number(valeur);
}

/** Un instant saisi à l'heure locale, rendu en UTC; {@code null} s'il est vide. */
export function instant(valeurs: ValeursSaisies, cle: string): string | null {
  const valeur = texte(valeurs, cle);
  return valeur === null ? null : new Date(valeur).toISOString();
}

function mesure(valeurs: ValeursSaisies): object {
  return { description: texte(valeurs, 'description'), etat: texte(valeurs, 'etat'), date: texte(valeurs, 'date') };
}

const SIGNALEMENT: Saisie = {
  titre: 'Signaler à l’organisme',
  envoi: 'Signaler',
  introduction:
    'Les renseignements disponibles maintenant (10.23.05 b) : le signalement est immédiat, ce qui s’apprend ' +
    'ensuite s’ajoute en complément.',
  chemin: 'signalement',
  succes: 'Événement signalé',
  champs: [
    {
      cle: 'renseignementsVises',
      libelle: 'i) Renseignements personnels et de santé visés',
      type: 'zone',
      aide: 'Ou, s’ils ne sont pas connus, la raison au champ suivant — l’un ou l’autre.',
    },
    { cle: 'raisonSiInconnus', libelle: 'i) Raison de ne pas pouvoir les décrire', type: 'zone' },
    { cle: 'circonstances', libelle: 'ii) Circonstances', type: 'zone', obligatoire: true },
    { cle: 'cause', libelle: 'ii) Cause, si elle est connue', type: 'zone' },
    { cle: 'survenuDu', libelle: 'iii) Survenu le, ou à partir du', type: 'date', obligatoire: true },
    { cle: 'survenuAu', libelle: 'iii) Jusqu’au (facultatif)', type: 'date' },
    { cle: 'periodeApproximative', libelle: 'iii) La date ou la période est une approximation', type: 'case' },
    { cle: 'personnes', libelle: 'v) Nombre de personnes concernées', type: 'nombre', obligatoire: true },
    { cle: 'personnesAuQuebec', libelle: 'v) Dont résidant au Québec', type: 'nombre', obligatoire: true },
    { cle: 'nombresApproximatifs', libelle: 'v) Ces nombres sont une approximation', type: 'case' },
    {
      cle: 'description',
      libelle: 'vi) Mesure prise ou envisagée (facultatif)',
      type: 'zone',
      aide: 'D’autres mesures s’ajoutent ensuite, chacune datée.',
    },
    { cle: 'etat', libelle: 'vi) État de la mesure', type: 'choix', choix: ETATS_DE_MESURE, defaut: 'PRISE' },
    { cle: 'date', libelle: 'vi) Date de la mesure, ou délai envisagé', type: 'date' },
  ],
  corps: (valeurs) => ({
    renseignementsVises: texte(valeurs, 'renseignementsVises'),
    raisonSiInconnus: texte(valeurs, 'raisonSiInconnus'),
    circonstances: texte(valeurs, 'circonstances'),
    cause: texte(valeurs, 'cause'),
    survenuDu: texte(valeurs, 'survenuDu'),
    survenuAu: texte(valeurs, 'survenuAu'),
    periodeApproximative: valeurs['periodeApproximative'] === true,
    personnes: nombre(valeurs, 'personnes'),
    personnesAuQuebec: nombre(valeurs, 'personnesAuQuebec'),
    nombresApproximatifs: valeurs['nombresApproximatifs'] === true,
    mesures: texte(valeurs, 'description') === null ? [] : [mesure(valeurs)],
  }),
};

const MESURE: Saisie = {
  titre: 'Consigner une mesure',
  envoi: 'Consigner la mesure',
  introduction: 'Une mesure de résolution ou d’atténuation, et sa date (10.23.05 a i, b vi).',
  chemin: 'mesures',
  succes: 'Mesure consignée',
  champs: [
    { cle: 'description', libelle: 'Mesure', type: 'zone', obligatoire: true },
    { cle: 'etat', libelle: 'État de la mesure', type: 'choix', choix: ETATS_DE_MESURE, defaut: 'PRISE', obligatoire: true },
    { cle: 'date', libelle: 'Date de la mesure, ou délai envisagé', type: 'date', obligatoire: true },
  ],
  corps: mesure,
};

const PREUVE: Saisie = {
  titre: 'Consigner une preuve',
  envoi: 'Consigner la preuve',
  introduction:
    'Ce qu’est la pièce et où elle est préservée (10.23.05 a iii) — la pièce elle-même reste hors du registre.',
  chemin: 'preuves',
  succes: 'Preuve consignée',
  champs: [
    { cle: 'description', libelle: 'Preuve', type: 'zone', obligatoire: true },
    { cle: 'conservation', libelle: 'Lieu et mode de conservation', type: 'texte', obligatoire: true },
  ],
  corps: (valeurs) => ({ description: texte(valeurs, 'description'), conservation: texte(valeurs, 'conservation') }),
};

const COMPLEMENT: Saisie = {
  titre: 'Ajouter un complément',
  envoi: 'Ajouter le complément',
  introduction: 'Une information connue après le signalement, sur la rubrique qu’elle précise (10.23.05 b).',
  chemin: 'complements',
  succes: 'Complément ajouté',
  champs: [
    {
      cle: 'rubrique',
      libelle: 'Rubrique précisée',
      type: 'choix',
      obligatoire: true,
      choix: RUBRIQUES.map((rubrique) => ({ valeur: rubrique.cle, libelle: rubrique.libelle })),
      defaut: RUBRIQUES[0].cle,
    },
    { cle: 'texte', libelle: 'Complément', type: 'zone', obligatoire: true },
  ],
  corps: (valeurs) => ({ rubrique: texte(valeurs, 'rubrique'), texte: texte(valeurs, 'texte') }),
};

const RAPPORT: Saisie = {
  titre: 'Produire le rapport post-événement',
  envoi: 'Produire le rapport',
  introduction: 'Le rapport communiqué à l’organisme au terme de l’enquête (10.23.05 c).',
  chemin: 'rapport',
  succes: 'Rapport produit',
  champs: [
    { cle: 'causes', libelle: 'i) Cause ou causes', type: 'zone', obligatoire: true },
    { cle: 'actions', libelle: 'ii) Actions entreprises', type: 'zone', obligatoire: true },
    { cle: 'mesuresDePrevention', libelle: 'iii) Mesures contre la récurrence', type: 'zone', obligatoire: true },
  ],
  corps: (valeurs) => ({
    causes: texte(valeurs, 'causes'),
    actions: texte(valeurs, 'actions'),
    mesuresDePrevention: texte(valeurs, 'mesuresDePrevention'),
  }),
};

function compteRendu(evenement: VueEvenementDeSecurite): Saisie {
  const mesures = evenement.inscriptions.filter((inscription) => inscription.nature === 'MESURE');
  return {
    titre: 'Rendre compte d’une mesure',
    envoi: 'Rendre compte',
    introduction: 'Son application et son efficacité, dont l’exploitation rend compte à l’organisme (10.23.05 a ii).',
    chemin: 'comptes-rendus',
    succes: 'Compte rendu consigné',
    champs: [
      {
        cle: 'mesure',
        libelle: 'Mesure',
        type: 'choix',
        obligatoire: true,
        choix: mesures.map((inscrite) => ({ valeur: inscrite.identifiant, libelle: inscrite.texte })),
        defaut: mesures[0]?.identifiant ?? '',
      },
      { cle: 'texte', libelle: 'Application et efficacité', type: 'zone', obligatoire: true },
    ],
    corps: (valeurs) => ({ mesure: texte(valeurs, 'mesure'), texte: texte(valeurs, 'texte') }),
  };
}

/** La saisie de l'exploitation pour cette action; l'observation relève de l'établissement. */
export function saisiePour(action: ActionSurEvenement, evenement: VueEvenementDeSecurite): Saisie {
  switch (action) {
    case 'signaler':
      return SIGNALEMENT;
    case 'mesure':
      return MESURE;
    case 'compte-rendu':
      return compteRendu(evenement);
    case 'preuve':
      return PREUVE;
    case 'complement':
      return COMPLEMENT;
    default:
      return RAPPORT;
  }
}
