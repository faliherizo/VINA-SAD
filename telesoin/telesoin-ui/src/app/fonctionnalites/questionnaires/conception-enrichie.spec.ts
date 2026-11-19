import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ConceptionEnrichie } from './conception-enrichie';
import {
  DimensionsOffertes,
  ServiceFormulairesEnrichis,
  VueEssai,
  VueRetrait,
} from './service-formulaires-enrichis';
import { VueBrouillon } from './service-questionnaires';

/** Doublure du service : signaux réglables et appels espionnés. */
class ServiceDEssai {
  readonly sources = signal([]);
  readonly dimensions = signal<DimensionsOffertes | null>(null);
  readonly retraits = signal<readonly VueRetrait[]>([]);
  readonly chargerLesDimensions = jasmine.createSpy('chargerLesDimensions').and.resolveTo(undefined);
  readonly chargerLesRetraits = jasmine.createSpy('chargerLesRetraits').and.resolveTo(undefined);
  readonly structurer = jasmine.createSpy('structurer').and.resolveTo(true);
  readonly rendreApplicable = jasmine.createSpy('rendreApplicable').and.resolveTo(true);
  readonly essayer = jasmine.createSpy('essayer');
  readonly retirer = jasmine.createSpy('retirer').and.resolveTo(true);
}

