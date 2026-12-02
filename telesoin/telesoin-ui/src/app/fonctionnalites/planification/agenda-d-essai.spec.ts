import { Agenda as VueAgenda, Occurrence } from './service-planification';

/**
 * Données fictives des essais de l'agenda (US-575) : une journée de l'équipe « SAD Gaspé-Nord » — une visite
 * assignée avec avertissement accepté et consigne, une rencontre sans usager non assignée, une annulée.
 */
export const EQUIPE = { identifiant: 'e-1', libelle: 'SAD Gaspé-Nord', membres: ['inf.tremblay', 'ts.cote'] };

const CHOIX = (id: string, libelle: string) => ({ id, code: id.toUpperCase(), libelle });

export function occurrence(modifications: Partial<Occurrence> = {}): Occurrence {
  return {
    identifiant: 'o-1', intervention: 'i-1', jour: '2026-12-01', debut: '08:30', fin: '09:15',
    debutLocal: '2026-12-01T08:30', dureeMinutes: 45, mode: CHOIX('visite', 'Visite à domicile'),
    service: CHOIX('plaie', 'Soins de plaie'), priorite: CHOIX('haute', 'Haute'), lieu: '12, rue des Érables, Gaspé',
    usager: { identifiant: 'u-1', nom: 'Tremblay, Louise' }, equipe: { id: 'e-1', code: null, libelle: 'SAD Gaspé-Nord' },
    participants: [{ intervenant: 'inf.tremblay', motifDAcceptation: 'Remplacement', avertissementsAcceptes: ['Hors quart'] }],
    competencesRequises: ['Soins de plaies'], statut: 'PREVUE', libelleStatut: 'Prévue', motifAnnulation: null,
    recurrence: 'Chaque semaine', consignes: [{ categorie: 'Intervention à deux', texte: 'Visite à deux' }],
    ...modifications,
  };
}

export const VISITE = occurrence();
export const RENCONTRE = occurrence({
  identifiant: 'o-2', debut: '11:00', fin: '12:00', debutLocal: '2026-12-01T11:00', dureeMinutes: 60, usager: null,
  mode: CHOIX('rencontre', 'Rencontre interprofessionnelle'), service: CHOIX('psi', 'PSI'), participants: [],
  competencesRequises: [], consignes: undefined, recurrence: 'Intervention unique',
});
export const ANNULEE = occurrence({
  identifiant: 'o-3', debut: '14:00', fin: '14:30', dureeMinutes: 30, participants: [], statut: 'ANNULEE',
  libelleStatut: 'Annulée', motifAnnulation: 'Usagère hospitalisée', consignes: [],
});
export const DEPLACEE = occurrence({
  identifiant: 'o-4', debut: '15:00', fin: '15:45', statut: 'DEPLACEE', libelleStatut: 'Déplacée', consignes: [],
  participants: [{ intervenant: 'ts.cote', motifDAcceptation: null, avertissementsAcceptes: [] }],
});

export function jourDEquipe(occurrences: readonly Occurrence[] = [VISITE, RENCONTRE, ANNULEE, DEPLACEE]): VueAgenda {
  return {
    portee: 'Agenda de l’équipe SAD Gaspé-Nord', vue: 'JOUR', du: '2026-12-01', au: '2026-12-01',
    fuseau: 'America/Toronto', jours: [{ date: '2026-12-01', libelle: 'Mardi 1 décembre 2026', occurrences }],
  };
}

export function semaine(): VueAgenda {
  const jours = ['2026-11-30', '2026-12-01', '2026-12-02', '2026-12-03', '2026-12-04', '2026-12-05', '2026-12-06'];
  return {
    portee: 'Mon agenda', vue: 'SEMAINE', du: jours[0], au: jours[6], fuseau: 'America/Toronto',
    jours: jours.map((date) => ({ date, libelle: `Jour ${date}`, occurrences: date === '2026-12-01' ? [VISITE] : [] })),
  };
}
