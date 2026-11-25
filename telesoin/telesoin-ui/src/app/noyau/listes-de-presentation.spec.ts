import { HttpErrorResponse } from '@angular/common/http';

import * as m0 from '../fonctionnalites/gouvernance-ia/registre-ia';
import * as m1 from '../fonctionnalites/nouveautes/rubriques-de-note';
import * as m2 from '../fonctionnalites/rapports/service-constructeur-de-rapports';
import * as m3 from '../fonctionnalites/rapports/service-rapports';
import * as m4 from '../fonctionnalites/soutien/service-soutien';
import * as m5 from '../partage/service-signatures';
import * as m6 from '../fonctionnalites/billetterie/libelles-billetterie';
import * as m7 from '../fonctionnalites/horaires/service-horaires';
import * as m8 from '../fonctionnalites/extraction/service-extraction';
import * as m9 from '../fonctionnalites/demandes/service-demandes';
import * as m10 from '../fonctionnalites/charges/service-charges';
import * as m11 from '../fonctionnalites/dictionnaire-des-interventions/service-dictionnaire-des-interventions';
import * as m12 from '../fonctionnalites/taches/service-taches';
import * as m13 from '../fonctionnalites/exploitation/incidents-exploitation';
import * as m14 from '../fonctionnalites/modeles/modeles';
import * as m15 from '../fonctionnalites/protocoles/service-protocoles';
import * as m16 from '../fonctionnalites/services-rendus/service-services-rendus';
import * as m17 from '../fonctionnalites/evenements-de-securite/modeles-securite';
import { VueEvenementDeSecurite } from '../fonctionnalites/evenements-de-securite/modeles-securite';
import { ActionSurEvenement } from '../fonctionnalites/evenements-de-securite/registre-securite';
import { saisiePour } from '../fonctionnalites/evenements-de-securite/saisies-securite';
import { refusEnClair } from '../fonctionnalites/services-rendus/service-services-rendus';
import { commandeDeVerification, EXEMPLE_DE_LOT, EXEMPLE_DE_TRAME, EXEMPLE_D_APPAIRAGE } from '../fonctionnalites/integration/exemples-d-integration';
import { EtatAlerte, NiveauAlerte, Parametre, libelleEtat, libelleNiveau, libelleParametre } from '../partage/modeles';

type Traduire = (cle: string) => string;

/** Tous les textes d'une valeur, accesseurs compris. */
function textes(valeur: unknown): string[] {
  if (typeof valeur === 'string') return [valeur];
  if (valeur === null || typeof valeur !== 'object') return [];
  return Object.values(valeur).flatMap(textes);
}

