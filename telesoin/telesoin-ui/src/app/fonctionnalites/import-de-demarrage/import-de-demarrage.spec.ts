import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Comptes, ImportDeDemarrage, Rapport } from './import-de-demarrage';

/** Import des dossiers de démarrage (critère 19.13, ADR-0128) : format, simulation, exécution, rapports. */
describe('Écran de l’import des dossiers de démarrage', () => {
  let fixture: ComponentFixture<ImportDeDemarrage>;
  let http: HttpTestingController;
  const racine = '/api/administration/import-de-demarrage';
  const comptes: Comptes = { lues: 3, nouveaux: 1, existants: 0, aTrancher: 1, refusees: 1, suivisOuverts: 1, suivisDejaOuverts: 0 };
  const rapport = (simulation: boolean): Rapport => ({
    identifiant: 'r-1',
    auteur: 'admin.demarrage',
    le: '2026-11-26T15:00:00Z',
    nomFichier: 'cohorte.csv',
    empreinte: 'ab12',
    simulation,
    comptes,
    lignes: [
      { numero: 2, issue: 'NOUVEL_USAGER', suivi: 'OUVERTURE', usager: 'u-1', raison: null, ecarts: [] },
      { numero: 3, issue: 'A_TRANCHER', suivi: 'AUCUN', usager: 'u-2', raison: 'La fiche du registre diffère du fichier.', ecarts: ['nom', 'dateDeNaissance', 'autre'] },
      { numero: 4, issue: 'REFUSEE', suivi: 'AUCUN', usager: null, raison: 'Date de naissance illisible.', ecarts: [] },
    ],
  });
  const resume = { identifiant: 'r-0', auteur: 'admin', le: '2026-11-20T15:00:00Z', nomFichier: 'premier.csv', empreinte: 'cd34', comptes };

  const page = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const texte = (): string => page().textContent ?? '';
  const bouton = (debut: string): HTMLButtonElement =>
    Array.from(page().querySelectorAll<HTMLButtonElement>('button')).find((un) => un.textContent!.trim().startsWith(debut))!;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function choisir(fichier: File | null): void {
    const champ = page().querySelector<HTMLInputElement>('#fichier-de-demarrage')!;
    Object.defineProperty(champ, 'files', { value: fichier ? [fichier] : [], configurable: true });
    champ.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  async function demarrer(rapports: object[] = [resume]): Promise<void> {
    TestBed.configureTestingModule({
      imports: [ImportDeDemarrage],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ImportDeDemarrage);
    fixture.detectChanges();
    expect(texte()).toContain('Chargement…');
    http.expectOne(urlApi(`${racine}/format`)).flush({
      colonnes: [
        { nom: 'nam', requise: true },
        { nom: 'telephone', requise: false },
        { nom: 'equipe', requise: false },
        { nom: 'inconnue', requise: false },
      ],
    });
    http.expectOne(urlApi(`${racine}/rapports`)).flush(rapports);
    await stabiliser();
  }

  afterEach(() => http.verify());

  it('documente les colonnes : requises, facultatives, requises avec un protocole', async () => {
    await demarrer();
    const lignes = Array.from(page().querySelectorAll('tbody')[0].querySelectorAll('tr')).map((tr) =>
      Array.from(tr.children).map((cellule) => cellule.textContent!.trim()).join(' ').trim(),
    );
    expect(lignes[0]).toContain('nam Oui Numéro d’assurance maladie');
    expect(lignes[1]).toContain('telephone Non Téléphone');
    expect(lignes[2]).toContain('equipe Si un protocole est donné');
    expect(lignes[3]).toBe('inconnue Non');
    expect(texte()).toContain('premier.csv');
    expect(texte()).toContain('3 lues · 1 nouvelles · 0 retrouvées · 1 à trancher · 1 refusées · 1 suivis ouverts');
  });

  it('simule le fichier choisi, montre les lignes à revoir, puis offre l’exécution', async () => {
    await demarrer([]);
    expect(texte()).toContain('Aucun import exécuté pour l’établissement.');
    expect(bouton('Simuler').disabled).toBeTrue();
    expect(bouton('Exécuter l’import').disabled).toBeTrue();

    const fichier = new File(['nam;nom'], 'cohorte.csv', { type: 'text/csv' });
    choisir(fichier);
    expect(texte()).toContain('Fichier choisi : cohorte.csv.');
    expect(bouton('Exécuter l’import').disabled).toBeTrue();
    bouton('Simuler').click();
    const requete = http.expectOne(urlApi(`${racine}/simulation`));
    expect(requete.request.method).toBe('POST');
    expect((requete.request.body as FormData).get('fichier')).toEqual(jasmine.any(File));
    requete.flush(rapport(true));
    await stabiliser();

    expect(texte()).toContain('Simulation de cohorte.csv — rien n’a été écrit');
    expect(texte()).toContain('Simulation terminée : 3 lignes, 1 refusées, 1 à trancher.');
    expect(texte()).toContain('Champs qui diffèrent : nom, date de naissance, autre.');
    expect(texte()).toContain('Date de naissance illisible.');
    expect(texte()).not.toContain('Télécharger le rapport (CSV)');
    const rangees = page().querySelectorAll('.rapport tbody tr');
    expect(rangees.length).toBe(2);
    const lien = page().querySelector<HTMLAnchorElement>('.rapport a')!;
    expect(lien.getAttribute('href')).toBe('/usagers/u-2/fiche');
    expect(lien.getAttribute('aria-label')).toBe('Ouvrir la fiche de la ligne 3');
    expect(bouton('Exécuter l’import').disabled).toBeFalse();
    expect(document.activeElement?.id).toBe('titre-rapport');
  });

  it('exécute, annonce le résultat et relit les imports; un autre fichier demande une nouvelle simulation', async () => {
    await demarrer([]);
    const notifications = TestBed.inject(Notifications);
    spyOn(notifications, 'succes');
    choisir(new File(['x'], 'cohorte.csv'));
    bouton('Simuler').click();
    http.expectOne(urlApi(`${racine}/simulation`)).flush(rapport(true));
    await stabiliser();

    bouton('Exécuter l’import').click();
    http.expectOne(urlApi(`${racine}/execution`)).flush(rapport(false));
    await stabiliser();
    http.expectOne(urlApi(`${racine}/rapports`)).flush([resume]);
    await stabiliser();

    expect(notifications.succes).toHaveBeenCalledWith('Import exécuté',
      '1 fiches nouvelles, 1 suivis ouverts, 1 lignes refusées, 1 à trancher.');
    expect(texte()).toContain('Import de cohorte.csv du');
    expect(texte()).toContain('par admin.demarrage');
    expect(bouton('Exécuter l’import').disabled).toBeTrue();

    choisir(null);
    expect(texte()).toContain('Aucun fichier choisi.');
    bouton('Fermer le rapport').click();
    fixture.detectChanges();
    expect(page().querySelector('.rapport')).toBeNull();
  });

  it('un fichier refusé par le serveur ne laisse aucun rapport ni n’ouvre l’exécution', async () => {
    await demarrer([]);
    choisir(new File(['x'], 'mauvais.csv'));
    bouton('Simuler').click();
    http.expectOne(urlApi(`${racine}/simulation`)).flush({ detail: 'colonne inconnue' }, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(page().querySelector('.rapport')).toBeNull();
    expect(bouton('Exécuter l’import').disabled).toBeTrue();
    const ecran = fixture.componentInstance as unknown as { executer(): Promise<void>; simuler(): Promise<void> };
    choisir(null);
    await ecran.simuler();
    await ecran.executer();
  });

  it('consulte un import exécuté, sans ligne à revoir; un rapport introuvable ne montre rien', async () => {
    await demarrer();
    bouton('Consulter').click();
    http.expectOne(urlApi(`${racine}/rapports/r-0`)).flush({ ...rapport(false), lignes: [rapport(false).lignes[0]] });
    await stabiliser();
    expect(texte()).toContain('Aucune ligne refusée ni à trancher.');
    expect(texte()).toContain('Lignes lues');
    expect(bouton('Consulter').getAttribute('aria-label')).toContain('Consulter le rapport du');

    bouton('Fermer le rapport').click();
    bouton('Consulter').click();
    http.expectOne(urlApi(`${racine}/rapports/r-0`)).flush(null, { status: 404, statusText: 'Introuvable' });
    await stabiliser();
    expect(page().querySelector('.rapport')).toBeNull();
  });

  it('télécharge le gabarit et les rapports sous le nom que donne le serveur', async () => {
    await demarrer();
    const clic = spyOn(HTMLAnchorElement.prototype, 'click');
    spyOn(URL, 'createObjectURL').and.returnValue('blob:gabarit');
    spyOn(URL, 'revokeObjectURL');

    bouton('Télécharger le gabarit').click();
    http.expectOne(urlApi(`${racine}/gabarit`)).flush(new Blob(['nam']), {
      headers: { 'Content-Disposition': 'attachment; filename="gabarit-import-de-demarrage.csv"' },
    });
    await stabiliser();
    expect(clic).toHaveBeenCalled();
    expect(texte()).toContain('Gabarit téléchargé : gabarit-import-de-demarrage.csv.');

    bouton('CSV').click();
    http.expectOne(urlApi(`${racine}/rapports/r-0/csv`)).flush(new Blob(['ligne']));
    await stabiliser();
    expect(texte()).toContain('Rapport téléchargé : rapport-import-de-demarrage-r-0.csv.');

    bouton('CSV').click();
    http.expectOne(urlApi(`${racine}/rapports/r-0/csv`)).flush(null, { status: 403, statusText: 'Refus' });
    await stabiliser();
    expect(URL.revokeObjectURL).toHaveBeenCalledTimes(2);
  });

  it('sans le format ni les rapports, l’écran reste utilisable', async () => {
    TestBed.configureTestingModule({
      imports: [ImportDeDemarrage],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ImportDeDemarrage);
    fixture.detectChanges();
    http.expectOne(urlApi(`${racine}/format`)).flush(null, { status: 403, statusText: 'Refus' });
    http.expectOne(urlApi(`${racine}/rapports`)).flush(null, { status: 403, statusText: 'Refus' });
    await stabiliser();
    expect(page().querySelectorAll('tbody tr').length).toBe(0);
    expect(texte()).toContain('Aucun import exécuté pour l’établissement.');
  });

  it('le rapport exécuté affiché se télécharge depuis son panneau', async () => {
    await demarrer([]);
    choisir(new File(['x'], 'cohorte.csv'));
    bouton('Simuler').click();
    http.expectOne(urlApi(`${racine}/simulation`)).flush(rapport(true));
    await stabiliser();
    bouton('Exécuter l’import').click();
    http.expectOne(urlApi(`${racine}/execution`)).flush(rapport(false));
    await stabiliser();
    http.expectOne(urlApi(`${racine}/rapports`)).flush([]);
    await stabiliser();
    spyOn(HTMLAnchorElement.prototype, 'click');
    spyOn(URL, 'createObjectURL').and.returnValue('blob:rapport');
    bouton('Télécharger le rapport (CSV)').click();
    http.expectOne(urlApi(`${racine}/rapports/r-1/csv`)).flush(new Blob(['ligne']), {
      headers: { 'Content-Disposition': 'attachment; filename="rapport-r-1.csv"' },
    });
    await stabiliser();
    expect(texte()).toContain('Rapport téléchargé : rapport-r-1.csv.');
  });
});
