import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../noyau/configuration';
import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { CLE_RETOUR_APRES_REAUTHENTIFICATION, Reauthentification } from '../noyau/reauthentification';
import { Session } from '../noyau/session';
import { FENETRE } from '../noyau/sortie-vers-le-fournisseur';
import { DialogueReauthentification } from './dialogue-reauthentification';

/** Confirmation d'identité avant une action sensible (devis 18.9) : mot de passe, ou fournisseur. */
describe('Confirmation d’identité', () => {
  let fixture: ComponentFixture<DialogueReauthentification>;
  let serveur: HttpTestingController;
  let reauthentification: Reauthentification;
  let contexte: ContexteUtilisateur;
  let ecran: Record<string, unknown> & {
    motDePasse: string;
    code: string;
    confirmer(): Promise<void>;
    parLeFournisseur(etablissement: string): Promise<void>;
    abandonner(): void;
    echec(): string | null;
  };

  const fenetre = { location: { assign: jasmine.createSpy('assign') } };
  const identite = { identifiant: 'inf.tremblay', nomAffichage: 'Louise', etablissement: 'SQ-CN', nomEtablissement: 'CN', roles: [] };

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      imports: [DialogueReauthentification],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]), { provide: FENETRE, useValue: fenetre }],
    });
    serveur = TestBed.inject(HttpTestingController);
    reauthentification = TestBed.inject(Reauthentification);
    contexte = TestBed.inject(ContexteUtilisateur);
    contexte.definir(identite);
    fixture = TestBed.createComponent(DialogueReauthentification);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
  });

  afterEach(() => {
    serveur.verify();
    sessionStorage.clear();
  });

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  it('session par mot de passe : confirme, puis conclut favorablement', async () => {
    const demande = reauthentification.demander();
    fixture.detectChanges();
    expect(texte()).toContain('Mot de passe');
    ecran.motDePasse = 'secret';
    const envoi = ecran.confirmer();
    serveur.expectOne(urlApi('/api/session/reauthentification')).flush(null);
    await envoi;
    expect(await demande).toBeTrue();
    expect(ecran.motDePasse).toBe('');
  });

  it('mot de passe refusé : le dit, et laisse la boîte ouverte', async () => {
    reauthentification.demander();
    ecran.motDePasse = 'faux';
    const envoi = ecran.confirmer();
    serveur.expectOne(urlApi('/api/session/reauthentification')).flush({}, { status: 401, statusText: 'Refus' });
    await envoi;
    fixture.detectChanges();
    expect(ecran.echec()).toContain('incorrect');
    expect(reauthentification.ouverte()).toBeTrue();
    ecran.abandonner();
    expect(reauthentification.ouverte()).toBeFalse();
    ecran.abandonner();
  });

  it('session institutionnelle : retient l’écran courant, puis part chez le fournisseur', async () => {
    contexte.definir({ ...identite, etablissementFederation: 'SQ-CN' });
    reauthentification.demander();
    fixture.detectChanges();
    expect(texte()).toContain('service d’identités'.replace('’', "'"));
    const depart = spyOn(TestBed.inject(Session), 'adresseDeFederation').and.rejectWith(new Error('panne'));
    await ecran.parLeFournisseur('SQ-CN');
    expect(depart).toHaveBeenCalledWith('SQ-CN', true);
    expect(sessionStorage.getItem(CLE_RETOUR_APRES_REAUTHENTIFICATION)).toBe('/');
    expect(ecran.echec()).toContain('ne répond pas');
  });

  it('session institutionnelle joignable : la page part chez le fournisseur', async () => {
    spyOn(TestBed.inject(Session), 'adresseDeFederation').and.resolveTo('https://idp.exemple/autoriser');
    await ecran.parLeFournisseur('SQ-CN');
    expect(fenetre.location.assign).toHaveBeenCalledWith('https://idp.exemple/autoriser');
  });
});