/** Les listes et libellés de présentation suivent la traduction de l'écran (critère 1.2, ADR-0108). */
describe('Listes de présentation', () => {
  const listes: readonly (readonly [string, (traduire?: Traduire) => unknown])[] = [
    ['registre-ia#CATEGORIES', m0.CATEGORIES as never],
    ['rubriques-de-note#RUBRIQUES', m1.RUBRIQUES as never],
    ['rubriques-de-note#PUBLICS', m1.PUBLICS as never],
    ['service-constructeur-de-rapports#LIBELLES_DES_COMPARAISONS', m2.LIBELLES_DES_COMPARAISONS as never],
    ['service-rapports#OPERATEURS', m3.OPERATEURS as never],
    ['service-soutien#PORTEES', m4.PORTEES as never],
    ['service-signatures#ETATS_EN_CLAIR', m5.ETATS_EN_CLAIR as never],
    ['service-signatures#ETAPES_EN_CLAIR', m5.ETAPES_EN_CLAIR as never],
    ['libelles-billetterie#CATEGORIES', m6.CATEGORIES as never],
    ['libelles-billetterie#PRIORITES', m6.PRIORITES as never],
    ['libelles-billetterie#ETATS', m6.ETATS as never],
    ['libelles-billetterie#FAITS', m6.FAITS as never],
    ['libelles-billetterie#RESPECTS', m6.RESPECTS as never],
    ['service-horaires#JOURS', m7.JOURS as never],
    ['service-extraction#FORMATS', m8.FORMATS as never],
    ['service-demandes#CATEGORIES', m9.CATEGORIES as never],
    ['service-charges#LIBELLES_DES_PROVENANCES', m10.LIBELLES_DES_PROVENANCES as never],
    ['service-dictionnaire-des-interventions#LISTES_DOCUMENTEES', m11.LISTES_DOCUMENTEES as never],
    ['service-taches#ETATS_TACHE', m12.ETATS_TACHE as never],
    ['incidents-exploitation#LIBELLES_DES_GRAVITES', m13.LIBELLES_DES_GRAVITES as never],
    ['incidents-exploitation#RESPECTS', m13.RESPECTS as never],
    ['modeles#ISSUES', m14.ISSUES as never],
    ['service-protocoles#PARAMETRES', m15.PARAMETRES as never],
    ['service-protocoles#NIVEAUX', m15.NIVEAUX as never],
    ['service-protocoles#TYPES_DE_REGLE', m15.TYPES_DE_REGLE as never],
    ['service-services-rendus#LIBELLES_DES_MECANISMES', m16.LIBELLES_DES_MECANISMES as never],
    ['service-services-rendus#LIBELLES_DES_CONSTATS_DE_POSITION', m16.LIBELLES_DES_CONSTATS_DE_POSITION as never],
    ['service-services-rendus#LIBELLES_DES_SITUATIONS', m16.LIBELLES_DES_SITUATIONS as never],
    ['modeles-securite#ETAPES', m17.ETAPES as never],
    ['modeles-securite#NATURES', m17.NATURES as never],
    ['modeles-securite#RUBRIQUES', m17.RUBRIQUES as never],
    ['modeles-securite#REGLES', m17.REGLES as never],
  ];

  for (const [nom, liste] of listes) {
    it(`${nom} : livrée en français, rendue par la traduction de l’écran`, () => {
      const traduits = textes(liste((cle) => `en:${cle}`)).filter((texte) => texte.startsWith('en:'));
      expect(traduits.length).toBeGreaterThan(0);
      const livres = textes(liste());
      expect(livres.some((texte) => texte.startsWith('ecran.') || texte.trim() === '')).toBeFalse();
      expect(livres.length).toBe(textes(liste((cle) => `en:${cle}`)).length);
    });
  }

  it('niveau, état et paramètre d’une alerte : livrés en français, traduits à la demande', () => {
    const en = ((cle: string) => `en:${cle}`) as never;
    const niveaux: NiveauAlerte[] = ['INFORMATION', 'VIGILANCE', 'URGENTE', 'CRITIQUE'];
    const etats: EtatAlerte[] = ['GENEREE', 'CONSULTEE', 'PRISE_EN_CHARGE', 'ESCALADEE', 'FERMEE'];
    const parametres: Parametre[] = ['POIDS', 'TEMPERATURE', 'SATURATION_OXYGENE', 'FREQUENCE_CARDIAQUE', 'TENSION_SYSTOLIQUE',
      'TENSION_DIASTOLIQUE', 'GLYCEMIE', 'PRISE_MEDICAMENT', 'CHUTE_DETECTEE', 'ACTIVITE'];
    expect(niveaux.map((niveau) => libelleNiveau(niveau))).toEqual(['Information', 'Vigilance', 'Urgente', 'Critique']);
    expect(etats.map((etat) => libelleEtat(etat))).toEqual(['Nouvelle', 'Consultée', 'Prise en charge', 'Escaladée', 'Fermée']);
    expect(new Set(parametres.map((parametre) => libelleParametre(parametre))).size).toBe(parametres.length);
    expect(libelleParametre('POIDS', en)).toBe('en:ecran.modeles.poids');
  });

  it('chaque saisie d’un événement de sécurité se lit dans la langue de l’écran', () => {
    const evenement = { inscriptions: [] } as unknown as VueEvenementDeSecurite;
    const actions = ['signaler', 'mesure', 'compte-rendu', 'preuve', 'complement', 'rapport'] as const satisfies readonly ActionSurEvenement[];
    for (const action of actions) {
      expect(textes(saisiePour(action, evenement, ((cle: string) => `en:${cle}`) as never)).filter((texte) => texte.startsWith('en:')).length)
        .withContext(action).toBeGreaterThan(2);
    }
  });

  it('un refus du service rendu : le detail du serveur, sinon un repli traduit selon le statut', () => {
    const refus = (status: number, error: unknown = null) => refusEnClair(new HttpErrorResponse({ status, error }), ((cle: string) => cle) as never);
    expect(refus(422, { detail: 'Déjà confirmé.' })).toBe('Déjà confirmé.');
    expect(new Set([refus(403), refus(404), refus(500)]).size).toBe(3);
    expect(refusEnClair(null)).toBe('Le serveur a refusé la demande.');
  });

  it('les exemples d’intégration sont du code recopiable', () => {
    for (const exemple of [EXEMPLE_D_APPAIRAGE, EXEMPLE_DE_TRAME, EXEMPLE_DE_LOT]) expect(exemple).toMatch(/^POST \/api\//);
    expect(commandeDeVerification('hote.ca').split('\n')[1]).toBe('  https://hote.ca/api/objets-connectes/trames \\');
  });
});
