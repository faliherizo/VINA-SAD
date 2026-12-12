import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, input } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { FusionDuDossier } from './fusion-du-dossier';
import { DossierFusionne, ElementRegroupe, ServiceFusionDuDossier, VueDeLaFusion as VueFusion } from './service-fusion-du-dossier';

@Component({
  imports: [FusionDuDossier],
  template: '<ts-fusion-du-dossier [usager]="identifiant()" /><p class="onglet">{{ identifiant() }}</p>',
})
class Espace {
  readonly identifiant = input('');
}

const CONSERVE: DossierFusionne = {
  identifiant: 'u-a', nomAffichage: 'Rita M. Tremblay', nam: 'LAVJ 5001 0111', source: 'INDEX_PATIENT',
  libelleSource: 'Index patient maître', identifiantsSources: [],
};
const VERSE: DossierFusionne = {
  identifiant: 'u-b', nomAffichage: 'Rita Tremblay', nam: 'TREL 4853 1216', source: 'SAISIE_MANUELLE',
  libelleSource: 'Saisie par l’équipe', identifiantsSources: [{ systeme: 'I-CLSC', valeur: 'ICLSC-778' }],
};

function fusion(demande: string, presentation: VueFusion['presentation'], verses: DossierFusionne[] = [VERSE]): VueFusion {
  return { presentation, demande, conserve: CONSERVE, demandeEstVerse: demande !== CONSERVE.identifiant, verses };
}

function element(source: DossierFusionne, enLectureSeule: boolean, titre: string): ElementRegroupe {
  return {
    dossierSource: source, enLectureSeule,
    element: {
      identifiant: titre, rubrique: 'NOTE_D_INTERVENTION', rubriqueLibelle: 'Note d’intervention', titre,
      effetA: '2026-12-01T15:00:00Z', consigneA: '2026-12-01T15:00:00Z', signalements: [], complements: [],
    },
  };
}

