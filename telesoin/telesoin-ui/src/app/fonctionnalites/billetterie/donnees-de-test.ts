import { DemandeDeSoutien } from './service-billetterie';

/** Une demande de soutien telle que l'API la rend, pour les essais des deux écrans (ADR-0105). */
export function demandeDEssai(modifications: Partial<DemandeDeSoutien> = {}): DemandeDeSoutien {
  return {
    identifiant: 'd1',
    numero: 'SOU-2026-000123',
    etablissement: 'CIUSSS-CN',
    demandeur: 'louise',
    categorie: 'ANOMALIE',
    objet: 'Agenda vide',
    description: 'L’agenda de l’équipe ne s’affiche plus.',
    graviteDeclaree: 'P2',
    etat: 'OUVERT',
    ouvertA: '2026-11-24T14:00:00Z',
    priseEnCharge: { depuis: '2026-11-24T14:00:00Z', limite: '2026-11-24T16:00:00Z', respect: 'EN_COURS' },
    resolution: { respect: 'SANS_CIBLE' },
    faits: [
      { identifiant: 'f1', nature: 'OUVERTURE', auteur: 'louise', survenuA: '2026-11-24T14:00:00Z', texte: '', interne: false },
    ],
    ...modifications,
  };
}
