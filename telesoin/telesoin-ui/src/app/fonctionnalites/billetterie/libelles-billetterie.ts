import {
  CategorieDeDemande,
  EcheanceDuSoutien,
  EtatDuBillet,
  NatureDuFait,
  PrioriteDeSoutien,
  RespectDuDelai,
} from './service-billetterie';

/** Libellés et mise en forme communs aux deux écrans de la billetterie du soutien (ADR-0105). */
export const CATEGORIES: readonly { readonly code: CategorieDeDemande; readonly libelle: string }[] = [
  { code: 'UTILISATION', libelle: 'Question d’utilisation' },
  { code: 'ANOMALIE', libelle: 'Anomalie de l’application' },
  { code: 'INCIDENT', libelle: 'Incident de service' },
  { code: 'SECURITE', libelle: 'Sécurité ou confidentialité' },
];

/** Les niveaux du Contrat 10.19.01, dits en clair pour le demandeur qui choisit. */
export const PRIORITES: readonly { readonly code: PrioriteDeSoutien; readonly libelle: string }[] = [
  { code: 'P1', libelle: 'P1 — Solution inopérante, ou intégrité des données compromise' },
  { code: 'P2', libelle: 'P2 — Fonction essentielle inopérante, ou sauvegardes touchées' },
  { code: 'P3', libelle: 'P3 — Fonction non essentielle touchée, contournement possible' },
  { code: 'P4', libelle: 'P4 — Autre problème ou demande d’information' },
];

export const ETATS: Readonly<Record<EtatDuBillet, string>> = {
  OUVERT: 'Ouverte, en attente de prise en charge',
  PRIS_EN_CHARGE: 'Prise en charge',
  RESOLU: 'Résolue',
  FERME: 'Fermée',
};

export const FAITS: Readonly<Record<NatureDuFait, string>> = {
  OUVERTURE: 'Ouverture',
  QUALIFICATION: 'Priorité attribuée',
  PRISE_EN_CHARGE: 'Prise en charge',
  COMMENTAIRE: 'Commentaire',
  RESOLUTION: 'Résolution',
  FERMETURE: 'Fermeture',
  REOUVERTURE: 'Réouverture',
  RATTACHEMENT_D_INCIDENT: 'Nouvelle occurrence de l’alerte',
  RETABLISSEMENT_D_INCIDENT: 'Alerte rétablie',
};

/** Le libellé dit le jugement, la teinte ne fait que l'appuyer (WCAG 1.4.1). */
export const RESPECTS: Readonly<Record<RespectDuDelai, { libelle: string; teinte: string }>> = {
  RESPECTEE: { libelle: 'dans le délai', teinte: 'ts-badge--succes' },
  DEPASSEE: { libelle: 'échéance dépassée', teinte: 'ts-badge--critique' },
  EN_COURS: { libelle: 'en cours, dans le délai', teinte: 'ts-badge--vigilance' },
  SANS_CIBLE: { libelle: 'délai non fixé', teinte: 'ts-badge--neutre' },
};

export function libelleDeLaCategorie(code: CategorieDeDemande): string {
  return CATEGORIES.find((categorie) => categorie.code === code)?.libelle ?? code;
}

/** « P2 », ou « Non qualifiée » tant que le soutien n'a pas attribué de priorité. */
export function libelleDeLaPriorite(priorite: PrioriteDeSoutien | null | undefined): string {
  return priorite ?? 'Non qualifiée';
}

/** Une échéance en clair : « échéance 24 nov., 11 h 00 — dans le délai ». */
export function echeanceEnClair(echeance: EcheanceDuSoutien): string {
  const jugement = RESPECTS[echeance.respect].libelle;
  if (!echeance.limite) {
    return jugement;
  }
  const limite = new Intl.DateTimeFormat('fr-CA', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(new Date(echeance.limite));
  return `échéance ${limite} — ${jugement}`;
}
