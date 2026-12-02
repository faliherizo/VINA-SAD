import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Horloge } from '../../noyau/horloge';
import { Extraction } from './extraction';
import { JeuDecrit, ServiceExtraction } from './service-extraction';

/** Doublure du service : dictionnaire et extraction en cours posés par l'essai, gestes en espions. */
class ServiceExtractionDouble {
  readonly dictionnaire = signal<readonly JeuDecrit[]>([]);
  readonly enChargement = signal(false);
  readonly jeuEnCours = signal<string | null>(null);
  readonly rafraichir = jasmine.createSpy('rafraichir').and.resolveTo();
  readonly extraire = jasmine.createSpy('extraire').and.resolveTo();
}

const JEUX: JeuDecrit[] = [
  {
    nom: 'episodes',
    description: 'Épisodes de suivi.',
    colonnes: [
      { nom: 'id_usager', description: 'Identifiant pseudonymisé', type: 'texte' },
      { nom: 'debut', description: 'Début de l’épisode', type: 'date' },
    ],
  },
  { nom: 'alertes', description: 'Alertes levées.', colonnes: [] },
];

/** Section 16 de l'avis (lot B) : l'extraction se borne dans le temps, se choisit par format, se documente. */
describe('Extraction des données d’évaluation', () => {
  let service: ServiceExtractionDouble;

  beforeEach(() => {
    service = new ServiceExtractionDouble();
    TestBed.configureTestingModule({
      providers: [
        { provide: ServiceExtraction, useValue: service },
        { provide: Horloge, useValue: { aujourdHui: (decalage = 0) => (decalage === 0 ? '2026-12-01' : '2026-09-02') } },
      ],
    });
  });

  function monter(): ComponentFixture<Extraction> {
    const fixture = TestBed.createComponent(Extraction);
    fixture.detectChanges();
    return fixture;
  }

  function page(fixture: ComponentFixture<Extraction>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function dates(fixture: ComponentFixture<Extraction>): HTMLInputElement[] {
    return [...page(fixture).querySelectorAll<HTMLInputElement>('input[type="date"]')];
  }

  function changer(fixture: ComponentFixture<Extraction>, champ: HTMLInputElement | HTMLSelectElement, valeur: string): void {
    champ.value = valeur;
    champ.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  function boutons(fixture: ComponentFixture<Extraction>): HTMLButtonElement[] {
    return [...page(fixture).querySelectorAll<HTMLButtonElement>('.jeu button')];
  }

  it('relit le dictionnaire; pendant la première lecture, un squelette tient la place', () => {
    service.enChargement.set(true);
    const fixture = monter();
    expect(service.rafraichir).toHaveBeenCalled();
    expect(page(fixture).querySelector('.squelette-bloc')).not.toBeNull();
  });

  it('sans dictionnaire (profil non autorisé), l’écran le dit', () => {
    const fixture = monter();
    expect(page(fixture).querySelector('.ts-etat-vide')?.textContent).toContain('Dictionnaire indisponible');
  });

  it('période par défaut : les quatre-vingt-dix derniers jours, au jour civil local, valide', () => {
    service.dictionnaire.set(JEUX);
    const fixture = monter();
    expect(dates(fixture).map((champ) => champ.value)).toEqual(['2026-09-02', '2026-12-01']);
    expect(page(fixture).querySelector('[role="alert"]')).toBeNull();
    expect(boutons(fixture).every((bouton) => !bouton.disabled)).toBeTrue();
  });

  it('documente chaque jeu : description, colonnes nommées, typées et décrites', () => {
    service.dictionnaire.set(JEUX);
    const fixture = monter();
    const [episodes, alertes] = [...page(fixture).querySelectorAll('article.jeu')];
    expect(episodes.querySelector('h2')?.textContent).toBe('episodes');
    expect(episodes.querySelector('summary')?.textContent?.trim()).toBe('2 colonnes documentées');
    expect([...episodes.querySelectorAll('tbody tr')].map((tr) => [...tr.querySelectorAll('td')].map((td) => td.textContent)))
      .toEqual([['id_usager', 'texte', 'Identifiant pseudonymisé'], ['debut', 'date', 'Début de l’épisode']]);
    expect(alertes.querySelector('summary')?.textContent?.trim()).toBe('0 colonnes documentées');
  });

  it('une période inversée, vide, ou de plus de quinze mois est refusée : alerte, boutons désactivés, rien n’est extrait', async () => {
    service.dictionnaire.set(JEUX);
    const fixture = monter();
    const [debut, fin] = dates(fixture);
    const alerte = () => page(fixture).querySelector('[role="alert"]');

    changer(fixture, debut, '2026-12-05');
    expect(alerte()?.textContent).toContain('ne pas dépasser quinze mois');
    expect(boutons(fixture).every((bouton) => bouton.disabled)).toBeTrue();

    changer(fixture, debut, '');
    expect(alerte()).not.toBeNull();

    changer(fixture, debut, '2025-01-01');
    changer(fixture, fin, '2026-12-01');
    expect(alerte()).not.toBeNull();

    // Le geste lui-même revérifie la période : un appel direct, bouton contourné, n'extrait rien.
    await (fixture.componentInstance as unknown as { extraire(jeu: string): Promise<void> }).extraire('episodes');
    expect(service.extraire).not.toHaveBeenCalled();

    changer(fixture, debut, '2025-09-01');
    expect(alerte()).toBeNull();
  });

  it('extrait le jeu choisi au format choisi, CSV par défaut', () => {
    service.dictionnaire.set(JEUX);
    const fixture = monter();
    const formats = page(fixture).querySelector<HTMLSelectElement>('#format-episodes')!;
    expect([...formats.options].map((option) => option.value)).toEqual(['csv', 'xlsx', 'json', 'pdf']);
    boutons(fixture)[0].click();
    expect(service.extraire).toHaveBeenCalledWith('episodes', '2026-09-02', '2026-12-01', 'csv');

    changer(fixture, formats, 'xlsx');
    changer(fixture, dates(fixture)[1], '2026-11-30');
    boutons(fixture)[1].click();
    expect(service.extraire).toHaveBeenCalledWith('alertes', '2026-09-02', '2026-11-30', 'xlsx');
  });

  it('pendant une extraction, tous les boutons attendent et celui du jeu en cours le dit', () => {
    service.dictionnaire.set(JEUX);
    service.jeuEnCours.set('episodes');
    const fixture = monter();
    expect(boutons(fixture).map((bouton) => [bouton.textContent?.trim(), bouton.disabled]))
      .toEqual([['Extraction…', true], ['Extraire', true]]);
  });
});
