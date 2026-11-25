import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Dialogue } from './dialogue';

@Component({
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Dialogue],
  template: `
    @if (ouvrantPresent()) {
      <button id="ouvrant">Ouvrir</button>
    }
    <ts-dialogue titre="Fermer l’alerte" [ouvert]="ouvert()" (ferme)="fermer()"><p id="contenu">Contenu</p></ts-dialogue>
  `,
})
class Hote {
  readonly ouvert = signal(false);
  readonly ouvrantPresent = signal(true);
  fermetures = 0;

  fermer(): void {
    this.fermetures++;
    this.ouvert.set(false);
  }
}

/** Dialogue modal natif : toute fermeture prévient l'écran, et le focus revient à ce qui l'a ouvert. */
describe('Dialogue', () => {
  let fixture: ComponentFixture<Hote>;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const boite = (): HTMLDialogElement => racine().querySelector('dialog')!;

  async function stabiliser(): Promise<void> {
    fixture.detectChanges();
    await fixture.whenStable();
    // « close » est émis par une tâche du navigateur, non pendant l'appel.
    await new Promise((resolve) => setTimeout(resolve, 20));
    fixture.detectChanges();
  }

  beforeEach(async () => {
    fixture = TestBed.createComponent(Hote);
    fixture.autoDetectChanges();
    await stabiliser();
    racine().querySelector<HTMLButtonElement>('#ouvrant')!.focus();
    fixture.componentInstance.ouvert.set(true);
    await stabiliser();
  });

  it('s’ouvre en modale, nommée par son titre', () => {
    expect(boite().matches(':modal')).toBeTrue();
    expect(boite().getAttribute('aria-label')).toBe('Fermer l’alerte');
  });

  it('la croix referme, prévient une fois et rend le focus', async () => {
    racine().querySelector<HTMLButtonElement>('button[aria-label="Fermer"]')!.click();
    await stabiliser();
    expect(boite().open).toBeFalse();
    expect(fixture.componentInstance.fermetures).toBe(1);
    expect(document.activeElement?.id).toBe('ouvrant');
  });

  it('un clic sur le fond referme; un clic dans le contenu, non', async () => {
    racine().querySelector<HTMLElement>('#contenu')!.click();
    await stabiliser();
    expect(boite().open).toBeTrue();
    boite().click();
    await stabiliser();
    expect(boite().open).toBeFalse();
    expect(fixture.componentInstance.fermetures).toBe(1);
  });

  it('l’écran peut la refermer lui-même', async () => {
    fixture.componentInstance.ouvert.set(false);
    await stabiliser();
    expect(boite().open).toBeFalse();
    expect(fixture.componentInstance.fermetures).toBe(1);
  });

  it('un bouton d’ouverture disparu entre-temps ne fait rien échouer', async () => {
    fixture.componentInstance.ouvrantPresent.set(false);
    await stabiliser();
    racine().querySelector<HTMLButtonElement>('button[aria-label="Fermer"]')!.click();
    await stabiliser();
    expect(fixture.componentInstance.fermetures).toBe(1);
    expect(document.activeElement?.id).not.toBe('ouvrant');
  });
});
