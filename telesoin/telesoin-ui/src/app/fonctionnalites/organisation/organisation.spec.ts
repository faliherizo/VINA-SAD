import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { Organisation } from './organisation';
import { Equipe, ServiceOrganisation } from './service-organisation';

/**
 * Les gestes sur une équipe — ajouter, retirer un membre, désactiver — s'ouvrent dans le flux, sous
 * l'équipe, et chaque bouton porte un nom qui dit de quelle équipe il s'agit (WCAG 2.4.6, 2.5.3).
 */
describe('Organisation du réseau — gestes sur une équipe', () => {
  const equipes = signal<readonly Equipe[]>([]);
  let service: jasmine.SpyObj<ServiceOrganisation>;
  let notifications: jasmine.SpyObj<Notifications>;
  let fixture: ComponentFixture<Organisation>;
  const element = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const bouton = (nom: string): HTMLButtonElement =>
    [...element().querySelectorAll<HTMLButtonElement>('button')].find(
      (candidat) => (candidat.getAttribute('aria-label') ?? candidat.textContent!.trim()) === nom,
    )!;

  async function stabiliser(): Promise<void> {
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function soumettre(): void {
    element().querySelector('ts-saisie-dans-le-flux form')!.dispatchEvent(new Event('submit', { cancelable: true }));
  }

  beforeEach(async () => {
    equipes.set([
      { identifiant: 'e1', codePointDeService: 'P1', libelle: 'Équipe Nord', membres: ['ana', 'bob'], active: true },
      { identifiant: 'e2', codePointDeService: 'P1', libelle: 'Équipe Sud', membres: [], active: true },
      { identifiant: 'e3', codePointDeService: 'P1', libelle: 'Équipe Ouest', membres: ['cy'], active: false },
    ]);
    service = jasmine.createSpyObj<ServiceOrganisation>(
      'ServiceOrganisation',
      ['charger', 'ajouterUnMembre', 'retirerUnMembre', 'desactiver'],
      { territoires: signal([]), pointsDeService: signal([]), equipes, mesEquipes: signal([]), enChargement: signal(false) },
    );
    service.charger.and.resolveTo();
    service.ajouterUnMembre.and.resolveTo();
    service.retirerUnMembre.and.resolveTo();
    service.desactiver.and.resolveTo();
    notifications = jasmine.createSpyObj<Notifications>('Notifications', ['succes']);
    TestBed.configureTestingModule({
      imports: [Organisation],
      providers: [
        provideRouter([]),
        { provide: ServiceOrganisation, useValue: service },
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: () => true } },
        { provide: Notifications, useValue: notifications },
      ],
    });
    fixture = TestBed.createComponent(Organisation);
    document.body.appendChild(fixture.nativeElement);
    await stabiliser();
  });

  afterEach(() => (fixture.nativeElement as HTMLElement).remove());

  it('chaque bouton de geste nomme son équipe, et son texte visible est contenu dans ce nom', () => {
    const noms = [...element().querySelectorAll<HTMLButtonElement>('.ligne button')].map((candidat) => ({
      nom: candidat.getAttribute('aria-label')!,
      visible: candidat.textContent!.trim(),
    }));

    expect(noms.map(({ nom }) => nom)).toEqual([
      'Retirer ana de Équipe Nord',
      'Retirer bob de Équipe Nord',
      'Ajouter un membre à « Équipe Nord »',
      'Désactiver « Équipe Nord »',
      'Ajouter un membre à « Équipe Sud »',
      'Désactiver « Équipe Sud »',
    ]);
    expect(new Set(noms.map(({ nom }) => nom)).size).toBe(noms.length);
    noms.forEach(({ nom, visible }) => expect(nom).toContain(visible));
  });

  it('ajouter un membre : la saisie s’ouvre sous l’équipe, exige l’identifiant, puis se referme', async () => {
    const declencheur = bouton('Ajouter un membre à « Équipe Nord »');
    declencheur.click();
    await stabiliser();

    expect(declencheur.getAttribute('aria-expanded')).toBe('true');
    const champ = element().querySelector<HTMLInputElement>('#ajout-e1-membre')!;
    expect(document.activeElement).toBe(champ);
    expect(element().querySelector('label[for="ajout-e1-membre"]')!.textContent).toContain('Identifiant à ajouter à « Équipe Nord »');

    soumettre();
    await stabiliser();
    expect(service.ajouterUnMembre).not.toHaveBeenCalled();
    expect(element().querySelector('#ajout-e1-membre-erreur')).not.toBeNull();

    champ.value = ' dina ';
    champ.dispatchEvent(new Event('input'));
    soumettre();
    await stabiliser();

    expect(service.ajouterUnMembre).toHaveBeenCalledOnceWith('e1', 'dina');
    expect(notifications.succes).toHaveBeenCalledOnceWith('Membre ajouté.');
    expect(element().querySelector('[role="status"]')!.textContent).toContain('Membre ajouté.');
    expect(element().querySelector('ts-saisie-dans-le-flux')).toBeNull();
    expect(document.activeElement).toBe(declencheur);
  });

  it('un second clic sur le geste ouvert le referme; Annuler rend le focus au bouton', async () => {
    const declencheur = bouton('Ajouter un membre à « Équipe Sud »');
    declencheur.click();
    await stabiliser();
    declencheur.click();
    await stabiliser();
    expect(element().querySelector('ts-saisie-dans-le-flux')).toBeNull();

    declencheur.focus();
    declencheur.click();
    await stabiliser();
    bouton('Annuler').click();
    await stabiliser();
    expect(element().querySelector('ts-saisie-dans-le-flux')).toBeNull();
    expect(document.activeElement).toBe(declencheur);
  });

  it('retirer un membre se confirme dans le flux; le focus passe ensuite à « Ajouter un membre »', async () => {
    bouton('Retirer bob de Équipe Nord').click();
    await stabiliser();

    const question = element().querySelector<HTMLElement>('#retrait-e1-titre')!;
    expect(question.textContent).toContain('Retirer bob de « Équipe Nord » ?');
    expect(document.activeElement).toBe(question);
    expect(bouton('Confirmer le retrait').classList).toContain('ts-bouton--danger');

    service.retirerUnMembre.and.callFake(async () => {
      equipes.update((liste) => liste.map((equipe) => (equipe.identifiant === 'e1' ? { ...equipe, membres: ['ana'] } : equipe)));
    });
    soumettre();
    await stabiliser();

    expect(service.retirerUnMembre).toHaveBeenCalledOnceWith('e1', 'bob');
    expect(document.activeElement).toBe(bouton('Ajouter un membre à « Équipe Nord »'));
  });

  it('désactiver se confirme dans le flux; un refus du serveur laisse la confirmation ouverte', async () => {
    service.desactiver.and.rejectWith(new Error('refus'));
    bouton('Désactiver « Équipe Sud »').click();
    await stabiliser();
    expect(element().querySelector('#desactivation-e2-titre')!.textContent).toContain('Elle cessera de recevoir des tâches');

    soumettre();
    await stabiliser();
    expect(service.desactiver).toHaveBeenCalledOnceWith('e2');
    expect(notifications.succes).not.toHaveBeenCalled();
    expect(element().querySelector('#desactivation-e2-titre')).not.toBeNull();

    service.desactiver.and.callFake(async () => {
      equipes.update((liste) => liste.map((equipe) => (equipe.identifiant === 'e2' ? { ...equipe, active: false } : equipe)));
    });
    soumettre();
    await stabiliser();
    expect(notifications.succes).toHaveBeenCalledOnceWith('Équipe désactivée.');
    expect(document.activeElement).toBe(element().querySelector('#equipe-e2'));
  });
});
