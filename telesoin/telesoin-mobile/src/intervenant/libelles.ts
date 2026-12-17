import { RaisonSansCarte } from './carte-de-tournee';
import { NatureDeSaisie, PlanDeTournee } from './contrats';
import { EtatDeSaisie } from './file-de-saisies';
import { echeanceDite } from './libelles-de-la-remise';
import { BilanDeSynchronisation } from './synchroniseur';
import { ProvenanceDuPaquet } from './tournee';

/**
 * Libellés de l'écran « Ma tournée », en un seul endroit : l'écran n'écrit aucune phrase lui-même, ce qui
 * prépare une traduction et garde les tournures cohérentes d'un état à l'autre.
 */
export const libelles = {
  titre: 'Ma tournée',
  onglet: 'Tournée',
  /** Canal Android des avis poussés (ADR-0095) : son nom se lit dans les réglages du téléphone. */
  canalDesNotifications: 'Changements de tournée',
  chargement: 'Chargement de la tournée…',
  aucuneVisite: 'Aucune visite à votre horaire pour cette période.',
  aucunPaquet:
    "Aucune tournée sur l'appareil, et le serveur ne répond pas. Réessayez quand le réseau sera revenu.",
  memoireSeule:
    "Cet appareil n'offre pas de trousseau sécurisé : la tournée et vos saisies restent en mémoire seulement et "
    + "disparaissent si l'application est fermée. Synchronisez avant de la fermer.",
  chiffre: "Tournée gardée chiffrée sur l'appareil; la clé est dans le trousseau du système.",
  consignes: 'Consignes de sécurité',
  aucuneConsigne: 'Aucune consigne de sécurité en vigueur.',
  plan: "Plan d'intervention en vigueur",
  aucunPlan: 'Aucun plan en vigueur.',
  adresse: 'Adresse',
  adresseInconnue: 'Adresse non consignée à la fiche.',
  annulee: 'Visite annulée',
  ouvrir: 'Ouvrir la fiche',
  /** US-593 (M04) : la visite s'ouvre par-dessus la tournée; le retour dit où il mène. */
  retour: '‹ Ma tournée',
  retourNom: 'Retour à ma tournée',
  visite: (nom: string) => `Visite — ${nom}`,
  surPlace: 'Je suis sur place',
  surPlaceDepuis: (heure: string) => `Sur place depuis ${heure} : cette heure devient le début du service.`,
  aFaire: 'À faire pendant la visite',
  aucuneIntervention: 'Aucune intervention prévue aux plans de la personne.',
  reprendreDansLaNote: 'Ajouter les interventions cochées à la note',
  fermer: 'Fermer la fiche',
  confirmation: 'Confirmer le service rendu',
  statut: 'Statut de réalisation',
  motif: 'Motif de non-réalisation',
  precision: 'Précision du motif',
  precisionExigee: 'Précision du motif (exigée)',
  choisi: 'choisi',
  /** Critère 7.1 (US-620) : le service, le lieu et les tâches, comme à l'écran web. */
  serviceRendu: 'Service rendu',
  servicePlanifie: (service: string | null) => (service ? `Service planifié : ${service}` : 'Service planifié'),
  lieu: 'Lieu de la prestation (vide : celui du planifié)',
  tachesRealisees: 'Tâches réalisées',
  /** Addenda 3, Q19 (US-623) : comment le service a réellement eu lieu, transmis à I-CLSC. */
  modeDeRealisation: 'Mode de réalisation',
  modeNonPrecise: 'Non précisé',
  debut: 'Début (AAAA-MM-JJTHH:MM)',
  fin: 'Fin (AAAA-MM-JJTHH:MM)',
  confirmer: 'Mettre la confirmation en file',
  note: "Note d'intervention",
  typeDeNote: 'Type de note',
  texteDeNote: 'Texte de la note',
  duree: 'Durée en minutes',
  noter: 'Signer et mettre la note en file',
  /** ADR-0171 : ce que la signature hors ligne engage, dit avant d'appuyer. */
  signatureDeLaNote:
    'Signer fige le texte : votre identité, l’heure de l’appareil et l’empreinte du contenu partent avec la note, '
    + 'et le serveur refuse une note modifiée après sa signature.',
  noteSignee: 'Signée sur l’appareil : la signature part avec la note.',
  brouillonChiffre: 'Note en cours gardée chiffrée sur l’appareil : elle se reprend après fermeture.',
  brouillonMemoire:
    'Note en cours gardée en mémoire seulement : sans trousseau sécurisé, elle disparaît si l’application est '
    + 'fermée.',
  synchroniser: 'Synchroniser maintenant',
  saisies: 'Mes saisies',
  aucuneSaisie: 'Aucune saisie depuis le téléchargement.',
  enFile: 'Saisie gardée sur l’appareil; elle partira au retour du réseau.',
  confirmationNature: 'Confirmation',
  noteNature: 'Note',
  formulaireNature: 'Formulaire',
  planDepuis: 'en vigueur depuis le',
  problematique: 'Problématique',
  objectif: 'Objectif',
  moyens: 'Moyens',
  echeance: 'Échéance',
  resultatAttendu: 'Résultat attendu',
  carte: 'Carte de la route du jour',
  carteResume: 'Carte de la route du jour : départ et visites numérotées dans l’ordre de la route. La liste des visites, '
    + 'plus bas, en donne chaque détail.',
  legendeParLesRues: 'Pastille blanche cerclée : départ. Pastilles numérotées : ordre des visites. Trait plein : le '
    + 'chemin planifié par les rues.',
  legendeEnLigneDroite: 'Pastille blanche cerclée : départ. Pastilles numérotées : ordre des visites. Trait en '
    + 'tirets : les visites reliées en ligne droite, faute de tracé.',
  attribution: '© les contributeurs d’OpenStreetMap, données sous licence ODbL. Fond de carte hébergé avec la '
    + 'plateforme.',
  carteEchec: 'La carte n’a pas pu être affichée. La liste des visites, plus bas, reste complète.',
} as const;

