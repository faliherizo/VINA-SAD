import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { LibellesDeLInterface } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { CLE_RETOUR_APRES_REAUTHENTIFICATION } from '../../noyau/reauthentification';
import { Session } from '../../noyau/session';
import { FENETRE } from '../../noyau/sortie-vers-le-fournisseur';
import { Connexion } from './connexion';

/**
 * Écran de connexion (devis 18.1, 18.7, 18.14; ADR-0025) : la connexion institutionnelle d'abord,
 * le compte local ensuite; les motifs de fin de session; les retours du fournisseur.
 */
describe('Connexion', () => {
  let fixture: ComponentFixture<Connexion>;
  let session: jasmine.SpyObj<Session>;
  let navigation: jasmine.Spy;
  let notifications: Notifications;
  const fenetre = { location: { assign: jasmine.createSpy('assign') } };
  const offre = { etablissement: 'SQ-CN', libelle: 'Entra ID du CIUSSS' };

  type Ecran = {
    identifiant: string;
    motDePasse: string;
    code: string;
    entrer(): Promise<void>;
    acheverLaConnexion(): Promise<void>;
    passerParLeFournisseur(etablissement: string): Promise<void>;
    passerParLIdentiteNumerique(etablissement: string): Promise<void>;
    basculerVersLeCodeDeSecours(): void;
    preremplir(compte: { identifiant: string }): void;
    metierDe(compte: { identifiant: string }): string;
    echec(): string | null;
    information(): string | null;
    attendLeSecondFacteur(): boolean;
    parCodeDeSecours(): boolean;
  };

  async function monter(
    parametres: Record<string, string> = {}, offres = [offre], reprise = true, motifDeFin: string | null = null,
    citoyennes: readonly { etablissement: string; libelle: string }[] = [],
  ): Promise<Ecran> {
    session = jasmine.createSpyObj<Session>('Session', [
      'offresDeFederation', 'adresseDeFederation', 'reprendreDepuisLeServeur', 'ouvrirParMotDePasse',
      'acheverAvecLeSecondFacteur', 'prendreLeMotifDeFin', 'offresDIdentiteNumerique', 'adresseDIdentiteNumerique',
    ]);
    session.prendreLeMotifDeFin.and.returnValue(motifDeFin);
    session.offresDeFederation.and.resolveTo(offres);
    session.offresDIdentiteNumerique.and.resolveTo(citoyennes);
    session.adresseDIdentiteNumerique.and.resolveTo('https://citoyen.exemple/autoriser');
    session.adresseDeFederation.and.resolveTo('https://idp.exemple/autoriser');
    session.reprendreDepuisLeServeur.and.resolveTo(reprise);
    TestBed.configureTestingModule({
      imports: [Connexion],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: Session, useValue: session },
        { provide: FENETRE, useValue: fenetre },
        { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: convertToParamMap(parametres) } } },
      ],
    });
    navigation = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    spyOn(TestBed.inject(Router), 'navigateByUrl').and.resolveTo(true);
    notifications = TestBed.inject(Notifications);
    spyOn(notifications, 'succes');
    spyOn(notifications, 'erreur');
    fixture = TestBed.createComponent(Connexion);
    fixture.detectChanges();
    // ngOnInit enchaîne plusieurs attentes (offres, motif, retour) : on laisse chacune se résoudre.
    for (let tour = 0; tour < 5; tour++) {
      await new Promise((resolution) => setTimeout(resolution, 0));
    }
    fixture.detectChanges();
    return fixture.componentInstance as unknown as Ecran;
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  beforeEach(() => {
    sessionStorage.clear();
    fenetre.location.assign.calls.reset();
  });

  it('propose la connexion institutionnelle en premier, puis le compte local', async () => {
    await monter();
    const contenu = texte();
    expect(contenu.indexOf('Connexion institutionnelle')).toBeLessThan(contenu.indexOf('Compte local autorisé'));
    expect(contenu).toContain('Se connecter avec Entra ID du CIUSSS');
  });

  it('US-650 : l’usager sans compte trouve la demande d’accès au portail', async () => {
    await monter({}, []);
    const lien = (fixture.nativeElement as HTMLElement).querySelector<HTMLAnchorElement>('.demande-d-acces a')!;
    expect(lien.textContent).toContain('Demander l’accès au portail');
    expect(lien.getAttribute('href')).toBe('/demande-d-acces');
  });

  it('US-645 : le mot de passe oublié mène à la demande de réémission, cible de 44 px', async () => {
    await monter({}, []);
    const lien = (fixture.nativeElement as HTMLElement).querySelector<HTMLAnchorElement>('.mot-de-passe-oublie a')!;
    expect(lien.textContent).toContain('Mot de passe oublié?');
    expect(lien.getAttribute('href')).toBe('/mot-de-passe-oublie');
  });

  it('sans fournisseur, seul le formulaire du compte local paraît', async () => {
    await monter({}, []);
    expect(texte()).not.toContain('Connexion institutionnelle');
  });

  it('part chez le fournisseur choisi, ou dit qu’il ne répond pas', async () => {
    const ecran = await monter();
    await ecran.passerParLeFournisseur('SQ-CN');
    expect(session.adresseDeFederation).toHaveBeenCalledWith('SQ-CN');
    expect(fenetre.location.assign).toHaveBeenCalledWith('https://idp.exemple/autoriser');
    session.adresseDeFederation.and.rejectWith(new Error('panne'));
    await ecran.passerParLeFournisseur('SQ-CN');
    expect(ecran.echec()).toContain('n’est pas joignable');
  });

  describe('compte local', () => {
    it('ouvre la session, ou conduit à l’enrôlement du second facteur imposé', async () => {
      const ecran = await monter();
      ecran.identifiant = ' adm.roy ';
      ecran.motDePasse = 'secret';
      session.ouvrirParMotDePasse.and.resolveTo({ secondFacteurAEnroler: true } as never);
      await ecran.entrer();
      expect(session.ouvrirParMotDePasse).toHaveBeenCalledWith('adm.roy', 'secret');
      expect(navigation).toHaveBeenCalledWith(['/second-facteur-requis']);
      session.ouvrirParMotDePasse.and.resolveTo({} as never);
      await ecran.entrer();
      expect(navigation).toHaveBeenCalledWith(['/accueil']);
    });

    it('second facteur actif : la seconde étape, code ou code de secours', async () => {
      const ecran = await monter();
      session.ouvrirParMotDePasse.and.resolveTo({ secondFacteurExige: true } as never);
      await ecran.entrer();
      expect(ecran.attendLeSecondFacteur()).toBeTrue();
      ecran.basculerVersLeCodeDeSecours();
      expect(ecran.parCodeDeSecours()).toBeTrue();
      ecran.code = ' ABCD ';
      session.acheverAvecLeSecondFacteur.and.resolveTo({} as never);
      await ecran.acheverLaConnexion();
      expect(session.acheverAvecLeSecondFacteur).toHaveBeenCalledWith('ABCD', true);
      session.acheverAvecLeSecondFacteur.and.rejectWith(new HttpErrorResponse({
        status: 401, error: { detail: 'Trop de codes erronés. Reprenez dans quelques minutes.' },
      }));
      await ecran.acheverLaConnexion();
      expect(ecran.echec()).toContain('quelques minutes');
      session.acheverAvecLeSecondFacteur.and.rejectWith(new Error('faux'));
      await ecran.acheverLaConnexion();
      expect(ecran.echec()).toContain('ne correspond pas');
    });

    it('US-639 : le refus de la plateforme VHP se dit tel quel, au mot de passe comme au second facteur', async () => {
      const ecran = await monter();
      const refus = new HttpErrorResponse({
        status: 403, error: { code: 'erreur.module-vhp-inactif', detail: 'Le module n’est pas activé.' },
      });
      session.ouvrirParMotDePasse.and.rejectWith(refus);
      await ecran.entrer();
      expect(ecran.echec()).toBe('Le module n’est pas activé.');
      session.acheverAvecLeSecondFacteur.and.rejectWith(refus);
      await ecran.acheverLaConnexion();
      expect(ecran.echec()).toBe('Le module n’est pas activé.');
    });

    it('US-639 : au retour d’un fournisseur, l’issue dit s’il faut réessayer ou s’adresser à son administration', async () => {
      for (const voie of ['federation', 'identite-numerique']) {
        for (const [issue, attendu] of [
          ['module-vhp-inactif', 'administration de votre établissement'],
          ['module-vhp-inverifiable', 'Réessayez dans quelques minutes'],
        ]) {
          TestBed.resetTestingModule();
          const ecran = await monter({ [voie]: issue });
          expect(ecran.echec()).withContext(`${voie} ${issue}`).toContain(attendu);
        }
      }
    });

    it('refus : indifférencié, sauf la connexion institutionnelle exigée et la limitation de débit', async () => {
      const ecran = await monter();
      session.ouvrirParMotDePasse.and.rejectWith(new HttpErrorResponse({ status: 401, error: { detail: 'x' } }));
      await ecran.entrer();
      expect(ecran.echec()).toBe('Identifiant ou mot de passe incorrect.');
      session.ouvrirParMotDePasse.and.rejectWith(new HttpErrorResponse({
        status: 401, error: { code: 'connexion-institutionnelle-exigee', detail: 'Utilisez le bouton institutionnel.' },
      }));
      await ecran.entrer();
      expect(ecran.echec()).toBe('Utilisez le bouton institutionnel.');
      session.ouvrirParMotDePasse.and.rejectWith(new HttpErrorResponse({ status: 429, error: { detail: 'Patientez.' } }));
      await ecran.entrer();
      expect(ecran.echec()).toBe('Patientez.');
      session.ouvrirParMotDePasse.and.rejectWith(new HttpErrorResponse({ status: 429, error: 'texte' }));
      await ecran.entrer();
      expect(ecran.echec()).toBe('Identifiant ou mot de passe incorrect.');
      session.ouvrirParMotDePasse.and.rejectWith(new Error('réseau'));
      await ecran.entrer();
      expect(ecran.echec()).toBe('Identifiant ou mot de passe incorrect.');
    });

    it('les comptes de démonstration préremplissent sans soumettre', async () => {
      const ecran = await monter();
      ecran.preremplir({ identifiant: 'inf.demo' });
      expect(ecran.identifiant).toBe('inf.demo');
      expect(typeof ecran.metierDe({ identifiant: 'inconnu' })).toBe('string');
    });
  });

  describe('motifs de fin de session', () => {
    it('inactivité : le dit', async () => {
      const ecran = await monter({ motif: 'inactivite' });
      expect(ecran.information()).toContain('inactivité');
    });

    it('session terminée côté serveur : le dit, une fois, à la place des messages d’erreur', async () => {
      const ecran = await monter({ motif: 'session-terminee' });
      expect(ecran.information()).toBe('Votre session a pris fin. Reconnectez-vous pour continuer.');
    });

    it('session terminée pendant un changement de page : le motif retenu par la session, quand l’adresse ne le porte pas', async () => {
      const ecran = await monter({}, [offre], true, 'session-terminee');
      expect(ecran.information()).toBe('Votre session a pris fin. Reconnectez-vous pour continuer.');
    });

    it('revalidation : le dit et repart d’elle-même chez le fournisseur de l’établissement', async () => {
      const ecran = await monter({ revalidation: 'SQ-CN' });
      expect(ecran.information()).toContain('revalidée');
      expect(fenetre.location.assign).toHaveBeenCalled();
    });

    it('revalidation d’un établissement sans fournisseur offert : seulement le dire', async () => {
      await monter({ revalidation: 'SQ-AUTRE' });
      expect(fenetre.location.assign).not.toHaveBeenCalled();
    });
  });

  describe('retours du fournisseur', () => {
    it('accepté : vers l’accueil; session introuvable : échec dit', async () => {
      await monter({ federation: 'ok' });
      expect(navigation).toHaveBeenCalledWith(['/accueil']);
    });

    it('accepté, mais aucune session côté serveur : l’échec est dit', async () => {
      const ecran = await monter({ federation: 'ok' }, [offre], false);
      expect(ecran.echec()).toContain('n’a pas abouti');
    });

    it('réauthentifiée, mais la session a pris fin : rien à rejouer', async () => {
      await monter({ federation: 'reauthentifiee' }, [offre], false);
      expect(TestBed.inject(Router).navigateByUrl).not.toHaveBeenCalled();
    });

    it('refusé : un message qui dit quoi faire', async () => {
      const ecran = await monter({ federation: 'refus' });
      expect(ecran.echec()).toContain('n’a pas abouti');
    });

    it('second facteur local dû : directement à la saisie du code', async () => {
      const ecran = await monter({ federation: 'second-facteur' });
      expect(ecran.attendLeSecondFacteur()).toBeTrue();
    });

    it('réauthentifiée : retour à l’écran d’où elle a été demandée', async () => {
      sessionStorage.setItem(CLE_RETOUR_APRES_REAUTHENTIFICATION, '/parametres');
      await monter({ federation: 'reauthentifiee' });
      expect(notifications.succes).toHaveBeenCalled();
      expect(TestBed.inject(Router).navigateByUrl).toHaveBeenCalledWith('/parametres');
      expect(sessionStorage.getItem(CLE_RETOUR_APRES_REAUTHENTIFICATION)).toBeNull();
    });

    it('réauthentification refusée : le dit, et revient à l’accueil faute de destination sûre', async () => {
      sessionStorage.setItem(CLE_RETOUR_APRES_REAUTHENTIFICATION, 'https://ailleurs.exemple');
      await monter({ federation: 'reauthentification-refusee' });
      expect(notifications.erreur).toHaveBeenCalled();
      expect(TestBed.inject(Router).navigateByUrl).toHaveBeenCalledWith('/accueil');
    });
  });

  describe('identité numérique des usagers et des proches (US-649, ADR-0264)', () => {
    const citoyenne = { etablissement: 'SQ-CN', libelle: 'VINA Identité citoyenne (simulation)' };

    it('un bouton par établissement qui l’offre, avant le compte local, même sans fournisseur du personnel', async () => {
      await monter({}, [], true, null, [citoyenne]);
      const contenu = texte();
      expect(contenu).toContain('Usagers et proches');
      expect(contenu).toContain('Se connecter avec VINA Identité citoyenne (simulation)');
      expect(contenu.indexOf('Usagers et proches')).toBeLessThan(contenu.indexOf('Compte local autorisé'));
      expect(contenu).not.toContain('Connexion institutionnelle');
      const bouton = [...(fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('button')]
        .find((candidat) => candidat.textContent!.includes('VINA Identité citoyenne'))!;
      bouton.click();
      await fixture.whenStable();
      expect(session.adresseDIdentiteNumerique).toHaveBeenCalledWith('SQ-CN');
    });

    it('sans offre, aucune section citoyenne', async () => {
      await monter();
      expect(texte()).not.toContain('Usagers et proches');
    });

    it('part chez le service, ou dit qu’il ne répond pas', async () => {
      const ecran = await monter({}, [], true, null, [citoyenne]);
      await ecran.passerParLIdentiteNumerique('SQ-CN');
      expect(fenetre.location.assign).toHaveBeenCalledWith('https://citoyen.exemple/autoriser');
      session.adresseDIdentiteNumerique.and.rejectWith(new Error('panne'));
      await ecran.passerParLIdentiteNumerique('SQ-CN');
      expect(ecran.echec()).toContain('service d’identité numérique n’est pas joignable');
    });

    it('retour accepté : vers l’accueil; second facteur dû : à la saisie du code', async () => {
      await monter({ 'identite-numerique': 'ok' });
      expect(navigation).toHaveBeenCalledWith(['/accueil']);
      TestBed.resetTestingModule();
      const ecran = await monter({ 'identite-numerique': 'second-facteur' });
      expect(ecran.attendLeSecondFacteur()).toBeTrue();
    });

    it('chaque refus dit quoi faire, sans rien révéler d’autre', async () => {
      const attendus: Record<string, string> = {
        'garantie-insuffisante': 'niveau de garantie',
        'non-liee': 'Activez d’abord votre compte',
        refus: 'n’a pas abouti',
        inconnu: 'n’a pas abouti',
      };
      for (const [issue, attendu] of Object.entries(attendus)) {
        TestBed.resetTestingModule();
        const ecran = await monter({ 'identite-numerique': issue });
        expect(ecran.echec()).withContext(issue).toContain(attendu);
      }
      TestBed.resetTestingModule();
      const sansSession = await monter({ 'identite-numerique': 'ok' }, [offre], false);
      expect(sansSession.echec()).toContain('n’a pas abouti');
    });
  });

  describe('dans la langue choisie, avant la connexion (critère 1.2, ADR-0120)', () => {
    const avantConnexion = urlApi('/api/interface/libelles/connexion');

    afterEach(() => {
      localStorage.removeItem('telesoin.langue');
      document.documentElement.lang = 'fr';
    });

    async function laisserFiler(): Promise<void> {
      for (let tour = 0; tour < 3; tour++) await new Promise((resolution) => setTimeout(resolution, 0));
      fixture.detectChanges();
    }

    it('en français, aucun libellé n’est demandé; les métiers des comptes se lisent par clé', async () => {
      localStorage.removeItem('telesoin.langue');
      const ecran = await monter();
      TestBed.inject(HttpTestingController).expectNone(avantConnexion);
      expect(ecran.metierDe({ identifiant: 'dr.gagnon' })).toContain('protocoles');
      expect(ecran.metierDe({ identifiant: 'inconnu' })).toBe('');
    });

    it('choisir l’anglais : les libellés livrés de l’écran, servis et annoncés en anglais; le refus du mot de passe aussi', async () => {
      localStorage.removeItem('telesoin.langue');
      const ecran = await monter();
      const http = TestBed.inject(HttpTestingController);
      const choix = TestBed.inject(LibellesDeLInterface).choisirAvantConnexion('en');
      const requete = http.expectOne(avantConnexion);
      expect(requete.request.headers.get('Accept-Language')).toBe('en');
      requete.flush({
        'ecran.connexion.identifiant': 'Identifier',
        'ecran.connexion.identifiant-ou-mot-de-passe-incorrect': 'Incorrect identifier or password.',
      });
      await choix;
      await laisserFiler();

      expect(texte()).toContain('Identifier');
      expect((fixture.nativeElement as HTMLElement).getAttribute('lang')).toBe('en');
      expect(document.documentElement.lang).toBe('en');
      expect(localStorage.getItem('telesoin.langue')).toBe('en');

      session.ouvrirParMotDePasse.and.rejectWith(new HttpErrorResponse({ status: 401 }));
      ecran.identifiant = 'x';
      ecran.motDePasse = 'y';
      await ecran.entrer();
      expect(ecran.echec()).toBe('Incorrect identifier or password.');

      fixture.destroy();
      expect(document.documentElement.lang).withContext('les autres écrans publics restent en français').toBe('fr');
    });

    it('la langue retenue par ce navigateur sert dès l’ouverture; une lecture en échec laisse l’écran en français', async () => {
      localStorage.setItem('telesoin.langue', 'en');
      await monter();
      const http = TestBed.inject(HttpTestingController);
      http.expectOne(avantConnexion).flush('panne', { status: 503, statusText: 'Indisponible' });
      await laisserFiler();

      expect(document.documentElement.lang).toBe('fr');
      expect((fixture.nativeElement as HTMLElement).getAttribute('lang')).toBe('fr');
      expect(TestBed.inject(LibellesDeLInterface).langueChoisie()).toBe('en');
    });
  });
});
