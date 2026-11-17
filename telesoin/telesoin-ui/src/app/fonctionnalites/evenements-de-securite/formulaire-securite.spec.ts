import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ChampDeSaisie, FormulaireSecurite, ValeursSaisies } from './formulaire-securite';
import { A_SIGNALER, SIGNALE } from './registre-securite.spec';
import { instant, nombre, saisiePour, texte } from './saisies-securite';

const CHAMPS: readonly ChampDeSaisie[] = [
  { cle: 'titre', libelle: 'Intitulé', type: 'texte', obligatoire: true, aide: 'Court.' },
  { cle: 'circonstances', libelle: 'Circonstances', type: 'zone', aide: 'Brève.' },
  { cle: 'survenuDu', libelle: 'Survenu le', type: 'date' },
  { cle: 'connu', libelle: 'Connu le', type: 'instant' },
  { cle: 'personnes', libelle: 'Personnes', type: 'nombre' },
  { cle: 'approximatif', libelle: 'Approximation', type: 'case' },
  { cle: 'etat', libelle: 'État', type: 'choix', choix: [{ valeur: 'PRISE', libelle: 'Prise' }, { valeur: 'ENVISAGEE', libelle: 'Envisagée' }], defaut: 'PRISE', aide: 'Choisir.' },
  { cle: 'sansAide', libelle: 'Sans aide', type: 'choix' },
];

/** Saisie au registre de sécurité (FONC-S08) : libellés reliés, valeurs relevées, corps envoyés au serveur. */
describe('Saisie au registre de sécurité', () => {
  let fixture: ComponentFixture<FormulaireSecurite>;
  let page: HTMLElement;

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [FormulaireSecurite] });
    fixture = TestBed.createComponent(FormulaireSecurite);
    fixture.componentRef.setInput('champs', CHAMPS);
    fixture.componentRef.setInput('prefixe', 'essai');
    fixture.componentRef.setInput('envoi', 'Envoyer');
    fixture.componentRef.setInput('introduction', 'Introduction.');
    fixture.detectChanges();
    page = fixture.nativeElement as HTMLElement;
  });

  function saisir(selecteur: string, valeur: string, evenement = 'input'): void {
    const champ = page.querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(evenement));
  }

  it('relie chaque libellé à son contrôle, et chaque aide à son champ', () => {
    for (const champ of CHAMPS.filter((candidat) => candidat.type !== 'case')) {
      expect(page.querySelector(`label[for="essai-${champ.cle}"]`)).withContext(champ.cle).not.toBeNull();
    }
    expect(page.querySelector('#essai-titre')!.getAttribute('aria-describedby')).toBe('essai-titre-aide');
    expect(page.querySelector('#essai-sansAide')!.getAttribute('aria-describedby')).toBeNull();
    expect(page.querySelector('#essai-connu')!.getAttribute('type')).toBe('datetime-local');
    expect(page.querySelector('#essai-personnes')!.getAttribute('type')).toBe('number');
    expect(page.querySelector('#essai-survenuDu')!.getAttribute('type')).toBe('date');
    expect(page.querySelector('#essai-titre')!.getAttribute('type')).toBe('text');
    expect(page.textContent).toContain('Introduction.');
  });

  it('rend les valeurs saisies à l’envoi, et annule sur demande', () => {
    let envoyees: ValeursSaisies | undefined;
    let annulee = false;
    fixture.componentInstance.soumis.subscribe((valeurs) => (envoyees = valeurs));
    fixture.componentInstance.annule.subscribe(() => (annulee = true));

    saisir('#essai-titre', 'Fuite');
    saisir('#essai-circonstances', 'Courriel');
    saisir('#essai-etat', 'ENVISAGEE', 'change');
    const caseACocher = page.querySelector<HTMLInputElement>('#essai-approximatif')!;
    caseACocher.checked = true;
    caseACocher.dispatchEvent(new Event('change'));
    page.querySelector('form')!.dispatchEvent(new Event('submit'));

    expect(envoyees).toEqual(jasmine.objectContaining({
      titre: 'Fuite', circonstances: 'Courriel', etat: 'ENVISAGEE', approximatif: true, sansAide: '', personnes: '',
    }));
    page.querySelector<HTMLButtonElement>('button[type="button"]')!.click();
    expect(annulee).toBeTrue();
  });

  it('met en forme les valeurs : texte nettoyé, nombre, instant en UTC, vide absent', () => {
    expect(texte({ a: '  b ' }, 'a')).toBe('b');
    expect(texte({ a: ' ' }, 'a')).toBeNull();
    expect(texte({ a: true }, 'a')).toBeNull();
    expect(nombre({ a: '4' }, 'a')).toBe(4);
    expect(nombre({}, 'a')).toBeNull();
    expect(instant({ a: '2027-03-16T13:05' }, 'a')).toBe(new Date('2027-03-16T13:05').toISOString());
    expect(instant({}, 'a')).toBeNull();
  });

  it('compose le signalement : rubriques, approximations, et la mesure initiale si elle est décrite', () => {
    const signalement = saisiePour('signaler', A_SIGNALER);
    expect(signalement.chemin).toBe('signalement');
    expect(signalement.corps({
      raisonSiInconnus: 'Analyse', circonstances: 'Refus', survenuDu: '2027-03-15', periodeApproximative: true,
      personnes: '3', personnesAuQuebec: '2', description: 'Compte suspendu', etat: 'PRISE', date: '2027-03-16',
    })).toEqual({
      renseignementsVises: null, raisonSiInconnus: 'Analyse', circonstances: 'Refus', cause: null,
      survenuDu: '2027-03-15', survenuAu: null, periodeApproximative: true, personnes: 3, personnesAuQuebec: 2,
      nombresApproximatifs: false, mesures: [{ description: 'Compte suspendu', etat: 'PRISE', date: '2027-03-16' }],
    });
    expect(signalement.corps({ circonstances: 'Refus' })).toEqual(jasmine.objectContaining({ mesures: [] }));
  });

  it('compose chaque suite à son chemin', () => {
    expect(saisiePour('mesure', SIGNALE).corps({ description: 'Formation', etat: 'ENVISAGEE', date: '2027-04-01' }))
      .toEqual({ description: 'Formation', etat: 'ENVISAGEE', date: '2027-04-01' });
    expect(saisiePour('preuve', SIGNALE).corps({ description: 'Copie', conservation: 'Coffre' }))
      .toEqual({ description: 'Copie', conservation: 'Coffre' });
    expect(saisiePour('complement', SIGNALE).corps({ rubrique: 'MESURES', texte: 'Précision' }))
      .toEqual({ rubrique: 'MESURES', texte: 'Précision' });
    expect(saisiePour('rapport', SIGNALE).corps({ causes: 'c', actions: 'a', mesuresDePrevention: 'm' }))
      .toEqual({ causes: 'c', actions: 'a', mesuresDePrevention: 'm' });
    const compteRendu = saisiePour('compte-rendu', SIGNALE);
    expect(compteRendu.chemin).toBe('comptes-rendus');
    expect(compteRendu.champs[0].choix?.map((choix) => choix.valeur)).toEqual(['m1', 'm2']);
    expect(compteRendu.champs[0].defaut).toBe('m1');
    expect(compteRendu.corps({ mesure: 'm1', texte: 'Efficace' })).toEqual({ mesure: 'm1', texte: 'Efficace' });
    expect(saisiePour('compte-rendu', A_SIGNALER).champs[0].defaut).toBe('');
  });
});
