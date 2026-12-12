import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { ContexteUtilisateur, Role } from '../noyau/contexte-utilisateur';
import { ModulesOfferts } from '../noyau/modules-offerts';
import { ServiceMessagerie } from '../fonctionnalites/messagerie/service-messagerie';
import { ReleveDesEchanges } from '../fonctionnalites/messages/releve-des-echanges';
import { ServiceTaches } from '../fonctionnalites/taches/service-taches';
import { AccesRapides } from './acces-rapides';

@Component({ template: '' })
class Vide {}

/**
 * US-568 : les accès « Tâches » et « Messages » de la barre, avec leur compte écrit et annoncé. US-580 : « Messages »
 * réunit les non-lus de la messagerie et des échanges, et mène à la page Messages.
 */
describe('Accès rapides de la barre', () => {
  let fixture: ComponentFixture<AccesRapides>;
  let modules: Record<string, boolean | null>;
  let demarrer: jasmine.Spy;
  let arreter: jasmine.Spy;
  let demarrerLesEchanges: jasmine.Spy;
  let arreterLesEchanges: jasmine.Spy;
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

  /**
   * Répond aux compteurs de tâches relus par la barre. Les ouvertes sont toujours plus nombreuses que celles à voir :
   * la pastille compte les secondes (US-632).
   */
  async function tachesAVoir(aVoir: number): Promise<void> {
    await stabiliser();
    serveur.expectOne((requete) => requete.url.endsWith('/api/taches/compteurs'))
      .flush({ ouvertes: aVoir + 2, enRetard: 0, faitesTrenteJours: 0, aVoir });
    await stabiliser();
  }

  /** La région annoncée qui porte ce compte. */
  const annonce = (debut: string) =>
    [...element().querySelectorAll('[role="status"]')].find((region) => region.textContent?.startsWith(debut))
      ?.textContent;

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
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([{ path: '**', component: Vide }])],
    });
    serveur = TestBed.inject(HttpTestingController);
    spyOn(TestBed.inject(ModulesOfferts), 'aMontrer').and.callFake((module: string) => modules[module] ?? null);
    const messagerie = TestBed.inject(ServiceMessagerie);
    demarrer = spyOn(messagerie, 'demarrer');
    arreter = spyOn(messagerie, 'arreter').and.callThrough();
    const echanges = TestBed.inject(ReleveDesEchanges);
    demarrerLesEchanges = spyOn(echanges, 'demarrer');
    arreterLesEchanges = spyOn(echanges, 'arreter').and.callThrough();
  });

  afterEach(() => {
    TestBed.inject(ServiceTaches).arreterLeReleve();
    serveur.verify();
  });

  it('n’affiche rien et ne relève rien sans identité', async () => {
    creer();
    await stabiliser();
    expect(element().querySelectorAll('a').length).toBe(0);
    expect(arreter).toHaveBeenCalled();
    expect(arreterLesEchanges).toHaveBeenCalled();
    expect(demarrer).not.toHaveBeenCalled();
    expect(demarrerLesEchanges).not.toHaveBeenCalled();
  });

  it('offre les tâches et les messages à l’intervenante, avec leur compte dit en toutes lettres', async () => {
    connecter('ROLE_TS_INTERVENANT');
    creer();
    await tachesAVoir(0);
    expect(demarrer).toHaveBeenCalled();
    expect(demarrerLesEchanges).toHaveBeenCalled();
    expect(lien('/taches')?.getAttribute('aria-label')).toBe('Tâches : aucune tâche à voir.');
    expect(lien('/taches')?.querySelector('.acces__compte')).toBeNull();
    expect(annonce('Tâches')).toBe('Tâches : aucune tâche à voir.');
    expect(lien('/echanges')?.textContent?.trim()).toBe('Messages');
    expect(lien('/echanges')?.getAttribute('aria-label')).toBe('Messages : aucun non lu.');
    expect(annonce('Messages')).toBe('Messages : aucun non lu.');
  });

  it('écrit et annonce le compte des tâches à voir, au singulier comme au pluriel (US-632)', async () => {
    connecter('ROLE_TS_INTERVENANT');
    creer();
    await tachesAVoir(1);
    expect(lien('/taches')?.getAttribute('aria-label')).toBe('Tâches : 1 tâche à voir.');
    expect(lien('/taches')?.querySelector('.acces__compte')?.textContent?.trim()).toBe('1');
    expect(annonce('Tâches')).toBe('Tâches : 1 tâche à voir.');

    connecter('ROLE_TS_INTERVENANT');
    await tachesAVoir(3);
    expect(lien('/taches')?.getAttribute('aria-label')).toBe('Tâches : 3 tâches à voir.');
  });

  it('lance le relevé des tâches pour la personne connectée (US-632)', async () => {
    // La période et l'invitation d'un autre onglet sont éprouvées avec le service; ici, qui lance le relevé.
    const demarrerLeReleve = spyOn(TestBed.inject(ServiceTaches), 'demarrerLeReleve').and.callThrough();
    connecter('ROLE_TS_INTERVENANT');
    creer();
    await tachesAVoir(1);
    expect(demarrerLeReleve).toHaveBeenCalled();
  });

  it('cesse de relever les tâches à la déconnexion', async () => {
    connecter('ROLE_TS_INTERVENANT');
    creer();
    await tachesAVoir(0);
    const arreterLeReleve = spyOn(TestBed.inject(ServiceTaches), 'arreterLeReleve').and.callThrough();
    TestBed.inject(ContexteUtilisateur).effacer();
    await stabiliser();
    expect(arreterLeReleve).toHaveBeenCalled();
  });

  it('réunit les non-lus de la messagerie et des échanges, et mène à la vue où ils sont', async () => {
    connecter('ROLE_TS_INTERVENANT');
    creer();
    await tachesAVoir(0);
    await messagesNonLus(1);
    expect(lien('/messagerie')?.getAttribute('aria-label')).toBe('Messages : 1 non lu.');
    expect(lien('/messagerie')?.querySelector('.acces__compte')?.textContent?.trim()).toBe('1');

    TestBed.inject(ReleveDesEchanges).constater(3);
    fixture.detectChanges();
    expect(lien('/echanges')?.getAttribute('aria-label')).toBe('Messages : 4 non lus.');
    expect(lien('/echanges')?.querySelector('.acces__compte')?.textContent?.trim()).toBe('4');
    expect(annonce('Messages')).toBe('Messages : 4 non lus.');
  });

  it('se marque actif sur chaque vue de la page Messages, fil ouvert compris', async () => {
    connecter('ROLE_TS_INTERVENANT');
    creer();
    await tachesAVoir(0);
    expect(lien('/echanges')?.classList).not.toContain('acces--actif');
    await TestBed.inject(Router).navigateByUrl('/echanges/f-1');
    fixture.detectChanges();
    expect(lien('/echanges')?.classList).toContain('acces--actif');
    await TestBed.inject(Router).navigateByUrl('/messages');
    fixture.detectChanges();
    expect(lien('/echanges')?.classList).toContain('acces--actif');
  });

  it('ne relève aucune correspondance pour qui n’en a pas; ses avis restent offerts', async () => {
    connecter('ROLE_TS_PARC');
    creer();
    await tachesAVoir(0);
    expect(lien('/messages')?.getAttribute('aria-label')).toBe('Messages : aucun non lu.');
    expect(lien('/taches')).not.toBeNull();
    expect(demarrer).not.toHaveBeenCalled();
    expect(demarrerLesEchanges).not.toHaveBeenCalled();
  });

  it('retire la messagerie de l’usager quand l’exploitation retire « messagerie avec l’usager », et sans le module', async () => {
    modules['communication.messagerieUsager'] = false;
    connecter('ROLE_TS_USAGER');
    creer();
    await stabiliser();
    expect(element().querySelectorAll('a').length).toBe(0);

    modules['communication.messagerieUsager'] = true;
    connecter('ROLE_TS_USAGER');
    await stabiliser();
    expect(lien('/messagerie')).not.toBeNull();

    modules['communication'] = false;
    connecter('ROLE_TS_USAGER');
    await stabiliser();
    expect(element().querySelectorAll('a').length).toBe(0);
  });
});
