import { Role } from './contexte-utilisateur';
import { PLAN_DE_NAVIGATION } from './plan-de-navigation';
import {
  DestinationOfferte,
  RUBRIQUES,
  RubriqueOfferte,
  cheminDe,
  composerLesRubriques,
  filDAriane,
  rubriqueDeLAdresse,
} from './rubriques';

function destination(chemin: string, groupe = 'Suivi'): DestinationOfferte {
  return { chemin, libelle: `Écran ${chemin}`, precision: `À quoi sert ${chemin}`, groupe };
}

const libelles = (cle: string) => ({ libelle: `Rubrique ${cle}`, precision: `Précision ${cle}` });

/** US-568, ADR-0181 : le rangement des écrans en rubriques, posé sur le plan et sur l'offre du serveur. */
describe('Rubriques du rail', () => {
  describe('le rangement', () => {
    const chemins = [...new Set(PLAN_DE_NAVIGATION.flatMap((groupe) => groupe.entrees.map((entree) => entree.chemin)))];
    const ranges = RUBRIQUES.flatMap((rubrique) => rubrique.chemins);

    it('range chaque destination du plan, une fois et une seule', () => {
      expect(chemins.filter((chemin) => !ranges.includes(chemin))).withContext('destinations sans rubrique').toEqual([]);
      expect(ranges.filter((chemin, rang) => ranges.indexOf(chemin) !== rang)).withContext('rangées deux fois').toEqual([]);
      expect(ranges.filter((chemin) => !chemins.includes(chemin))).withContext('absentes du plan').toEqual([]);
    });

    it('ne montre jamais plus de sept rubriques dans le rail à un même rôle, ni à la coordination la plus chargée', () => {
      const rolesDe = (chemin: string): readonly Role[] =>
        PLAN_DE_NAVIGATION.flatMap((groupe) => groupe.entrees).filter((entree) => entree.chemin === chemin)
          .flatMap((entree) => entree.roles);
      const profils: readonly (readonly Role[])[] = [
        ['ROLE_TS_INTERVENANT'], ['ROLE_TS_INSCRIPTION'], ['ROLE_TS_PILOTAGE'], ['ROLE_TS_PARC'], ['ROLE_TS_EXTRACTION'],
        ['ROLE_TS_PARTENAIRE'], ['ROLE_TS_USAGER'], ['ROLE_TS_PROCHE'], ['ROLE_TS_MILIEU_VIE'], ['ROLE_TS_ADMINISTRATION'],
        ['ROLE_TS_SUPER_ADMIN'], ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE', 'ROLE_TS_INSCRIPTION'],
      ];
      for (const roles of profils) {
        const visibles = RUBRIQUES.filter((rubrique) => rubrique.place === 'rail').filter((rubrique) =>
          rubrique.atterrissage !== undefined || rubrique.chemins.some((chemin) => rolesDe(chemin).some((role) => roles.includes(role))));
        expect(visibles.length).withContext(roles.join('+')).toBeLessThanOrEqual(7);
      }
    });

    it('a une seule rubrique d’administration, une seule au panneau du compte et une seule dans la barre', () => {
      expect(RUBRIQUES.filter((rubrique) => rubrique.place === 'administration').length).toBe(1);
      expect(RUBRIQUES.filter((rubrique) => rubrique.place === 'compte').length).toBe(1);
      expect(RUBRIQUES.filter((rubrique) => rubrique.place === 'barre').map((rubrique) => rubrique.cle)).toEqual(['messages']);
    });

    it('range les échanges et la messagerie sous « Messages », hors du rail (US-580, maquette E16)', () => {
      const messages = RUBRIQUES.find((rubrique) => rubrique.cle === 'messages');
      expect(messages).toEqual(jasmine.objectContaining({
        place: 'barre', atterrissage: '/messages', chemins: ['/echanges', '/messagerie'],
      }));
    });
  });

  describe('la composition', () => {
    it('écarte une rubrique sans destination offerte, sauf celle qui a sa propre page', () => {
      const rubriques = composerLesRubriques([destination('/demandes'), destination('/listes-d-attente')], libelles);
      expect(rubriques.map((rubrique) => rubrique.cle)).toEqual(['journee', 'demandes', 'messages']);
      expect(rubriques[0]).toEqual(jasmine.objectContaining({ lien: '/accueil', destinations: [], place: 'rail' }));
    });

    it('mène à la destination unique, ou à la page d’atterrissage de la rubrique', () => {
      const rubriques = composerLesRubriques(
        [destination('/demandes'), destination('/registre-usagers'), destination('/cohorte')],
        libelles,
      );
      const parCle = new Map(rubriques.map((rubrique) => [rubrique.cle, rubrique]));
      expect(parCle.get('demandes')?.lien).toBe('/demandes');
      expect(parCle.get('usagers')?.lien).toBe('/rubriques/usagers');
      expect(parCle.get('usagers')?.libelle).toBe('Rubrique usagers');
      expect(parCle.get('usagers')?.precision).toBe('Précision usagers');
      expect(parCle.get('usagers')?.prefixes).toEqual(['/usagers/']);
      expect(parCle.get('demandes')?.prefixes).toEqual([]);
    });

    it('s’ouvre sur son adresse d’ouverture quand sa condition est offerte : les indicateurs sur les cibles (US-579)', () => {
      const avecRapports = composerLesRubriques([destination('/rapports'), destination('/extraction')], libelles);
      expect(avecRapports.find((rubrique) => rubrique.cle === 'indicateurs')?.lien).toBe('/rapports/cibles');
      const sansRapports = composerLesRubriques([destination('/utilisation'), destination('/extraction')], libelles);
      expect(sansRapports.find((rubrique) => rubrique.cle === 'indicateurs')?.lien).toBe('/rubriques/indicateurs');
    });

    it('présente les destinations dans l’ordre de la rubrique, non dans celui de l’offre', () => {
      const [, usagers] = composerLesRubriques([destination('/cohorte'), destination('/registre-usagers')], libelles);
      expect(usagers.destinations.map((offerte) => offerte.chemin)).toEqual(['/registre-usagers', '/cohorte']);
    });
  });

  describe('la rubrique d’une adresse', () => {
    const rubriques = composerLesRubriques(
      [destination('/signatures'), destination('/signatures/regles'), destination('/registre-usagers'), destination('/cohorte'),
        destination('/demandes')],
      libelles,
    );

    it('se lit sur la page propre, la page d’atterrissage, une destination ou un sous-chemin', () => {
      expect(rubriqueDeLAdresse('/accueil', rubriques)?.cle).toBe('journee');
      expect(rubriqueDeLAdresse('/rubriques/usagers?x=1', rubriques)?.cle).toBe('usagers');
      expect(rubriqueDeLAdresse('/demandes/d-1#piece', rubriques)?.cle).toBe('demandes');
    });

    it('retient la destination la plus longue : « /signatures/regles » relève de l’administration', () => {
      expect(rubriqueDeLAdresse('/signatures/regles', rubriques)?.cle).toBe('administration');
      expect(rubriqueDeLAdresse('/signatures', rubriques)?.cle).toBe('journee');
    });

    it('rattache une adresse hors plan par préfixe, et ne rattache pas l’inconnu', () => {
      expect(rubriqueDeLAdresse('/usagers/u-1/fiche', rubriques)?.cle).toBe('usagers');
      expect(rubriqueDeLAdresse('/parametrage/types-de-plan', rubriques)?.cle).toBe('administration');
      expect(rubriqueDeLAdresse('/inconnu', rubriques)).toBeNull();
      expect(rubriqueDeLAdresse('/demandes-de-soutien', rubriques)).toBeNull();
    });

    it('rattache les vues de la page Messages à sa rubrique, et non au rail', () => {
      const avecLesMessages = composerLesRubriques([destination('/echanges'), destination('/messagerie')], libelles);
      expect(rubriqueDeLAdresse('/messages', avecLesMessages)?.cle).toBe('messages');
      expect(rubriqueDeLAdresse('/echanges/f-1', avecLesMessages)?.place).toBe('barre');
      expect(filDAriane('/echanges/f-1', rubriqueDeLAdresse('/echanges/f-1', avecLesMessages), 'Échanges')).toEqual([
        { libelle: 'Rubrique messages', lien: '/messages' },
        { libelle: 'Écran /echanges', lien: '/echanges' },
        { libelle: 'Échanges', lien: null },
      ]);
    });

    it('lit le chemin sans paramètres ni fragment', () => {
      expect(cheminDe('/a/b?c=d#e')).toBe('/a/b');
    });
  });

  describe('le fil d’Ariane', () => {
    const usagers: RubriqueOfferte = {
      cle: 'usagers', place: 'rail', libelle: 'Usagers', precision: '', lien: '/rubriques/usagers',
      destinations: [destination('/registre-usagers'), destination('/cohorte')], prefixes: ['/usagers/'],
    };
    const unique: RubriqueOfferte = { ...usagers, cle: 'demandes', libelle: 'Demandes', lien: '/demandes',
      destinations: [destination('/demandes')], prefixes: [] };

    it('mène de la rubrique à la page courante, qui ne porte pas de lien', () => {
      expect(filDAriane('/cohorte', usagers, 'Cohorte suivie')).toEqual([
        { libelle: 'Usagers', lien: '/rubriques/usagers' },
        { libelle: 'Cohorte suivie', lien: null },
      ]);
    });

    it('passe par la destination qui contient la page quand on est plus bas', () => {
      // La destination unique est aussi le lien de la rubrique : elle n'est pas nommée deux fois.
      expect(filDAriane('/demandes/d-1', unique, 'Demande')).toEqual([
        { libelle: 'Demandes', lien: '/demandes' },
        { libelle: 'Demande', lien: null },
      ]);
      expect(filDAriane('/registre-usagers/import', usagers, 'Import')).toEqual([
        { libelle: 'Usagers', lien: '/rubriques/usagers' },
        { libelle: 'Écran /registre-usagers', lien: '/registre-usagers' },
        { libelle: 'Import', lien: null },
      ]);
    });

    it('ne nomme qu’une fois une rubrique et sa destination de même nom, en gardant le lien le plus précis', () => {
      const homonyme: RubriqueOfferte = { ...usagers, cle: 'demandes', libelle: 'Demandes', lien: '/rubriques/demandes',
        destinations: [{ ...destination('/demandes'), libelle: 'Demandes' }], prefixes: [] };
      expect(filDAriane('/demandes/d-1', homonyme, 'Demande de services')).toEqual([
        { libelle: 'Demandes', lien: '/demandes' },
        { libelle: 'Demande de services', lien: null },
      ]);
    });

    it('est vide sur une page de premier niveau, hors rubrique ou sans titre', () => {
      expect(filDAriane('/rubriques/usagers', usagers, 'Usagers')).toEqual([]);
      expect(filDAriane('/demandes', unique, 'Demandes')).toEqual([]);
      expect(filDAriane('/cohorte', null, 'Cohorte')).toEqual([]);
      expect(filDAriane('/cohorte', usagers, '')).toEqual([]);
    });

    it('nomme la rubrique seule au-dessus d’une page hors plan', () => {
      expect(filDAriane('/usagers/u-1/fiche', usagers, 'Fiche de l’usager')).toEqual([
        { libelle: 'Usagers', lien: '/rubriques/usagers' },
        { libelle: 'Fiche de l’usager', lien: null },
      ]);
    });
  });
});
