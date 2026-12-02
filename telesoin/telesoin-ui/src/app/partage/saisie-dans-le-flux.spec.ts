import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ChampDeSaisie, SaisieDansLeFlux, ValeursSaisies } from './saisie-dans-le-flux';

@Component({
  imports: [SaisieDansLeFlux],
  template: `
    <button type="button" id="declencheur" #declencheur (click)="ouverte.set(true)">Ouvrir</button>
    <button type="button" id="repli">Repli</button>
    <button type="button" id="ailleurs">Ailleurs</button>
    @if (ouverte()) {
      <ts-saisie-dans-le-flux
        identifiant="essai"
        titre="Retirer ce membre ?"
        [explication]="explication()"
        [champs]="champs()"
        [confirmer]="confirmer()"
        [destructif]="destructif()"
        [origine]="avecOrigine() ? declencheur : null"
        repli="#repli"
        (confirme)="recues.push($event)"
        (annule)="annulations = annulations + 1"
      />
    }
  `,
})
class Hote {
  readonly ouverte = signal(false);
  readonly champs = signal<readonly ChampDeSaisie[]>([]);
  readonly explication = signal('');
  readonly confirmer = signal('');
  readonly destructif = signal(false);
  readonly avecOrigine = signal(true);
  readonly recues: ValeursSaisies[] = [];
  annulations = 0;
}

/**
 * La saisie dans le flux remplace les fenêtres natives : elle valide ce qui est obligatoire, dit quoi
 * corriger, et rend le focus là où la personne l'avait laissé.
 */
