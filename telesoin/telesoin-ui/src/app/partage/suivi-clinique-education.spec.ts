import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { ModulesOfferts } from '../noyau/modules-offerts';
import { ServiceDossierClinique, VueNote } from './service-dossier-clinique';
import { SuiviClinique } from './suivi-clinique';

/** Fiches remises, dialogues et soumissions vides du suivi clinique. */
describe('Suivi clinique — fiches et dialogues', () => {
  let fixture: ComponentFixture<SuiviClinique>;
  let http: HttpTestingController;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const texte = (): string => (racine().textContent ?? '').replace(/\s+/g, ' ');
  const bouton = (libelle: string): HTMLButtonElement =>
    [...racine().querySelectorAll('button')].find((candidat) => candidat.textContent?.includes(libelle))!;

  function saisir(selecteur: string, valeur: string): void {
    const champ = racine().querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    fixture.detectChanges();
  }

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((resolve) => setTimeout(resolve, 0));
      fixture.detectChanges();
    }
  }

  const REMISES = urlApi('/api/education/usagers/u-1/remises');
  const FICHES = urlApi('/api/education/fiches');
  const NOTES = urlApi('/api/interventions/usagers/u-1');
  const remise = (identifiant: string, lueA: string | null = null) => ({ identifiant, titre: `Fiche ${identifiant}`,
    resume: null, contenu: `Texte ${identifiant}`, numeroVersion: 1, remiseA: '2026-11-20T10:00:00Z', lueA });
  const NOTE = { identifiant: 'n-1', libelleType: 'Appel', resume: 'Appel de suivi', dureeMinutes: 15,
    auteur: 'inf.roy', realiseeA: '2026-11-15T14:00:00Z', consigneeA: '2026-11-15T15:00:00Z', tardive: false,
    delaiDeConsignationMinutes: 0, motifDeCorrectionExige: false, addenda: [], noteRectifiee: 'n-0',
    motifRectification: null } as unknown as VueNote;

  async function ouvrir(professionnelle: boolean, remises = [remise('1'), remise('2')]): Promise<void> {
    TestBed.configureTestingModule({
      imports: [SuiviClinique],
      providers: [provideHttpClient(), provideHttpClientTesting(),
        { provide: ModulesOfferts, useValue: { charger: () => Promise.resolve(), aMontrer: () => true } }],
    });
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(ContexteUtilisateur).definir({ identifiant: 'c', nomAffichage: 'C', etablissement: 'SQ-CN',
      nomEtablissement: 'CN', roles: [professionnelle ? 'ROLE_TS_INTERVENANT' : 'ROLE_TS_USAGER'] });
    fixture = TestBed.createComponent(SuiviClinique);
    fixture.componentRef.setInput('identifiantUsager', 'u-1');
    fixture.componentRef.setInput('vueProfessionnelle', professionnelle);
    fixture.detectChanges();
    await stabiliser();
    http.expectOne(REMISES).flush(remises);
    if (professionnelle) {
      http.expectOne((requete) => requete.url === FICHES).flush({ elements: [{ code: 'SEL', titre: 'Le sel' }],
        numeroPage: 0, taillePage: 50, total: 1 });
      http.expectOne((requete) => requete.url === NOTES).flush({ elements: [NOTE], numeroPage: 0, taillePage: 25,
        total: 1 });
      // La rédaction progressive a ses propres essais : ses lectures n'importent pas ici.
      http.match(() => true).forEach((requete) => requete.flush([]));
    }
    await stabiliser();
  }

  afterEach(() => http.verify());

  it('l’usager ne demande ni notes ni bibliothèque, et lit une fiche à la fois', async () => {
    await ouvrir(false);
    expect(texte()).toContain('2 non lue(s)');
    const [premiere, seconde] = racine().querySelectorAll<HTMLButtonElement>('.fiche__bascule');
    premiere.click();
    fixture.detectChanges();
    expect(texte()).toContain('Texte 1');
    seconde.click();
    fixture.detectChanges();
    expect(texte()).not.toContain('Texte 1');
    expect(texte()).toContain('Texte 2');
    seconde.click();
    fixture.detectChanges();
    expect(seconde.getAttribute('aria-expanded')).toBe('false');
  });

  it('« J’ai lu » consigne la lecture et relit les remises', async () => {
    await ouvrir(false, [remise('1')]);
    bouton("J'ai lu").click();
    http.expectOne(urlApi('/api/education/remises/1/lecture')).flush(null);
    await stabiliser();
    http.expectOne(REMISES).flush([remise('1', '2026-11-21T10:00:00Z')]);
    await stabiliser();
    expect(texte()).toContain('lue le');
    expect(bouton("J'ai lu")).toBeUndefined();
  });

  it('l’intervenant remet la fiche choisie; sans fiche choisie, rien ne part', async () => {
    await ouvrir(true, []);
    const choix = [...racine().querySelectorAll('select')].find((select) => select.textContent?.includes('Le sel'))!;
    choix.value = '';
    bouton('Remettre').click();
    await stabiliser();
    http.expectNone({ method: 'POST', url: REMISES });

    choix.value = 'SEL';
    bouton('Remettre').click();
    const envoi = http.expectOne({ method: 'POST', url: REMISES });
    expect(envoi.request.body).toEqual({ codeFiche: 'SEL' });
    envoi.flush(null);
    await stabiliser();
    http.expectOne(REMISES).flush([remise('1')]);
    await stabiliser();
    expect(texte()).toContain('Fiche 1');
  });

  it('une rectification sans motif ancien le dit, et la croix referme sans rien envoyer', async () => {
    await ouvrir(true);
    expect(texte()).toContain('Motif : non consigné (antérieur)');
    for (const [geste, selecteur] of [['Rectifier', '#texte-rectifie'], ['Ajouter un addenda', '#texte-addenda']]) {
      bouton(geste).click();
      await stabiliser();
      const boite = racine().querySelector(selecteur)!.closest('dialog')!;
      boite.querySelector<HTMLButtonElement>('button[aria-label="Fermer"]')!.click();
      await new Promise((resolve) => setTimeout(resolve, 20));
      await stabiliser();
      expect(racine().querySelector(selecteur)).withContext(geste).toBeNull();
    }
  });

  it('un motif saisi part nettoyé; un texte inchangé ou un addenda vide ne part pas', async () => {
    await ouvrir(true);
    const rectifier = spyOn(fixture.debugElement.injector.get(ServiceDossierClinique), 'rectifier').and.resolveTo(false);
    const completer = spyOn(fixture.debugElement.injector.get(ServiceDossierClinique), 'completer').and.resolveTo(false);
    const soumettre = (selecteur: string) =>
      racine().querySelector(selecteur)!.closest('form')!.dispatchEvent(new Event('submit', { cancelable: true }));

    bouton('Rectifier').click();
    await stabiliser();
    soumettre('#texte-rectifie');
    expect(rectifier).withContext('texte inchangé').not.toHaveBeenCalled();
    saisir('#texte-rectifie', ' Appel : dyspnée ');
    saisir('#motif-rectification', ' Oubli ');
    soumettre('#texte-rectifie');
    await stabiliser();
    expect(rectifier).toHaveBeenCalledOnceWith('n-1', 'Appel : dyspnée', 'Oubli');
    expect(racine().querySelector('#texte-rectifie')).withContext('un refus garde la saisie').not.toBeNull();

    bouton('Ajouter un addenda').click();
    await stabiliser();
    soumettre('#texte-addenda');
    expect(completer).not.toHaveBeenCalled();
    saisir('#texte-addenda', ' Rappelée ');
    soumettre('#texte-addenda');
    await stabiliser();
    expect(completer).toHaveBeenCalledOnceWith('n-1', 'Rappelée');
    expect(racine().querySelector('#texte-addenda')).not.toBeNull();
  });
});