/** Lot A3 (ADR-0032) : structure, applicabilité, essai en bac à sable et retrait daté. */
describe('Conception enrichie d’un formulaire', () => {
  let fixture: ComponentFixture<ConceptionEnrichie>;
  let service: ServiceDEssai;

  const brouillon: VueBrouillon = {
    code: 'EVAL',
    titre: 'Évaluation',
    modifiePar: 'pilote',
    modifieA: null,
    destination: 'INTERVENANT',
    questions: [
      {
        code: 'POIDS',
        libelle: 'Poids',
        aide: null,
        type: 'NUMERIQUE',
        choix: [],
        obligatoire: true,
        condition: null,
      },
    ],
    sections: [{ code: 'MESURES', libelle: 'Mesures', repetable: false, maximum: 1 }],
    validations: [{ code: 'V1', expression: 'POIDS > 0', message: 'Un poids positif.', codeQuestion: 'POIDS' }],
    applicabilite: {
      professions: ['INF'],
      roles: [],
      services: [],
      programmes: [],
      territoires: [],
      contextes: [],
    },
  };

  const essai: VueEssai = {
    formulaire: { code: 'EVAL', numeroVersion: 1, titre: 'Évaluation', questions: brouillon.questions },
    aujourdhui: '2026-11-19',
    posees: ['POIDS'],
    retenues: { POIDS: '72' },
    occurrences: {},
    anomalies: [{ cle: 'POIDS', nature: 'VALIDATION', code: 'V1', message: 'Un poids positif.' }],
  };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const bouton = (id: string): HTMLButtonElement => racine().querySelector<HTMLButtonElement>(`#${id}`)!;

  async function stabiliser(): Promise<void> {
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function saisir(selecteur: string, valeur: string, evenement = 'input'): void {
    const champ = racine().querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(evenement));
  }

  beforeEach(async () => {
    service = new ServiceDEssai();
    service.dimensions.set({
      professions: [
        { code: 'INF', libelle: 'Infirmière', active: true },
        { code: 'TS', libelle: 'Travailleuse sociale', active: false },
      ],
      roles: [],
      services: [],
      programmes: [],
      territoires: [],
      contextes: [{ code: 'DOMICILE', libelle: 'Visite à domicile', active: true }],
    });
    TestBed.configureTestingModule({
      imports: [ConceptionEnrichie],
      providers: [{ provide: ServiceFormulairesEnrichis, useValue: service }],
    });
    fixture = TestBed.createComponent(ConceptionEnrichie);
    fixture.componentRef.setInput('brouillon', brouillon);
    fixture.componentRef.setInput('versions', [
      { numeroVersion: 1, titre: 'Évaluation', entreeEnVigueur: '2026-11-01', nombreDeQuestions: 1, destination: 'INTERVENANT' },
      { numeroVersion: 2, titre: 'Évaluation', entreeEnVigueur: '2026-11-10', nombreDeQuestions: 1, destination: 'INTERVENANT' },
    ]);
    await stabiliser();
  });

  it('recopie le brouillon, charge dimensions et retraits, et étiquette chaque contrôle', () => {
    expect(service.chargerLesDimensions).toHaveBeenCalled();
    expect(service.chargerLesRetraits).toHaveBeenCalledWith('EVAL');
    expect(racine().querySelector<HTMLInputElement>('#eval-section-code-0')!.value).toBe('MESURES');
    expect(racine().querySelector('label[for="eval-validation-message-0"]')).not.toBeNull();
    const cases = racine().querySelectorAll<HTMLInputElement>('.dimension input[type="checkbox"]');
    expect(cases.length).toBe(3);
    expect(cases[0].checked).toBeTrue();
    expect(racine().textContent).toContain('(désactivée)');
    expect(racine().textContent).toContain('ne restreint rien');
  });

  it('ajoute, modifie, retire et enregistre sections et validations', async () => {
    bouton('eval-ajouter-section').click();
    await stabiliser();
    saisir('#eval-section-libelle-1', 'Plaies');
    const repetable = racine().querySelectorAll<HTMLInputElement>('.ligne input[type="checkbox"]')[1];
    repetable.checked = true;
    repetable.dispatchEvent(new Event('change'));
    await stabiliser();
    saisir('#eval-section-maximum-1', '5');
    saisir('#eval-section-code-1', 'plaies');
    bouton('eval-ajouter-validation').click();
    await stabiliser();
    saisir('#eval-validation-expression-1', ' POIDS < 300 ');
    saisir('#eval-validation-message-1', 'Moins de 300 kg.');
    saisir('#eval-validation-code-1', 'v2');
    saisir('#eval-validation-question-1', 'POIDS', 'change');
    await stabiliser();

    bouton('eval-enregistrer-structure').click();
    await stabiliser();

    const [code, sections, validations] = service.structurer.calls.mostRecent().args;
    expect(code).toBe('EVAL');
    expect(sections[1]).toEqual({ code: 'PLAIES', libelle: 'Plaies', repetable: true, maximum: 5 });
    expect(validations[1]).toEqual({
      code: 'V2',
      expression: 'POIDS < 300',
      message: 'Moins de 300 kg.',
      codeQuestion: 'POIDS',
    });
    expect(racine().textContent).toContain('Sections et validations enregistrées.');

    racine().querySelectorAll<HTMLButtonElement>('.ligne button')[0].click();
    await stabiliser();
    bouton('eval-enregistrer-structure').click();
    await stabiliser();
    expect(service.structurer.calls.mostRecent().args[1].length).toBe(1);
  });

  it('ne retient une section répétée que si elle l’est, et retire une validation', async () => {
    saisir('#eval-section-code-0', 'mesures');
    racine()
      .querySelectorAll<HTMLButtonElement>('.ligne button')[1]
      .click();
    await stabiliser();
    service.structurer.and.resolveTo(false);
    bouton('eval-enregistrer-structure').click();
    await stabiliser();
    const [, sections, validations] = service.structurer.calls.mostRecent().args;
    expect(sections[0].maximum).toBe(1);
    expect(validations).toEqual([]);
    expect(racine().textContent).not.toContain('Sections et validations enregistrées.');
  });

  it('enregistre l’applicabilité cochée', async () => {
    const cases = racine().querySelectorAll<HTMLInputElement>('.dimension input[type="checkbox"]');
    cases[0].checked = false;
    cases[0].dispatchEvent(new Event('change'));
    cases[2].checked = true;
    cases[2].dispatchEvent(new Event('change'));
    await stabiliser();

    bouton('eval-enregistrer-applicabilite').click();
    await stabiliser();

    expect(service.rendreApplicable).toHaveBeenCalledWith('EVAL', {
      professions: [],
      roles: [],
      services: [],
      programmes: [],
      territoires: [],
      contextes: ['DOMICILE'],
    });
    expect(racine().textContent).toContain("Règle d'applicabilité enregistrée.");
  });

  it('dit que les dimensions manquent quand le serveur ne les donne pas', async () => {
    service.dimensions.set(null);
    service.rendreApplicable.and.resolveTo(false);
    await stabiliser();
    expect(racine().textContent).toContain('ne sont pas disponibles');
    bouton('eval-enregistrer-applicabilite').click();
    await stabiliser();
    expect(racine().textContent).not.toContain("Règle d'applicabilité enregistrée.");
  });

  it('essaie le brouillon, puis montre le verdict du serveur sans rien enregistrer', async () => {
    service.essayer.and.resolveTo(essai);
    bouton('eval-essayer').click();
    await stabiliser();
    expect(service.essayer).toHaveBeenCalledWith('EVAL', {});
    expect(racine().querySelector('ts-formulaire-dynamique')).not.toBeNull();
    expect(racine().textContent).toContain('ni version, ni fiche');

    bouton('eval-verifier').click();
    await stabiliser();
    const verdict = racine().querySelector('#eval-verdict')!;
    expect(verdict.getAttribute('role')).toBe('status');
    expect(verdict.textContent).toContain('POIDS : Un poids positif.');
    expect(verdict.textContent).toContain('72');

    service.essayer.and.resolveTo({ ...essai, anomalies: [] });
    bouton('eval-verifier').click();
    await stabiliser();
    expect(verdict.textContent).toContain('la saisie serait acceptée');

    service.essayer.and.resolveTo(null);
    bouton('eval-essayer').click();
    await stabiliser();
    expect(racine().querySelector('ts-formulaire-dynamique')).toBeNull();
    bouton('eval-essayer').click();
    await stabiliser();
  });

  it('retire une version non encore retirée, datée en UTC, avec son motif', async () => {
    service.retraits.set([
      { code: 'EVAL', numeroVersion: 1, effectifA: '2026-11-15T12:00:00Z', consigneA: '', auteur: 'pilote', motif: 'Remplacée' },
    ]);
    await stabiliser();
    const options = racine().querySelectorAll('#eval-retrait-version option');
    expect(options.length).toBe(2);
    expect(racine().textContent).toContain('Remplacée');
    expect(bouton('eval-retirer-version').disabled).toBeTrue();

    saisir('#eval-retrait-version', '2', 'change');
    saisir('#eval-retrait-motif', ' Fin du projet ');
    saisir('#eval-retrait-date', '2026-12-01T08:30');
    await stabiliser();
    bouton('eval-retirer-version').click();
    await stabiliser();

    const [code, numero, motif, effectif] = service.retirer.calls.mostRecent().args;
    expect([code, numero, motif]).toEqual(['EVAL', 2, 'Fin du projet']);
    expect(effectif).toBe(new Date('2026-12-01T08:30').toISOString());
    expect(racine().textContent).toContain('Version 2 retirée.');

    service.retirer.and.resolveTo(false);
    saisir('#eval-retrait-version', '2', 'change');
    saisir('#eval-retrait-motif', 'Encore');
    await stabiliser();
    bouton('eval-retirer-version').click();
    await stabiliser();
    expect(service.retirer.calls.mostRecent().args[3]).toBeNull();
  });
});
