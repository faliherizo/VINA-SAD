import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur, Role } from '../noyau/contexte-utilisateur';
import { ModulesOfferts } from '../noyau/modules-offerts';
import { ServiceMessagerie } from '../fonctionnalites/messagerie/service-messagerie';
import { AccesRapides } from './acces-rapides';

/** US-568 : les accès « Tâches » et « Messages » de la barre, avec leur compte écrit et annoncé. */
describe('Accès rapides de la barre', () => {
  let fixture: ComponentFixture<AccesRapides>;
  let modules: Record<string, boolean | null>;
  let demarrer: jasmine.Spy;
  let arreter: jasmine.Spy;
  let serveur: HttpTestingController;

  const element = () => fixture.nativeElement as HTMLElement;
  const lien = (href: string) => element().querySelector<HTMLAnchorElement>(`a[href="${href}"]`);

  function connecter(...roles: Role[]): void {
    TestBed.inject(ContexteUtilisateur).definir({ identifiant: 'u', nomAffichage: 'N', etablissement: 'E', nomEtablissement: 'C', roles });
  }

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function creer(): void {
    fixture = TestBed.createComponent(AccesRapides);
    fixture.detectChanges();
  }

  /** Répond aux compteurs de tâches relus par la barre. */
  async function tachesOuvertes(ouvertes: number): Promise<void> {
    await stabiliser();
    serveur.expectOne((requete) => requete.url.endsWith('/api/taches/compteurs'))
      .flush({ ouvertes, enRetard: 0, faitesTrenteJours: 0 });
    await stabiliser();
  }

  /** Relève la messagerie, comme le ferait le relevé périodique, avec ce nombre de messages non lus. */
  async function messagesNonLus(nombre: number): Promise<void> {
    const releve = TestBed.inject(ServiceMessagerie).rafraichir();
    serveur.expectOne((requete) => requete.url.endsWith('/api/communication/mes-conversations'))
      .flush({ messagesNonLus: nombre, conversationsAvecDuNonLu: nombre > 0 ? 1 : 0, conversations: [] });
    await releve;
    fixture.detectChanges();
  }

  beforeEach(() => {
    modules = { communication: true, 'communication.messagerieUsager': true };
    TestBed.configureTestingModule({
      imports: [AccesRapides],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    serveur = TestBed.inject(HttpTestingController);
    spyOn(TestBed.inject(ModulesOfferts), 'aMontrer').and.callFake((module: string) => modules[module] ?? null);
    const messagerie = TestBed.inject(ServiceMessagerie);
    demarrer = spyOn(messagerie, 'demarrer');
    arreter = spyOn(messagerie, 'arreter').and.callThrough();
  });

  afterEach(() => serveur.verify());

  it('n’affiche rien et ne relève rien sans identité', async () => {
    creer();
    await stabiliser();
    expect(element().querySelectorAll('a').length).toBe(0);
    expect(arreter).toHaveBeenCalled();
    expect(demarrer).not.toHaveBeenCalled();
  });

  it('offre les tâches et la messagerie à l’intervenante, avec leur compte dit en toutes lettres', async () => {
    connecter('ROLE_TS_INTERVENANT');
    creer();
    await tachesOuvertes(0);
    expect(demarrer).toHaveBeenCalled();
    expect(lien('/taches')?.getAttribute('aria-label')).toBe('Tâches : aucune tâche ouverte.');
    expect(lien('/taches')?.querySelector('.acces__compte')).toBeNull();
    expect(lien('/messagerie')?.getAttribute('aria-label')).toBe('Messagerie : aucun message non lu.');
    expect(element().querySelector('[role="status"]')?.textContent).toBe('Messagerie : aucun message non lu.');
  });

  it('écrit le compte des tâches ouvertes, au singulier comme au pluriel', async () => {
    connecter('ROLE_TS_INTERVENANT');
    creer();
    await tachesOuvertes(1);
    expect(lien('/taches')?.getAttribute('aria-label')).toBe('Tâches : 1 tâche ouverte.');
    expect(lien('/taches')?.querySelector('.acces__compte')?.textContent?.trim()).toBe('1');

    connecter('ROLE_TS_INTERVENANT');
    await tachesOuvertes(3);
    expect(lien('/taches')?.getAttribute('aria-label')).toBe('Tâches : 3 tâches ouvertes.');
  });

  it('écrit le compte des messages non lus, au singulier comme au pluriel', async () => {
    connecter('ROLE_TS_INTERVENANT');
    creer();
    await tachesOuvertes(0);
    await messagesNonLus(1);
    expect(lien('/messagerie')?.getAttribute('aria-label')).toBe('Messagerie : 1 message non lu.');
    expect(lien('/messagerie')?.querySelector('.acces__compte')?.textContent?.trim()).toBe('1');
    await messagesNonLus(4);
    expect(lien('/messagerie')?.getAttribute('aria-label')).toBe('Messagerie : 4 messages non lus.');
  });

  it('ne propose pas la messagerie à qui ne correspond avec personne', async () => {
    connecter('ROLE_TS_PARC');
    creer();
    await tachesOuvertes(0);
    expect(lien('/messagerie')).toBeNull();
    expect(lien('/taches')).not.toBeNull();
    expect(demarrer).not.toHaveBeenCalled();
  });

  it('retire la messagerie de l’usager quand l’exploitation retire « messagerie avec l’usager », et sans le module', async () => {
    modules['communication.messagerieUsager'] = false;
    connecter('ROLE_TS_USAGER');
    creer();
    await stabiliser();
    expect(lien('/messagerie')).toBeNull();
    expect(lien('/taches')).toBeNull();

    modules['communication.messagerieUsager'] = true;
    connecter('ROLE_TS_USAGER');
    await stabiliser();
    expect(lien('/messagerie')).not.toBeNull();

    modules['communication'] = false;
    connecter('ROLE_TS_USAGER');
    await stabiliser();
    expect(lien('/messagerie')).toBeNull();
  });
});
