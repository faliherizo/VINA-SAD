import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { TraceComparee, projeter } from './trace-comparee';

/** Tracé planifié et tracé exécuté côte à côte (critère 6.6, ADR-0207) : par le trait, et dits en mots. */
describe('Tracé comparé', () => {
  let fixture: ComponentFixture<TraceComparee>;
  const planifie = 'stufHvkfaLbuBfiBcuBgiB';
  const execute = { polyligne: '_}sfHnwgaLn}@n}@', positions: 2, premiere: '2026-11-24T09:45', derniere: '2026-11-24T10:10' };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [TraceComparee], providers: [provideHttpClient(), provideHttpClientTesting()] });
    fixture = TestBed.createComponent(TraceComparee);
    fixture.componentRef.setInput('intervenant', 'inf.a');
  });

  it('dessine le planifié en trait plein et l’exécuté en pointillés, et le résume en mots', () => {
    fixture.componentRef.setInput('tracePlanifie', planifie);
    fixture.componentRef.setInput('traceExecutee', execute);
    fixture.detectChanges();
    const svg = racine().querySelector('svg')!;
    expect(svg.getAttribute('role')).toBe('img');
    expect(svg.getAttribute('aria-label')).toBe('2 position(s) relevée(s) pendant la tournée de inf.a, de 09:45 à 10:10.');
    expect(racine().querySelector('.trace__planifie')!.getAttribute('points')!.split(' ').length).toBe(3);
    expect(racine().querySelector('.trace__execute')!.getAttribute('points')!.split(' ').length).toBe(2);
    expect(racine().textContent).toContain('Trait plein : route planifiée');
    expect(racine().textContent).toContain('Pointillés : route exécutée');
    expect(racine().querySelector('figure')!.getAttribute('aria-labelledby')).toBe('legende-trace-inf.a');
  });

  it('sans position relevée, seul le planifié se dessine, et la légende le dit', () => {
    fixture.componentRef.setInput('tracePlanifie', planifie);
    fixture.detectChanges();
    expect(racine().querySelector('.trace__planifie')).not.toBeNull();
    expect(racine().querySelector('.trace__execute')).toBeNull();
    expect(racine().textContent).toContain('Aucune position relevée pendant la tournée de inf.a');
  });

  it('sans aucun tracé, rien ne se dessine; une polyligne illisible est ignorée', () => {
    fixture.componentRef.setInput('tracePlanifie', '~');
    fixture.detectChanges();
    expect(racine().querySelector('svg')).toBeNull();
    expect(racine().textContent).toContain('Aucune position relevée');
  });

  it('projette dans le cadre : ouest à gauche, nord en haut; un seul point reste dans le cadre', () => {
    const projection = projeter([[[-68.54, 48.43], [-68.52, 48.45]]])!;
    const [x1, y1] = projection([-68.54, 48.43]).split(',').map(Number);
    const [x2, y2] = projection([-68.52, 48.45]).split(',').map(Number);
    expect(x2).toBeGreaterThan(x1);
    expect(y2).toBeLessThan(y1);
    expect(projeter([])).toBeNull();
    const seul = projeter([[[-68.5, 48.4]]])!([-68.5, 48.4]).split(',').map(Number);
    expect(seul[0]).toBeGreaterThanOrEqual(0);
    expect(seul[1]).toBeLessThanOrEqual(200);
  });
});
