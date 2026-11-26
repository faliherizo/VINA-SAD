import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { LibellesDeLInterface } from '../../noyau/libelles';
import { Aide } from './aide';
import { SectionDAide } from './service-aide';

/**
 * FONC-S10 — écran d'aide : la section de l'écran d'où l'on vient en tête, le focus sur son titre,
 * et une section par écran web ouvert à la personne.
 */
describe('Écran du mode d’emploi', () => {
  let fixture: ComponentFixture<Aide>;
  let http: HttpTestingController;

  const sections: SectionDAide[] = [
    {
      titre: 'Suivre sa cohorte au quotidien', pourQui: 'Intervenante', roles: ['ROLE_TS_INTERVENANT'],
      contenu: 'Commencer par le tableau de bord.', module: 'telesurveillance', surface: null, ecran: null, langue: 'fr',
    },
    {
      titre: 'Les appels sont-ils enregistrés ?', pourQui: 'Tout le monde', roles: [],
      contenu: 'Jamais.', module: 'communication', surface: null, ecran: null, langue: 'fr',
    },
    {
      titre: 'Tableau de bord populationnel', pourQui: 'Intervenante, pilote clinique', roles: [],
      contenu: 'Traiter une alerte — Prendre en charge.', module: 'telesurveillance', surface: 'WEB',
      ecran: '/tableau-bord', langue: 'fr',
    },
    {
      titre: 'Cohorte suivie', pourQui: 'Intervenante', roles: [],
      contenu: 'Chercher — Ouvrir.', module: 'telesurveillance', surface: 'WEB', ecran: '/cohorte', langue: 'fr',
    },
  ];

  function element(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  async function ouvrir(ecran?: string, modules: readonly string[] = ['plateforme', 'ia-assistance']): Promise<void> {
    fixture = TestBed.createComponent(Aide);
    if (ecran !== undefined) {
      fixture.componentRef.setInput('ecran', ecran);
    }
    fixture.detectChanges();
    http.expectOne(urlApi('/api/navigation/modules')).flush(modules);
    http.expectOne(urlApi('/api/aide')).flush(sections);
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    await fixture.whenStable();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [Aide],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(ContexteUtilisateur).definir({
      identifiant: 'inf.tremblay',
      nomAffichage: 'Louise Tremblay',
      etablissement: 'SQ-CN',
      nomEtablissement: 'Santé Québec Capitale-Nationale',
      roles: ['ROLE_TS_INTERVENANT'],
    });
  });

  afterEach(() => {
    http.verify();
    localStorage.removeItem('telesoin.langue');
    document.documentElement.lang = 'fr';
  });

  it('présente la section de l’écran d’où l’on vient, et y pose le focus', async () => {
    await ouvrir('/tableau-bord');

    const titre = element().querySelector<HTMLElement>('#aide-ecran-courant');
    expect(titre?.textContent).toContain("Sur l'écran « Tableau de bord populationnel »");
    expect(document.activeElement).toBe(titre);
    const retour = element().querySelector<HTMLAnchorElement>('.ecran-courant a');
    expect(retour?.getAttribute('href')).toBe('/tableau-bord');
  });

  it('déplie la section de cet écran parmi les écrans, et replie les autres', async () => {
    await ouvrir('/tableau-bord');

    const details = Array.from(
      element().querySelectorAll<HTMLDetailsElement>('[aria-label="Les écrans"] details'),
    );
    expect(details.map((detail) => detail.open)).toEqual([true, false]);
  });

  it('sans écran d’origine, ne présente que le mode d’emploi complet', async () => {
    await ouvrir();

    expect(element().querySelector('.ecran-courant')).toBeNull();
    expect(element().querySelectorAll('[aria-label="Les écrans"] details').length).toBe(2);
    // Les sections d'écran ne se mêlent pas aux questions courantes.
    expect(element().querySelector('.questions')?.textContent).not.toContain('Tableau de bord');
  });

  it('un écran non documenté pour la personne n’affiche pas de section vide', async () => {
    await ouvrir('/administration');

    expect(element().querySelector('.ecran-courant')).toBeNull();
  });

  it('FONC-T06 — avec l’assistance IA, le guide qui répond aux questions est offert', async () => {
    await ouvrir();

    expect(element().querySelector('ts-guide-d-usage')).not.toBeNull();
  });

  it('FONC-T06 — sans l’assistance IA, le guide est absent et le mode d’emploi reste entier', async () => {
    await ouvrir(undefined, ['plateforme']);

    expect(element().querySelector('ts-guide-d-usage')).toBeNull();
    expect(element().querySelectorAll('[aria-label="Les écrans"] details').length).toBe(2);
  });

  describe('critère 1.2 — servi dans la langue choisie (ADR-0122)', () => {
    const enAnglais: SectionDAide[] = [
      { ...sections[0], titre: 'Following your cohort day to day', contenu: 'Start with the dashboard.', langue: 'en' },
      sections[1],
      { ...sections[2], titre: 'Population dashboard', contenu: 'Handle an alert — Take charge.', langue: 'en' },
      sections[3],
    ];

    async function passerALAnglais(): Promise<void> {
      const choix = TestBed.inject(LibellesDeLInterface).choisirLaLangue('en');
      http.expectOne(urlApi('/api/interface/libelles')).flush({
        'ecran.aide.sur-l-ecran': 'On the “{{section}}” screen',
        'ecran.aide.revenir-a-l-ecran': 'Back to the “{{section}}” screen',
      });
      await choix;
      fixture.detectChanges();
      http.expectOne(urlApi('/api/aide')).flush(enAnglais);
      await new Promise((resolution) => setTimeout(resolution, 0));
      fixture.detectChanges();
      await fixture.whenStable();
    }

    it('relit le mode d’emploi dans la nouvelle langue, sans recharger la page', async () => {
      await ouvrir('/tableau-bord');

      await passerALAnglais();

      const titre = element().querySelector<HTMLElement>('#aide-ecran-courant');
      expect(titre?.textContent?.trim()).toBe('On the “Population dashboard” screen');
      expect(element().querySelector('.ecran-courant .guide__contenu')?.textContent).toBe('Handle an alert — Take charge.');
      expect(element().getAttribute('lang')).toBe('en');
    });

    it('une page non traduite s’affiche en français et l’annonce; une page traduite n’annonce rien de plus', async () => {
      await ouvrir('/cohorte');

      await passerALAnglais();

      const courante = element().querySelector('.ecran-courant');
      expect(courante?.querySelector('#aide-ecran-courant span')?.getAttribute('lang')).toBe('fr');
      expect(courante?.querySelector('.guide__contenu')?.getAttribute('lang')).toBe('fr');
      expect(courante?.querySelector('.retour span')?.getAttribute('lang')).toBe('fr');
      const ecrans = Array.from(element().querySelectorAll('[aria-label="Les écrans"] details, [aria-label="Screens"] details'));
      expect(ecrans.map((detail) => detail.getAttribute('lang'))).toEqual([null, 'fr']);
      expect(element().querySelector('.questions div')?.getAttribute('lang')).toBe('fr');
    });

    it('en français, aucune section n’annonce une autre langue', async () => {
      await ouvrir('/tableau-bord');

      expect(element().querySelectorAll('.guide[lang], .questions [lang], .ecran-courant [lang]').length).toBe(0);
    });
  });
});
