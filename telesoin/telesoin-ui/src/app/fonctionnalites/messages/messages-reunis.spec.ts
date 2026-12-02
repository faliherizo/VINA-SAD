import { Component, input, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, RouterLink, provideRouter } from '@angular/router';

import { ServiceMessagerie } from '../messagerie/service-messagerie';
import { MessagesReunis } from './messages-reunis';
import { Offre, OffreDesMessages, VueDesMessages } from './offre-des-messages';
import { ReleveDesEchanges } from './releve-des-echanges';
import { ServiceDesAvis } from './service-des-avis';

/** Doublures des écrans réunis : la page les range, elle ne les éprouve pas. */
@Component({ selector: 'ts-echanges-securises', template: '<h1>Échanges entre intervenants {{ fil() }}</h1>' })
class EchangesDouble {
  readonly fil = input<string | undefined>(undefined);
}
@Component({ selector: 'ts-messagerie', template: '<h1>Messagerie et appels</h1>' })
class MessagerieDouble {}
@Component({ selector: 'ts-avis-reunis', template: '<h1>Avis à traiter</h1>' })
class AvisDouble {}

const SOURCES = { affectations: true, notifications: false, changements: false, corrections: false, taches: true, portail: false };
const SANS_SOURCE = { ...SOURCES, affectations: false, taches: false };

/** US-580 (maquette E16) : une seule page « Messages » qui réunit les échanges, la messagerie et les avis. */
describe('Page Messages', () => {
  let offre: ReturnType<typeof signal<Offre>>;
  let relire: jasmine.Spy;
  let naviguer: jasmine.Spy;
  const nonLusDesEchanges = signal(0);
  const nonLusDeLaMessagerie = signal(0);
  const aTraiter = signal(0);

  beforeEach(() => {
    offre = signal<Offre>({ echanges: true, messagerie: true, sources: SOURCES });
    relire = jasmine.createSpy('relire').and.resolveTo(undefined);
    nonLusDesEchanges.set(0);
    nonLusDeLaMessagerie.set(0);
    aTraiter.set(0);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: OffreDesMessages, useValue: { offre } },
        { provide: ServiceDesAvis, useValue: { relire, aTraiter } },
        { provide: ReleveDesEchanges, useValue: { nonLus: nonLusDesEchanges } },
        { provide: ServiceMessagerie, useValue: { messagesNonLus: nonLusDeLaMessagerie } },
      ],
    });
    TestBed.overrideComponent(MessagesReunis, { set: { imports: [EchangesDouble, MessagerieDouble, AvisDouble, RouterLink] } });
    naviguer = spyOn(TestBed.inject(Router), 'navigateByUrl').and.resolveTo(true);
  });

  function monter(vue?: VueDesMessages, fil?: string): ComponentFixture<MessagesReunis> {
    const fixture = TestBed.createComponent(MessagesReunis);
    if (vue) fixture.componentRef.setInput('vue', vue);
    if (fil) fixture.componentRef.setInput('fil', fil);
    fixture.detectChanges();
    return fixture;
  }

  const page = (fixture: ComponentFixture<MessagesReunis>) => fixture.nativeElement as HTMLElement;
  const liens = (fixture: ComponentFixture<MessagesReunis>) =>
    [...page(fixture).querySelectorAll<HTMLAnchorElement>('nav[aria-label="Vues de la page Messages"] a')];

  it('trois vues à leur adresse; la vue des échanges est la page courante, avec le fil de l’adresse', () => {
    const fixture = monter('echanges', 'f-1');
    const vues = liens(fixture);
    expect(vues.map((lien) => lien.textContent?.replace(/\s+/g, ' ').trim()))
      .toEqual(['Échanges entre intervenants', 'Messagerie avec les usagers', 'Avis']);
    expect(vues.map((lien) => lien.getAttribute('href'))).toEqual(['/echanges', '/messagerie', '/messages']);
    expect(vues.map((lien) => lien.getAttribute('aria-current'))).toEqual(['page', null, null]);
    expect(vues[0].classList).toContain('actif');
    expect(page(fixture).querySelector('h1')?.textContent).toBe('Échanges entre intervenants f-1');
  });

  it('écrit le nombre de non-lus et d’avis de chaque vue, et le dit en toutes lettres', () => {
    nonLusDesEchanges.set(2);
    nonLusDeLaMessagerie.set(1);
    aTraiter.set(3);
    const fixture = monter('messagerie');
    const vues = liens(fixture);
    expect(vues.map((lien) => lien.querySelector('.compte')?.textContent)).toEqual(['2', '1', '3']);
    expect(vues.map((lien) => lien.querySelector('.ts-lecteur-ecran')?.textContent)).toEqual([', 2 non lu(s)', ', 1 non lu(s)', ', 3 à traiter']);
    expect(vues[0].querySelector('.compte')?.getAttribute('aria-hidden')).toBe('true');
    expect(page(fixture).querySelector('h1')?.textContent).toBe('Messagerie et appels');
  });

  it('sans vue donnée par la route, ce sont les avis; ils sont lus une fois, selon les sources offertes', () => {
    const fixture = monter();
    expect(page(fixture).querySelector('h1')?.textContent).toBe('Avis à traiter');
    expect(liens(fixture).map((lien) => lien.getAttribute('aria-current'))).toEqual([null, null, 'page']);
    offre.set({ echanges: true, messagerie: false, sources: SOURCES });
    fixture.detectChanges();
    expect(relire).toHaveBeenCalledOnceWith(SOURCES);
  });

  it('une seule vue offerte : aucune navigation; aucun avis offert : rien n’est lu', () => {
    offre.set({ echanges: false, messagerie: true, sources: SANS_SOURCE });
    const fixture = monter('messagerie');
    expect(page(fixture).querySelector('nav')).toBeNull();
    expect(relire).not.toHaveBeenCalled();
    expect(naviguer).not.toHaveBeenCalled();
  });

  it('l’adresse des avis non offerts renvoie à la première vue qui l’est', () => {
    offre.set({ echanges: false, messagerie: true, sources: SANS_SOURCE });
    monter('avis');
    expect(naviguer).toHaveBeenCalledWith('/messagerie', { replaceUrl: true });
  });

  it('rien d’offert : la vue des avis dit qu’il n’y a rien, sans renvoi', () => {
    offre.set({ echanges: false, messagerie: false, sources: SANS_SOURCE });
    const fixture = monter('avis');
    expect(naviguer).not.toHaveBeenCalled();
    expect(page(fixture).querySelector('h1')?.textContent).toBe('Avis à traiter');
  });
});
