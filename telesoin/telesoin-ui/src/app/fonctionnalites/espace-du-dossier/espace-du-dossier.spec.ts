import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, input } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { EcransOuverts } from '../../noyau/ecrans-ouverts';
import { Horloge } from '../../noyau/horloge';
import { EspaceDuDossier, ONGLETS_DU_DOSSIER, ongletDeLAdresse } from './espace-du-dossier';
import { ongletDeLEspace } from './routage-de-l-espace';
import { ServiceEspaceDuDossier } from './service-espace-du-dossier';

@Component({ template: '<p class="onglet">{{ identifiant() }}</p>' })
class Onglet {
  readonly identifiant = input('');
}

const TOUTES = [
  'usager.fiches.consulter', 'usager.chronologie.consulter', 'dossier-sante.dossier.consulter',
  'dossier-sante.plans.consulter', 'dossier-sante.pieces-jointes.consulter',
];

/** US-569 (ADR-0181, maquette E05) : l'espace de l'usager, son bandeau et ses onglets à adresse propre. */
describe('Espace de l’usager', () => {
  let permissions: Set<string>;
  let ecransOuverts: Set<string>;
  let identite: jasmine.Spy;

  beforeEach(() => {
    permissions = new Set(TOUTES);
    ecransOuverts = new Set(['/agenda', '/mandats-partenaires']);
    identite = jasmine.createSpy('identite').and.resolveTo({
      identifiant: 'u-1', nam: 'TREL44120112', nomAffichage: 'Louise Tremblay', dateDeNaissance: '1944-12-01',
    });
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(),
        provideRouter([{
          path: 'usagers/:identifiant',
          component: EspaceDuDossier,
          children: [
            { path: '', pathMatch: 'full', redirectTo: 'apercu' },
            ...ONGLETS_DU_DOSSIER.map((onglet) => ongletDeLEspace({ path: onglet.chemin, component: Onglet })),
          ],
        }], withComponentInputBinding()),
        { provide: ServiceEspaceDuDossier, useValue: { identite, milieuDeVie: () => Promise.reject(), allergieGrave: () => Promise.reject() } },
        { provide: Horloge, useValue: { aujourdHui: () => '2026-12-01' } },
        {
          provide: ContexteUtilisateur,
          useValue: { possedeLaPermission: (permission: string) => permissions.has(permission), possedeUnDes: () => true },
        },
        {
          provide: EcransOuverts,
          useValue: { charger: () => Promise.resolve(), estVisible: (entree: { chemin: string }) => ecransOuverts.has(entree.chemin) },
        },
      ],
    });
  });

  async function ouvrir(adresse: string): Promise<{ harnais: RouterTestingHarness; page: HTMLElement }> {
    const harnais = await RouterTestingHarness.create();
    await harnais.navigateByUrl(adresse);
    await harnais.fixture.whenStable();
    harnais.detectChanges();
    return { harnais, page: harnais.routeNativeElement as HTMLElement };
  }

  function onglets(page: HTMLElement): string[] {
    return [...page.querySelectorAll('nav a')].map((lien) => lien.textContent?.trim() ?? '');
  }

  it('l’adresse nue ouvre l’Aperçu, en gardant le fragment; le bandeau nomme l’usager', async () => {
    const { page } = await ouvrir('/usagers/u-1#interpretation');
    const routeur = TestBed.inject(Router);

    expect(routeur.url).toBe('/usagers/u-1/apercu#interpretation');
    expect(page.querySelector('h1')?.textContent).toContain('Louise Tremblay');
    expect(identite).toHaveBeenCalledWith('u-1');
    const actif = page.querySelector('nav a[aria-current="page"]');
    expect(actif?.textContent?.trim()).toBe('Aperçu');
    expect(page.querySelector('.onglet')?.textContent).withContext('l’onglet reçoit l’usager de l’espace').toBe('u-1');
  });

  it('les onglets sont des liens de navigation, dans l’ordre, chacun à son adresse', async () => {
    const { page } = await ouvrir('/usagers/u-1/sante');

    const navigation = page.querySelector('nav');
    expect(navigation?.getAttribute('aria-label')).toBe('Sections du dossier');
    expect(page.querySelector('[role="tablist"], [role="tab"]')).toBeNull();
    expect(onglets(page)).toEqual([
      'Aperçu', 'Fiche', 'Chronologie', 'Santé', 'Plans', 'Notes et formulaires', 'Services', 'Documents', 'Partenaires',
      'Historique',
    ]);
    expect(page.querySelector('nav a[aria-current="page"]')?.getAttribute('href')).toBe('/usagers/u-1/sante');
  });

  it('un onglet dont la permission ou l’écran manque n’est pas rendu', async () => {
    permissions = new Set(['usager.fiches.consulter']);
    ecransOuverts.clear();
    const { page } = await ouvrir('/usagers/u-1/fiche');

    expect(onglets(page)).toEqual(['Aperçu', 'Fiche']);
    const options = [...page.querySelectorAll('option')].map((option) => option.textContent?.trim());
    expect(options).toEqual(['Aperçu', 'Fiche']);
  });

  it('les documents s’offrent aussi à qui ne peut qu’exporter le dossier; les services, à qui voit les services rendus', async () => {
    permissions = new Set(['usager.dossier.exporter']);
    ecransOuverts = new Set(['/services-rendus']);
    const { page } = await ouvrir('/usagers/u-1/documents');

    expect(onglets(page)).toEqual(['Aperçu', 'Services', 'Documents']);
  });

  it('la liste « Section du dossier » mène à la section choisie, au bouton seulement (WCAG 3.2.2)', async () => {
    const { harnais, page } = await ouvrir('/usagers/u-1/apercu');
    const routeur = TestBed.inject(Router);

    const liste = page.querySelector<HTMLSelectElement>('#section-du-dossier')!;
    expect(page.querySelector('label[for="section-du-dossier"]')?.textContent?.trim()).toBe('Section du dossier');
    expect(liste.value).toBe('apercu');
    liste.value = 'plans';
    liste.dispatchEvent(new Event('change'));
    harnais.detectChanges();
    expect(routeur.url).withContext('choisir ne navigue pas').toBe('/usagers/u-1/apercu');

    page.querySelector<HTMLButtonElement>('.section button')!.click();
    await harnais.fixture.whenStable();
    harnais.detectChanges();
    expect(routeur.url).toBe('/usagers/u-1/plans');
    expect(page.querySelector<HTMLSelectElement>('#section-du-dossier')!.value).toBe('plans');
  });

  it('passer à un autre usager relit le bandeau et l’onglet', async () => {
    const { harnais, page } = await ouvrir('/usagers/u-1/fiche');
    identite.and.resolveTo({ identifiant: 'u-2', nam: 'GAGM50010199', nomAffichage: 'Marc Gagnon', dateDeNaissance: '1950-01-01' });

    await harnais.navigateByUrl('/usagers/u-2/fiche');
    await harnais.fixture.whenStable();
    harnais.detectChanges();

    expect(page.querySelector('h1')?.textContent).toContain('Marc Gagnon');
    expect(page.querySelector('.onglet')?.textContent).toBe('u-2');
  });

  it('une identité illisible le dit, et les onglets restent offerts', async () => {
    identite.and.rejectWith(new Error('introuvable'));
    const { page } = await ouvrir('/usagers/u-9/apercu');

    expect(page.textContent).toContain('Fiche indisponible');
    expect(onglets(page).length).toBe(10);
  });

  it('la ligne réduite paraît quand le bandeau sort de la vue, dit les consignes, et ramène au bandeau', async () => {
    const { harnais, page } = await ouvrir('/usagers/u-1/apercu');
    const espace = harnais.fixture.debugElement.query((noeud) => noeud.componentInstance instanceof EspaceDuDossier)
      .componentInstance as unknown as { suivreLeBandeau(entrees: { isIntersecting: boolean }[]): void;
        consignes: { set(nombre: number): void } };
    const resume = page.querySelector('.resume-du-dossier')!;
    expect(resume.classList).not.toContain('resume-du-dossier--visible');

    espace.suivreLeBandeau([]);
    espace.suivreLeBandeau([{ isIntersecting: false }]);
    espace.consignes.set(1);
    harnais.detectChanges();
    expect(resume.classList).toContain('resume-du-dossier--visible');
    expect(resume.textContent).toMatch(/Louise Tremblay\s*·\s*⚠\s*1 consigne/);

    espace.consignes.set(3);
    harnais.detectChanges();
    expect(resume.textContent).toContain('3 consignes');

    const bandeau = page.querySelector<HTMLElement>('ts-bandeau-de-l-usager section')!;
    const defilement = spyOn(bandeau.parentElement!.parentElement!, 'scrollIntoView');
    resume.querySelector<HTMLButtonElement>('button')!.click();
    expect(defilement).toHaveBeenCalled();
    expect(document.activeElement).toBe(bandeau);

    espace.suivreLeBandeau([{ isIntersecting: true }]);
    harnais.detectChanges();
    expect(resume.classList).not.toContain('resume-du-dossier--visible');
  });

  it('à 390 px de large, rien ne déborde : les onglets passent à la ligne', async () => {
    const { harnais, page } = await ouvrir('/usagers/u-1/apercu');
    page.style.display = 'flex';
    page.style.width = '390px';
    harnais.detectChanges();

    expect(page.scrollWidth).withContext('aucun débordement horizontal').toBeLessThanOrEqual(page.clientWidth);
    const liens = [...page.querySelectorAll<HTMLElement>('nav a')];
    expect(liens.every((lien) => lien.getBoundingClientRect().height >= 44)).withContext('cibles de 44 px').toBeTrue();
  });

  it('lit l’onglet d’une adresse, sans paramètres ni fragment', () => {
    expect(ongletDeLAdresse('/usagers/u-1/sante#interpretation')).toBe('sante');
    expect(ongletDeLAdresse('/usagers/u-1/fiche/historique?x=1')).toBe('fiche');
    expect(ongletDeLAdresse('/usagers/u-1')).toBe('');
    expect(ongletDeLAdresse('')).toBe('');
  });
});
