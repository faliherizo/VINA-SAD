import { ComponentFixture, TestBed } from '@angular/core/testing';

import { QuestionSaisie } from '../fonctionnalites/questionnaires/service-questionnaires';
import { FormulaireDynamique, FormulairePublie, questionsPosees } from './formulaire-dynamique';

/**
 * Rendu générique d'un formulaire publié (DYN-07) : un contrôle par type, des conditions appliquées
 * à la saisie, et seules les réponses aux questions posées envoyées.
 */
describe('Formulaire dynamique', () => {
  const question = (partiel: Partial<QuestionSaisie> & Pick<QuestionSaisie, 'code' | 'type'>): QuestionSaisie => ({
    libelle: partiel.code,
    aide: null,
    choix: [],
    obligatoire: false,
    condition: null,
    ...partiel,
  });

  const grille: FormulairePublie = {
    code: 'GRILLE',
    numeroVersion: 2,
    titre: 'Grille de chute',
    questions: [
      question({ code: 'CHUTE', type: 'OUI_NON', libelle: 'Chute récente?', obligatoire: true }),
      question({
        code: 'GRAVITE',
        type: 'CHOIX_UNIQUE',
        libelle: 'Gravité',
        aide: 'Selon la personne',
        obligatoire: true,
        choix: [
          { code: 'LEGERE', libelle: 'Légère' },
          { code: 'GRAVE', libelle: 'Grave' },
        ],
        condition: { codeQuestion: 'CHUTE', valeursAttendues: ['OUI'] },
      }),
      question({ code: 'POIDS', type: 'NUMERIQUE', libelle: 'Poids', aide: 'En kilogrammes' }),
      question({ code: 'NOTE', type: 'TEXTE', libelle: 'Note' }),
    ],
  };

  let fixture: ComponentFixture<FormulaireDynamique>;
  let envois: Record<string, string>[];

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  function cocher(nom: string, valeur: string): void {
    const radio = racine().querySelector<HTMLInputElement>(`input[name="${nom}"][value="${valeur}"]`)!;
    radio.checked = true;
    radio.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  function saisir(selecteur: string, valeur: string): void {
    const champ = racine().querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function envoyer(): void {
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [FormulaireDynamique] });
    fixture = TestBed.createComponent(FormulaireDynamique);
    fixture.componentRef.setInput('formulaire', grille);
    envois = [];
    fixture.componentInstance.soumis.subscribe((reponses) => envois.push(reponses));
    fixture.detectChanges();
  });

  it('calcule le parcours comme le domaine : une réponse masquée n’appelle plus rien', () => {
    const codes = (reponses: Record<string, string>) =>
      questionsPosees(grille.questions, reponses).map((q) => q.code);
    expect(codes({})).toEqual(['CHUTE', 'POIDS', 'NOTE']);
    expect(codes({ CHUTE: 'OUI' })).toEqual(['CHUTE', 'GRAVITE', 'POIDS', 'NOTE']);
    expect(codes({ CHUTE: 'NON', GRAVITE: 'GRAVE' })).toEqual(['CHUTE', 'POIDS', 'NOTE']);
  });

  it('rend chaque type avec un contrôle étiqueté, l’aide reliée, et la question conditionnelle à la demande', () => {
    expect(racine().querySelectorAll('legend')[0].textContent).toContain('Chute récente? (obligatoire)');
    expect(racine().querySelector('input[name="grille-gravite"]')).toBeNull();
    const poids = racine().querySelector<HTMLInputElement>('#grille-poids')!;
    expect(poids.getAttribute('inputmode')).toBe('decimal');
    expect(poids.getAttribute('aria-describedby')).toBe('grille-poids-aide');
    expect(racine().querySelector('label[for="grille-note"]')).not.toBeNull();

    cocher('grille-chute', 'OUI');
    expect(racine().querySelectorAll('input[name="grille-gravite"]').length).toBe(2);
    expect(racine().textContent).toContain('Selon la personne');
  });

  it('refuse l’envoi sans les obligatoires posés, en les nommant', () => {
    envoyer();
    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('Chute récente?.');
    cocher('grille-chute', 'OUI');
    envoyer();
    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('Gravité.');
    expect(envois).toEqual([]);
  });

  it('n’envoie que les réponses aux questions posées, sans les vides', () => {
    cocher('grille-chute', 'OUI');
    cocher('grille-gravite', 'GRAVE');
    cocher('grille-chute', 'NON');
    saisir('#grille-poids', ' 72,5 ');
    saisir('#grille-note', '   ');
    envoyer();
    expect(racine().querySelector('[role="alert"]')).toBeNull();
    expect(envois).toEqual([{ CHUTE: 'NON', POIDS: '72,5' }]);

    fixture.componentInstance.reinitialiser();
    fixture.detectChanges();
    expect(racine().querySelector<HTMLInputElement>('#grille-poids')!.value).toBe('');
  });
});
