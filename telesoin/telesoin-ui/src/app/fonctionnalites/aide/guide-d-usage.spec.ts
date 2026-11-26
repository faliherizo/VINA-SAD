import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { LibellesDeLInterface } from '../../noyau/libelles';
import { GuideDUsage } from './guide-d-usage';

/** Guide d'usage : l'avertissement précède la saisie, une question vide ne part pas, la réponse cite sa source. */
describe('Guide d’usage', () => {
  let fixture: ComponentFixture<GuideDUsage>;
  let http: HttpTestingController;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const texte = (): string => (racine().textContent ?? '').replace(/\s+/g, ' ');
  const bouton = (libelle: string): HTMLButtonElement =>
    [...racine().querySelectorAll('button')].find((candidat) => candidat.textContent?.includes(libelle))!;

  function saisir(selecteur: string, valeur: string): void {
    const champ = racine().querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    fixture.detectChanges();
  }

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((resolve) => setTimeout(resolve, 0));
      fixture.detectChanges();
    }
  }

  const QUESTIONS = urlApi('/api/aide/questions');

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [GuideDUsage],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(GuideDUsage);
    fixture.detectChanges();
  });

  afterEach(() => {
    http.verify();
    localStorage.removeItem('telesoin.langue');
    document.documentElement.lang = 'fr';
  });

  function poser(question: string): void {
    saisir('#question-guide', question);
    bouton('Demander').click();
    fixture.detectChanges();
  }

  it('avertit de ne nommer personne, et n’envoie pas une question vide', () => {
    expect(texte()).toContain('N\'écrivez aucun renseignement sur une personne suivie');
    poser('   ');
    expect(bouton('Demander').disabled).toBeTrue();
    http.expectNone(QUESTIONS);
  });

  it('pose la question nettoyée, cite la source, puis efface la réponse', async () => {
    poser('  Comment escalader une alerte ? ');
    expect(bouton('Un instant').disabled).toBeTrue();
    const requete = http.expectOne(QUESTIONS);
    expect(requete.request.body).toEqual({ question: 'Comment escalader une alerte ?' });
    requete.flush({ texte: 'Ouvrez l’alerte.', sources: ['Alertes', 'Escalade'], issue: 'EXPLIQUEE', signature: 'Guide' });
    await stabiliser();
    expect(texte()).toContain('Ouvrez l’alerte.');
    expect(texte()).toContain('D’après « Alertes », « Escalade ».');
    expect(texte()).not.toContain('Question de soin');

    bouton('Effacer cette réponse').click();
    fixture.detectChanges();
    expect(texte()).not.toContain('Ouvrez l’alerte.');
  });

  it('signale une question de soin, et dit l’échec sans perdre la saisie', async () => {
    poser('Quelle dose ?');
    http.expectOne(QUESTIONS).flush({ texte: 'Adressez-vous à l’équipe.', sources: [],
      issue: 'HORS_SUJET_CLINIQUE', signature: 'Guide' });
    await stabiliser();
    expect(texte()).toContain('Question de soin');
    expect(racine().querySelector('.guide-usage__source')).toBeNull();

    poser('Quelle dose ?');
    http.expectOne(QUESTIONS).flush(null, { status: 503, statusText: 'x' });
    await stabiliser();
    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('Le guide ne répond pas');
    expect(racine().querySelector<HTMLInputElement>('#question-guide')!.value).toBe('Quelle dose ?');
  });

  it('ADR-0122 — en anglais, la réponse et les sections citées, rédigées en français, l’annoncent', async () => {
    const choix = TestBed.inject(LibellesDeLInterface).choisirLaLangue('en');
    http.expectOne(urlApi('/api/interface/libelles')).flush({
      'ecran.guide-d-usage.d-apres': 'According to “{{sources}}”.',
      'ecran.guide-d-usage.demander': 'Ask',
    });
    await choix;
    fixture.detectChanges();

    saisir('#question-guide', 'Escalate?');
    bouton('Ask').click();
    fixture.detectChanges();
    http.expectOne(QUESTIONS).flush({ texte: 'Ouvrez l’alerte.', sources: ['Alertes', 'Escalade'], issue: 'EXPLIQUEE',
      signature: 'Guide' });
    await stabiliser();

    expect(racine().querySelector('.guide-usage__texte')?.getAttribute('lang')).toBe('fr');
    const source = racine().querySelector('.guide-usage__source');
    expect(source?.textContent).toBe('According to “Alertes”, “Escalade”.');
    expect(source?.querySelector('span')?.getAttribute('lang')).toBe('fr');
    expect(racine().getAttribute('lang')).toBe('en');
  });

  it('en français, rien n’est annoncé dans une autre langue', async () => {
    poser('Escalade ?');
    http.expectOne(QUESTIONS).flush({ texte: 'Ouvrez l’alerte.', sources: ['Alertes'], issue: 'EXPLIQUEE', signature: 'G' });
    await stabiliser();

    expect(racine().querySelector('.guide-usage__texte')?.hasAttribute('lang')).toBeFalse();
    expect(racine().querySelector('.guide-usage__source span')?.hasAttribute('lang')).toBeFalse();
  });
});
