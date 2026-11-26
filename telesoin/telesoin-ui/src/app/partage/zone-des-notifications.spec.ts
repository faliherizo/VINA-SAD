import { ComponentFixture, TestBed } from '@angular/core/testing';
import { computed, signal } from '@angular/core';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { NotificationPoussee, NotificationsPoussees } from './notifications-poussees';
import { ZoneDesNotifications } from './zone-des-notifications';

/** Double du service : l'essai fixe ce qui est à montrer et compte les démarrages. */
class ServiceDouble {
  readonly liste = signal<readonly NotificationPoussee[]>([]);
  readonly visibles = computed(() => this.liste());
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

/** Zone des notifications poussées (critères 6.5 et 6.7, ADR-0095). */
describe('Zone des notifications poussées', () => {
  let fixture: ComponentFixture<ZoneDesNotifications>;
  let service: ServiceDouble;
  const utilisateur = signal<{ identifiant: string } | null>({ identifiant: 'repartiteur' });

  function element(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  beforeEach(() => {
    service = new ServiceDouble();
    TestBed.configureTestingModule({
      imports: [ZoneDesNotifications],
      providers: [
        provideRouter([]),
        { provide: NotificationsPoussees, useValue: service },
        { provide: ContexteUtilisateur, useValue: { utilisateur } },
      ],
    });
    fixture = TestBed.createComponent(ZoneDesNotifications);
    fixture.detectChanges();
  });

  it('ne montre rien sans notification, hormis la région polie', () => {
    expect(element().querySelector('section')).toBeNull();
    const statut = element().querySelector('[role="status"]');
    expect(statut?.getAttribute('aria-live')).toBe('polite');
    expect(statut?.textContent?.trim()).toBe('');
  });

  it('liste chaque notification avec son heure, un lien vers son écran et « Masquer »', () => {
    service.liste.set([ANOMALIE]);
    service.annonce.set('Nouvelle notification : Une intervention reste à planifier.');
    fixture.detectChanges();

    const zone = element().querySelector('section');
    expect(zone?.getAttribute('aria-label')).toBe('Notifications');
    expect(zone?.textContent).toContain('Une intervention reste à planifier');
    expect(zone?.textContent).toContain('24 novembre, 9 h 05');
    expect(zone?.querySelector('time')?.getAttribute('datetime')).toBe('2026-11-24T09:05:00');
    const lien = zone?.querySelector('a');
    expect(lien?.getAttribute('href')).toBe('/routes');
    expect(lien?.getAttribute('aria-label')).toBe('Ouvrir : Une intervention reste à planifier');
    expect(element().querySelector('[role="status"]')?.textContent).toContain('Nouvelle notification');

    (zone?.querySelector('button') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(service.masquees).toEqual(['n1']);
    expect(element().querySelector('section')).toBeNull();
  });

  it('redémarre à chaque changement d’identité', () => {
    const avant = service.demarrages;
    utilisateur.set(null);
    fixture.detectChanges();
    expect(service.demarrages).toBe(avant + 1);
  });

  it('rend une heure lisible même d’une date partielle', () => {
    service.liste.set([{ ...ANOMALIE, le: '2026-11-24' }]);
    fixture.detectChanges();
    expect(element().querySelector('section')?.textContent).toContain('24 novembre, 0 h 00');
  });

  it('rend l’heure à la région servie quand la page est en anglais (ADR-0121)', () => {
    document.documentElement.lang = 'en';
    try {
      service.liste.set([ANOMALIE]);
      fixture.detectChanges();
      expect(element().querySelector('section')?.textContent?.replace(/\s/g, ' ')).toContain('November 24, 9:05 a.m.');
    } finally {
      document.documentElement.lang = 'fr';
    }
  });
});
