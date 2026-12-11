import { ComponentFixture, TestBed } from '@angular/core/testing';

import { GraphiqueAnalytique, traceDuSecteur } from './graphique-analytique';
import { Graphique, Point } from './service-tableaux-de-bord';

/** Graphique d'une tuile (critère 11.3, ADR-0139) : rendu, résumé accessible, tableau de données équivalent. */
describe('Graphique analytique', () => {
  let fixture: ComponentFixture<GraphiqueAnalytique>;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const point = (etiquette: string, valeur: number | null, autres = false): Point =>
    ({ etiquette, vide: etiquette === '', valeur, autres });

  function dessiner(donnees: Graphique, regroupement = 'etat'): void {
    fixture = TestBed.createComponent(GraphiqueAnalytique);
    fixture.componentRef.setInput('donnees', donnees);
    fixture.componentRef.setInput('titre', 'Demandes');
    fixture.componentRef.setInput('mesure', 'Nombre de lignes');
    fixture.componentRef.setInput('regroupement', regroupement);
    fixture.componentRef.setInput('identifiant', 'essai');
    fixture.detectChanges();
  }

  beforeEach(() => TestBed.configureTestingModule({ imports: [GraphiqueAnalytique] }));

  it('un indicateur montre sa valeur et la nomme, sans tableau', () => {
    dessiner({ type: 'INDICATEUR', points: [point('', 1234.5)], tronque: false });
    const indicateur = racine().querySelector('.indicateur')!;
    expect(indicateur.getAttribute('role')).toBe('img');
    expect(indicateur.getAttribute('aria-label')).toContain('Demandes : 1');
    expect(racine().textContent).toContain('Nombre de lignes');
    expect(racine().querySelector('details')).toBeNull();
  });

  it('US-618 : un graphique forable ouvre le détail de chaque groupe, jamais de la part « Autres » ni du groupe vide', () => {
    dessiner({ type: 'BARRES', points: [point('RECUE', 4), point('', 2), point('Autres', 1, true)], tronque: false });
    const emis: Point[] = [];
    fixture.componentInstance.forer.subscribe((p) => emis.push(p));
    expect(racine().querySelectorAll('tbody button').length).withContext('non forable par défaut').toBe(0);
    fixture.componentRef.setInput('forable', true);
    fixture.detectChanges();
    const entetes = [...racine().querySelectorAll('thead th')].map((th) => th.textContent!.trim());
    expect(entetes).toEqual(['etat', 'Nombre de lignes', 'Détail']);
    const boutons = racine().querySelectorAll<HTMLButtonElement>('tbody button');
    expect(boutons.length).toBe(1);
    expect(boutons[0].getAttribute('aria-label')).toBe('Voir les lignes du groupe « RECUE »');
    expect(racine().querySelectorAll('.sans-detail').length).toBe(2);
    boutons[0].click();
    expect(emis).toEqual([point('RECUE', 4)]);
  });

  it('US-618 : un indicateur forable offre « Voir le détail »', () => {
    dessiner({ type: 'INDICATEUR', points: [point('', 7)], tronque: false });
    expect(racine().querySelector('.detail')).toBeNull();
    fixture.componentRef.setInput('forable', true);
    fixture.detectChanges();
    const emis: Point[] = [];
    fixture.componentInstance.forer.subscribe((p) => emis.push(p));
    const bouton = racine().querySelector<HTMLButtonElement>('.detail')!;
    expect(bouton.textContent!.trim()).toBe('Voir le détail');
    expect(bouton.getAttribute('aria-label')).toBe('Voir les lignes qui composent « Demandes »');
    bouton.click();
    expect(emis).toEqual([point('', 7)]);
  });

  it('un indicateur sans valeur montre un tiret', () => {
    dessiner({ type: 'INDICATEUR', points: [point('', null)], tronque: false });
    expect(racine().querySelector('.indicateur__valeur')!.textContent).toBe('—');
  });

  it('des barres proportionnées, étiquetées, avec leur tableau; les vides et le plafond sont dits', () => {
    dessiner({ type: 'BARRES', points: [point('RECUE', 4), point('', 2), point('FERMEE', -1)], tronque: true });
    const traits = [...racine().querySelectorAll<HTMLElement>('.barre__trait')].map((trait) => trait.style.width);
    expect(traits).toEqual(['100%', '50%', '25%']);
    expect(racine().textContent).toContain('(sans valeur)');
    expect(racine().querySelector('.barres')!.getAttribute('aria-label'))
      .toBe('Demandes : 3 groupe(s), de -1 à 4. Le tableau des données suit.');
    expect(racine().textContent).toContain('Seuls les 3 premiers groupes');
    const entetes = [...racine().querySelectorAll('thead th')].map((th) => th.textContent!.trim());
    expect(entetes).toEqual(['etat', 'Nombre de lignes']);
    expect(racine().querySelectorAll('tbody th[scope="row"]').length).toBe(3);
  });

  it('des barres toutes nulles ne débordent pas', () => {
    dessiner({ type: 'BARRES', points: [point('A', 0), point('B', null)], tronque: false });
    expect([...racine().querySelectorAll<HTMLElement>('.barre__trait')].map((t) => t.style.width)).toEqual(['0%', '0%']);
    expect(racine().querySelector('.barres')!.getAttribute('aria-label')).toContain('de 0 à 0');
  });

  it('sans point, le graphique le dit et n’offre pas de tableau', () => {
    dessiner({ type: 'LIGNES', points: [], tronque: false });
    expect(racine().textContent).toContain('Aucune donnée ne correspond.');
    expect(racine().querySelector('details')).toBeNull();
  });

  it('une courbe relie ses sommets, saute les valeurs vides et écrit ses bornes en texte', () => {
    dessiner({ type: 'LIGNES', points: [point('2026-10-01', 1), point('2026-11-01', null), point('2026-12-01', 3)],
      tronque: false }, 'recue_a');
    expect(racine().querySelectorAll('circle.lignes__sommet').length).toBe(2);
    expect(racine().querySelector('polyline')!.getAttribute('points')).toBe('12.0,188.0 588.0,12.0');
    expect(racine().textContent).toContain('Maximum : 3');
    expect(racine().textContent).toContain('Minimum : 1');
    expect(racine().querySelector('.axe--abscisses')!.textContent).toContain('2026-10-01');
    expect(racine().querySelector('.lignes__trace')!.getAttribute('aria-hidden')).toBe('true');
  });

  it('une courbe d’un seul point le pose à gauche, une courbe sans valeur n’a pas de bornes', () => {
    dessiner({ type: 'LIGNES', points: [point('2026-10-01', 5)], tronque: false });
    expect(racine().querySelector('polyline')!.getAttribute('points')).toBe('12.0,188.0');
    dessiner({ type: 'LIGNES', points: [point('2026-10-01', null)], tronque: false });
    expect(racine().textContent).toContain('Maximum : —');
  });

  it('un anneau a un motif par série, une légende écrite et la part de chacun', () => {
    dessiner({ type: 'ANNEAU', points: [point('RECUE', 3), point('FERMEE', 1), point('', 0, true)], tronque: false });
    expect(racine().querySelectorAll('pattern').length).toBe(6);
    expect(racine().querySelector('pattern')!.id).toBe('essai-motif-1');
    expect(racine().querySelectorAll('path.anneau__secteur').length).toBe(2);
    const legende = [...racine().querySelectorAll('.legende li')].map((li) => li.textContent!.trim());
    expect(legende[0]).toMatch(/^RECUE — 3 \(75\s?%\)$/);
    expect(legende[2]).toContain('Autres');
    expect([...racine().querySelectorAll('thead th')].map((th) => th.textContent!.trim())).toContain('Part');
  });

  it('un anneau de total nul le dit', () => {
    dessiner({ type: 'ANNEAU', points: [point('RECUE', 0)], tronque: false });
    expect(racine().textContent).toContain('Aucune valeur à répartir');
  });

  it('un secteur qui fait le tour entier se ferme juste avant, un grand secteur prend le grand arc', () => {
    expect(traceDuSecteur(0, 1)).toContain(' 0 1 1 ');
    expect(traceDuSecteur(0, 0.25)).toContain(' 0 0 1 ');
    expect(traceDuSecteur(0, 1)).not.toEqual(traceDuSecteur(0, 0.5));
  });
});
