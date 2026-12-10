import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { Consentements } from './consentements';
import { FinaliteDeLUsager, UsagerTrouve } from './service-consentements';

/** Écran des consentements par finalité (critère 16.18, ADR-0028). */
describe('Consentements par finalité', () => {
  let fixture: ComponentFixture<Consentements>;
  let serveur: HttpTestingController;
  let notifications: Notifications;
  let peutConsigner: boolean;
  let ecran: {
    terme: string;
    formulaire: { nature: string; moyen: string; versionDuTexte: string; motif: string };
    edition: { (): string | null; set(valeur: string | null): void };
    rechercher(): Promise<void>;
    pages: { allerA(rang: number): void; page(): number };
    choisir(usager: UsagerTrouve): Promise<void>;
    ouvrir(finalite: FinaliteDeLUsager): Promise<void>;
    consigner(finalite: FinaliteDeLUsager): Promise<void>;
  };

  const registre = urlApi('/api/registre-usagers');
  const adresse = urlApi('/api/registre-usagers/u1/consentements-par-finalite');
  const moyens = urlApi('/api/referentiels/moyen-de-recueil-du-consentement');
  const usager: UsagerTrouve = { identifiant: 'u1', nomAffichage: 'Boucher, Sophie', namFormate: 'BOUS-7306-2012' };
  const objets: FinaliteDeLUsager = {
    identifiant: 'f-objets', libelle: 'Objets connectés', active: true, traitement: 'OBJETS_CONNECTES',
    traitementEnClair: 'la collecte de mesures par un objet connecté', consentementExige: false, etat: 'ACCORDE',
    admis: true, historique: [{
      identifiant: 'd1', rang: 1, nature: 'ACCORD', survenueA: '2026-10-02T15:30:00Z', recueilliPar: 'inf.tremblay',
      moyen: 'Formulaire écrit signé', versionDuTexte: 'F-12 v3', motif: 'Accepte la balance',
    }],
  };
  const infolettre: FinaliteDeLUsager = {
    identifiant: 'f-info', libelle: 'Infolettre', active: false, traitement: null, traitementEnClair: null,
    consentementExige: true, etat: 'NON_DECLARE', admis: false, historique: [],
  };

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  function creer(): void {
    TestBed.configureTestingModule({
      imports: [Consentements],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    serveur = TestBed.inject(HttpTestingController);
    notifications = TestBed.inject(Notifications);
    spyOn(notifications, 'succes');
    spyOn(TestBed.inject(ContexteUtilisateur), 'possedeLaPermission').and.callFake(() => peutConsigner);
    fixture = TestBed.createComponent(Consentements);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
  }

  async function choisirLUsager(finalites: FinaliteDeLUsager[] = [objets, infolettre]): Promise<void> {
    const choix = ecran.choisir(usager);
    serveur.expectOne(adresse).flush(finalites);
    await choix;
    await stabiliser();
  }

  beforeEach(async () => {
    peutConsigner = true;
    creer();
    serveur.expectOne((r) => r.url === registre).flush({
      elements: [usager], numeroPage: 0, taillePage: 10, total: 30,
    });
    await stabiliser();
  });

  afterEach(() => serveur.verify());

  it('liste les usagers par pages de dix, passe à la suivante, et relance la recherche', async () => {
    expect(texte()).toContain('Boucher, Sophie');
    expect(texte()).toContain('Suivante');

    ecran.pages.allerA(1);
    serveur.expectOne((r) => r.url === registre && r.params.get('page') === '1' && r.params.get('taille') === '10')
      .flush({ elements: [], numeroPage: 1, taillePage: 10, total: 30 });
    await stabiliser();
    expect(ecran.pages.page()).toBe(1);

    ecran.terme = 'Gagnon';
    const recherche = ecran.rechercher();
    serveur.expectOne((r) => r.url === registre && r.params.get('terme') === 'Gagnon')
      .error(new ProgressEvent('panne'));
    await recherche;
    await stabiliser();
    expect(texte()).toContain('Aucun usager ne correspond.');
  });

  it('montre l’état, l’effet, la finalité retirée et la preuve de l’historique', async () => {
    await choisirLUsager();

    expect(texte()).toContain('Consentements de Boucher, Sophie');
    expect(texte()).toContain('Accordé');
    expect(texte()).toContain('encadre la collecte de mesures par un objet connecté');
    expect(texte()).toContain('Permis aujourd’hui.');
    expect(texte()).toContain('Retirée de la liste');
    expect(texte()).toContain('Ne gouverne aucun traitement');
    expect(texte()).toContain('Historique de Objets connectés (1)');
    expect(texte()).toContain('F-12 v3');
    expect(texte()).toContain('Accepte la balance');
  });

  it('ouvre le formulaire sous la finalité, propose la révocation d’un accord, puis consigne', async () => {
    await choisirLUsager();

    const ouverture = ecran.ouvrir(objets);
    serveur.expectOne(moyens).flush([{ id: 'm1', libelle: 'Formulaire écrit signé' }]);
    await ouverture;
    await stabiliser();
    expect(ecran.formulaire.nature).toBe('REVOCATION');
    expect(texte()).toContain('Révocation');
    expect(texte()).not.toContain('Version du texte présenté');

    ecran.formulaire.moyen = 'm1';
    ecran.formulaire.motif = '  ';
    const consignation = ecran.consigner(objets);
    const envoi = serveur.expectOne((r) => r.url === adresse && r.method === 'POST');
    expect(envoi.request.body).toEqual({
      finalite: 'f-objets', nature: 'REVOCATION', moyen: 'm1', versionDuTexte: undefined, motif: undefined,
    });
    envoi.flush({ identifiant: 'd2' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne((r) => r.url === adresse && r.method === 'GET').flush([{ ...objets, etat: 'REVOQUE', admis: false }]);
    await consignation;
    await stabiliser();

    expect(notifications.succes).toHaveBeenCalledWith('Déclaration consignée pour « Objets connectés » : révocation.');
    expect(ecran.edition()).toBeNull();
    expect(texte()).toContain('Révoqué');
  });

  it('un accord porte la version du texte; un refus du serveur garde le formulaire ouvert', async () => {
    await choisirLUsager([{ ...infolettre, active: true }]);

    const ouverture = ecran.ouvrir(infolettre);
    serveur.expectOne(moyens).error(new ProgressEvent('panne'));
    await ouverture;
    await stabiliser();
    expect(ecran.formulaire.nature).toBe('ACCORD');
    expect(texte()).toContain('Version du texte présenté');

    ecran.formulaire = { nature: 'ACCORD', moyen: 'm1', versionDuTexte: ' F-1 v1 ', motif: ' lu ' };
    const consignation = ecran.consigner(infolettre);
    const envoi = serveur.expectOne((r) => r.url === urlApi('/api/registre-usagers/u1/consentements-par-finalite'));
    expect(envoi.request.body).toEqual({
      finalite: 'f-info', nature: 'ACCORD', moyen: 'm1', versionDuTexte: 'F-1 v1', motif: 'lu',
    });
    envoi.flush({ detail: 'refusé' }, { status: 422, statusText: 'Unprocessable' });
    await consignation;
    expect(ecran.edition()).toBe('f-info');
    expect(notifications.succes).not.toHaveBeenCalled();

    const fermeture = ecran.ouvrir(infolettre);
    await fermeture;
    expect(ecran.edition()).toBeNull();
  });

  it('une panne à la lecture des finalités laisse la liste vide; sans usager, rien ne part', async () => {
    const choix = ecran.choisir(usager);
    serveur.expectOne(adresse).error(new ProgressEvent('panne'));
    await choix;
    await stabiliser();
    expect(texte()).toContain('Aucune finalité n\'est déclarée');

    (ecran as unknown as { choisi: { set(valeur: null): void } }).choisi.set(null);
    await ecran.consigner(objets);
  });

  it('sans la permission de gérer, l’écran se lit sans bouton pour consigner', async () => {
    serveur.verify();
    TestBed.resetTestingModule();
    peutConsigner = false;
    creer();
    serveur.expectOne((r) => r.url === registre).flush({ elements: [usager], numeroPage: 0, taillePage: 25, total: 1 });
    await stabiliser();
    await choisirLUsager();

    expect(texte()).toContain('Objets connectés');
    expect(texte()).not.toContain('Consigner');
  });
});
