import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ChangeDetectionStrategy, Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { urlApi } from './configuration';
import { intercepteurErreurs } from './intercepteurs';
import { LibellesDeLInterface, interpoler, libellesDeLEcran, livre } from './libelles';
import { Notifications } from './notifications';

const ESSAI = { 'ecran.essai.titre': 'Titre' } as const;

@Component({ selector: 'ts-essai-traduit', changeDetection: ChangeDetectionStrategy.OnPush, template: `{{ t('ecran.essai.titre') }}` })
class EssaiTraduit {
  protected readonly t = libellesDeLEcran(ESSAI);
}

@Component({ selector: 'ts-essai-francais', changeDetection: ChangeDetectionStrategy.OnPush, template: `{{ t('ecran.essai.titre') }}` })
class EssaiFrancais {
  protected readonly t = libellesDeLEcran(ESSAI, { traduit: false });
}

@Component({ selector: 'ts-essai-enveloppe', changeDetection: ChangeDetectionStrategy.OnPush, template: '' })
class EssaiEnveloppe {
  protected readonly t = libellesDeLEcran(ESSAI, { annonce: false });
}

/** Libellés de l'interface surchargés par l'établissement (critère 1.2, ADR-0087). */
describe('Libellés de l’interface', () => {
  let libelles: LibellesDeLInterface;
  let http: HttpTestingController;
  const adresse = urlApi('/api/interface/libelles');

  beforeEach(() => {
    localStorage.removeItem('telesoin.langue');
    document.documentElement.lang = 'fr';
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([intercepteurErreurs])), provideHttpClientTesting()],
    });
    libelles = TestBed.inject(LibellesDeLInterface);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    localStorage.removeItem('telesoin.langue');
    document.documentElement.lang = 'fr';
  });

  it('montre le libellé livré tant que le serveur n’a rien dit, puis la surcharge de l’établissement', async () => {
    expect(libelles.libelle('navigation.administration.libelle', 'Administration')).toBe('Administration');

    const lecture = libelles.charger();
    const requete = http.expectOne(adresse);
    expect(requete.request.headers.get('Accept-Language')).toBe('fr');
    requete.flush({ 'navigation.administration.libelle': 'Gestion' });
    await lecture;

    expect(libelles.libelle('navigation.administration.libelle', 'Administration')).toBe('Gestion');
    expect(libelles.libelle('navigation.suivi.libelle', 'Suivi')).toBe('Suivi');

    libelles.oublier();
    expect(libelles.libelle('navigation.administration.libelle', 'Administration')).toBe('Administration');
  });

  it('une lecture en échec garde les libellés connus, sans message d’erreur', async () => {
    const erreur = spyOn(TestBed.inject(Notifications), 'erreur');
    const premiere = libelles.charger();
    http.expectOne(adresse).flush({ 'navigation.suivi.libelle': 'Mon travail' });
    await premiere;

    const seconde = libelles.charger();
    http.expectOne(adresse).flush('panne', { status: 503, statusText: 'Indisponible' });
    await seconde;

    expect(libelles.libelle('navigation.suivi.libelle', 'Suivi')).toBe('Mon travail');
    expect(erreur).not.toHaveBeenCalled();
  });

  it('interpole les paramètres {{nom}}, et laisse tel quel un paramètre sans valeur', () => {
    expect(libelles.libelle('coquille.environnement.bandeau', 'Environnement de {{ environnement }}', {
      environnement: 'démonstration',
    })).toBe('Environnement de démonstration');
    expect(interpoler('{{a}} et {{b}}', { a: 'un' })).toBe('un et {{b}}');
  });

  it('choisir l’anglais : demandé au serveur, retenu, et annoncé par la page une fois servi (ADR-0108)', async () => {
    expect(libelles.langueChoisie()).toBe('fr');
    expect(libelles.langueServie()).toBe('fr');

    const choix = libelles.choisirLaLangue('en');
    const requete = http.expectOne(adresse);
    expect(requete.request.headers.get('Accept-Language')).toBe('en');
    expect(libelles.langueChoisie()).toBe('en');
    expect(libelles.langueServie()).withContext('rien n’est encore servi en anglais').toBe('fr');
    expect(document.documentElement.lang).toBe('fr');
    requete.flush({ 'ecran.accueil.titre': 'Hello' });
    await choix;

    expect(libelles.langueServie()).toBe('en');
    expect(document.documentElement.lang).toBe('en');
    expect(localStorage.getItem('telesoin.langue')).toBe('en');
    expect(libelles.libelle('ecran.accueil.titre', 'Bonjour')).toBe('Hello');
    expect(libelles.libelle('ecran.inconnue.titre', 'Repli français')).withContext('clé absente : le livré').toBe('Repli français');

    libelles.oublier();
    expect(libelles.langueServie()).toBe('fr');
    expect(document.documentElement.lang).toBe('fr');
    expect(libelles.langueChoisie()).withContext('le choix survit à la déconnexion').toBe('en');
  });

  it('si la lecture en anglais échoue, la page reste annoncée en français, avec ses libellés livrés', async () => {
    const choix = libelles.choisirLaLangue('en');
    http.expectOne(adresse).flush('panne', { status: 503, statusText: 'Indisponible' });
    await choix;

    expect(libelles.langueServie()).toBe('fr');
    expect(document.documentElement.lang).toBe('fr');
    expect(libelles.libelle('ecran.accueil.titre', 'Bonjour')).toBe('Bonjour');
  });

  it('la langue retenue sert dès la création du service', async () => {
    localStorage.setItem('telesoin.langue', 'en');
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const neuf = TestBed.inject(LibellesDeLInterface);
    const autreHttp = TestBed.inject(HttpTestingController);

    expect(neuf.langueChoisie()).toBe('en');
    const lecture = neuf.charger();
    const requete = autreHttp.expectOne(adresse);
    expect(requete.request.headers.get('Accept-Language')).toBe('en');
    requete.flush({});
    await lecture;
    autreHttp.verify();
    http = autreHttp;
  });

  it('à la connexion, la langue retenue au profil prime sur celle du navigateur (ADR-0120)', async () => {
    localStorage.setItem('telesoin.langue', 'fr');
    const lecture = libelles.chargerPourLaPersonne();
    http.expectOne(urlApi('/api/mon-compte/langue')).flush({ langue: 'en', offertes: ['en', 'fr'] });
    await Promise.resolve();
    await Promise.resolve();
    const requete = http.expectOne(adresse);
    expect(requete.request.headers.get('Accept-Language')).toBe('en');
    requete.flush({ 'ecran.accueil.titre': 'Hello' });
    await lecture;

    expect(libelles.langueChoisie()).toBe('en');
    expect(libelles.langueServie()).toBe('en');
    expect(localStorage.getItem('telesoin.langue')).withContext('ce navigateur suit le profil').toBe('en');
  });

  it('sans préférence au profil, ou si elle ne se lit pas, la langue du navigateur vaut', async () => {
    localStorage.setItem('telesoin.langue', 'en');
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const neuf = TestBed.inject(LibellesDeLInterface);
    http = TestBed.inject(HttpTestingController);

    const sansPreference = neuf.chargerPourLaPersonne();
    http.expectOne(urlApi('/api/mon-compte/langue')).flush({ langue: null, offertes: ['en', 'fr'] });
    await Promise.resolve();
    await Promise.resolve();
    http.expectOne(adresse).flush({});
    await sansPreference;
    expect(neuf.langueChoisie()).toBe('en');

    const enPanne = neuf.chargerPourLaPersonne();
    http.expectOne(urlApi('/api/mon-compte/langue')).flush('panne', { status: 503, statusText: 'Indisponible' });
    await Promise.resolve();
    await Promise.resolve();
    http.expectOne(adresse).flush({});
    await enPanne;
    expect(neuf.langueChoisie()).toBe('en');
  });

  it('connectée, la personne qui change de langue la retient à son profil; déconnectée, au navigateur seul', async () => {
    const connexion = libelles.chargerPourLaPersonne();
    http.expectOne(urlApi('/api/mon-compte/langue')).flush({ langue: null, offertes: ['en', 'fr'] });
    await Promise.resolve();
    await Promise.resolve();
    http.expectOne(adresse).flush({});
    await connexion;

    const choix = libelles.choisirLaLangue('en');
    const retenue = http.expectOne(urlApi('/api/mon-compte/langue'));
    expect(retenue.request.method).toBe('PUT');
    expect(retenue.request.body).toEqual({ langue: 'en' });
    retenue.flush('refus', { status: 404, statusText: 'Introuvable' });
    await Promise.resolve();
    await Promise.resolve();
    http.expectOne(adresse).flush({});
    await choix;
    expect(libelles.langueChoisie()).withContext('un profil injoignable n’empêche pas le choix').toBe('en');

    libelles.oublier();
    const horsSession = libelles.choisirLaLangue('fr');
    http.expectOne(adresse).flush({});
    await horsSession;
    http.expectNone(urlApi('/api/mon-compte/langue'));
  });

  it('libellesDeLEcran : la clé de l’écran, sa valeur livrée en repli, ses paramètres', async () => {
    const t = TestBed.runInInjectionContext(() =>
      libellesDeLEcran({ 'ecran.essai.titre': 'Titre', 'ecran.essai.compte': '{{n}} élément(s)' } as const),
    );
    expect(t('ecran.essai.titre')).toBe('Titre');
    expect(t('ecran.essai.compte', { n: '3' })).toBe('3 élément(s)');

    const lecture = libelles.charger();
    http.expectOne(adresse).flush({ 'ecran.essai.titre': 'Title' });
    await lecture;
    expect(t('ecran.essai.titre')).toBe('Title');
  });

  it('un paramètre nul s’affiche vide; `livre` rend la valeur livrée sans rien lire', () => {
    expect(interpoler('{{a}}-{{b}}', { a: null, b: 0 })).toBe('-0');
    expect(livre({ 'ecran.essai.titre': 'Essai {{n}}' })('ecran.essai.titre', { n: 2 })).toBe('Essai 2');
    expect(livre({ 'ecran.essai.titre': 'Essai' })('ecran.essai.titre')).toBe('Essai');
  });

  it('un composant traduit annonce la langue servie; un composant encore français l’affiche et l’annonce', async () => {
    const traduit = TestBed.createComponent(EssaiTraduit);
    const francais = TestBed.createComponent(EssaiFrancais);
    const enveloppe = TestBed.createComponent(EssaiEnveloppe);
    const choix = libelles.choisirLaLangue('en');
    http.expectOne(adresse).flush({ 'ecran.essai.titre': 'Title' });
    await choix;
    for (const essai of [traduit, francais, enveloppe]) essai.detectChanges();

    expect(traduit.nativeElement.textContent).toBe('Title');
    expect(traduit.nativeElement.getAttribute('lang')).toBe('en');
    expect(francais.nativeElement.textContent).toBe('Titre');
    expect(francais.nativeElement.getAttribute('lang')).toBe('fr');
    expect(enveloppe.nativeElement.hasAttribute('lang')).toBeFalse();
  });
});