const SANS_CARTE: Readonly<Record<RaisonSansCarte, string>> = {
  'sans-fond': 'Aucun fond de carte n’est configuré pour cette application : la liste des visites, plus bas, reste '
    + 'complète.',
  'sans-trajet': 'Aucune route planifiée pour aujourd’hui : la liste des visites, plus bas, donne votre horaire.',
  'autre-jour': 'La route emportée n’est pas celle d’aujourd’hui : synchronisez quand le réseau sera revenu. La liste '
    + 'des visites, plus bas, reste complète.',
  'hors-ligne': 'Hors ligne : la carte ne s’affiche pas sans réseau. La liste des visites, plus bas, reste complète.',
};

/** Pourquoi la carte n'est pas montrée, en toutes lettres, avec ce qui demeure. */
export function sansCarte(raison: RaisonSansCarte): string {
  return SANS_CARTE[raison];
}

const ETATS: Readonly<Record<EtatDeSaisie, string>> = {
  'en-attente': 'En attente d’envoi',
  envoyee: 'Envoyée',
  'en-conflit': 'En conflit : une tâche de réconciliation est ouverte',
  refusee: 'Refusée',
};

const NATURES: Readonly<Record<NatureDeSaisie, string>> = {
  CONFIRMATION_DE_SERVICE: libelles.confirmationNature,
  NOTE_D_INTERVENTION: libelles.noteNature,
  FORMULAIRE: libelles.formulaireNature,
};

export function libelleDeLaNature(nature: NatureDeSaisie): string {
  return NATURES[nature];
}

/** Les lignes d'un élément de plan, dans l'ordre de lecture; ce qui manque ne s'écrit pas. */
export function lignesDeLElement(element: PlanDeTournee['elements'][number]): readonly string[] {
  const lignes: readonly (readonly [string, string | null])[] = [
    [libelles.problematique, element.probleme],
    [libelles.objectif, element.objectif],
    [libelles.moyens, element.moyens],
    [libelles.echeance, element.echeance],
    [libelles.resultatAttendu, element.resultatAttendu],
  ];
  return lignes.filter(([, valeur]) => valeur).map(([libelle, valeur]) => `${libelle} : ${valeur}`);
}

export function libelleDeLEtat(etat: EtatDeSaisie): string {
  return ETATS[etat];
}

export function provenance(provenanceDuPaquet: ProvenanceDuPaquet, telechargeA: string | null, fuseau?: string): string {
  if (provenanceDuPaquet === 'serveur') {
    return 'Tournée à jour, téléchargée à l’instant.';
  }
  return provenanceDuPaquet === 'appareil'
    ? `Hors ligne : tournée téléchargée le ${telechargeA ? echeanceDite(telechargeA, 'fr-CA', fuseau) : '—'}.`
    : libelles.aucunPaquet;
}

/**
 * Le bandeau permanent de la tournée quand le réseau manque (critères 6.8 et 6.9, US-552).
 *
 * <p>La provenance du paquet ne le disait qu'à l'ouverture : un réseau perdu en cours de tournée ne changeait rien à
 * l'écran, et l'on pouvait croire envoyée une saisie restée sur l'appareil. `null` en ligne : le bilan de la
 * synchronisation dit alors ce qui reste.
 */
export function etatDuReseau(enLigne: boolean, enAttente: number): string | null {
  if (enLigne) {
    return null;
  }
  if (enAttente === 0) {
    return 'Hors ligne : la tournée reste lisible et vos saisies se gardent sur l’appareil.';
  }
  const saisies = enAttente === 1 ? '1 saisie attend' : `${enAttente} saisies attendent`;
  return `Hors ligne : ${saisies} sur l’appareil; l’envoi partira de lui-même au retour du réseau.`;
}

export function expiration(expireA: string, fuseau?: string): string {
  return `Cette tournée s’effacera de l’appareil le ${echeanceDite(expireA, 'fr-CA', fuseau)}, réseau ou non.`;
}

export function bilan(resultat: BilanDeSynchronisation): string {
  const parties = [`${resultat.envoyees} envoyée(s)`, `${resultat.enConflit} en conflit`,
    `${resultat.refusees} refusée(s)`, `${resultat.restantes} en attente`];
  if (resultat.horsLigne) {
    return `Pas de réseau : ${parties.join(', ')}. Rien n’est perdu, l’envoi reprendra.`;
  }
  if (resultat.refusDuServeur !== null) {
    return `Le serveur a refusé l’envoi (${resultat.refusDuServeur}) : ${parties.join(', ')}.`;
  }
  return `Synchronisation terminée : ${parties.join(', ')}.`;
}
