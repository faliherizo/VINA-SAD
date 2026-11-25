import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Journal, VueAncrages, VueIntegrite } from './journal';

/** Journal des accès (FONC-S02) : actes, intégrité de la chaîne d'empreintes, export de la période. */
describe('Écran du journal', () => {
  let fixture: ComponentFixture<Journal>;
  let http: HttpTestingController;
  let ecran: Record<string, (...args: never[]) => unknown>;

  const journal = urlApi('/api/utilisation/journal');
  const integrite = urlApi('/api/utilisation/journal/integrite');
  const exportation = urlApi('/api/utilisation/journal/export');
  const ancrages = urlApi('/api/utilisation/journal/ancrages');
  const page = {
    elements: [
      { survenuA: '2026-11-17T14:02:11Z', auteur: 'inf.tremblay', roles: ['ROLE_TS_INTERVENANT'], acte: 'CONSULTER_DOSSIER',
        libelleActe: 'Consultation d’un dossier', usager: '44444444-4444-4444-8444-444444444444', reussi: false,
        dureeMillisecondes: 4, parLaPlateforme: false },
      { survenuA: '2026-11-17T14:10:00Z', auteur: 'exploitation', roles: ['ROLE_TS_SUPER_ADMIN'], acte: 'ADMINISTRER_LES_MODULES',
        libelleActe: 'Activation ou désactivation d’un module', usager: null, reussi: true, dureeMillisecondes: 9,
        parLaPlateforme: true, precision: 'Archive chiffrée OpenPGP pour la clé ABCD' },
    ],
    numeroPage: 0, taillePage: 25, total: 2,
  };
  const intacte: VueIntegrite = { integre: true, entreesVerifiees: 1284, entreesAnterieures: 0, empreinteDeTete: 'ab'.repeat(32), rupture: null };

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  async function repondre(vue: VueIntegrite | null): Promise<void> {
    await fixture.whenStable();
    http.match((r) => r.url === journal).forEach((r) => r.flush(page));
    http.match(integrite).forEach((r) => (vue ? r.flush(vue) : r.flush(null, { status: 500, statusText: 'Erreur' })));
    await stabiliser();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent?.replace(/\s+/g, ' ') ?? '';
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [Journal], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Journal);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('annonce la vérification en cours, puis l’intégrité vérifiée et l’empreinte de tête', async () => {
    expect(texte()).toContain("Vérification de la chaîne d'empreintes en cours");
    await repondre(intacte);

    expect(texte()).toContain('Vérifiée');
    expect(texte()).toContain('1284 entrée(s) scellée(s) vérifiée(s)');
    expect(texte()).toContain('ab'.repeat(32));
    expect(texte()).not.toContain('antérieure(s) au scellement');
    expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')).toBeNull();
  });

  async function confronter(vue: VueAncrages | null): Promise<HTMLElement> {
    await repondre(intacte);
    (fixture.nativeElement as HTMLElement).querySelectorAll('button').forEach((bouton) => {
      if (bouton.textContent?.includes('Confronter aux témoins')) {
        bouton.click();
      }
    });
    await stabiliser();
    expect(texte()).toContain('Confrontation aux témoins en cours');
    http.expectOne(ancrages).flush(vue, vue ? undefined : { status: 503, statusText: 'Indisponible' });
    await stabiliser();
    return fixture.nativeElement as HTMLElement;
  }

  const sansTemoin = { temoinsDeTete: 0, temoinsDEpuration: 0, dernierRang: 0, ecarts: [] };

  it('confronte sur demande : des témoins concordants sont annoncés avec leur nombre et leur rang', async () => {
    const ecranRendu = await confronter({ etat: 'CONCORDANT', temoinsDeTete: 3, temoinsDEpuration: 1, dernierRang: 1284, ecarts: [] });

    expect(texte()).toContain('Concordants');
    expect(texte()).toContain('3 témoin(s) de tête et 1 d’épuration, jusqu’au rang 1284');
    expect(ecranRendu.querySelector('[role="alert"]')).toBeNull();
  });

  it('des témoins discordants sont une alerte qui nomme chaque rang et son motif', async () => {
    const ecranRendu = await confronter({ etat: 'DISCORDANT', temoinsDeTete: 2, temoinsDEpuration: 0, dernierRang: 9,
      ecarts: [{ rang: 9, motif: 'ENTREES_DISPARUES', libelle: 'Des entrées ont disparu.' }] });

    const alerte = ecranRendu.querySelector('[role="alert"]')!;
    expect(alerte.textContent).toContain('Discordants');
    expect(alerte.textContent).toContain('Rang 9 : Des entrées ont disparu.');
  });

  for (const [etat, attendu] of [
    ['NON_CONFIGURE', 'Aucun coffre des témoins'],
    ['INJOIGNABLE', 'Le coffre des témoins ne répond pas'],
    ['AUCUN_TEMOIN', 'Aucun témoin n'],
  ] as const) {
    it(`l'état ${etat} se dit sans passer pour une preuve`, async () => {
      await confronter({ etat, ...sansTemoin });
      expect(texte()).toContain(attendu);
    });
  }

  it('une confrontation impossible le dit', async () => {
    await confronter(null);
    expect(texte()).toContain("La confrontation n'a pas pu être faite.");
  });

  it('signale une chaîne rompue à son entrée, avec sa date, son motif, et les entrées antérieures', async () => {
    await repondre({
      integre: false, entreesVerifiees: 41, entreesAnterieures: 7, empreinteDeTete: 'cd'.repeat(32),
      rupture: { rang: 42, motif: 'CONTENU_ALTERE', libelleMotif: 'Le contenu de l’entrée ne correspond plus à son empreinte.', survenuA: '2026-11-17T14:02:11Z' },
    });

    const alerte = (fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')!;
    expect(alerte.textContent).toContain('Rompue à l\'entrée n° 42, du 2026-11-17');
    expect(alerte.textContent).toContain('ne correspond plus à son empreinte');
    expect(alerte.textContent).toContain('Les 41 entrée(s) qui la précèdent sont intactes');
    expect(texte()).toContain('7 entrée(s) antérieure(s) au scellement');
  });

  it('une fin tronquée est signalée sans date', async () => {
    await repondre({
      integre: false, entreesVerifiees: 3, entreesAnterieures: 0, empreinteDeTete: 'ef'.repeat(32),
      rupture: { rang: 4, motif: 'FIN_TRONQUEE', libelleMotif: 'Les dernières entrées du journal manquent.', survenuA: null },
    });

    expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')!.textContent).toContain('n° 4.');
  });

  it('dit quand la vérification n’a pas pu être faite, et la relance sur demande', async () => {
    await repondre(null);
    expect(texte()).toContain('La vérification n\'a pas pu être faite');

    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('.relancer')!.click();
    await repondre(intacte);
    expect(texte()).toContain('Vérifiée');
  });

  it('marque l’acte de la plateforme et le refus', async () => {
    await repondre(intacte);

    const lignes = (fixture.nativeElement as HTMLElement).querySelectorAll('tbody tr');
    expect(lignes[0].textContent).toContain('Refusé');
    expect(lignes[0].textContent).not.toContain('Plateforme');
    expect(lignes[1].textContent).toContain('Plateforme');
    expect(lignes[0].querySelector('.precision-de-l-acte')).toBeNull();
    expect(lignes[1].querySelector('.precision-de-l-acte')!.textContent).toContain('pour la clé ABCD');
  });

  it('exporte la période choisie, enregistre le fichier et le dit', async () => {
    await repondre(intacte);
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const creer = spyOn(URL, 'createObjectURL').and.returnValue('blob:journal');
    const revoquer = spyOn(URL, 'revokeObjectURL');
    const cliquer = spyOn(HTMLAnchorElement.prototype, 'click');
    (ecran['du'] as unknown as { set(v: string): void }).set('2026-11-01');
    (ecran['au'] as unknown as { set(v: string): void }).set('2026-11-17');

    const enCours = ecran['exporter']() as Promise<void>;
    fixture.detectChanges();
    expect(texte()).toContain('Export en cours…');
    const requete = http.expectOne((r) => r.url === exportation);
    expect(requete.request.params.get('du')).toBe('2026-11-01');
    expect(requete.request.params.get('au')).toBe('2026-11-17');
    expect(requete.request.responseType).toBe('blob');
    requete.flush(new Blob(['survenu_a;auteur\r\n'], { type: 'text/csv' }));
    await enCours;
    fixture.detectChanges();

    expect(creer).toHaveBeenCalled();
    expect(cliquer).toHaveBeenCalled();
    expect((cliquer.calls.mostRecent().object as HTMLAnchorElement).download).toBe('journal-du-2026-11-01-au-2026-11-17.csv');
    expect(revoquer).toHaveBeenCalledWith('blob:journal');
    expect(succes).toHaveBeenCalled();
    expect(texte()).toContain('Exporter la période (CSV)');
  });

  it('sans période, exporte les derniers jours sous un nom simple; un échec rend le bouton', async () => {
    await repondre(intacte);
    spyOn(URL, 'createObjectURL').and.returnValue('blob:journal');
    spyOn(URL, 'revokeObjectURL');
    const cliquer = spyOn(HTMLAnchorElement.prototype, 'click');

    const reussi = ecran['exporter']() as Promise<void>;
    const requete = http.expectOne((r) => r.url === exportation);
    expect(requete.request.params.keys()).toEqual([]);
    requete.flush(new Blob(['x']));
    await reussi;
    expect((cliquer.calls.mostRecent().object as HTMLAnchorElement).download).toBe('journal.csv');

    const echoue = ecran['exporter']() as Promise<void>;
    http.expectOne((r) => r.url === exportation).flush(new Blob(), { status: 403, statusText: 'Interdit' });
    await echoue;
    fixture.detectChanges();
    expect(texte()).toContain('Exporter la période (CSV)');
  });

  it('transmet la période à l’affichage et pagine', async () => {
    await repondre(intacte);
    (ecran['du'] as unknown as { set(v: string): void }).set('2026-11-01');
    ecran['afficher'](new Event('submit') as never);
    const requete = http.expectOne((r) => r.url === journal);
    expect(requete.request.params.get('du')).toBe('2026-11-01');
    expect(requete.request.params.get('au')).toBeNull();
    expect(requete.request.params.get('page')).toBe('0');
    requete.flush({ ...page, total: 60 });
    await stabiliser();
    expect(ecran['aUneSuite']()).toBeTrue();

    ecran['allerA'](1 as never);
    http.expectOne((r) => r.url === journal && r.params.get('page') === '1').flush({ ...page, numeroPage: 1, total: 60 });
    await stabiliser();
    expect(texte()).toContain('Page 2 — 60 acte(s)');
  });
});
