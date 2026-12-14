import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Component, computed, signal } from '@angular/core';
import { provideRouter } from '@angular/router';

import { EtatDeLaCoquille } from '../coquille/etat-de-la-coquille';
import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { NotificationPoussee, NotificationsPoussees } from './notifications-poussees';
import { ZoneDesNotifications } from './zone-des-notifications';

/** Double du service : l'essai fixe ce qui est à montrer et compte les démarrages. */
class ServiceDouble {
  readonly liste = signal<readonly NotificationPoussee[]>([]);
  readonly visibles = computed(() => this.liste());
  readonly offertes = signal(true);
  readonly annonce = signal('');
  demarrages = 0;
  readonly masquees: string[] = [];

  demarrer(): Promise<void> {
    this.demarrages += 1;
    return Promise.resolve();
  }

  masquer(identifiant: string): void {
    this.masquees.push(identifiant);
    this.liste.set(this.liste().filter((une) => une.identifiant !== identifiant));
  }
}

const ANOMALIE: NotificationPoussee = {
  identifiant: 'n1',
  sujet: 'INTERVENTION_A_PLANIFIER',
  titre: 'Une intervention reste à planifier',
  corps: "Ouvrez l'écran des routes pour voir les anomalies.",
  lien: '/routes',
  le: '2026-11-24T09:05:00',
};

function plusieurs(nombre: number): NotificationPoussee[] {
  return Array.from({ length: nombre }, (_, rang) => ({ ...ANOMALIE, identifiant: `n${rang}`, titre: `Avis ${rang}` }));
}

/** Un en-tête comme celui de la coquille, et un bouton de la page, hors de la cloche. */
@Component({
  imports: [ZoneDesNotifications],
  providers: [EtatDeLaCoquille],
  template: `
    <header style="height: 60px"><ts-notifications-poussees /></header>
    <button id="ailleurs" type="button">Ailleurs</button>
  `,
})
class Hote {}

async function rendu(): Promise<void> {
  await new Promise((resolution) => setTimeout(resolution, 0));
}

