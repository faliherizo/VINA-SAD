import {
  CategorieDeDemande,
  EcheanceDuSoutien,
  EtatDuBillet,
  NatureDuFait,
  PrioriteDeSoutien,
  RespectDuDelai,
} from './service-billetterie';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_LIBELLES_BILLETTERIE } from './libelles-libelles-billetterie';
import { regionDuDocument } from '../../noyau/formats-regionaux';

/** Libellés et mise en forme communs aux deux écrans de la billetterie du soutien (ADR-0105). */
export const CATEGORIES = (traduire: Traduction<keyof typeof LIBELLES_LIBELLES_BILLETTERIE> = livre(LIBELLES_LIBELLES_BILLETTERIE)): readonly { readonly code: CategorieDeDemande; readonly libelle: string }[] => ([
  { code: 'UTILISATION', get libelle() { return traduire('ecran.libelles-billetterie.question-d-utilisation'); } },
  { code: 'ANOMALIE', get libelle() { return traduire('ecran.libelles-billetterie.anomalie-de-l-application'); } },
  { code: 'INCIDENT', get libelle() { return traduire('ecran.libelles-billetterie.incident-de-service'); } },
  { code: 'SECURITE', get libelle() { return traduire('ecran.libelles-billetterie.securite-ou-confidentialite'); } },
]);

/** Les niveaux du Contrat 10.19.01, dits en clair pour le demandeur qui choisit. */
export const PRIORITES = (traduire: Traduction<keyof typeof LIBELLES_LIBELLES_BILLETTERIE> = livre(LIBELLES_LIBELLES_BILLETTERIE)): readonly { readonly code: PrioriteDeSoutien; readonly libelle: string }[] => ([
  { code: 'P1', get libelle() { return traduire('ecran.libelles-billetterie.p1-solution-inoperante-ou-integrite'); } },
  { code: 'P2', get libelle() { return traduire('ecran.libelles-billetterie.p2-fonction-essentielle-inoperante'); } },
  { code: 'P3', get libelle() { return traduire('ecran.libelles-billetterie.p3-fonction-non-essentielle-touchee'); } },
  { code: 'P4', get libelle() { return traduire('ecran.libelles-billetterie.p4-autre-probleme-ou-demande-d-information'); } },
]);

export const ETATS = (traduire: Traduction<keyof typeof LIBELLES_LIBELLES_BILLETTERIE> = livre(LIBELLES_LIBELLES_BILLETTERIE)): Readonly<Record<EtatDuBillet, string>> => ({
  get OUVERT() { return traduire('ecran.libelles-billetterie.ouverte-en-attente-de-prise-en-charge'); },
  get PRIS_EN_CHARGE() { return traduire('ecran.libelles-billetterie.prise-en-charge'); },
  get RESOLU() { return traduire('ecran.libelles-billetterie.resolue'); },
  get FERME() { return traduire('ecran.libelles-billetterie.fermee'); },
});

export const FAITS = (traduire: Traduction<keyof typeof LIBELLES_LIBELLES_BILLETTERIE> = livre(LIBELLES_LIBELLES_BILLETTERIE)): Readonly<Record<NatureDuFait, string>> => ({
  get OUVERTURE() { return traduire('ecran.libelles-billetterie.ouverture'); },
  get QUALIFICATION() { return traduire('ecran.libelles-billetterie.priorite-attribuee'); },
  get PRISE_EN_CHARGE() { return traduire('ecran.libelles-billetterie.prise-en-charge'); },
  get COMMENTAIRE() { return traduire('ecran.libelles-billetterie.commentaire'); },
  get RESOLUTION() { return traduire('ecran.libelles-billetterie.resolution'); },
  get FERMETURE() { return traduire('ecran.libelles-billetterie.fermeture'); },
  get REOUVERTURE() { return traduire('ecran.libelles-billetterie.reouverture'); },
  get RATTACHEMENT_D_INCIDENT() { return traduire('ecran.libelles-billetterie.nouvelle-occurrence-de-l-alerte'); },
  get RETABLISSEMENT_D_INCIDENT() { return traduire('ecran.libelles-billetterie.alerte-retablie'); },
});

/** Le libellé dit le jugement, la teinte ne fait que l'appuyer (WCAG 1.4.1). */
export const RESPECTS = (traduire: Traduction<keyof typeof LIBELLES_LIBELLES_BILLETTERIE> = livre(LIBELLES_LIBELLES_BILLETTERIE)): Readonly<Record<RespectDuDelai, { libelle: string; teinte: string }>> => ({
  RESPECTEE: { get libelle() { return traduire('ecran.libelles-billetterie.dans-le-delai'); }, teinte: 'ts-badge--succes' },
  DEPASSEE: { get libelle() { return traduire('ecran.libelles-billetterie.echeance-depassee'); }, teinte: 'ts-badge--critique' },
  EN_COURS: { get libelle() { return traduire('ecran.libelles-billetterie.en-cours-dans-le-delai'); }, teinte: 'ts-badge--vigilance' },
  SANS_CIBLE: { get libelle() { return traduire('ecran.libelles-billetterie.delai-non-fixe'); }, teinte: 'ts-badge--neutre' },
});

export function libelleDeLaCategorie(code: CategorieDeDemande, traduire: Traduction<keyof typeof LIBELLES_LIBELLES_BILLETTERIE> = livre(LIBELLES_LIBELLES_BILLETTERIE)): string {
  return CATEGORIES(traduire).find((categorie) => categorie.code === code)?.libelle ?? code;
}

/** « P2 », ou « Non qualifiée » tant que le soutien n'a pas attribué de priorité. */
export function libelleDeLaPriorite(priorite: PrioriteDeSoutien | null | undefined, traduire: Traduction<keyof typeof LIBELLES_LIBELLES_BILLETTERIE> = livre(LIBELLES_LIBELLES_BILLETTERIE)): string {
  return priorite ?? traduire('ecran.libelles-billetterie.non-qualifiee');
}

/** Une échéance en clair : « échéance 24 nov., 11 h 00 — dans le délai ». */
export function echeanceEnClair(echeance: EcheanceDuSoutien, traduire: Traduction<keyof typeof LIBELLES_LIBELLES_BILLETTERIE> = livre(LIBELLES_LIBELLES_BILLETTERIE)): string {
  const jugement = RESPECTS(traduire)[echeance.respect].libelle;
  if (!echeance.limite) {
    return jugement;
  }
  const limite = new Intl.DateTimeFormat(regionDuDocument(), {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(new Date(echeance.limite));
  return traduire('ecran.libelles-billetterie.echeance', { limite, jugement });
}
