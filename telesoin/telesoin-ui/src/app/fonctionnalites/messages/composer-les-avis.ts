import type { VueChangement } from '../interfaces/service-interfaces';
import type { Avis as AvisDuPortail } from '../partenaires/service-partenaires';
import type { AvisDAffectation } from '../planification/avis-d-affectation';
import type { CorrectionAApprouver } from '../services-rendus/service-services-rendus';
import type { CompteursTaches } from '../taches/service-taches';
import type { NotificationPoussee } from '../../partage/notifications-poussees';

/** D'où vient un avis; chaque nature a son titre écrit et son geste (maquette E16 ⑤). */
export type NatureDAvis = 'changement' | 'correction' | 'affectation' | 'taches' | 'portail' | 'notification';

/** Le geste d'un avis : une prise de connaissance consignée, ou un lien vers l'écran où l'on décide. */
export type GesteDAvis =
  | { readonly sorte: 'prise-de-connaissance'; readonly avis: string }
  | { readonly sorte: 'lien'; readonly chemin: string };

/** Un avis de la colonne, quelle que soit sa source. */
export interface AvisReuni {
  readonly identifiant: string;
  readonly nature: NatureDAvis;
  readonly actionRequise: boolean;
  /** Ce sur quoi il porte, tel que la source le nomme. */
  readonly objet: string;
  readonly detail: string | null;
  /** Date (« AAAA-MM-JJ ») ou instant local (« AAAA-MM-JJTHH:MM… ») de l'établissement; rien pour un compte. */
  readonly le: string | null;
  readonly geste: GesteDAvis;
  /** Pour une affectation changée : le début de l'intervention visée, que l'objet écrit. */
  readonly debut?: string;
  /** Pour les tâches en retard : leur nombre, que l'objet écrit. */
  readonly nombre?: number;
}

/** Ce que les lectures ont rendu; une source non offerte ou en panne est absente. */
export interface LecturesDAvis {
  readonly affectations?: readonly AvisDAffectation[];
  readonly changements?: readonly VueChangement[];
  readonly corrections?: readonly CorrectionAApprouver[];
  readonly taches?: CompteursTaches | null;
  readonly portail?: readonly AvisDuPortail[];
  readonly notifications?: readonly NotificationPoussee[];
}

const lien = (chemin: string): GesteDAvis => ({ sorte: 'lien', chemin });

function deChangements(changements: readonly VueChangement[]): AvisReuni[] {
  return changements.filter((un) => un.aDecider).map((un) => ({
    identifiant: `changement:${un.identifiant}`,
    nature: 'changement',
    actionRequise: true,
    objet: `${un.libelleNature} — ${un.nomUsager}`,
    detail: null,
    le: un.signaleLe,
    geste: lien('/changements-de-situation'),
  }));
}

function deCorrections(corrections: readonly CorrectionAApprouver[]): AvisReuni[] {
  return corrections.filter((une) => une.peutDecider).map((une) => ({
    identifiant: `correction:${une.serviceRendu}:${une.proposee.numero}`,
    nature: 'correction',
    actionRequise: true,
    objet: une.usager ? `${une.usager} — ${une.equipe}` : une.equipe,
    detail: null,
    le: une.jour,
    geste: lien('/services-rendus/corrections'),
  }));
}

function dAffectations(affectations: readonly AvisDAffectation[]): AvisReuni[] {
  return affectations.filter((un) => !un.prisEnConnaissance).map((un) => ({
    identifiant: `affectation:${un.identifiant}`,
    nature: 'affectation',
    actionRequise: true,
    objet: un.natureEnClair,
    detail: un.motif,
    le: un.le,
    debut: un.debut,
    geste: { sorte: 'prise-de-connaissance', avis: un.identifiant },
  }));
}

function deTaches(compteurs: CompteursTaches | null | undefined): AvisReuni[] {
  if (!compteurs || compteurs.enRetard === 0) {
    return [];
  }
  return [{
    identifiant: 'taches:en-retard',
    nature: 'taches',
    actionRequise: true,
    objet: '',
    detail: null,
    le: null,
    geste: lien('/taches'),
    nombre: compteurs.enRetard,
  }];
}

function duPortail(avis: readonly AvisDuPortail[]): AvisReuni[] {
  return avis.map((un) => ({
    identifiant: `portail:${un.nature}:${un.reference}:${un.le}`,
    nature: 'portail',
    actionRequise: un.actionRequise,
    objet: un.libelle,
    detail: null,
    le: un.le,
    geste: lien('/portail-partenaire'),
  }));
}

function deNotifications(notifications: readonly NotificationPoussee[]): AvisReuni[] {
  return notifications.map((une) => ({
    identifiant: `notification:${une.identifiant}`,
    nature: 'notification',
    actionRequise: false,
    objet: une.titre,
    detail: une.corps,
    le: une.le,
    geste: lien(une.lien),
  }));
}

/**
 * Les avis réunis (maquette E16 ⑤, Q-E16-1) : composés côté interface à partir des lectures existantes, sans
 * adresse nouvelle. Ce qui demande un geste d'abord, puis l'information; dans chaque groupe, le plus récent
 * d'abord, et le compte des tâches (sans date) à la fin de son groupe. Un avis d'affectation déjà lu ne demande
 * plus rien : il reste lisible dans l'agenda.
 */
export function composerLesAvis(lectures: LecturesDAvis): readonly AvisReuni[] {
  const tous = [
    ...deChangements(lectures.changements ?? []),
    ...deCorrections(lectures.corrections ?? []),
    ...dAffectations(lectures.affectations ?? []),
    ...deTaches(lectures.taches),
    ...duPortail(lectures.portail ?? []),
    ...deNotifications(lectures.notifications ?? []),
  ];
  return tous.sort(
    (un, autre) => Number(autre.actionRequise) - Number(un.actionRequise) || (autre.le ?? '').localeCompare(un.le ?? ''),
  );
}

/** « 2026-11-24T10:05:00 » en jour, heures et minutes; une date seule n'a pas d'heure. */
export function momentDe(le: string): { readonly jour: string; readonly heures: string | null; readonly minutes: string } {
  const [jour, heure] = le.split('T');
  if (!heure) {
    return { jour, heures: null, minutes: '' };
  }
  const [heures, minutes] = heure.split(':');
  return { jour, heures, minutes: minutes ?? '00' };
}
