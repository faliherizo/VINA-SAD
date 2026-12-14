import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';

import { LibellesDeLInterface } from '../../noyau/libelles';
import { Session } from '../../noyau/session';
import { FENETRE } from '../../noyau/sortie-vers-le-fournisseur';
import { Activation } from './activation';
import { LIBELLES_ACTIVATION } from './libelles-activation';
import { LienDActivation, ServiceActivation } from './service-activation';

/**
 * US-643 (ADR-0244) — l'écran public d'activation : le lien sans jeton, la saisie et ses critères dits en toutes
 * lettres, le refus indifférencié, la politique dite en détail, le second facteur imposé ou proposé, l'identifiant
 * attribué en dernier.
 */
describe('Activation du compte du portail', () => {
  const JETON = 'AbCdEfGhIjKlMnOpQrStUvWxYz0123456789-_abcde';
  const MOT_DE_PASSE = 'Un mot de passe assez long';
  let fixture: ComponentFixture<Activation>;
  let service: jasmine.SpyObj<ServiceActivation>;
  let navigation: jasmine.Spy;

  const erreur = (status: number, error: unknown = null) => new HttpErrorResponse({ status, error });

  const fenetre = { location: { assign: jasmine.createSpy('assign') } };
  const OFFRE = { etablissement: 'SQ-CN', libelle: 'VINA Identité citoyenne (simulation)' };

  function monter(jeton: string | null = JETON, sansCode = false,
                  offres: readonly { etablissement: string; libelle: string }[] = [],
                  parametres: Record<string, string> = {}): void {
    service = jasmine.createSpyObj<ServiceActivation>('ServiceActivation', [
      'activer', 'amorcerLeSecondFacteur', 'confirmerLeSecondFacteur', 'partirParLIdentiteNumerique',
    ]);
    fenetre.location.assign.calls.reset();
    TestBed.configureTestingModule({
      imports: [Activation],
      providers: [
        provideRouter([]),
        { provide: ServiceActivation, useValue: service },
        { provide: Session, useValue: { offresDIdentiteNumerique: () => Promise.resolve(offres) } },
        { provide: FENETRE, useValue: fenetre },
        { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: convertToParamMap(parametres) } } },
        { provide: LienDActivation, useValue: { prendreLeJeton: () => jeton, sansCode } },
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    spyOn(TestBed.inject(LibellesDeLInterface), 'chargerAvantConnexion').and.resolveTo();
    navigation = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    fixture = TestBed.createComponent(Activation);
    fixture.detectChanges();
  }

  function racine(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function element<T extends HTMLElement>(selecteur: string): T {
    return racine().querySelector<T>(selecteur)!;
  }

  function saisir(selecteur: string, valeur: string): void {
    const champ = element<HTMLInputElement>(selecteur);
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  async function stabiliser(): Promise<void> {
    await fixture.whenStable();
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function remplir(motDePasse = MOT_DE_PASSE): void {
    saisir('#activation-code', ' abcd 2345 ');
    saisir('#activation-naissance', '1948-05-31');
    saisir('#activation-mot-de-passe', motDePasse);
    saisir('#activation-confirmation', motDePasse);
  }

  async function soumettre(): Promise<void> {
    element<HTMLFormElement>('form').dispatchEvent(new Event('submit'));
    await stabiliser();
  }

  function bouton(texte: string): HTMLButtonElement {
    return [...racine().querySelectorAll<HTMLButtonElement>('button')].find((candidat) =>
      candidat.textContent!.includes(texte))!;
  }

  async function activerAvec(secondFacteur: 'IMPOSE' | 'PROPOSE' | 'INSCRIT'): Promise<void> {
    service.activer.and.resolveTo({ identifiant: 'abcd-ef23-gh', nature: 'USAGER', secondFacteur });
    remplir();
    await soumettre();
  }

  it('sans jeton au lien, dit quoi faire et n’offre aucun formulaire', () => {
    monter(null);
    expect(element('[role="alert"]').textContent).toContain(LIBELLES_ACTIVATION['ecran.connexion.activation.lien-absent']);
    expect(element('form')).toBeNull();
  });

  it('lit ses libellés avant la connexion, et nomme chaque champ', () => {
    monter();
    expect(TestBed.inject(LibellesDeLInterface).chargerAvantConnexion).toHaveBeenCalled();
    for (const champ of ['activation-code', 'activation-naissance', 'activation-mot-de-passe', 'activation-confirmation']) {
      expect(element(`label[for="${champ}"]`)).withContext(champ).not.toBeNull();
    }
    expect(element('h1').textContent).toContain('Activer votre compte');
  });

  it('dit chaque critère en toutes lettres, et n’ouvre l’envoi qu’une fois tout fait', () => {
    monter();
    const envoi = element<HTMLButtonElement>('button[type="submit"]');
    expect(envoi.disabled).toBeTrue();
    expect(element('#activation-criteres').textContent).toContain('À faire :');
    saisir('#activation-mot-de-passe', 'court');
    expect(element('#activation-criteres').textContent).toContain('(5 saisis)');

    remplir();
    expect(element('#activation-criteres').textContent).not.toContain('À faire :');
    expect(envoi.disabled).toBeFalse();
    saisir('#activation-confirmation', 'autre chose encore');
    expect(envoi.disabled).toBeTrue();
  });

  it('envoie le jeton, le code, la date et le mot de passe, puis efface les mots de passe', async () => {
    monter();
    await activerAvec('PROPOSE');

    expect(service.activer).toHaveBeenCalledOnceWith({
      jeton: JETON, code: 'abcd 2345', dateDeNaissance: '1948-05-31', motDePasse: MOT_DE_PASSE,
    });
    expect(element('h1').textContent).toContain('second facteur');
    expect(element('#activation-mot-de-passe')).toBeNull();
  });

  it('US-645 : un compte repris qui a déjà son second facteur va droit à la fin, sans enrôlement', async () => {
    monter();
    await activerAvec('INSCRIT');

    expect(element('h1').textContent).toContain(LIBELLES_ACTIVATION['ecran.connexion.activation.termine.titre']);
    expect(racine().textContent).toContain('abcd-ef23-gh');
    expect(service.amorcerLeSecondFacteur).not.toHaveBeenCalled();
  });

  it('US-650 : le lien d’une demande de l’usager n’a pas de code; le second facteur est annoncé', async () => {
    monter(JETON, true);
    expect(element('#activation-code')).toBeNull();
    expect(racine().textContent).toContain(LIBELLES_ACTIVATION['ecran.connexion.activation.introduction-sans-code']);
    saisir('#activation-naissance', '1948-05-31');
    saisir('#activation-mot-de-passe', MOT_DE_PASSE);
    saisir('#activation-confirmation', MOT_DE_PASSE);
    expect(element<HTMLButtonElement>('button[type="submit"]').disabled).toBeFalse();
    service.activer.and.resolveTo({ identifiant: 'abcd-ef23-gh', nature: 'USAGER', secondFacteur: 'IMPOSE' });
    await soumettre();
    expect(service.activer).toHaveBeenCalledOnceWith({
      jeton: JETON, code: '', dateDeNaissance: '1948-05-31', motDePasse: MOT_DE_PASSE,
    });
  });

  it('tout refus reçoit le même message, sans dire lequel des éléments ne concorde pas', async () => {
    monter();
    service.activer.and.rejectWith(erreur(403, { detail: 'détail du serveur' }));
    remplir();
    await soumettre();

    expect(element('[role="alert"]').textContent!.trim()).toBe(LIBELLES_ACTIVATION['ecran.connexion.activation.refus']);
    expect(element('form')).not.toBeNull();
  });

  it('la politique se dit en détail; le frein et l’injoignable ont leur message', async () => {
    monter();
    const messages: [HttpErrorResponse, string][] = [
      [erreur(422, { detail: 'Le mot de passe compte au moins 14 caractères.' }), 'au moins 14 caractères'],
      [erreur(429), LIBELLES_ACTIVATION['ecran.connexion.activation.trop-d-essais']],
      [erreur(0), LIBELLES_ACTIVATION['ecran.connexion.activation.injoignable']],
    ];
    remplir();
    for (const [refus, attendu] of messages) {
      service.activer.and.rejectWith(refus);
      await soumettre();
      expect(element('[role="alert"]').textContent).toContain(attendu);
    }
  });

  it('second facteur proposé : « Plus tard » mène à l’identifiant attribué, puis à la connexion', async () => {
    monter();
    await activerAvec('PROPOSE');
    expect(element('.explication').textContent).toContain('Recommandé');

    bouton('Plus tard').click();
    fixture.detectChanges();

    expect(element('h1').textContent).toContain('Votre compte est ouvert');
    expect(element('.identifiant code').textContent).toBe('abcd-ef23-gh');
    bouton('Aller à la connexion').click();
    expect(navigation).toHaveBeenCalledOnceWith(['/connexion']);
  });

  it('second facteur imposé : pas de « Plus tard »; QR, clé, confirmation, codes de secours, puis l’identifiant', async () => {
    monter();
    await activerAvec('IMPOSE');
    expect(element('.explication').textContent).toContain('exige');
    expect(bouton('Plus tard')).toBeUndefined();

    service.amorcerLeSecondFacteur.and.resolveTo({
      secret: 'JBSWY3DPEHPK3PXP', adresseOtpauth: 'otpauth://totp/VINA:abcd?secret=JBSWY3DPEHPK3PXP',
    });
    bouton('Activer le second facteur').click();
    await stabiliser();
    await stabiliser();
    expect(element('.cle code').textContent).toBe('JBSWY3DPEHPK3PXP');
    expect(element<HTMLImageElement>('img.qr').alt).toContain('Code QR');

    service.confirmerLeSecondFacteur.and.resolveTo(['AAAA-BBBB', 'CCCC-DDDD']);
    saisir('#activation-totp', ' 123456 ');
    await soumettre();
    expect(service.confirmerLeSecondFacteur).toHaveBeenCalledOnceWith('123456');
    expect(racine().querySelectorAll('.codes li').length).toBe(2);

    bouton('Je les ai notés').click();
    fixture.detectChanges();
    expect(element('.identifiant code').textContent).toBe('abcd-ef23-gh');
  });

  describe('par l’identité numérique (US-649, ADR-0264)', () => {
    async function monterAvecOffre(): Promise<void> {
      monter(JETON, false, [OFFRE]);
      await stabiliser();
    }

    function choisirLIdentiteNumerique(): void {
      element<HTMLInputElement>('input[value="identite-numerique"]').dispatchEvent(new Event('change'));
      fixture.detectChanges();
    }

    it('sans offre, aucun choix : le mot de passe reste la seule voie', async () => {
      monter();
      await stabiliser();
      expect(element('fieldset.voies')).toBeNull();
    });

    it('le choix retire le mot de passe; l’envoi n’exige que la preuve, puis part chez le service', async () => {
      await monterAvecOffre();
      expect(element('legend').textContent).toContain('Comment voulez-vous vous connecter?');
      choisirLIdentiteNumerique();
      expect(element('#activation-mot-de-passe')).toBeNull();
      const envoi = element<HTMLButtonElement>('button[type="submit"]');
      expect(envoi.textContent).toContain('Activer avec l’identité numérique');
      expect(envoi.disabled).toBeTrue();
      saisir('#activation-code', ' abcd 2345 ');
      saisir('#activation-naissance', '1948-05-31');
      expect(envoi.disabled).toBeFalse();

      service.partirParLIdentiteNumerique.and.resolveTo('https://citoyen.exemple/autoriser');
      await soumettre();
      expect(service.partirParLIdentiteNumerique).toHaveBeenCalledOnceWith({
        jeton: JETON, code: 'abcd 2345', dateDeNaissance: '1948-05-31',
      });
      expect(fenetre.location.assign).toHaveBeenCalledWith('https://citoyen.exemple/autoriser');
      expect(service.activer).not.toHaveBeenCalled();

      element<HTMLInputElement>('input[value="mot-de-passe"]').dispatchEvent(new Event('change'));
      fixture.detectChanges();
      expect(element('#activation-mot-de-passe')).not.toBeNull();
    });

    it('établissement sans identité numérique (422) : le dit; tout autre refus reste indifférencié', async () => {
      await monterAvecOffre();
      choisirLIdentiteNumerique();
      saisir('#activation-code', 'abcd2345');
      saisir('#activation-naissance', '1948-05-31');
      service.partirParLIdentiteNumerique.and.rejectWith(erreur(422, { detail: 'x' }));
      await soumettre();
      expect(element('[role="alert"]').textContent)
        .toContain(LIBELLES_ACTIVATION['ecran.connexion.activation.identite-numerique.non-offerte']);
      service.partirParLIdentiteNumerique.and.rejectWith(erreur(403));
      await soumettre();
      expect(element('[role="alert"]').textContent!.trim()).toBe(LIBELLES_ACTIVATION['ecran.connexion.activation.refus']);
    });

    it('retour activé : le compte est ouvert et lié; la connexion est la suite', async () => {
      monter(null, false, [OFFRE], { 'identite-numerique': 'activee' });
      await stabiliser();
      expect(element('h1').textContent).toContain('Votre compte est ouvert');
      expect(racine().textContent).toContain(LIBELLES_ACTIVATION['ecran.connexion.activation.identite-numerique.activee']);
      expect(element('form')).toBeNull();
      bouton('Aller à la connexion').click();
      expect(navigation).toHaveBeenCalledOnceWith(['/connexion']);
    });

    it('retour refusé : chaque issue dit quoi faire, et invite à rouvrir le lien', async () => {
      const issues: Record<string, string> = {
        'garantie-insuffisante': 'ecran.connexion.activation.identite-numerique.garantie-insuffisante',
        'deja-liee': 'ecran.connexion.activation.identite-numerique.deja-liee',
        'non-offerte': 'ecran.connexion.activation.identite-numerique.non-offerte',
        refus: 'ecran.connexion.activation.identite-numerique.refus',
        autre: 'ecran.connexion.activation.identite-numerique.refus',
      };
      for (const [issue, cle] of Object.entries(issues)) {
        TestBed.resetTestingModule();
        monter(null, false, [], { 'identite-numerique': issue });
        await stabiliser();
        expect(element('[role="alert"]').textContent!.trim()).withContext(issue)
          .toBe(LIBELLES_ACTIVATION[cle as keyof typeof LIBELLES_ACTIVATION]);
        expect(racine().textContent).toContain(LIBELLES_ACTIVATION['ecran.connexion.activation.identite-numerique.reprendre']);
        expect(element('h1').textContent).toContain('Activer votre compte');
      }
    });
  });

  it('un code faux se dit; une session d’activation échue renvoie à la connexion; le frein garde son message', async () => {
    monter();
    await activerAvec('IMPOSE');
    service.amorcerLeSecondFacteur.and.rejectWith(erreur(403));
    bouton('Activer le second facteur').click();
    await stabiliser();
    expect(element('[role="alert"]').textContent)
      .toContain(LIBELLES_ACTIVATION['ecran.connexion.activation.second-facteur.session-close']);

    service.amorcerLeSecondFacteur.and.rejectWith(erreur(429));
    bouton('Activer le second facteur').click();
    await stabiliser();
    expect(element('[role="alert"]').textContent).toContain(LIBELLES_ACTIVATION['ecran.connexion.activation.trop-d-essais']);

    service.amorcerLeSecondFacteur.and.resolveTo({ secret: 'JBSWY3DPEHPK3PXP', adresseOtpauth: 'otpauth://totp/x' });
    bouton('Activer le second facteur').click();
    await stabiliser();
    await stabiliser();
    service.confirmerLeSecondFacteur.and.rejectWith(erreur(422, { detail: 'code' }));
    saisir('#activation-totp', '000000');
    await soumettre();
    expect(element('[role="alert"]').textContent)
      .toContain(LIBELLES_ACTIVATION['ecran.connexion.activation.second-facteur.code-refuse']);
  });
});
