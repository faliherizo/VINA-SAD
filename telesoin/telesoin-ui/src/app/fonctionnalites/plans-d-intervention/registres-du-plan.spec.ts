import { ComponentFixture, TestBed } from '@angular/core/testing';

import { RegistresDuPlan } from './registres-du-plan';
import { GabaritDePlan, InscriptionSaisie, inscriptionsAReviser } from './service-gabarits-de-plan';

/** Les rubriques en registre d'un plan normé, à la saisie (Devis 4.2, ADR-0142). */
describe('Registres du plan — saisie', () => {
  let fixture: ComponentFixture<RegistresDuPlan>;
  let inscriptions: InscriptionSaisie[];
  const gabarit: GabaritDePlan = {
    code: 'pti', version: 1, libelle: 'PTI', aConfirmer: true, definiPar: 'pil', definiA: '2027-03-01T15:00:00Z',
    sections: [
      { code: 'elements', libelle: 'Éléments', nature: 'ELEMENTS', obligatoire: false, champs: [] },
      { code: 'constats', libelle: 'Constats de l’évaluation', nature: 'REGISTRE', obligatoire: true,
        cloture: 'Résolu / satisfait', champs: [
          { code: 'heure', libelle: 'Heure', nature: 'HEURE', obligatoire: false },
          { code: 'jour', libelle: 'Jour', nature: 'DATE', obligatoire: false },
          { code: 'probleme', libelle: 'Problème ou besoin prioritaire', libelleAnglais: 'Priority problem',
            nature: 'TEXTE', obligatoire: true }] },
      { code: 'notes', libelle: 'Notes', nature: 'REGISTRE', obligatoire: false, champs: [
        { code: 'note', libelle: 'Note', nature: 'TEXTE', obligatoire: true }] }],
  };

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [RegistresDuPlan] });
    inscriptions = inscriptionsAReviser([
      { cle: 'i1', section: 'constats', numero: 1, inscriteLe: '2027-03-01', initiales: 'JT',
        valeurs: { probleme: 'Plaie au talon' }, closeLe: '2027-03-10', closePar: 'JT' },
      { cle: 'i2', section: 'constats', numero: 2, inscriteLe: '2027-03-01', initiales: 'JT',
        valeurs: { probleme: 'Risque de chute' } }]);
    fixture = TestBed.createComponent(RegistresDuPlan);
    fixture.componentRef.setInput('gabarit', gabarit);
    fixture.componentRef.setInput('inscriptions', inscriptions);
    fixture.componentRef.setInput('jour', '2027-03-15');
    fixture.detectChanges();
    await fixture.whenStable();
  });

  it('relit les inscriptions reprises, n’offre la clôture qu’à celles qui sont ouvertes', () => {
    expect(texte()).toContain('Constats de l’évaluation (obligatoire)');
    expect(texte()).toContain('Constats de l’évaluation, n° 1');
    expect(texte()).toContain('Plaie au talon');
    expect(texte()).toContain('Résolu / satisfait');
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('#registre-constats-0-close-le')).toBeNull();
    expect(element.querySelector('#registre-constats-1-close-le')).not.toBeNull();
    expect(element.querySelector('#registre-constats-1-close-par')).toBeNull();
    expect(texte()).toContain('Aucune inscription.');
    expect(texte()).not.toContain('Éléments');
  });

  it('dater la clôture demande les initiales de qui clôt', async () => {
    inscriptions[1].closeLe = '2027-03-15';
    fixture.componentRef.setInput('inscriptions', [...inscriptions]);
    fixture.detectChanges();
    await fixture.whenStable();
    expect((fixture.nativeElement as HTMLElement).querySelector('#registre-constats-1-close-par')).not.toBeNull();
  });

  it('ajoute une inscription datée du jour, avec chaque champ selon sa nature, puis la retire', async () => {
    const ecran = fixture.componentInstance as unknown as {
      ajouter(section: unknown): void;
      retirer(inscription: InscriptionSaisie): void;
    };
    ecran.ajouter(gabarit.sections[1]);
    ecran.ajouter(gabarit.sections[2]);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(inscriptions.length).toBe(4);
    expect(inscriptions[2].inscriteLe).toBe('2027-03-15');
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector<HTMLInputElement>('#registre-constats-2-heure')?.type).toBe('time');
    expect(element.querySelector<HTMLInputElement>('#registre-constats-2-jour')?.type).toBe('date');
    expect(element.querySelector('textarea#registre-constats-2-probleme')).not.toBeNull();
    expect(texte()).toContain('Heure (facultatif)');
    expect(texte()).toContain('Constats de l’évaluation, nouvelle inscription');

    ecran.retirer(inscriptions[3]);
    ecran.retirer(inscriptions[2]);
    fixture.detectChanges();
    expect(inscriptions.length).toBe(2);
  });
});