/** Critère 19.7, US-637 (ADR-0243) : redirection d'un dossier versé, ou vue regroupée du dossier conservé. */
describe('Fusion du dossier', () => {
  let controleur: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(),
        provideRouter([{ path: 'usagers/:identifiant/:onglet', component: Espace }], withComponentInputBinding()),
      ],
    });
    controleur = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controleur.verify());

  async function ouvrir(adresse: string): Promise<{ harnais: RouterTestingHarness; page: HTMLElement }> {
    const harnais = await RouterTestingHarness.create();
    await harnais.navigateByUrl(adresse);
    return { harnais, page: harnais.routeNativeElement as HTMLElement };
  }

  async function repondre(harnais: RouterTestingHarness, adresse: string, corps: object): Promise<void> {
    controleur.expectOne((requete) => requete.url.endsWith(adresse)).flush(corps);
    await stabiliser(harnais);
  }

  /** Laisse aboutir les promesses, la navigation qu'elles déclenchent, puis l'effet du dossier nouvellement ouvert. */
  async function stabiliser(harnais: RouterTestingHarness): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await harnais.fixture.whenStable();
      harnais.detectChanges();
    }
  }

  it('un dossier jamais fusionné ne montre rien, et sa région d’annonce reste vide', async () => {
    const { harnais, page } = await ouvrir('/usagers/u-a/apercu');
    await repondre(harnais, '/api/registre-usagers/u-a/fusion', fusion('u-a', 'redirection', []));

    expect(page.querySelector('[role="status"]')?.textContent?.trim()).toBe('');
    expect(page.querySelector('section')).toBeNull();
  });

  it('redirection : le dossier versé mène au conservé, à la même section, et l’avis s’annonce', async () => {
    const { harnais, page } = await ouvrir('/usagers/u-b/fiche');
    await repondre(harnais, '/api/registre-usagers/u-b/fusion', fusion('u-b', 'redirection'));
    await repondre(harnais, '/api/registre-usagers/u-a/fusion', fusion('u-a', 'redirection'));

    expect(TestBed.inject(Router).url).toBe('/usagers/u-a/fiche');
    const avis = page.querySelector('[role="status"]');
    expect(avis?.classList).not.toContain('ts-lecteur-ecran');
    expect(avis?.textContent).toContain('Le dossier de Rita Tremblay (NAM TREL 4853 1216) a été fusionné dans ce dossier');
    expect(page.querySelector('section')).toBeNull();
  });

  it('redirection sans le versé parmi les lisibles : la redirection a lieu, sans avis nominatif', async () => {
    TestBed.inject(ServiceFusionDuDossier).avisDeRedirection.set(null);
    const { harnais, page } = await ouvrir('/usagers/u-b/apercu');
    await repondre(harnais, '/api/registre-usagers/u-b/fusion', fusion('u-b', 'redirection', []));
    await repondre(harnais, '/api/registre-usagers/u-a/fusion', fusion('u-a', 'redirection', []));

    expect(TestBed.inject(Router).url).toBe('/usagers/u-a/apercu');
    expect(page.querySelector('[role="status"]')?.textContent?.trim()).toBe('');
  });

  it('vue regroupée au dossier versé : avis, lien vers le conservé, éléments étiquetés et en lecture seule', async () => {
    const { harnais, page } = await ouvrir('/usagers/u-b/apercu');
    await repondre(harnais, '/api/registre-usagers/u-b/fusion', fusion('u-b', 'vue-regroupee'));
    await repondre(harnais, '/api/registre-usagers/u-b/fusion/vue-regroupee', {
      elements: [element(VERSE, true, 'Appel téléphonique'), element(CONSERVE, false, 'Visite à domicile')],
      numeroPage: 0, taillePage: 10, total: 2,
    });

    expect(page.querySelector('[role="status"]')?.textContent).toContain(
      'Ce dossier a été fusionné dans le dossier de Rita M. Tremblay (NAM LAVJ 5001 0111)');
    expect(page.querySelector('a')?.getAttribute('href')).toBe('/usagers/u-a/apercu');
    expect(page.querySelector('details')?.open).toBeTrue();
    const lignes = [...page.querySelectorAll('tbody tr')].map((ligne) => ligne.textContent ?? '');
    expect(lignes[0]).toContain('Identifiants sources : I-CLSC ICLSC-778');
    expect(lignes[0]).toContain('Lecture seule — dossier versé');
    expect(lignes[0]).toContain('Provenance : Saisie par l’équipe');
    expect(lignes[1]).toContain('Aucun identifiant source');
    expect(lignes[1]).toContain('Dossier conservé');
  });

  it('vue regroupée au dossier conservé : le nombre de versés, la vue repliée, puis la page suivante', async () => {
    const { harnais, page } = await ouvrir('/usagers/u-a/apercu');
    await repondre(harnais, '/api/registre-usagers/u-a/fusion', fusion('u-a', 'vue-regroupee'));
    await repondre(harnais, '/api/registre-usagers/u-a/fusion/vue-regroupee', {
      elements: Array.from({ length: 10 }, (_, rang) => element(VERSE, true, `Note ${rang}`)),
      numeroPage: 0, taillePage: 10, total: 11,
    });

    expect(page.querySelector('[role="status"]')?.textContent).toContain('Ce dossier regroupe 1 dossier(s) versé(s)');
    expect(page.querySelector('details')?.open).toBeFalse();
    (page.querySelector('[data-cible="suivante"]') as HTMLButtonElement).click();
    controleur.expectOne((requete) => requete.url.endsWith('/fusion/vue-regroupee')
      && requete.params.get('page') === '1').flush({ elements: [element(VERSE, true, 'Note 10')], numeroPage: 1, taillePage: 10, total: 11 });
    await harnais.fixture.whenStable();
    harnais.detectChanges();

    expect(page.querySelectorAll('tbody tr').length).toBe(1);
  });

  it('vue regroupée vide, puis illisible', async () => {
    const { harnais, page } = await ouvrir('/usagers/u-a/apercu');
    await repondre(harnais, '/api/registre-usagers/u-a/fusion', fusion('u-a', 'vue-regroupee'));
    await repondre(harnais, '/api/registre-usagers/u-a/fusion/vue-regroupee', { elements: [], numeroPage: 0, taillePage: 10, total: 0 });
    expect(page.textContent).toContain('Aucun élément à regrouper.');

    await harnais.navigateByUrl('/usagers/u-b/apercu');
    await repondre(harnais, '/api/registre-usagers/u-b/fusion', fusion('u-b', 'vue-regroupee'));
    controleur.expectOne((requete) => requete.url.endsWith('/u-b/fusion/vue-regroupee'))
      .flush({}, { status: 403, statusText: 'Forbidden' });
    await harnais.fixture.whenStable();
    harnais.detectChanges();
    expect(page.textContent).toContain('La vue regroupée n’a pas pu être lue.');
  });

  it('une fusion illisible ne montre rien', async () => {
    const { harnais, page } = await ouvrir('/usagers/u-a/apercu');
    controleur.expectOne((requete) => requete.url.endsWith('/u-a/fusion')).flush({}, { status: 404, statusText: 'Not Found' });
    await harnais.fixture.whenStable();
    harnais.detectChanges();

    expect(page.querySelector('section')).toBeNull();
  });
});
