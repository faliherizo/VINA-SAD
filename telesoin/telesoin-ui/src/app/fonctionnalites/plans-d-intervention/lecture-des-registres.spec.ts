import { ComponentFixture, TestBed } from '@angular/core/testing';

import { LectureDesRegistres } from './lecture-des-registres';
import { GabaritDePlan } from './service-gabarits-de-plan';

/** Les rubriques en registre d'une version de plan, à la lecture (Devis 4.2, ADR-0142). */
describe('Registres du plan — lecture', () => {
  let fixture: ComponentFixture<LectureDesRegistres>;
  const gabarit: GabaritDePlan = {
    code: 'pti', version: 1, libelle: 'PTI', aConfirmer: true, definiPar: 'pil', definiA: '2027-03-01T15:00:00Z',
    sections: [
      { code: 'elements', libelle: 'Éléments', nature: 'ELEMENTS', obligatoire: false, champs: [] },
      { code: 'constats', libelle: 'Constats', nature: 'REGISTRE', obligatoire: true, cloture: 'Résolu / satisfait',
        champs: [{ code: 'probleme', libelle: 'Problème', nature: 'TEXTE', obligatoire: true },
          { code: 'heure', libelle: 'Heure', nature: 'HEURE', obligatoire: false }] },
      { code: 'notes', libelle: 'Notes', nature: 'REGISTRE', obligatoire: false, champs: [
        { code: 'note', libelle: 'Note', nature: 'TEXTE', obligatoire: true }] }],
  };

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  it('nomme chaque inscription, ses champs remplis et sa clôture, en mots', async () => {
    TestBed.configureTestingModule({ imports: [LectureDesRegistres] });
    fixture = TestBed.createComponent(LectureDesRegistres);
    fixture.componentRef.setInput('gabarit', gabarit);
    fixture.componentRef.setInput('inscriptions', [
      { cle: 'i1', section: 'constats', numero: 1, inscriteLe: '2027-03-01', initiales: 'JT',
        valeurs: { probleme: 'Plaie' }, closeLe: '2027-03-10', closePar: 'JT' },
      { cle: 'i2', section: 'constats', numero: 2, inscriteLe: '2027-03-01', initiales: 'AB',
        valeurs: { probleme: 'Chute' } }]);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(texte()).toContain('N° 1');
    expect(texte()).toContain('Plaie');
    expect(texte()).toContain('Résolu / satisfait');
    expect(texte()).toContain('Ouverte');
    expect(texte()).not.toContain('Heure');
    expect(texte()).toContain('Aucune inscription.');

    fixture.componentRef.setInput('inscriptions', undefined);
    fixture.detectChanges();
    expect(texte()).not.toContain('N° 1');
  });
});
