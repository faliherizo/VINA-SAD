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

  describe('moteur enrichi (lot A3)', () => {
    const enrichi: FormulairePublie = {
      code: 'PLAIES',
      numeroVersion: 1,
      titre: 'Suivi des plaies',
      sections: [
        { code: 'IDENTITE', libelle: 'Identité', repetable: false, maximum: 1 },
        { code: 'PLAIES', libelle: 'Plaies', repetable: true, maximum: 2 },
      ],
      validations: [
        {
          code: 'FIN',
          expression: 'FIN >= DEBUT',
          message: 'La date de fin suit la date de début : corrigez la date de fin.',
          codeQuestion: 'FIN',
        },
      ],
      questions: [
        question({ code: 'DEBUT', type: 'DATE', libelle: 'Début', section: 'IDENTITE' }),
        question({ code: 'FIN', type: 'DATE', libelle: 'Fin', section: 'IDENTITE' }),
        question({
          code: 'SYMPTOMES',
          type: 'CHOIX_MULTIPLE',
          libelle: 'Symptômes',
          choix: [
            { code: 'TOUX', libelle: 'Toux' },
            { code: 'FIEVRE', libelle: 'Fièvre' },
          ],
        }),
        question({ code: 'SIEGE', type: 'TEXTE', libelle: 'Siège', section: 'PLAIES', obligatoire: true }),
        question({ code: 'SURFACE', type: 'NUMERIQUE', libelle: 'Surface', section: 'PLAIES' }),
        question({ code: 'TOTAL', type: 'CALCUL', libelle: 'Surface totale', calcul: 'somme(SURFACE)' }),
        question({ code: 'SUIVI', type: 'TEXTE', libelle: 'Suivi', afficherSi: 'TOTAL > 10' }),
      ],
    };
    let modifications: Record<string, string>[];

    beforeEach(() => {
      fixture = TestBed.createComponent(FormulaireDynamique);
      fixture.componentRef.setInput('formulaire', enrichi);
      fixture.componentRef.setInput('aujourdhui', '2026-11-19');
      fixture.componentRef.setInput('reponsesInitiales', { 'SURFACE[2]': '4' });
      envois = [];
      modifications = [];
      fixture.componentInstance.soumis.subscribe((reponses) => envois.push(reponses));
      fixture.componentInstance.modifie.subscribe((reponses) => modifications.push(reponses));
      fixture.detectChanges();
    });

    function cocherCase(valeur: string, coche: boolean): void {
      const caseACocher = racine().querySelector<HTMLInputElement>(`input[type="checkbox"][value="${valeur}"]`)!;
      caseACocher.checked = coche;
      caseACocher.dispatchEvent(new Event('change'));
      fixture.detectChanges();
    }

    function bouton(texte: string): HTMLButtonElement {
      return Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find((candidat) =>
        candidat.textContent?.includes(texte),
      )!;
    }

    it('regroupe en sections, rend une ligne par occurrence et calcule à la frappe', () => {
      const legendes = Array.from(racine().querySelectorAll('legend')).map((legende) => legende.textContent?.trim());
      expect(legendes).toContain('Identité');
      expect(legendes).toContain('Plaies — ligne 2');
      expect(racine().querySelector('#plaies-total')!.textContent).toContain('4');
      saisir('#plaies-surface-1', '7,5');
      expect(racine().querySelector('#plaies-total')!.textContent).toContain('11.5');
      expect(racine().querySelector('#plaies-suivi')).not.toBeNull();
      expect(modifications.at(-1)).toEqual({ 'SURFACE[2]': '4', 'SURFACE[1]': '7,5' });
    });

    it('ajoute et retire des lignes, borné par le maximum, en renumérotant', () => {
      expect(bouton('Ajouter une ligne').disabled).toBeTrue();
      bouton('Retirer la ligne 1').click();
      fixture.detectChanges();
      expect(racine().querySelector<HTMLInputElement>('#plaies-surface-1')!.value).toBe('4');
      expect(racine().querySelector('#plaies-surface-2')).toBeNull();
      expect(bouton('Ajouter une ligne').disabled).toBeFalse();
      bouton('Ajouter une ligne').click();
      fixture.detectChanges();
      expect(racine().querySelector('#plaies-surface-2')).not.toBeNull();
    });

    it('relie l’erreur de validation croisée au champ, et dit quoi corriger', () => {
      saisir('#plaies-debut', '2026-11-20');
      saisir('#plaies-fin', '2026-11-19');
      saisir('#plaies-siege-1', 'Talon');
      saisir('#plaies-siege-2', 'Sacrum');
      envoyer();
      const fin = racine().querySelector<HTMLInputElement>('#plaies-fin')!;
      expect(fin.getAttribute('aria-invalid')).toBe('true');
      expect(fin.getAttribute('aria-describedby')).toBe('plaies-fin-erreur');
      expect(racine().querySelector('#plaies-fin-erreur')!.textContent).toContain('corrigez la date de fin');
      expect(racine().querySelector('[role="alert"] a')!.getAttribute('href')).toBe('#plaies-fin');
      expect(envois).toEqual([]);

      saisir('#plaies-fin', '2026-11-21');
      cocherCase('FIEVRE', true);
      cocherCase('TOUX', true);
      cocherCase('FIEVRE', false);
      envoyer();
      expect(envois).toEqual([
        {
          DEBUT: '2026-11-20',
          FIN: '2026-11-21',
          SYMPTOMES: 'TOUX',
          'SIEGE[1]': 'Talon',
          'SIEGE[2]': 'Sacrum',
          'SURFACE[2]': '4',
        },
      ]);
    });

    it('nomme la ligne d’une réponse obligatoire manquante', () => {
      envoyer();
      expect(racine().querySelector('[role="alert"]')!.textContent).toContain('Siège (ligne 1)');
    });
  });
});
