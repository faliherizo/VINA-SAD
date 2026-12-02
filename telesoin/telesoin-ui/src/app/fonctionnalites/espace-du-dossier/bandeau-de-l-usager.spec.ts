import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Horloge } from '../../noyau/horloge';
import { BandeauDeLUsager, LectureDeLIdentite } from './bandeau-de-l-usager';

const LOUISE: LectureDeLIdentite = {
  etat: 'lue',
  identite: { identifiant: 'u-1', nam: 'TREL44120112', nomAffichage: 'Louise Tremblay', dateDeNaissance: '1944-12-01' },
};

const CONSIGNES = (r: { url: string }) => r.url === urlApi('/api/registre-usagers/u-1/consignes-de-securite');
const MILIEU = urlApi('/api/registre-usagers/u-1/milieux-de-vie');
const SANTE = urlApi('/api/usagers/u-1/sante');

/** US-569 (maquette E05 ③) : le bandeau d'identité et de consignes, chaque information sous son droit. */
describe('Bandeau d’identité de l’usager', () => {
  let http: HttpTestingController;
  let permissions: Set<string>;

  function monter(lecture: LectureDeLIdentite = LOUISE): ComponentFixture<BandeauDeLUsager> {
    const fixture = TestBed.createComponent(BandeauDeLUsager);
    fixture.componentRef.setInput('usager', 'u-1');
    fixture.componentRef.setInput('lecture', lecture);
    fixture.detectChanges();
    return fixture;
  }

  async function stable(fixture: ComponentFixture<BandeauDeLUsager>): Promise<void> {
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function texte(fixture: ComponentFixture<BandeauDeLUsager>): string {
    return (fixture.nativeElement as HTMLElement).textContent?.replace(/\s+/g, ' ') ?? '';
  }

  function liens(fixture: ComponentFixture<BandeauDeLUsager>): string[] {
    return [...(fixture.nativeElement as HTMLElement).querySelectorAll('a')].map((lien) => lien.textContent?.trim() ?? '');
  }

  beforeEach(() => {
    permissions = new Set([
      'usager.consignes.consulter', 'usager.fiches.consulter', 'dossier-sante.dossier.consulter',
      'dossier-sante.dossier.consigner', 'planification.interventions.planifier',
    ]);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: (permission: string) => permissions.has(permission) } },
        { provide: Horloge, useValue: { aujourdHui: () => '2026-12-01' } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('dit le nom en titre, l’âge, le NAM masqué, le milieu, les consignes et l’allergie grave', async () => {
    const fixture = monter();
    const lues: number[] = [];
    fixture.componentInstance.consignesLues.subscribe((nombre) => lues.push(nombre));
    http.expectOne(MILIEU).flush({ usager: 'u-1', enVigueur: { milieu: 'Domicile, 12 rue des Érables, Gaspé' },
      periodes: [], ressources: [] });
    http.expectOne(SANTE).flush({ problemes: [], medication: [], consultations: [], allergies: {
      statut: { etat: 'DOCUMENTE', libelle: 'Documenté', questionPosee: true },
      allergies: [{ identifiant: 'a', substance: 'pénicilline', criticiteLibelle: 'grave', gravite: 3, opposable: true }],
    } });
    http.expectOne(CONSIGNES).flush([{ identifiant: 'c-1', categorie: { libelle: 'Intervention à deux' },
      texte: 'chien à attacher', debut: '2026-11-01' }]);
    await stable(fixture);
    await stable(fixture);

    const page = fixture.nativeElement as HTMLElement;
    expect(page.querySelector('h1')?.textContent).toContain('Louise Tremblay');
    expect(page.querySelector('section')?.getAttribute('aria-label')).toBe('Identité et consignes');
    expect(texte(fixture)).toContain('82 ans');
    expect(texte(fixture)).toContain('NAM •••• 0112');
    expect(texte(fixture)).not.toContain('TREL44120112');
    expect(texte(fixture)).toContain('Numéro d’assurance maladie masqué, se terminant par 0112');
    expect(texte(fixture)).toContain('Domicile, 12 rue des Érables, Gaspé');
    expect(texte(fixture)).toContain('Intervention à deux : chien à attacher');
    expect(texte(fixture)).toContain('Allergie : pénicilline (grave)');
    expect(liens(fixture)).toEqual(['Nouvelle note', 'Planifier']);
    expect(page.querySelector('a')?.getAttribute('href')).toBe('/usagers/u-1/notes-et-formulaires');
    expect(lues).toEqual([1]);
  });

  it('sans droit : ni milieu, ni allergie, ni consignes, ni actions — et rien n’est demandé', async () => {
    permissions.clear();
    const fixture = monter();
    await stable(fixture);

    expect(texte(fixture)).toContain('Louise Tremblay');
    expect(texte(fixture)).not.toContain('Allergie');
    expect(liens(fixture)).toEqual([]);
    expect(fixture.nativeElement.querySelector('[role="group"]')).toBeNull();
  });

  it('une lecture secondaire en panne laisse le bandeau lisible, sans rien inventer', async () => {
    permissions.delete('planification.interventions.planifier');
    const fixture = monter();
    http.expectOne(MILIEU).flush('panne', { status: 503, statusText: 'Service Unavailable' });
    http.expectOne(SANTE).flush('refus', { status: 403, statusText: 'Forbidden' });
    http.expectOne(CONSIGNES).flush([]);
    await stable(fixture);

    expect(texte(fixture)).toContain('82 ans');
    expect(texte(fixture)).not.toContain('Allergie');
    expect(liens(fixture)).toEqual(['Nouvelle note']);
  });

  it('pendant la lecture, le dit; illisible, le dit et ramène aux usagers', async () => {
    permissions.clear();
    const fixture = monter({ etat: 'chargement' });
    expect(texte(fixture)).toContain("Chargement de l'identité de l'usager…");

    fixture.componentRef.setInput('lecture', { etat: 'illisible' });
    await stable(fixture);
    expect(texte(fixture)).toContain('Fiche indisponible');
    expect(liens(fixture)).toEqual(['Revenir aux usagers']);
  });
});
