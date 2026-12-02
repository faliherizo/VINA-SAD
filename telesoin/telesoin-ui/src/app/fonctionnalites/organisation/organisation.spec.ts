import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { Organisation } from './organisation';
import { Equipe, ServiceOrganisation, TYPE_D_UNITE } from './service-organisation';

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

/**
 * Territoires, unités administratives et équipes : ce que l'écran envoie au serveur pour chacun, ce qu'il
 * annonce, et ce qu'il ne propose pas à qui ne peut que consulter.
 */
describe('Organisation du réseau — territoires, unités et équipes', () => {
  const choix = (id: string, active = true) => ({ id, code: id.toUpperCase(), libelle: `Libellé ${id}`, active });
  const territoires = [
    { code: 'CN-EST', libelle: 'Capitale-Nationale Est', pointsDeService: 1, actif: true },
    { code: 'CN-OUEST', libelle: 'Capitale-Nationale Ouest', pointsDeService: 0, actif: false },
  ];
  const points = [
    {
      code: 'PS-1', codeTerritoire: 'CN-EST', libelle: 'CLSC de Charlesbourg', adresse: '1000, boul. Henri-Bourassa',
      equipes: 1, actif: true, type: choix('clsc'), services: [choix('sad'), choix('ancien', false)],
    },
    { code: 'PS-2', codeTerritoire: 'CN-EST', libelle: 'Point fermé', equipes: 0, actif: false, services: [] },
  ];
  let permis: boolean;
  let enChargement: ReturnType<typeof signal<boolean>>;
  let mesEquipes: ReturnType<typeof signal<readonly Equipe[]>>;
  let service: jasmine.SpyObj<ServiceOrganisation>;
  let notifications: jasmine.SpyObj<Notifications>;
  let fixture: ComponentFixture<Organisation>;
  const element = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const textes = (selecteur: string): string[] =>
    [...element().querySelectorAll(selecteur)].map((noeud) => noeud.textContent!.replace(/\s+/g, ' ').trim());
  const bouton = (nom: string): HTMLButtonElement =>
    [...element().querySelectorAll<HTMLButtonElement>('button')].find(
      (candidat) => (candidat.getAttribute('aria-label') ?? candidat.textContent!.trim()) === nom,
    )!;

  async function stabiliser(): Promise<void> {
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise((suite) => setTimeout(suite));
    fixture.detectChanges();
  }

  async function saisir(selecteur: string, valeur: string): Promise<void> {
    const champ = element().querySelector<HTMLInputElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ.tagName === 'SELECT' ? 'change' : 'input'));
    await stabiliser();
  }

  async function envoyer(selecteur: string): Promise<void> {
    element().querySelector(selecteur)!.closest('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    await stabiliser();
  }

  async function monter(): Promise<void> {
    service = jasmine.createSpyObj<ServiceOrganisation>(
      'ServiceOrganisation',
      ['charger', 'options', 'creerUnTerritoire', 'modifierUnTerritoire', 'creerUnPointDeService',
        'modifierUnPointDeService', 'constituerUneEquipe'],
      {
        territoires: signal(territoires), pointsDeService: signal(points as never), equipes: signal([]),
        mesEquipes, enChargement,
      },
    );
    service.charger.and.resolveTo();
    service.options.and.callFake(async (type: string) => (type === TYPE_D_UNITE ? [choix('chsld')] : [choix('sad'), choix('repit')]));
    for (const geste of ['creerUnTerritoire', 'modifierUnTerritoire', 'creerUnPointDeService', 'modifierUnPointDeService',
      'constituerUneEquipe'] as const) {
      service[geste].and.resolveTo();
    }
    notifications = jasmine.createSpyObj<Notifications>('Notifications', ['succes']);
    TestBed.configureTestingModule({
      imports: [Organisation],
      providers: [
        provideRouter([]),
        { provide: ServiceOrganisation, useValue: service },
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: () => permis } },
        { provide: Notifications, useValue: notifications },
      ],
    });
    fixture = TestBed.createComponent(Organisation);
    await stabiliser();
  }

  beforeEach(() => {
    permis = true;
    enChargement = signal(false);
    mesEquipes = signal<readonly Equipe[]>([]);
  });

  it('pendant le chargement, un squelette tient la place; ensuite, mes équipes ou leur absence se disent', async () => {
    enChargement.set(true);
    await monter();
    expect(element().querySelector('.ts-squelette')).not.toBeNull();
    expect(service.charger).toHaveBeenCalled();

    enChargement.set(false);
    await stabiliser();
    expect(textes('#titre-mes-equipes + *, .ts-carte__corps .vide')[0]).toContain('Vous n');

    mesEquipes.set([{ identifiant: 'e1', codePointDeService: 'PS-1', libelle: 'Équipe A', membres: ['a', 'b'], active: true }]);
    await stabiliser();
    expect(textes('.ligne__meta')[0]).toBe('Unité PS-1 · 2 membre(s)');
  });

  it('une intervenante consulte sans rien pouvoir régler', async () => {
    permis = false;
    await monter();
    expect(element().querySelectorAll('.ts-carte__entete button').length).toBe(0);
    expect(bouton('Modifier le territoire Capitale-Nationale Est')).toBeUndefined();
    expect(textes('.ts-etiquette')).toEqual(['Désactivé', 'Désactivée']);
    expect(element().textContent).toContain('1000, boul. Henri-Bourassa');
    expect(element().textContent).toContain('Libellé ancien (retiré de la liste)');
  });

  it('sans territoire, sans unité ni équipe, chaque liste le dit', async () => {
    await monter();
    (service as unknown as { territoires: ReturnType<typeof signal> }).territoires.set([]);
    (service as unknown as { pointsDeService: ReturnType<typeof signal> }).pointsDeService.set([]);
    await stabiliser();
    expect(textes('p.vide')).toEqual(jasmine.arrayContaining([
      'Aucun territoire déclaré.', 'Aucune unité administrative déclarée.', 'Aucune équipe constituée.',
    ]));
  });

  it('crée un territoire, l’annonce et referme le formulaire; « Annuler » le referme aussi', async () => {
    await monter();
    const ajouter = element().querySelectorAll<HTMLButtonElement>('.ts-carte__entete button')[0];
    ajouter.click();
    await stabiliser();
    expect(ajouter.textContent!.trim()).toBe('Annuler');
    ajouter.click();
    await stabiliser();
    expect(element().querySelector('#territoire-code')).toBeNull();

    ajouter.click();
    await stabiliser();
    await saisir('#territoire-code', 'CN-NORD');
    await saisir('#territoire-libelle', 'Capitale-Nationale Nord');
    await envoyer('#territoire-code');

    expect(service.creerUnTerritoire).toHaveBeenCalledOnceWith('CN-NORD', 'Capitale-Nationale Nord');
    expect(notifications.succes).toHaveBeenCalledOnceWith('Territoire créé.');
    expect(element().querySelector('[role="status"]')!.textContent).toBe('Territoire créé.');
    expect(element().querySelector('#territoire-code')).toBeNull();
  });

  it('modifie un territoire : nom et activité partent, le formulaire se referme; un second clic l’aurait refermé', async () => {
    await monter();
    const modifier = bouton('Modifier le territoire Capitale-Nationale Est');
    modifier.click();
    await stabiliser();
    expect(modifier.getAttribute('aria-expanded')).toBe('true');
    expect(element().querySelector<HTMLInputElement>('#territoire-nom-CN-EST')!.value).toBe('Capitale-Nationale Est');
    bouton('Annuler').click();
    await stabiliser();
    expect(element().querySelector('#territoire-nom-CN-EST')).toBeNull();

    modifier.click();
    await stabiliser();
    modifier.click();
    await stabiliser();
    expect(element().querySelector('#territoire-nom-CN-EST')).toBeNull();

    modifier.click();
    await stabiliser();
    await saisir('#territoire-nom-CN-EST', 'Capitale Est');
    element().querySelector<HTMLInputElement>('form.formulaire--edition input[type="checkbox"]')!.click();
    await stabiliser();
    await envoyer('#territoire-nom-CN-EST');

    expect(service.modifierUnTerritoire).toHaveBeenCalledOnceWith('CN-EST', 'Capitale Est', false);
    expect(notifications.succes).toHaveBeenCalledOnceWith('Territoire enregistré.');
    expect(element().querySelector('#territoire-nom-CN-EST')).toBeNull();
  });

  it('crée une unité parmi les territoires actifs; une adresse vide part comme absente', async () => {
    await monter();
    element().querySelectorAll<HTMLButtonElement>('.ts-carte__entete button')[1].click();
    await stabiliser();
    const territoiresProposes = [...element().querySelectorAll<HTMLOptionElement>('#point-territoire option')].map((o) => o.value);
    expect(territoiresProposes).toEqual(['', 'CN-EST']);

    await saisir('#point-code', 'PS-3');
    await saisir('#point-territoire', 'CN-EST');
    await saisir('#point-libelle', 'CLSC Limoilou');
    await envoyer('#point-code');

    expect(service.creerUnPointDeService).toHaveBeenCalledOnceWith({
      code: 'PS-3', codeTerritoire: 'CN-EST', libelle: 'CLSC Limoilou', adresse: null,
    });
    expect(notifications.succes).toHaveBeenCalledOnceWith('Unité créée.');
  });

  it('modifie une unité : les listes gardent ce qu’elle porte, chaque service se coche et se décoche', async () => {
    await monter();
    const modifier = bouton('Modifier l’unité CLSC de Charlesbourg');
    modifier.click();
    await stabiliser();

    expect([...element().querySelectorAll<HTMLOptionElement>('#unite-type-PS-1 option')].map((o) => o.value))
      .toEqual(['', 'chsld', 'clsc']);
    const cases = (): HTMLInputElement[] => [...element().querySelectorAll<HTMLInputElement>('fieldset.cases input')];
    expect(cases().map((c) => c.name)).toEqual(['service-sad', 'service-repit', 'service-ancien']);
    expect(cases().map((c) => c.checked)).toEqual([true, false, true]);

    cases()[1].click();
    cases()[2].click();
    await stabiliser();
    await saisir('#unite-adresse-PS-1', '');
    await saisir('#unite-type-PS-1', 'chsld');
    await envoyer('#unite-nom-PS-1');

    expect(service.modifierUnPointDeService).toHaveBeenCalledOnceWith('PS-1', {
      libelle: 'CLSC de Charlesbourg', adresse: null, type: 'chsld', services: ['sad', 'repit'], actif: true,
    });
    expect(notifications.succes).toHaveBeenCalledOnceWith('Unité enregistrée.');
    expect(element().querySelector('#unite-nom-PS-1')).toBeNull();
  });

  it('sans les listes du serveur, l’unité garde ce qu’elle porte; sans type ni service, rien n’est proposé de plus', async () => {
    await monter();
    service.options.and.rejectWith(new Error('panne'));
    bouton('Modifier l’unité CLSC de Charlesbourg').click();
    await stabiliser();
    expect([...element().querySelectorAll<HTMLOptionElement>('#unite-type-PS-1 option')].map((o) => o.value)).toEqual(['', 'clsc']);
    expect([...element().querySelectorAll<HTMLInputElement>('fieldset.cases input')].map((c) => c.name))
      .toEqual(['service-sad', 'service-ancien']);

    bouton('Modifier l’unité CLSC de Charlesbourg').click();
    await stabiliser();
    expect(element().querySelector('#unite-nom-PS-1')).toBeNull();

    bouton('Modifier l’unité Point fermé').click();
    await stabiliser();
    expect(element().querySelector<HTMLSelectElement>('#unite-type-PS-2')!.options.length).toBe(1);
    expect(element().querySelector('fieldset.cases .aide')).not.toBeNull();
    await envoyer('#unite-nom-PS-2');
    expect(service.modifierUnPointDeService).toHaveBeenCalledOnceWith('PS-2', {
      libelle: 'Point fermé', adresse: null, type: null, services: [], actif: false,
    });
  });

  it('constitue une équipe : les membres se lisent séparés par des virgules, les vides écartés', async () => {
    await monter();
    bouton('Constituer une équipe').click();
    await stabiliser();
    expect([...element().querySelectorAll<HTMLOptionElement>('#equipe-point option')].map((o) => o.value)).toEqual(['', 'PS-1']);

    await saisir('#equipe-point', 'PS-1');
    await saisir('#equipe-libelle', 'Équipe de jour');
    await saisir('#equipe-membres', ' inf.roy, dr.cote , ,inf.gagnon ');
    await envoyer('#equipe-libelle');

    expect(service.constituerUneEquipe).toHaveBeenCalledOnceWith({
      codePointDeService: 'PS-1', libelle: 'Équipe de jour', membres: ['inf.roy', 'dr.cote', 'inf.gagnon'],
    });
    expect(notifications.succes).toHaveBeenCalledOnceWith('Équipe constituée.');
    expect(element().querySelector('#equipe-libelle')).toBeNull();
  });
});
