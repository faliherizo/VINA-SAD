import { Component } from '@angular/core';
import { ViewportScroller } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { App } from './app';
import { ContexteUtilisateur, Role } from './noyau/contexte-utilisateur';
import { LibellesDeLInterface } from './noyau/libelles';
import { EcransOuverts } from './noyau/ecrans-ouverts';
import { Notifications } from './noyau/notifications';
import { NotificationsPoussees } from './partage/notifications-poussees';
import { Session } from './noyau/session';
import { ThemeDeLInterface } from './noyau/theme-de-l-interface';

@Component({ template: '<h1>Écran</h1>' })
class Ecran {}

/** US-568 (ADR-0181) : la coquille — barre, rail repliable, panneau du compte, évitement, langue, messages. */
describe('Coquille de l’application', () => {
  let fixture: ComponentFixture<App>;
  let decalage: () => [number, number];

  const element = () => fixture.nativeElement as HTMLElement;
  const bouton = (id: string) => element().querySelector<HTMLButtonElement>(`#${id}`)!;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  async function ouvrir(adresse: string, ...roles: Role[]): Promise<void> {
    if (roles.length > 0) {
      TestBed.inject(ContexteUtilisateur).definir({
        identifiant: 'u', nomAffichage: 'Julie Tremblay', etablissement: 'E', nomEtablissement: 'CISSS de la Gaspésie', roles,
      });
    }
    fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    await TestBed.inject(Router).navigateByUrl(adresse);
    await stabiliser();
  }

  function echap(): void {
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([{ path: '**', component: Ecran }])],
    });
    spyOn(TestBed.inject(Session), 'demarrer');
    spyOn(TestBed.inject(ViewportScroller), 'setOffset').and.callFake((offset) => {
      decalage = offset as () => [number, number];
    });
  });

  afterEach(() => {
    fixture?.destroy();
    document.documentElement.removeAttribute('data-theme');
  });

  it('sans session : la marque, la langue et le thème, sans rail ni compte', async () => {
    await ouvrir('/connexion');
    expect(element().querySelector('.marque__precision')?.textContent?.trim()).toBe('Soins virtuels et télésurveillance');
    expect(element().querySelector('ts-rail-de-navigation')).toBeNull();
    expect(element().querySelector('#bouton-menu')).toBeNull();
    expect(element().querySelector('#bouton-compte')).toBeNull();
    expect(element().querySelector('ts-recherche-d-usager')).toBeNull();

    const theme = [...element().querySelectorAll('button')].find((candidat) => candidat.textContent?.includes('Thème'))!;
    theme.click();
    expect(TestBed.inject(ThemeDeLInterface).theme()).toBe('clair');
    expect(TestBed.inject(Session).demarrer).toHaveBeenCalled();
  });

  it('sur l’écran de connexion, change de langue par les seuls libellés lus sans session', async () => {
    await ouvrir('/connexion');
    const libelles = TestBed.inject(LibellesDeLInterface);
    const avant = spyOn(libelles, 'choisirAvantConnexion').and.resolveTo();
    const apres = spyOn(libelles, 'choisirLaLangue').and.resolveTo();
    const langue = element().querySelector<HTMLButtonElement>('button[lang]')!;
    expect(langue.textContent?.trim()).toBe('English');
    langue.click();
    expect(avant).toHaveBeenCalledWith('en');
    expect(apres).not.toHaveBeenCalled();
  });

  it('connecté : l’établissement, la recherche, le rail, et la langue choisie au profil', async () => {
    await ouvrir('/accueil', 'ROLE_TS_INTERVENANT');
    expect(element().querySelector('.marque__precision')?.textContent?.trim()).toBe('CISSS de la Gaspésie');
    expect(element().querySelector('ts-recherche-d-usager')).not.toBeNull();
    expect(element().querySelector('#rail nav')).not.toBeNull();
    expect(element().querySelector('ts-fil-d-ariane')).not.toBeNull();
    // Devis 14.8, 17.1 (US-586) : le bandeau des travaux planifiés suit le bandeau du soutien, sur toute page connectée.
    expect(element().querySelector('ts-banniere-du-soutien + ts-banniere-des-travaux')).not.toBeNull();
    const choisir = spyOn(TestBed.inject(LibellesDeLInterface), 'choisirLaLangue').and.resolveTo();
    element().querySelector<HTMLButtonElement>('button[lang]')!.click();
    expect(choisir).toHaveBeenCalledWith('en');
  });

  it('ne propose la recherche d’usager qu’à qui le registre est offert', async () => {
    await ouvrir('/portail-partenaire', 'ROLE_TS_PARTENAIRE');
    expect(element().querySelector('ts-recherche-d-usager')).toBeNull();
    expect(element().querySelector('#rail')).not.toBeNull();
  });

  it('déplie le rail par « Menu », y porte le focus, et le replie à Échap en rendant le focus au bouton', async () => {
    await ouvrir('/accueil', 'ROLE_TS_INTERVENANT');
    const menu = bouton('bouton-menu');
    expect(menu.getAttribute('aria-controls')).toBe('rail');
    expect(menu.getAttribute('aria-expanded')).toBe('false');
    menu.click();
    fixture.detectChanges();
    expect(menu.getAttribute('aria-expanded')).toBe('true');
    expect(element().querySelector('.corps')?.classList).toContain('corps--menu-ouvert');
    await stabiliser();
    expect(document.activeElement).toBe(element().querySelector('#rail a'));

    echap();
    expect(menu.getAttribute('aria-expanded')).toBe('false');
    await stabiliser();
    expect(document.activeElement).toBe(menu);

    menu.click();
    menu.click();
    fixture.detectChanges();
    expect(menu.getAttribute('aria-expanded')).toBe('false');
  });

  it('en tiroir (ADR-0195) : la page derrière est inerte et ne défile plus; le voile et « Fermer le menu » le referment', async () => {
    await ouvrir('/accueil', 'ROLE_TS_INTERVENANT');
    const menu = bouton('bouton-menu');
    const entete = element().querySelector('header.entete')!;
    const contenu = element().querySelector('main#contenu')!;
    expect(entete.hasAttribute('inert')).toBeFalse();
    expect(element().querySelector('.voile')).toBeNull();

    menu.click();
    fixture.detectChanges();
    expect(entete.hasAttribute('inert')).toBeTrue();
    expect(contenu.hasAttribute('inert')).toBeTrue();
    expect(document.body.style.overflow).toBe('hidden');
    element().querySelector<HTMLElement>('.voile')!.click();
    fixture.detectChanges();
    expect(menu.getAttribute('aria-expanded')).toBe('false');
    expect(entete.hasAttribute('inert')).toBeFalse();
    expect(document.body.style.overflow).toBe('');
    await stabiliser();
    expect(document.activeElement).toBe(menu);

    menu.click();
    fixture.detectChanges();
    const fermer = element().querySelector<HTMLButtonElement>('.tiroir__fermer')!;
    expect(fermer.textContent?.trim()).toBe('Fermer le menu');
    fermer.click();
    fixture.detectChanges();
    expect(menu.getAttribute('aria-expanded')).toBe('false');
    expect(contenu.hasAttribute('inert')).toBeFalse();
  });

  it('le tiroir porte la langue en pied, et le compte ses initiales dans l’ordre parlé', async () => {
    await ouvrir('/accueil', 'ROLE_TS_INTERVENANT');
    expect(element().querySelector('.entete__initiales')?.textContent?.trim()).toBe('JT');
    const langue = element().querySelector<HTMLButtonElement>('.tiroir__langue')!;
    expect(langue.getAttribute('lang')).toBe('en');
    expect(element().querySelector('.entete__langue')?.classList).toContain('entete__langue--au-tiroir');

    const coquille = fixture.componentInstance as unknown as { initiales(nom: string): string };
    expect(coquille.initiales('Tremblay, Louise')).toBe('LT');
    expect(coquille.initiales('Dr. Marc-André Gagnon')).toBe('DM');
    expect(coquille.initiales('  ')).toBe('');
  });

  it('ouvre le panneau du compte dans le flux, le referme à Échap, et toute navigation referme les panneaux', async () => {
    await ouvrir('/accueil', 'ROLE_TS_INTERVENANT');
    const compte = bouton('bouton-compte');
    const panneau = element().querySelector<HTMLElement>('#panneau-du-compte')!;
    expect(compte.textContent).toContain('Julie Tremblay');
    expect(compte.textContent).toContain('Votre compte');
    expect(panneau.hidden).toBeTrue();

    compte.click();
    fixture.detectChanges();
    expect(compte.getAttribute('aria-expanded')).toBe('true');
    expect(panneau.hidden).toBeFalse();
    echap();
    expect(panneau.hidden).toBeTrue();
    await stabiliser();
    expect(document.activeElement).toBe(compte);

    echap();
    expect(compte.getAttribute('aria-expanded')).toBe('false');

    compte.click();
    await TestBed.inject(Router).navigateByUrl('/taches');
    await stabiliser();
    expect(panneau.hidden).toBeTrue();
  });

  it('range les notifications derrière une cloche de la barre, que la navigation referme (ADR-0268)', async () => {
    spyOn(TestBed.inject(EcransOuverts), 'ouvertParLeServeur').and.callFake((chemin: string) => chemin === '/agenda');
    spyOn(TestBed.inject(NotificationsPoussees), 'demarrer').and.resolveTo();
    await ouvrir('/accueil', 'ROLE_TS_INTERVENANT');
    // Plus de liste en haut de page : la cloche est une commande de la barre, à côté du compte.
    expect(element().querySelector('.entete__commandes > ts-notifications-poussees.avec-cloche')).not.toBeNull();
    expect(element().querySelector('header ~ ts-notifications-poussees')).toBeNull();
    const cloche = bouton('bouton-notifications');
    cloche.click();
    fixture.detectChanges();
    expect(cloche.getAttribute('aria-expanded')).toBe('true');
    bouton('bouton-compte').click();
    fixture.detectChanges();
    expect(cloche.getAttribute('aria-expanded')).toBe('false');

    cloche.click();
    await TestBed.inject(Router).navigateByUrl('/taches');
    await stabiliser();
    expect(cloche.getAttribute('aria-expanded')).toBe('false');
  });

  it('publie la hauteur réservée par la pile des messages, et la rend à zéro quand elle se vide', async () => {
    await ouvrir('/accueil', 'ROLE_TS_INTERVENANT');
    const reserve = () => document.documentElement.style.getPropertyValue('--ts-reserve-des-messages');
    const image = () => new Promise((resolution) => requestAnimationFrame(() => resolution(undefined)));
    const notifications = TestBed.inject(Notifications);

    notifications.erreur('Refus', 'Écran non accessible');
    fixture.detectChanges();
    await image();
    await image();
    const message = element().querySelector<HTMLElement>('.messages')!;
    const attendue = Math.ceil(window.innerHeight - message.getBoundingClientRect().top) + 8;
    expect(reserve()).withContext('le panneau des notifications s’arrête au-dessus de la pile').toBe(`${attendue}px`);

    notifications.fermer(notifications.messages()[0].identifiant);
    fixture.detectChanges();
    await image();
    await image();
    expect(reserve()).toBe('0px');
  });

  it('le lien d’évitement porte le focus sur le contenu, sans navigation par ancre', async () => {
    await ouvrir('/accueil', 'ROLE_TS_INTERVENANT');
    const clic = new MouseEvent('click', { cancelable: true });
    element().querySelector('.ts-evitement')!.dispatchEvent(clic);
    expect(clic.defaultPrevented).toBeTrue();
    expect(document.activeElement?.id).toBe('contenu');
  });

  it('la page publique n’a ni en-tête ni rail, et son contenu prend toute la largeur', async () => {
    await ouvrir('/', 'ROLE_TS_INTERVENANT');
    expect(element().querySelector('.entete')).toBeNull();
    expect(element().querySelector('#rail')).toBeNull();
    expect(element().querySelector('main')?.classList).toContain('contenu--pleine-largeur');
    expect(decalage()).toEqual([0, 0]);
  });

  it('décale l’ancre de la hauteur de l’en-tête seulement quand il est collé, et publie cette hauteur', async () => {
    await ouvrir('/accueil', 'ROLE_TS_INTERVENANT');
    const entete = element().querySelector<HTMLElement>('.entete')!;
    entete.style.position = 'sticky';
    expect(decalage()[1]).toBe(entete.getBoundingClientRect().height + 8);
    entete.style.position = 'static';
    expect(decalage()).toEqual([0, 0]);

    await new Promise((resolution) => requestAnimationFrame(() => resolution(undefined)));
    await stabiliser();
    expect(document.documentElement.style.getPropertyValue('--ts-hauteur-entete')).toMatch(/px$/);
  });

  it('montre le bandeau d’environnement hors production, et les messages avec leur lien', async () => {
    await ouvrir('/accueil', 'ROLE_TS_INTERVENANT');
    expect(element().querySelector('.bandeau-environnement')?.textContent).toContain('les données affichées ne sont pas réelles');

    const notifications = TestBed.inject(Notifications);
    notifications.information('Nouveau message', 'De Louise', { chemin: '/messagerie', libelle: 'Aller le lire' });
    notifications.erreur('Refus', 'Écran non accessible');
    fixture.detectChanges();
    const messages = [...element().querySelectorAll('.message')];
    expect(messages.length).toBe(2);
    expect(messages[0].querySelector('a')?.textContent).toBe('Aller le lire');
    const fermer = messages[1].querySelector<HTMLButtonElement>('.message__fermer')!;
    expect(fermer.getBoundingClientRect().height).toBeGreaterThanOrEqual(44);
    expect(fermer.getBoundingClientRect().width).toBeGreaterThanOrEqual(44);
    // Survolé ou focalisé, un message ne part pas ; quitté, il part trois secondes plus tard.
    const notificationsDeLaCoquille = TestBed.inject(Notifications);
    const suspendre = spyOn(notificationsDeLaCoquille, 'suspendre').and.callThrough();
    const reprendre = spyOn(notificationsDeLaCoquille, 'reprendre').and.callThrough();
    const [avis, refus] = notificationsDeLaCoquille.messages();
    messages[0].dispatchEvent(new MouseEvent('mouseenter'));
    expect(suspendre).toHaveBeenCalledWith(avis.identifiant);
    messages[0].dispatchEvent(new MouseEvent('mouseleave'));
    expect(reprendre).toHaveBeenCalledWith(avis.identifiant);

    reprendre.calls.reset();
    fermer.focus();
    expect(suspendre).toHaveBeenCalledWith(refus.identifiant);
    messages[1].dispatchEvent(new MouseEvent('mouseleave'));
    expect(reprendre).withContext('le focus y reste : le compte ne repart pas').not.toHaveBeenCalled();
    fermer.dispatchEvent(new FocusEvent('focusout', { bubbles: true, relatedTarget: messages[1] }));
    expect(reprendre).withContext('le focus passe à un autre élément du message').not.toHaveBeenCalled();
    fermer.blur();
    expect(reprendre).toHaveBeenCalledWith(refus.identifiant);

    messages[0].querySelector<HTMLAnchorElement>('a')!.click();
    messages[1].querySelector<HTMLButtonElement>('button')!.click();
    fixture.detectChanges();
    expect(element().querySelectorAll('.message').length).toBe(0);
  });
});
