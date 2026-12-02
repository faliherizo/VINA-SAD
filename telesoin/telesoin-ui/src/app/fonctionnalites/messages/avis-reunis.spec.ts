import { computed, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { AvisReunis } from './avis-reunis';
import { AvisReuni } from './composer-les-avis';
import { OffreDesMessages } from './offre-des-messages';
import { ServiceDesAvis, SourceLue } from './service-des-avis';

const SOURCES = { affectations: true, notifications: false, changements: true, corrections: false, taches: true, portail: false };

const AVIS: readonly AvisReuni[] = [
  { identifiant: 'changement:c-1', nature: 'changement', actionRequise: true, objet: 'Hospitalisation — Louise Tremblay',
    detail: null, le: '2026-12-01T08:15:00', geste: { sorte: 'lien', chemin: '/changements-de-situation' } },
  { identifiant: 'affectation:a-1', nature: 'affectation', actionRequise: true, objet: 'Intervention confiée',
    detail: 'Absence de la titulaire', le: '2026-12-01T07:00:00', debut: '2026-12-03T09:30',
    geste: { sorte: 'prise-de-connaissance', avis: 'a-1' } },
  { identifiant: 'correction:s-1:2', nature: 'correction', actionRequise: true, objet: 'SAD Est', detail: null,
    le: '2026-11-28', geste: { sorte: 'lien', chemin: '/services-rendus/corrections' } },
  { identifiant: 'taches:en-retard', nature: 'taches', actionRequise: true, objet: '', detail: null, le: null,
    geste: { sorte: 'lien', chemin: '/taches' }, nombre: 2 },
  { identifiant: 'notification:n-1', nature: 'notification', actionRequise: false, objet: 'Votre tournée a changé',
    detail: null, le: '2026-12-01T09:00:00', geste: { sorte: 'lien', chemin: '/agenda' } },
];

/** US-580 (maquette E16 ⑤) : la vue « Avis » de la page Messages. */
describe('Avis réunis — vue', () => {
  let avis: ReturnType<typeof signal<readonly AvisReuni[]>>;
  let enLecture: ReturnType<typeof signal<boolean>>;
  let enPanne: ReturnType<typeof signal<readonly SourceLue[]>>;
  let relire: jasmine.Spy;
  let prendreConnaissance: jasmine.Spy;

  beforeEach(() => {
    avis = signal<readonly AvisReuni[]>(AVIS);
    enLecture = signal(false);
    enPanne = signal<readonly SourceLue[]>([]);
    relire = jasmine.createSpy('relire').and.resolveTo(undefined);
    prendreConnaissance = jasmine.createSpy('prendreConnaissance').and.callFake(async () => {
      avis.update((tous) => tous.filter((un) => un.nature !== 'affectation'));
    });
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: OffreDesMessages, useValue: { offre: () => ({ echanges: true, messagerie: true, sources: SOURCES }) } },
        {
          provide: ServiceDesAvis,
          useValue: {
            avis: avis.asReadonly(), enLecture: enLecture.asReadonly(), enPanne: enPanne.asReadonly(),
            aTraiter: computed(() => avis().filter((un) => un.actionRequise).length), relire, prendreConnaissance,
          },
        },
      ],
    });
  });

  function monter(): ComponentFixture<AvisReunis> {
    const fixture = TestBed.createComponent(AvisReunis);
    fixture.detectChanges();
    return fixture;
  }

  const page = (fixture: ComponentFixture<AvisReunis>) => fixture.nativeElement as HTMLElement;
  const etat = (fixture: ComponentFixture<AvisReunis>) => page(fixture).querySelector('[role="status"]')?.textContent?.trim();

  it('titre la vue, rappelle que rien de clinique ne part par courriel, et résume les avis dans la région polie', () => {
    const fixture = monter();
    expect(page(fixture).querySelector('h1')?.textContent).toBe('Avis à traiter');
    expect(page(fixture).textContent).toContain('sans renseignement clinique');
    expect(etat(fixture)).toBe('5 avis, dont 4 demandant un geste.');
  });

  it('fait de chaque avis un article titré par sa nature, avec son état, sa date, son objet et son geste nommé', () => {
    const fixture = monter();
    const articles = [...page(fixture).querySelectorAll('article')];
    expect(articles.length).toBe(5);
    expect(articles.map((un) => un.querySelector('h3')?.textContent)).toEqual([
      'Changement de situation à trancher', 'Affectation changée', 'Correction de service rendu à approuver',
      'Tâches en retard', 'Notification',
    ]);
    expect(articles[0].getAttribute('aria-labelledby')).toBe(articles[0].querySelector('h3')?.id ?? 'absent');
    expect(articles[0].textContent).toContain('Action requise · 2026-12-01 à 08 h 15');
    expect(articles[2].textContent).toContain('Action requise · 2026-11-28');
    expect(articles[3].textContent).toContain('2 tâche(s) en retard dans votre file.');
    expect(articles[4].textContent).toContain('Information · 2026-12-01 à 09 h 00');
    expect(articles[1].textContent).toContain('Intervention confiée, le 2026-12-03 à 09 h 30');
    expect(articles[1].textContent).toContain('Absence de la titulaire');

    const trancher = articles[0].querySelector('a')!;
    expect(trancher.textContent?.trim()).toBe('Trancher');
    expect(trancher.getAttribute('href')).toBe('/changements-de-situation');
    expect(trancher.getAttribute('aria-label')).toBe('Trancher : Changement de situation à trancher, Hospitalisation — Louise Tremblay');
    expect(articles[3].querySelector('a')?.getAttribute('aria-label')).toBe('Ouvrir les tâches : Tâches en retard, 2 tâche(s) en retard dans votre file.');
    const connaissance = articles[1].querySelector('button')!;
    expect(connaissance.textContent?.trim()).toBe('J’en prends connaissance');
    expect(connaissance.getAttribute('aria-label'))
      .toBe('J’en prends connaissance : Affectation changée, Intervention confiée, le 2026-12-03 à 09 h 30');
  });

  it('prend connaissance d’un avis : il disparaît, la région le dit, le focus va au titre de la liste', async () => {
    const fixture = monter();
    page(fixture).querySelector<HTMLButtonElement>('article button')!.click();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(prendreConnaissance).toHaveBeenCalledWith('a-1');
    expect(page(fixture).querySelectorAll('article').length).toBe(4);
    expect(etat(fixture)).toBe('Avis pris en connaissance : Intervention confiée, le 2026-12-03 à 09 h 30.');
    expect(document.activeElement).toBe(page(fixture).querySelector('#titre-des-avis'));
  });

  it('un refus laisse l’avis à sa place et ne déplace pas le focus', async () => {
    prendreConnaissance.and.rejectWith(new Error('refus'));
    const fixture = monter();
    page(fixture).querySelector<HTMLButtonElement>('article button')!.click();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(page(fixture).querySelectorAll('article').length).toBe(5);
    expect(etat(fixture)).toBe('5 avis, dont 4 demandant un geste.');
  });

  it('dit la lecture, puis « Rien à traiter. » quand il n’y a aucun avis', () => {
    enLecture.set(true);
    const fixture = monter();
    expect(etat(fixture)).toBe('Lecture des avis…');
    enLecture.set(false);
    avis.set([]);
    fixture.detectChanges();
    expect(etat(fixture)).toBe('Rien à traiter.');
    expect(page(fixture).querySelector('ul')).toBeNull();
  });

  it('nomme les sources qui n’ont pu être lues, et les relit selon l’offre', async () => {
    enPanne.set(['corrections', 'portail']);
    const fixture = monter();
    expect(page(fixture).textContent).toContain('Certains avis n’ont pu être lus : corrections à approuver, avis du portail.');
    const relireLesAvis = [...page(fixture).querySelectorAll('button')].find((un) => un.textContent?.trim() === 'Relire les avis')!;
    relireLesAvis.click();
    await fixture.whenStable();
    expect(relire).toHaveBeenCalledWith(SOURCES);
  });
});