describe('Saisie dans le flux', () => {
  let fixture: ComponentFixture<Hote>;
  let hote: Hote;
  const element = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const champ = <T extends HTMLElement = HTMLInputElement>(selecteur: string): T =>
    element().querySelector(selecteur) as T;
  const boutons = (): HTMLButtonElement[] => [...element().querySelectorAll<HTMLButtonElement>('form button')];

  function ouvrir(champs: readonly ChampDeSaisie[] = []): void {
    hote.champs.set(champs);
    champ<HTMLButtonElement>('#declencheur').focus();
    champ<HTMLButtonElement>('#declencheur').click();
    fixture.detectChanges();
  }

  function saisir(selecteur: string, valeur: string, evenement = 'input'): void {
    const controle = champ<HTMLInputElement>(selecteur);
    controle.value = valeur;
    controle.dispatchEvent(new Event(evenement));
    fixture.detectChanges();
  }

  function soumettre(): void {
    element().querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    fixture.detectChanges();
  }

  beforeEach(() => {
    fixture = TestBed.createComponent(Hote);
    hote = fixture.componentInstance;
    document.body.appendChild(fixture.nativeElement);
    fixture.detectChanges();
  });

  afterEach(() => (fixture.nativeElement as HTMLElement).remove());

  it('une confirmation sans champ porte le focus sur sa question, nommée par elle, avec les libellés livrés', () => {
    ouvrir();

    const question = champ<HTMLElement>('#essai-titre');
    expect(document.activeElement).toBe(question);
    expect(element().querySelector('form')!.getAttribute('aria-labelledby')).toBe('essai-titre');
    expect(boutons().map((bouton) => bouton.textContent!.trim())).toEqual(['Confirmer', 'Annuler']);
    expect(boutons()[0].classList).toContain('ts-bouton--principal');
    expect(element().querySelector('.saisie__explication')).toBeNull();

    soumettre();
    expect(hote.recues).toEqual([{}]);
  });

  it('un geste destructif prend le bouton de danger et le libellé de l’écran; l’explication s’affiche', () => {
    hote.destructif.set(true);
    hote.confirmer.set('Désactiver l’équipe');
    hote.explication.set('Elle cessera de recevoir des tâches.');
    ouvrir();

    expect(boutons()[0].textContent!.trim()).toBe('Désactiver l’équipe');
    expect(boutons()[0].classList).toContain('ts-bouton--danger');
    expect(element().querySelector('.saisie__explication')!.textContent).toContain('Elle cessera');
  });

  it('un champ obligatoire vide n’est pas envoyé : le message dit quoi corriger et le focus y revient', () => {
    ouvrir([{ nom: 'motif', libelle: 'Pourquoi ?', obligatoire: true, longueurMax: 512 }]);

    const motif = champ('#essai-motif');
    expect(document.activeElement).toBe(motif);
    expect(element().querySelector('label[for="essai-motif"]')!.textContent).toBe('Pourquoi ? (obligatoire)');
    expect(motif.getAttribute('aria-required')).toBe('true');
    expect(motif.getAttribute('maxlength')).toBe('512');

    saisir('#essai-motif', '   ');
    champ<HTMLButtonElement>('#ailleurs').focus();
    soumettre();

    expect(hote.recues).toEqual([]);
    expect(motif.getAttribute('aria-invalid')).toBe('true');
    expect(motif.getAttribute('aria-describedby')).toBe('essai-motif-erreur');
    expect(champ('#essai-motif-erreur').textContent).toContain('écrivez-y une réponse');
    expect(document.activeElement).toBe(motif);

    saisir('#essai-motif', '  Erreur de saisie  ');
    expect(champ('#essai-motif-erreur')).toBeNull();
    expect(motif.getAttribute('aria-invalid')).toBeNull();
    soumettre();
    expect(hote.recues).toEqual([{ motif: 'Erreur de saisie' }]);
  });

  it('chaque nature a son contrôle et son message; une obligation peut dépendre d’un autre champ', () => {
    ouvrir([
      { nom: 'quand', libelle: 'Date', nature: 'date', obligatoire: true, valeurInitiale: '2026-03-01' },
      {
        nom: 'niveau',
        libelle: 'Niveau',
        nature: 'choix',
        obligatoire: true,
        options: [
          { valeur: 'BAS', libelle: 'Bas' },
          { valeur: 'HAUT', libelle: 'Haut' },
        ],
      },
      {
        nom: 'suite',
        libelle: 'Suite',
        nature: 'zone',
        obligatoire: (valeurs) => valeurs['niveau'] === 'HAUT',
      },
      { nom: 'note', libelle: 'Note (facultatif)', mentionIncluse: true },
      { nom: 'sans', libelle: 'Sans options', nature: 'choix' },
    ]);

    expect(champ('#essai-quand').type).toBe('date');
    expect(champ('#essai-quand').value).toBe('2026-03-01');
    expect(champ('#essai-niveau').tagName).toBe('SELECT');
    expect(champ('#essai-suite').tagName).toBe('TEXTAREA');
    expect(element().querySelector('label[for="essai-suite"]')!.textContent).toBe('Suite (facultatif)');
    expect(element().querySelector('label[for="essai-note"]')!.textContent).toBe('Note (facultatif)');
    expect(champ<HTMLSelectElement>('#essai-sans').options.length).toBe(1);

    saisir('#essai-quand', '');
    soumettre();
    expect(champ('#essai-quand-erreur').textContent).toContain('indiquez une date');
    expect(champ('#essai-niveau-erreur').textContent).toContain('choisissez une valeur');
    expect(document.activeElement).toBe(champ('#essai-quand'));

    saisir('#essai-quand', '2026-03-02');
    saisir('#essai-niveau', 'HAUT', 'change');
    expect(element().querySelector('label[for="essai-suite"]')!.textContent).toBe('Suite (obligatoire)');
    expect(champ('#essai-suite').getAttribute('aria-invalid')).toBe('true');
    expect(champ('#essai-suite-erreur').textContent).toContain('écrivez-y une réponse');
    expect(champ<HTMLSelectElement>('#essai-niveau').value).toBe('HAUT');

    saisir('#essai-suite', 'Appel demain');
    soumettre();
    expect(hote.recues).toEqual([{ quand: '2026-03-02', niveau: 'HAUT', suite: 'Appel demain', note: '', sans: '' }]);
  });

  it('Annuler et Échap émettent l’annulation; la fermeture rend le focus au bouton d’origine', () => {
    ouvrir([{ nom: 'motif', libelle: 'Motif' }]);

    boutons()[1].click();
    champ('#essai-motif').dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    expect(hote.annulations).toBe(2);

    hote.ouverte.set(false);
    fixture.detectChanges();
    expect(document.activeElement).toBe(champ('#declencheur'));
  });

  it('sans origine désignée, le focus revient à l’élément actif à l’ouverture', () => {
    hote.avecOrigine.set(false);
    ouvrir([{ nom: 'motif', libelle: 'Motif' }]);

    hote.ouverte.set(false);
    fixture.detectChanges();
    expect(document.activeElement).toBe(champ('#declencheur'));
  });

  it('si le bouton d’origine a disparu, le focus va au repli désigné par l’écran', () => {
    ouvrir();
    champ('#declencheur').remove();

    hote.ouverte.set(false);
    fixture.detectChanges();
    expect(document.activeElement).toBe(champ('#repli'));
  });

  it('sans origine ni repli, rien ne reçoit le focus de force', () => {
    hote.avecOrigine.set(false);
    ouvrir();
    champ('#declencheur').remove();
    champ('#repli').id = 'autre';

    hote.ouverte.set(false);
    fixture.detectChanges();
    expect(document.activeElement).toBe(document.body);
  });

  it('si la personne est déjà ailleurs, la fermeture ne lui reprend pas le focus', () => {
    ouvrir();
    champ<HTMLButtonElement>('#ailleurs').focus();

    hote.ouverte.set(false);
    fixture.detectChanges();
    expect(document.activeElement).toBe(champ('#ailleurs'));
  });
});
