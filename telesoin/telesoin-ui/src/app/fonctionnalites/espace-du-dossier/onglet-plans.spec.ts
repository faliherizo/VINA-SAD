import { ViewportScroller } from '@angular/common';
import { Component, input, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';

import { PlansDIntervention, SectionDesPlans } from '../plans-d-intervention/plans-d-intervention';
import { OngletPlans } from './onglet-plans';

const sections = signal<readonly SectionDesPlans[]>([]);

@Component({
  selector: 'ts-plans-d-intervention',
  template: `<p class="usager">{{ usagerDeLEspace() }}</p>
    <section id="plans-de-l-usager"><h2 tabindex="-1">Plans de Gagnon, Paul</h2></section>
    <div id="remise-du-plan"><section><h4>Remettre le plan à l'usager</h4></section></div>`,
})
class EcranFactice {
  readonly usagerDeLEspace = input<string>();
  readonly sectionsAffichees = sections;
}

/** US-572 (maquette E08) : l'onglet Plans — h2, liens d'ancrage vers les sections affichées, écran raccordé. */
describe('Onglet Plans de l’espace de l’usager', () => {
  let fragment: string | null;
  let defiler: jasmine.Spy;

  beforeEach(() => {
    sections.set([]);
    fragment = null;
    defiler = jasmine.createSpy('scrollToAnchor');
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ViewportScroller, useValue: { scrollToAnchor: defiler, setOffset: () => undefined } },
        { provide: ActivatedRoute, useFactory: () => ({ snapshot: { fragment } }) },
      ],
    });
    TestBed.overrideComponent(OngletPlans, {
      remove: { imports: [PlansDIntervention] },
      add: { imports: [EcranFactice] },
    });
  });

  function monter(): { page: HTMLElement; rafraichir: () => void } {
    const fixture = TestBed.createComponent(OngletPlans);
    fixture.componentRef.setInput('identifiant', 'u-1');
    fixture.detectChanges();
    return { page: fixture.nativeElement as HTMLElement, rafraichir: () => fixture.detectChanges() };
  }

  function liens(page: HTMLElement): { texte: string; ancre: string }[] {
    return [...page.querySelectorAll('nav a')].map((lien) => ({
      texte: lien.textContent?.trim() ?? '',
      ancre: lien.getAttribute('href')?.split('#')[1] ?? '',
    }));
  }

  it('titre l’onglet d’un h2, sans h1, et confie l’usager de l’espace à l’écran des plans', () => {
    const { page } = monter();

    expect(page.querySelector('h2')?.textContent).toBe('Plans');
    expect(page.querySelector('h1')).toBeNull();
    expect(page.querySelector('.precision')?.textContent).toContain('remise du plan à l\'usager en PDF');
    expect(page.querySelector('.usager')?.textContent).toBe('u-1');
    expect(page.querySelector('nav')).withContext('aucune section affichée, aucun lien').toBeNull();
  });

  it('un lien par section affichée, dans l’ordre de la maquette, et qui suit l’écran', () => {
    sections.set(['plans-de-l-usager']);
    const { page, rafraichir } = monter();
    expect(page.querySelector('nav')?.getAttribute('aria-label')).toBe('Sections de l\'onglet Plans');
    expect(liens(page)).toEqual([{ texte: 'Plans de l\'usager', ancre: 'plans-de-l-usager' }]);

    sections.set(['plans-de-l-usager', 'plan-affiche', 'signature-de-la-version', 'remise-du-plan',
      'chronologie-des-versions', 'partenaires-au-plan']);
    rafraichir();
    expect(liens(page)).toEqual([
      { texte: 'Plans de l\'usager', ancre: 'plans-de-l-usager' },
      { texte: 'Plan affiché', ancre: 'plan-affiche' },
      { texte: 'Circuit de signatures', ancre: 'signature-de-la-version' },
      { texte: 'Remise à l\'usager', ancre: 'remise-du-plan' },
      { texte: 'Chronologie des versions', ancre: 'chronologie-des-versions' },
      { texte: 'Partenaires au plan', ancre: 'partenaires-au-plan' },
    ]);
  });

  it('un lien place le focus sur le titre de sa section, le rendant focalisable au besoin', async () => {
    sections.set(['plans-de-l-usager', 'remise-du-plan', 'partenaires-au-plan']);
    const { page } = monter();
    document.body.appendChild(page);
    const attendre = (): Promise<void> => new Promise((resolution) => setTimeout(resolution, 0));
    const lien = (ancre: string) => page.querySelector<HTMLAnchorElement>(`nav a[href$="#${ancre}"]`)!;

    lien('plans-de-l-usager').click();
    await attendre();
    expect(document.activeElement?.textContent).toBe('Plans de Gagnon, Paul');

    lien('remise-du-plan').click();
    await attendre();
    const titre = page.querySelector('#remise-du-plan h4')!;
    expect(titre.getAttribute('tabindex')).toBe('-1');
    expect(document.activeElement).toBe(titre);

    lien('partenaires-au-plan').click();
    await attendre();
    expect(document.activeElement).withContext('une section absente ne déplace pas le focus').toBe(titre);
    page.remove();
  });

  it('arrivé par un fragment, ramène à la section tant que la page grandit', async () => {
    fragment = 'remise-du-plan';
    const fixture = TestBed.createComponent(OngletPlans);
    fixture.componentRef.setInput('identifiant', 'u-1');
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise((resolution) => requestAnimationFrame(() => setTimeout(resolution, 0)));

    expect(defiler).toHaveBeenCalledWith('remise-du-plan');
    fixture.destroy();
  });
});