/** Cloche des notifications poussées (critères 6.5 et 6.7; ADR-0095, ADR-0268). */
describe('Cloche des notifications poussées', () => {
  let fixture: ComponentFixture<Hote>;
  let service: ServiceDouble;
  const utilisateur = signal<{ identifiant: string } | null>({ identifiant: 'repartiteur' });

  const element = () => fixture.nativeElement as HTMLElement;
  const cloche = () => element().querySelector<HTMLButtonElement>('#bouton-notifications')!;
  const panneau = () => element().querySelector<HTMLElement>('#panneau-des-notifications')!;
  const etat = () => fixture.debugElement.injector.get(EtatDeLaCoquille);

  function ouvrir(): void {
    cloche().click();
    fixture.detectChanges();
  }

  beforeEach(() => {
    service = new ServiceDouble();
    TestBed.configureTestingModule({
      imports: [Hote],
      providers: [
        provideRouter([]),
        { provide: NotificationsPoussees, useValue: service },
        { provide: ContexteUtilisateur, useValue: { utilisateur } },
      ],
    });
    fixture = TestBed.createComponent(Hote);
    fixture.autoDetectChanges();
    document.body.appendChild(fixture.nativeElement);
  });

  afterEach(() => {
    fixture.destroy();
    (fixture.nativeElement as HTMLElement).remove();
  });

  it('sans écran avisé ouvert, ni cloche ni panneau : seule la région polie demeure', () => {
    service.offertes.set(false);
    fixture.detectChanges();
    expect(cloche()).toBeNull();
    expect(element().querySelector('ts-notifications-poussees')?.classList).not.toContain('avec-cloche');
    const statut = element().querySelector('[role="status"]');
    expect(statut?.getAttribute('aria-live')).toBe('polite');
  });

  it('montre la cloche sans pastille à zéro, son panneau fermé et relié', () => {
    expect(element().querySelector('ts-notifications-poussees')?.classList).toContain('avec-cloche');
    expect(cloche().getAttribute('aria-label')).toBe('Notifications, aucune nouvelle');
    expect(cloche().getAttribute('aria-expanded')).toBe('false');
    expect(cloche().getAttribute('aria-controls')).toBe('panneau-des-notifications');
    expect(element().querySelector('.cloche__pastille')).toBeNull();
    expect(panneau().hidden).toBeTrue();
  });

  it('compte les notifications dans la pastille et dans le nom accessible, « 9+ » au-delà de neuf', () => {
    service.liste.set([ANOMALIE]);
    fixture.detectChanges();
    expect(cloche().getAttribute('aria-label')).toBe('Notifications, 1 nouvelle');
    expect(element().querySelector('.cloche__pastille')?.textContent?.trim()).toBe('1');
    expect(element().querySelector('.cloche__pastille')?.getAttribute('aria-hidden')).toBe('true');

    service.liste.set(plusieurs(3));
    fixture.detectChanges();
    expect(cloche().getAttribute('aria-label')).toBe('Notifications, 3 nouvelles');

    service.liste.set(plusieurs(12));
    fixture.detectChanges();
    expect(element().querySelector('.cloche__pastille')?.textContent?.trim()).toBe('9+');
    expect(cloche().getAttribute('aria-label')).toBe('Notifications, 12 nouvelles');
  });

  it('ouvre le panneau vide, y porte le focus, puis le referme à Échap en rendant le focus à la cloche', async () => {
    ouvrir();
    expect(cloche().getAttribute('aria-expanded')).toBe('true');
    expect(panneau().hidden).toBeFalse();
    expect(panneau().getAttribute('aria-labelledby')).toBe('titre-des-notifications');
    expect(panneau().textContent).toContain('Aucune notification');
    await rendu();
    expect(document.activeElement?.id).toBe('titre-des-notifications');

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();
    expect(panneau().hidden).toBeTrue();
    expect(document.activeElement).toBe(cloche());
  });

  it('Échap, panneau fermé, ne prend pas le focus', () => {
    const ailleurs = element().querySelector<HTMLButtonElement>('#ailleurs')!;
    ailleurs.focus();
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    expect(document.activeElement).toBe(ailleurs);
  });

  it('liste chaque notification avec son heure, un lien vers son écran qui referme, et « Masquer »', async () => {
    service.liste.set([ANOMALIE, { ...ANOMALIE, identifiant: 'n2', titre: 'Votre tournée a changé', lien: '/agenda' }]);
    service.annonce.set('Nouvelle notification : Une intervention reste à planifier.');
    ouvrir();

    const premiere = panneau().querySelector('li')!;
    expect(premiere.textContent).toContain('Une intervention reste à planifier');
    expect(premiere.textContent).toContain("Ouvrez l'écran des routes pour voir les anomalies.");
    expect(premiere.textContent).toContain('24 novembre, 9 h 05');
    expect(premiere.querySelector('time')?.getAttribute('datetime')).toBe('2026-11-24T09:05:00');
    const lien = premiere.querySelector('a')!;
    expect(lien.getAttribute('href')).toBe('/routes');
    expect(lien.getAttribute('aria-label')).toBe('Ouvrir : Une intervention reste à planifier');
    expect(element().querySelector('[role="status"]')?.textContent).toContain('Nouvelle notification');

    const masquer = premiere.querySelector('button')!;
    expect(masquer.getAttribute('aria-label')).toBe('Masquer : Une intervention reste à planifier');
    masquer.click();
    fixture.detectChanges();
    expect(service.masquees).toEqual(['n1']);
    expect(panneau().querySelectorAll('li').length).toBe(1);
    await rendu();
    expect(document.activeElement?.id).toBe('titre-des-notifications');

    panneau().querySelector('a')!.click();
    fixture.detectChanges();
    expect(etat().notifications()).toBeFalse();
  });

  it('se referme au clic hors de la cloche, et non au clic dans le panneau', () => {
    ouvrir();
    panneau().click();
    expect(etat().notifications()).toBeTrue();
    element().querySelector<HTMLButtonElement>('#ailleurs')!.click();
    fixture.detectChanges();
    expect(panneau().hidden).toBeTrue();
  });

  it('se referme quand le focus quitte la cloche et son panneau, sans piéger la tabulation', () => {
    ouvrir();
    const titre = panneau().querySelector('h2')!;
    titre.dispatchEvent(new FocusEvent('focusout', { bubbles: true, relatedTarget: cloche() }));
    expect(etat().notifications()).toBeTrue();
    titre.dispatchEvent(new FocusEvent('focusout', { bubbles: true, relatedTarget: null }));
    expect(etat().notifications()).toBeTrue();
    const ailleurs = element().querySelector<HTMLButtonElement>('#ailleurs')!;
    titre.dispatchEvent(new FocusEvent('focusout', { bubbles: true, relatedTarget: ailleurs }));
    expect(etat().notifications()).toBeFalse();
  });

  it('se place sous la cloche, aligné à droite, et suit la fenêtre tant qu’il est ouvert', () => {
    spyOn(cloche(), 'getBoundingClientRect').and.returnValue(new DOMRect(900, 10, 44, 44));
    const largeur = document.documentElement.clientWidth;
    ouvrir();
    expect(panneau().style.top).toBe('62px');
    expect(panneau().style.right).toBe(`${Math.max(8, largeur - 944)}px`);
    expect(panneau().style.maxHeight).toBe('calc(100dvh - 70px - var(--ts-reserve-des-messages, 0px))');

    (cloche().getBoundingClientRect as jasmine.Spy).and.returnValue(new DOMRect(900, -20, 44, 44));
    window.dispatchEvent(new Event('scroll'));
    fixture.detectChanges();
    expect(panneau().style.top).toBe('32px');

    etat().fermerTout();
    (cloche().getBoundingClientRect as jasmine.Spy).and.returnValue(new DOMRect(900, 100, 44, 44));
    window.dispatchEvent(new Event('resize'));
    fixture.detectChanges();
    expect(panneau().style.top).toBe('32px');
  });

  it('ouvert alors que la cloche disparaît, ne se replace pas', () => {
    ouvrir();
    const haut = panneau().style.top;
    service.offertes.set(false);
    fixture.detectChanges();
    window.dispatchEvent(new Event('resize'));
    expect(cloche()).toBeNull();
    expect(etat().notifications()).toBeTrue();
    expect(haut).toMatch(/px$/);
  });

  it('en fenêtre compacte, prend toute la largeur sous l’en-tête', () => {
    spyOn(window, 'matchMedia').and.returnValue({ matches: true } as MediaQueryList);
    ouvrir();
    const entete = element().querySelector('header')!.getBoundingClientRect();
    expect(panneau().style.top).toBe(`${Math.max(0, entete.bottom)}px`);
    expect(panneau().style.right).toBe('0px');
  });

  it('redémarre à chaque changement d’identité', () => {
    const avant = service.demarrages;
    utilisateur.set(null);
    fixture.detectChanges();
    expect(service.demarrages).toBe(avant + 1);
    utilisateur.set({ identifiant: 'repartiteur' });
  });

  it('rend une heure lisible même d’une date partielle', () => {
    service.liste.set([{ ...ANOMALIE, le: '2026-11-24' }]);
    ouvrir();
    expect(panneau().textContent).toContain('24 novembre, 0 h 00');
  });

  it('rend l’heure à la région servie quand la page est en anglais (ADR-0121)', () => {
    document.documentElement.lang = 'en';
    try {
      service.liste.set([ANOMALIE]);
      ouvrir();
      expect(panneau().textContent?.replace(/\s/g, ' ')).toContain('November 24, 9:05 a.m.');
    } finally {
      document.documentElement.lang = 'fr';
    }
  });
});
