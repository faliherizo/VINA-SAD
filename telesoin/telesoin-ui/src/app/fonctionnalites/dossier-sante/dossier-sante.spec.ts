import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { DossierDeSante, VoletsPermis } from '../../partage/modeles-sante';
import { DossierSante } from './dossier-sante';

/**
 * Volets du dossier de santé permis (Devis 4.1, US-452) : l'écran ne propose que les volets que la personne
 * peut écrire — permission et champ d'exercice, ensemble —; la lecture du dossier reste entière.
 */
describe('Dossier de santé — volets permis', () => {
  let fixture: ComponentFixture<DossierSante>;
  let http: HttpTestingController;

  const dossier: DossierDeSante = {
    problemes: [],
    allergies: { statut: { etat: 'NON_DOCUMENTE', libelle: 'Allergies non documentées', questionPosee: false }, allergies: [] },
    medication: [],
    consultations: [],
  };
  const referentiels = ['voie-de-temperature', 'categorie-d-allergie', 'criticite-d-allergie',
    'source-de-la-medication', 'niveau-d-urgence'];

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  async function demarrer(volets: VoletsPermis | null): Promise<void> {
    TestBed.configureTestingModule({
      imports: [DossierSante],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DossierSante);
    fixture.componentRef.setInput('identifiant', 'u-1');
    fixture.detectChanges();
    await stabiliser();
    http.expectOne(urlApi('/api/usagers/u-1/sante')).flush(dossier);
    referentiels.forEach((type) => http.expectOne(urlApi(`/api/referentiels/${type}`)).flush([]));
    const requete = http.expectOne(urlApi('/api/sante/volets-permis'));
    if (volets === null) {
      requete.flush({}, { status: 500, statusText: 'Erreur' });
    } else {
      requete.flush(volets);
    }
    await stabiliser();
  }

  function bouton(texte: string): HTMLButtonElement | undefined {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find((b) =>
      b.textContent?.trim().startsWith(texte));
  }

  async function onglet(libelle: string): Promise<void> {
    bouton(libelle)!.click();
    await stabiliser();
  }

  afterEach(() => http.verify());

  it('ne propose que les volets permis, et chacun des quatre selon sa règle', async () => {
    await demarrer({ problemes: false, allergies: true, medication: false, consultations: true });

    expect(racine().textContent).toContain('Problèmes de santé');
    expect(bouton('Consigner un problème')).toBeUndefined();
    await onglet('Allergies');
    expect(bouton('Consigner une allergie')).toBeDefined();
    expect(bouton('Déclarer « aucune allergie connue »')).toBeDefined();
    await onglet('Médication');
    expect(bouton('Consigner un médicament')).toBeUndefined();
    await onglet('Consultations');
    expect(bouton('Consigner une consultation')).toBeDefined();
  });

  it('propose chaque volet quand tous sont permis', async () => {
    await demarrer({ problemes: true, allergies: false, medication: true, consultations: false });

    expect(bouton('Consigner un problème')).toBeDefined();
    await onglet('Allergies');
    expect(bouton('Consigner une allergie')).toBeUndefined();
    expect(bouton('Déclarer « aucune allergie connue »')).toBeUndefined();
    await onglet('Médication');
    expect(bouton('Consigner un médicament')).toBeDefined();
    await onglet('Consultations');
    expect(bouton('Consigner une consultation')).toBeUndefined();
  });

  it('sans réponse du serveur, n’offre aucune écriture et laisse le dossier lisible', async () => {
    await demarrer(null);

    expect(racine().textContent).toContain('Problèmes de santé');
    expect(bouton('Consigner un problème')).toBeUndefined();
    await onglet('Consultations');
    expect(bouton('Consigner une consultation')).toBeUndefined();
  });
});
