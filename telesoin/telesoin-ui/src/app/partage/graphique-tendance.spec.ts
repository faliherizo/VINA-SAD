import { ComponentFixture, TestBed } from '@angular/core/testing';

import { GraphiqueTendance, PointTendance } from './graphique-tendance';

/**
 * La tendance d'un paramètre : la bande de normalité de l'usager superposée, les sorties de seuil et les valeurs
 * transmises en différé marquées, un résumé et un tableau pour le lecteur d'écran.
 */
describe('Graphique de tendance', () => {
  function point(priseA: string, valeur: number, transmiseEnDiffere = false): PointTendance {
    return { priseA, valeur, transmiseEnDiffere };
  }

  function monter(entrees: {
    valeurs: readonly PointTendance[]; unite?: string; borneInferieure?: number | null; borneSuperieure?: number | null;
  }): ComponentFixture<GraphiqueTendance> {
    const fixture = TestBed.createComponent(GraphiqueTendance);
    fixture.componentRef.setInput('libelle', 'Pouls');
    for (const [nom, valeur] of Object.entries(entrees)) {
      fixture.componentRef.setInput(nom, valeur);
    }
    fixture.detectChanges();
    return fixture;
  }

  function svg(fixture: ComponentFixture<GraphiqueTendance>): SVGSVGElement {
    return (fixture.nativeElement as HTMLElement).querySelector('svg')!;
  }

  function nombre(element: Element | null, attribut: string): number {
    return Number(element?.getAttribute(attribut));
  }

  it('sans mesure : le résumé le dit, rien n’est tracé', () => {
    const fixture = monter({ valeurs: [] });
    expect(svg(fixture).getAttribute('aria-label')).toBe('Pouls : aucune mesure.');
    expect(svg(fixture).getAttribute('viewBox')).toBe('0 0 100 40');
    expect(svg(fixture).querySelectorAll('rect').length).toBe(0);
    expect(svg(fixture).querySelector('polyline')).toBeNull();
    expect((fixture.nativeElement as HTMLElement).querySelector('caption')?.textContent?.trim()).toBe('Pouls — valeurs relevées');
  });

  it('une seule mesure, sans borne : un repère centré, sans courbe ni bande', () => {
    const fixture = monter({ valeurs: [point('2026-11-30 08:00', 70)], unite: 'bpm' });
    const marques = svg(fixture).querySelectorAll('rect.marque');
    expect(marques.length).toBe(1);
    // Une valeur seule : marge d'une unité de part et d'autre, elle tombe au milieu du cadre.
    expect(nombre(marques[0], 'x')).toBeCloseTo(49.6, 5);
    expect(nombre(marques[0], 'y')).toBeCloseTo(18.4, 5);
    expect(nombre(marques[0], 'width')).toBeCloseTo(0.8, 5);
    expect(nombre(marques[0], 'height')).toBeCloseTo(3.2, 5);
    expect(marques[0].classList).not.toContain('marque--hors-seuil');
    expect(svg(fixture).querySelector('polyline')).toBeNull();
    expect(svg(fixture).querySelector('rect.bande')).toBeNull();
    expect(svg(fixture).getAttribute('aria-label')).toBe('Pouls : 1 mesure(s), dernière valeur 70 bpm.');
  });

  it('trace la courbe, la bande de normalité, et marque les sorties de seuil et les valeurs différées', () => {
    const fixture = monter({
      valeurs: [point('j1', 60), point('j2', 80, true), point('j3', 100)],
      unite: 'bpm', borneInferieure: 70, borneSuperieure: 90,
    });
    // Étendue 60–100, marge de 15 % : 54 à 106 sur 40 unités de hauteur.
    expect(svg(fixture).querySelector('polyline')?.getAttribute('points')).toBe('0.00,35.38 50.00,20.00 100.00,4.62');
    const bande = svg(fixture).querySelector('rect.bande')!;
    expect(nombre(bande, 'y')).toBeCloseTo(12.3077, 3);
    expect(nombre(bande, 'height')).toBeCloseTo(15.3846, 3);
    expect(nombre(bande, 'width')).toBe(100);
    const marques = [...svg(fixture).querySelectorAll('rect.marque')];
    expect(marques.map((m) => m.classList.contains('marque--hors-seuil'))).toEqual([true, false, true]);
    expect(marques.map((m) => m.classList.contains('marque--differee'))).toEqual([false, true, false]);
    expect(svg(fixture).getAttribute('aria-label')).toBe('Pouls : 3 mesure(s), dernière valeur 100 bpm, dont 2 hors des seuils.');
    const lignes = [...(fixture.nativeElement as HTMLElement).querySelectorAll('tbody tr')];
    expect(lignes.map((tr) => [tr.querySelector('th')?.textContent, tr.querySelector('td')?.textContent])).toEqual([
      ['j1', '60 bpm'], ['j2', '80 bpm'], ['j3', '100 bpm'],
    ]);
  });

  it('une borne inférieure seule : la bande monte jusqu’en haut du cadre', () => {
    const fixture = monter({ valeurs: [point('j1', 10)], borneInferieure: 20 });
    const bande = svg(fixture).querySelector('rect.bande')!;
    expect(nombre(bande, 'y')).toBe(0);
    expect(nombre(bande, 'height')).toBeCloseTo(4.6154, 3);
    expect(svg(fixture).querySelector('rect.marque')?.classList).toContain('marque--hors-seuil');
  });

  it('une borne supérieure seule : la bande descend jusqu’au bas du cadre', () => {
    const fixture = monter({ valeurs: [point('j1', 10)], borneSuperieure: 5 });
    const bande = svg(fixture).querySelector('rect.bande')!;
    expect(nombre(bande, 'y')).toBeCloseTo(35.3846, 3);
    expect(nombre(bande, 'height')).toBeCloseTo(4.6154, 3);
    expect(svg(fixture).querySelector('rect.marque')?.classList).toContain('marque--hors-seuil');
  });

  it('des bornes confondues gardent une bande visible d’au moins une unité', () => {
    const fixture = monter({ valeurs: [], borneInferieure: 50, borneSuperieure: 50 });
    const bande = svg(fixture).querySelector('rect.bande')!;
    expect(nombre(bande, 'y')).toBe(20);
    expect(nombre(bande, 'height')).toBe(1);
  });
});
