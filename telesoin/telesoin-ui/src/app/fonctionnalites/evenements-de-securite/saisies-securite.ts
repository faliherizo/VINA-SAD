import { ChampDeSaisie, ValeursSaisies } from './formulaire-securite';
import { ActionSurEvenement } from './registre-securite';
import { RUBRIQUES, VueEvenementDeSecurite } from './modeles-securite';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SAISIES_SECURITE } from './libelles-saisies-securite';
import { LIBELLES_MODELES_SECURITE } from './libelles-modeles-securite';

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

const ETATS_DE_MESURE = (traduire: Traduction<keyof typeof LIBELLES_SAISIES_SECURITE> = livre(LIBELLES_SAISIES_SECURITE)) => ([
  { valeur: 'PRISE', get libelle() { return traduire('ecran.saisies-securite.prise'); } },
  { valeur: 'ENVISAGEE', get libelle() { return traduire('ecran.saisies-securite.envisagee'); } },
]);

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

const SIGNALEMENT = (traduire: Traduction<keyof typeof LIBELLES_SAISIES_SECURITE> = livre(LIBELLES_SAISIES_SECURITE)): Saisie => ({
  get titre() { return traduire('ecran.saisies-securite.signaler-a-l-organisme'); },
  get envoi() { return traduire('ecran.saisies-securite.signaler'); },
  get introduction() { return traduire('ecran.saisies-securite.les-renseignements-disponibles-maintenant-10'); },
  chemin: 'signalement',
  get succes() { return traduire('ecran.saisies-securite.evenement-signale'); },
  champs: [
    {
      cle: 'renseignementsVises',
      get libelle() { return traduire('ecran.saisies-securite.i-renseignements-personnels-et-de-sante-vises'); },
      type: 'zone',
      get aide() { return traduire('ecran.saisies-securite.ou-s-ils-ne-sont-pas-connus-la-raison-au-champ'); },
    },
    { cle: 'raisonSiInconnus', get libelle() { return traduire('ecran.saisies-securite.i-raison-de-ne-pas-pouvoir-les-decrire'); }, type: 'zone' },
    { cle: 'circonstances', get libelle() { return traduire('ecran.saisies-securite.ii-circonstances'); }, type: 'zone', obligatoire: true },
    { cle: 'cause', get libelle() { return traduire('ecran.saisies-securite.ii-cause-si-elle-est-connue'); }, type: 'zone' },
    { cle: 'survenuDu', get libelle() { return traduire('ecran.saisies-securite.iii-survenu-le-ou-a-partir'); }, type: 'date', obligatoire: true },
    { cle: 'survenuAu', get libelle() { return traduire('ecran.saisies-securite.iii-jusqu-au-facultatif'); }, type: 'date' },
    { cle: 'periodeApproximative', get libelle() { return traduire('ecran.saisies-securite.iii-la-date-ou-la-periode'); }, type: 'case' },
    { cle: 'personnes', get libelle() { return traduire('ecran.saisies-securite.v-nombre-de-personnes-concernees'); }, type: 'nombre', obligatoire: true },
    { cle: 'personnesAuQuebec', get libelle() { return traduire('ecran.saisies-securite.v-dont-residant-au-quebec'); }, type: 'nombre', obligatoire: true },
    { cle: 'nombresApproximatifs', get libelle() { return traduire('ecran.saisies-securite.v-ces-nombres-sont-une-approximation'); }, type: 'case' },
    {
      cle: 'description',
      get libelle() { return traduire('ecran.saisies-securite.vi-mesure-prise-ou-envisagee-facultatif'); },
      type: 'zone',
      get aide() { return traduire('ecran.saisies-securite.d-autres-mesures-s-ajoutent-ensuite-chacune'); },
    },
    { cle: 'etat', get libelle() { return traduire('ecran.saisies-securite.vi-etat-de-la-mesure'); }, type: 'choix', choix: ETATS_DE_MESURE(traduire), defaut: 'PRISE' },
    { cle: 'date', get libelle() { return traduire('ecran.saisies-securite.vi-date-de-la-mesure-ou-delai-envisage'); }, type: 'date' },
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
});

const MESURE = (traduire: Traduction<keyof typeof LIBELLES_SAISIES_SECURITE> = livre(LIBELLES_SAISIES_SECURITE)): Saisie => ({
  get titre() { return traduire('ecran.saisies-securite.consigner-une-mesure'); },
  get envoi() { return traduire('ecran.saisies-securite.consigner-la-mesure'); },
  get introduction() { return traduire('ecran.saisies-securite.une-mesure-de-resolution-ou-d-attenuation'); },
  chemin: 'mesures',
  get succes() { return traduire('ecran.saisies-securite.mesure-consignee'); },
  champs: [
    { cle: 'description', get libelle() { return traduire('ecran.saisies-securite.mesure'); }, type: 'zone', obligatoire: true },
    { cle: 'etat', get libelle() { return traduire('ecran.saisies-securite.etat-de-la-mesure'); }, type: 'choix', choix: ETATS_DE_MESURE(traduire), defaut: 'PRISE', obligatoire: true },
    { cle: 'date', get libelle() { return traduire('ecran.saisies-securite.date-de-la-mesure-ou-delai-envisage'); }, type: 'date', obligatoire: true },
  ],
  corps: mesure,
});

const PREUVE = (traduire: Traduction<keyof typeof LIBELLES_SAISIES_SECURITE> = livre(LIBELLES_SAISIES_SECURITE)): Saisie => ({
  get titre() { return traduire('ecran.saisies-securite.consigner-une-preuve'); },
  get envoi() { return traduire('ecran.saisies-securite.consigner-la-preuve'); },
  get introduction() { return traduire('ecran.saisies-securite.ce-qu-est-la-piece-et-ou-elle-est-preservee-10'); },
  chemin: 'preuves',
  get succes() { return traduire('ecran.saisies-securite.preuve-consignee'); },
  champs: [
    { cle: 'description', get libelle() { return traduire('ecran.saisies-securite.preuve'); }, type: 'zone', obligatoire: true },
    { cle: 'conservation', get libelle() { return traduire('ecran.saisies-securite.lieu-et-mode-de-conservation'); }, type: 'texte', obligatoire: true },
  ],
  corps: (valeurs) => ({ description: texte(valeurs, 'description'), conservation: texte(valeurs, 'conservation') }),
});

const COMPLEMENT = (traduire: Traduction<keyof typeof LIBELLES_SAISIES_SECURITE | keyof typeof LIBELLES_MODELES_SECURITE> = livre({ ...LIBELLES_SAISIES_SECURITE, ...LIBELLES_MODELES_SECURITE })): Saisie => ({
  get titre() { return traduire('ecran.saisies-securite.ajouter-un-complement'); },
  get envoi() { return traduire('ecran.saisies-securite.ajouter-le-complement'); },
  get introduction() { return traduire('ecran.saisies-securite.une-information-connue-apres-le-signalement'); },
  chemin: 'complements',
  get succes() { return traduire('ecran.saisies-securite.complement-ajoute'); },
  champs: [
    {
      cle: 'rubrique',
      get libelle() { return traduire('ecran.saisies-securite.rubrique-precisee'); },
      type: 'choix',
      obligatoire: true,
      choix: RUBRIQUES(traduire).map((rubrique) => ({ valeur: rubrique.cle, libelle: rubrique.libelle })),
      defaut: RUBRIQUES(traduire)[0].cle,
    },
    { cle: 'texte', get libelle() { return traduire('ecran.saisies-securite.complement'); }, type: 'zone', obligatoire: true },
  ],
  corps: (valeurs) => ({ rubrique: texte(valeurs, 'rubrique'), texte: texte(valeurs, 'texte') }),
});

const RAPPORT = (traduire: Traduction<keyof typeof LIBELLES_SAISIES_SECURITE> = livre(LIBELLES_SAISIES_SECURITE)): Saisie => ({
  get titre() { return traduire('ecran.saisies-securite.produire-le-rapport-post-evenement'); },
  get envoi() { return traduire('ecran.saisies-securite.produire-le-rapport'); },
  get introduction() { return traduire('ecran.saisies-securite.le-rapport-communique-a-l-organisme-au-terme'); },
  chemin: 'rapport',
  get succes() { return traduire('ecran.saisies-securite.rapport-produit'); },
  champs: [
    { cle: 'causes', get libelle() { return traduire('ecran.saisies-securite.i-cause-ou-causes'); }, type: 'zone', obligatoire: true },
    { cle: 'actions', get libelle() { return traduire('ecran.saisies-securite.ii-actions-entreprises'); }, type: 'zone', obligatoire: true },
    { cle: 'mesuresDePrevention', get libelle() { return traduire('ecran.saisies-securite.iii-mesures-contre-la-recurrence'); }, type: 'zone', obligatoire: true },
  ],
  corps: (valeurs) => ({
    causes: texte(valeurs, 'causes'),
    actions: texte(valeurs, 'actions'),
    mesuresDePrevention: texte(valeurs, 'mesuresDePrevention'),
  }),
});

function compteRendu(evenement: VueEvenementDeSecurite, traduire: Traduction<keyof typeof LIBELLES_SAISIES_SECURITE> = livre(LIBELLES_SAISIES_SECURITE)): Saisie {
  const mesures = evenement.inscriptions.filter((inscription) => inscription.nature === 'MESURE');
  return {
    titre: traduire('ecran.saisies-securite.rendre-compte-d-une-mesure'),
    envoi: traduire('ecran.saisies-securite.rendre-compte'),
    introduction: traduire('ecran.saisies-securite.son-application-et-son-efficacite-dont'),
    chemin: 'comptes-rendus',
    succes: traduire('ecran.saisies-securite.compte-rendu-consigne'),
    champs: [
      {
        cle: 'mesure',
        libelle: traduire('ecran.saisies-securite.mesure'),
        type: 'choix',
        obligatoire: true,
        choix: mesures.map((inscrite) => ({ valeur: inscrite.identifiant, libelle: inscrite.texte })),
        defaut: mesures[0]?.identifiant ?? '',
      },
      { cle: 'texte', libelle: traduire('ecran.saisies-securite.application-et-efficacite'), type: 'zone', obligatoire: true },
    ],
    corps: (valeurs) => ({ mesure: texte(valeurs, 'mesure'), texte: texte(valeurs, 'texte') }),
  };
}

/** La saisie de l'exploitation pour cette action; l'observation relève de l'établissement. */
export function saisiePour(action: ActionSurEvenement, evenement: VueEvenementDeSecurite, traduire: Traduction<keyof typeof LIBELLES_SAISIES_SECURITE | keyof typeof LIBELLES_MODELES_SECURITE> = livre({ ...LIBELLES_SAISIES_SECURITE, ...LIBELLES_MODELES_SECURITE })): Saisie {
  switch (action) {
    case 'signaler':
      return SIGNALEMENT(traduire);
    case 'mesure':
      return MESURE(traduire);
    case 'compte-rendu':
      return compteRendu(evenement, traduire);
    case 'preuve':
      return PREUVE(traduire);
    case 'complement':
      return COMPLEMENT(traduire);
    default:
      return RAPPORT(traduire);
  }
}
