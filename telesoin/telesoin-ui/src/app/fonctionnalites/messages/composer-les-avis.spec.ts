import type { VueChangement } from '../interfaces/service-interfaces';
import type { AvisDAffectation } from '../planification/avis-d-affectation';
import type { CorrectionAApprouver } from '../services-rendus/service-services-rendus';
import { composerLesAvis, momentDe } from './composer-les-avis';

export const CHANGEMENT = {
  identifiant: 'c-1', usager: 'u-1', nomUsager: 'Louise Tremblay', nature: 'HOSPITALISATION', libelleNature: 'Hospitalisation',
  proposeUneSuspension: true, survenue: '2026-11-30', source: 'I-CLSC', signaleLe: '2026-12-01T08:15:00', aDecider: true,
  issue: null, suspension: null, motif: null, decidePar: null, decideLe: null, annulation: null,
} as VueChangement;

export const CORRECTION = {
  serviceRendu: 's-1', occurrence: 'o-1', jour: '2026-11-28', usager: 'Gérard Lévesque', equipe: 'SAD Est',
  enVigueur: { numero: 1 }, proposee: { numero: 2 }, peutDecider: true,
} as unknown as CorrectionAApprouver;

export const AFFECTATION: AvisDAffectation = {
  identifiant: 'a-1', occurrence: 'o-2', debut: '2026-12-03T09:30', nature: 'CONFIEE', natureEnClair: 'Intervention confiée',
  motif: 'Absence de la titulaire', par: 'Paul Côté', le: '2026-12-01T07:00:00', prisEnConnaissance: false,
};

/** US-580 (maquette E16 ⑤, Q-E16-1) : les avis composés à partir des lectures existantes. */
describe('Composition des avis réunis', () => {
  it('rien à composer sans lecture', () => {
    expect(composerLesAvis({})).toEqual([]);
  });

  it('écrit chaque source en avis, avec sa nature, son objet, sa date et son geste', () => {
    const avis = composerLesAvis({
      changements: [CHANGEMENT, { ...CHANGEMENT, identifiant: 'c-2', aDecider: false }],
      corrections: [CORRECTION, { ...CORRECTION, serviceRendu: 's-2', usager: null, peutDecider: true },
        { ...CORRECTION, serviceRendu: 's-3', peutDecider: false }],
      affectations: [AFFECTATION, { ...AFFECTATION, identifiant: 'a-2', prisEnConnaissance: true }],
      taches: { ouvertes: 4, enRetard: 2, faitesTrenteJours: 0 },
      portail: [{ nature: 'NOUVELLE_DEMANDE', libelle: 'Nouvelle demande : G. Lévesque', actionRequise: true,
        le: '2026-11-29T10:00:00', reference: 'd-1' }],
      notifications: [{ identifiant: 'n-1', sujet: 'ROUTE', titre: 'Votre tournée a changé', corps: 'Deux visites déplacées',
        lien: '/agenda', le: '2026-12-01T09:00:00' }],
    });

    expect(avis.map((un) => un.identifiant)).toEqual([
      'changement:c-1', 'affectation:a-1', 'portail:NOUVELLE_DEMANDE:d-1:2026-11-29T10:00:00', 'correction:s-1:2',
      'correction:s-2:2', 'taches:en-retard', 'notification:n-1',
    ]);
    const parNature = new Map(avis.map((un) => [un.identifiant, un]));
    expect(parNature.get('changement:c-1')).toEqual(jasmine.objectContaining({
      objet: 'Hospitalisation — Louise Tremblay', le: '2026-12-01T08:15:00', actionRequise: true,
      geste: { sorte: 'lien', chemin: '/changements-de-situation' },
    }));
    expect(parNature.get('correction:s-1:2')?.objet).toBe('Gérard Lévesque — SAD Est');
    expect(parNature.get('correction:s-2:2')?.objet).toBe('SAD Est');
    expect(parNature.get('correction:s-2:2')?.geste).toEqual({ sorte: 'lien', chemin: '/services-rendus/corrections' });
    expect(parNature.get('affectation:a-1')).toEqual(jasmine.objectContaining({
      objet: 'Intervention confiée', detail: 'Absence de la titulaire', le: '2026-12-01T07:00:00', debut: '2026-12-03T09:30',
      geste: { sorte: 'prise-de-connaissance', avis: 'a-1' },
    }));
    expect(parNature.get('taches:en-retard')).toEqual(jasmine.objectContaining({ nombre: 2, le: null, geste: { sorte: 'lien', chemin: '/taches' } }));
    expect(parNature.get('notification:n-1')).toEqual(jasmine.objectContaining({
      actionRequise: false, objet: 'Votre tournée a changé', detail: 'Deux visites déplacées', geste: { sorte: 'lien', chemin: '/agenda' },
    }));
  });

  it('l’information du portail suit ce qui demande un geste; aucune tâche en retard, aucun avis de tâches', () => {
    const avis = composerLesAvis({
      taches: { ouvertes: 4, enRetard: 0, faitesTrenteJours: 0 },
      portail: [
        { nature: 'MANDAT_TERMINE', libelle: 'Mandat terminé', actionRequise: false, le: '2026-11-30T10:00:00', reference: 'm-1' },
        { nature: 'ECHEANCE', libelle: 'Échéance proche', actionRequise: true, le: '2026-11-20T10:00:00', reference: 'm-2' },
      ],
    });
    expect(avis.map((un) => un.objet)).toEqual(['Échéance proche', 'Mandat terminé']);
    expect(composerLesAvis({ taches: null })).toEqual([]);
  });

  it('lit un instant local en jour, heures et minutes; une date seule n’a pas d’heure', () => {
    expect(momentDe('2026-12-03T09:30:00')).toEqual({ jour: '2026-12-03', heures: '09', minutes: '30' });
    expect(momentDe('2026-12-03T09')).toEqual({ jour: '2026-12-03', heures: '09', minutes: '00' });
    expect(momentDe('2026-11-28')).toEqual({ jour: '2026-11-28', heures: null, minutes: '' });
  });
});
