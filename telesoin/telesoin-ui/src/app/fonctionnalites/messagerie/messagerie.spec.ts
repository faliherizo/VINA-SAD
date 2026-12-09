import { Component, computed, input, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { Messagerie } from './messagerie';
import { Conversation, ServiceMessagerie } from './service-messagerie';

/** Doublure du fil : il a ses propres essais; ici, seul compte ce que la messagerie lui passe. */
@Component({ selector: 'ts-echanges', template: '<p class="fil-ouvert">{{ identifiantUsager() }} {{ avecRappels() }} {{ vueProfessionnelle() }}</p>' })
class EchangesDouble {
  readonly identifiantUsager = input.required<string>();
  readonly avecRappels = input(true);
  readonly vueProfessionnelle = input(false);
}

class ServiceMessagerieDouble {
  readonly fils = signal<readonly Conversation[]>([]);
  readonly nonLus = signal(0);
  readonly conversations = computed(() => this.fils());
  readonly messagesNonLus = computed(() => this.nonLus());
  readonly demarrer = jasmine.createSpy('demarrer');
  readonly rafraichir = jasmine.createSpy('rafraichir').and.resolveTo();
}

const FILS: Conversation[] = [
  { usager: 'u1', nomAffichage: 'Usager Un', messagesNonLus: 2, dernierMessageA: '2026-11-30T15:00:00Z', dernierAuteur: 'u1', nomDernierAuteur: 'Usager Un', apercu: 'Bonjour' },
  { usager: 'u2', nomAffichage: 'Usager Deux', messagesNonLus: 0, dernierMessageA: '2026-11-29T15:00:00Z' },
];

/** La messagerie : la liste des fils à gauche, celui qu'on lit à droite, le compte des non-lus relevé. */
describe('Messagerie', () => {
  let service: ServiceMessagerieDouble;

  beforeEach(() => {
    service = new ServiceMessagerieDouble();
    TestBed.configureTestingModule({ providers: [{ provide: ServiceMessagerie, useValue: service }] });
    TestBed.overrideComponent(Messagerie, { set: { imports: [EchangesDouble, DateRegionale] } });
  });

  function connecter(roles: Role[]): void {
    TestBed.inject(ContexteUtilisateur).definir({
      identifiant: 'p1', nomAffichage: 'Personne', etablissement: 'E1', nomEtablissement: 'Établissement', roles,
    });
  }

  function monter(): ComponentFixture<Messagerie> {
    const fixture = TestBed.createComponent(Messagerie);
    fixture.detectChanges();
    return fixture;
  }

  function page(fixture: ComponentFixture<Messagerie>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  it('démarre le relevé; sans conversation ni fil choisi, l’écran le dit', () => {
    const fixture = monter();
    expect(service.demarrer).toHaveBeenCalled();
    expect(page(fixture).textContent).toContain('Aucune conversation pour l\'instant.');
    expect(page(fixture).textContent).toContain('Choisissez une conversation');
    expect(page(fixture).querySelector('.ts-etiquette')).toBeNull();
  });

  it('liste les fils : non-lus écrits en toutes lettres, aperçu et dernier auteur quand ils existent', () => {
    service.fils.set(FILS);
    service.nonLus.set(2);
    const fixture = monter();
    expect(page(fixture).querySelector('.ts-etiquette')?.textContent).toBe('2 non lu(s)');
    const [premier, second] = [...page(fixture).querySelectorAll<HTMLButtonElement>('button.fil')];
    expect(premier.querySelector('.fil__pastille')?.textContent).toBe('2');
    expect(premier.querySelector('.ts-lecteur-ecran')?.textContent?.trim()).toBe('2 message(s) non lu(s)');
    expect(premier.querySelector('.fil__apercu')?.textContent).toBe('Bonjour');
    expect(premier.querySelector('.fil__date')?.textContent).toContain('· Usager Un');
    expect(second.querySelector('.fil__pastille')).toBeNull();
    expect(second.querySelector('.fil__apercu')).toBeNull();
    expect(second.querySelector('.fil__date')?.textContent).not.toContain('·');
    expect([premier, second].map((fil) => fil.getAttribute('aria-current'))).toEqual(['false', 'false']);
  });

  it('le dernier auteur se lit par son nom; un serveur antérieur qui n’en donne pas laisse l’identifiant', () => {
    service.fils.set([{ usager: 'u3', nomAffichage: 'Usager Trois', messagesNonLus: 0,
      dernierMessageA: '2026-11-28T15:00:00Z', dernierAuteur: 'inf.tremblay' }]);
    const fixture = monter();
    expect(page(fixture).querySelector('button.fil .fil__date')?.textContent).toContain('· inf.tremblay');
  });

  it('ouvre un fil, l’annonce, puis relève le compte peu après (lecture consignée par le fil)', () => {
    jasmine.clock().install();
    connecter(['ROLE_TS_INTERVENANT']);
    service.fils.set(FILS);
    const fixture = monter();
    const premier = page(fixture).querySelector<HTMLButtonElement>('button.fil')!;
    premier.click();
    fixture.detectChanges();
    expect(premier.getAttribute('aria-current')).toBe('true');
    expect(page(fixture).querySelector('[role="status"]')?.textContent).toBe('Conversation avec Usager Un ouverte.');
    expect(page(fixture).querySelector('.fil-ouvert')?.textContent).toBe('u1 true true');
    expect(service.rafraichir).not.toHaveBeenCalled();
    try {
      jasmine.clock().tick(1_999);
      expect(service.rafraichir).not.toHaveBeenCalled();
      jasmine.clock().tick(1);
      expect(service.rafraichir).toHaveBeenCalledTimes(1);
    } finally {
      jasmine.clock().uninstall();
    }
  });

  it('pour l’usager ou un proche, le fil s’ouvre sans rappels ni vue professionnelle', () => {
    jasmine.clock().install();
    connecter(['ROLE_TS_USAGER']);
    service.fils.set(FILS);
    const fixture = monter();
    page(fixture).querySelectorAll<HTMLButtonElement>('button.fil')[1].click();
    fixture.detectChanges();
    expect(page(fixture).querySelector('.fil-ouvert')?.textContent).toBe('u2 false false');
    jasmine.clock().tick(2_000);
    jasmine.clock().uninstall();
  });

  it('« Actualiser » relit et annonce le nombre de non-lus', async () => {
    const fixture = monter();
    service.rafraichir.and.callFake(async () => service.nonLus.set(3));
    const actualiser = [...page(fixture).querySelectorAll<HTMLButtonElement>('button')].find((b) => b.textContent?.trim() === 'Actualiser')!;
    actualiser.click();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(service.rafraichir).toHaveBeenCalled();
    expect(page(fixture).querySelector('[role="status"]')?.textContent).toBe('3 message(s) non lu(s).');
  });
});
