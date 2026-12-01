import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ImportsRsipa } from './imports-rsipa';
import { FormatRsipa, RapportRsipa, VersionDuFormat } from './service-imports-rsipa';

/**
 * Addenda 1, Q13 (ADR-0177) : l'écran des évaluations du RSIPA — choisir l'export, l'essayer à blanc ligne par ligne,
 * trancher les ambiguïtés, verser; décrire le format en versions. Rien ne se devine, rien ne se recalcule.
 */
describe('Évaluations du RSIPA — import d’un fichier CSV', () => {
  let http: HttpTestingController;
  let succes: jasmine.Spy;

  const FORMAT = urlApi('/api/registre-usagers/rsipa/format');
  const ESSAIS = urlApi('/api/registre-usagers/rsipa/essais');
  const VERSEMENTS = urlApi('/api/registre-usagers/rsipa/versements');
  const GABARIT: VersionDuFormat = {
    version: 0, gabarit: true, encodage: 'UTF_8', separateur: 'POINT_VIRGULE', dates: 'AAAA_MM_JJ',
    systemeSource: 'RSIPA', colonnes: { NAM: 'NAM', IDENTIFIANT_SOURCE: 'NO_USAGER_RSIPA', DATE_EVALUATION: 'DATE_EVALUATION',
      PROFIL_ISO_SMAF: 'PROFIL_ISO_SMAF' },
  };
  const CHAMPS = (['NAM', 'IDENTIFIANT_SOURCE', 'NOM', 'DATE_EVALUATION', 'PROFIL_ISO_SMAF', 'SCORE_SMAF',
    'TYPE_EVALUATION', 'NUMERO_EVALUATION', 'SOMMAIRE_OEMC'] as const)
    .map((champ) => ({ champ, obligatoire: champ === 'DATE_EVALUATION' || champ === 'PROFIL_ISO_SMAF' }));
  const VIERGE: FormatRsipa = { enVigueur: GABARIT, versions: [], champs: CHAMPS };
  const LOUISE = { identifiant: 'u-louise', nom: 'Tremblay', prenom: 'Louise', naissance: '1948-03-12' };
  const MARC = { identifiant: 'u-marc', nom: 'Gagnon', prenom: 'Marc', naissance: '1952-06-15' };
  const RAPPORT: RapportRsipa = {
    nomDuFichier: 'export-rsipa.csv', empreinteDuFichier: 'e', versionDuFormat: 0,
    comptes: { lignes: 4, aVerser: 1, dejaVersees: 1, ambigues: 1, rejetees: 1, versees: 0 },
    lignes: [
      { numero: 2, issue: 'A_VERSER', usager: LOUISE, candidats: [], evaluation: { evalueeLe: '2026-11-03', profil: 7,
        score: -38.5, type: 'Réévaluation' }, versee: false },
      { numero: 3, issue: 'AMBIGUE', motif: 'IDENTIFIANTS_DISCORDANTS', candidats: [LOUISE, MARC],
        evaluation: { evalueeLe: '2026-10-01', profil: 9 }, versee: false },
      { numero: 4, issue: 'DEJA_VERSEE', candidats: [], evaluation: { evalueeLe: '2026-09-01', profil: 5 }, versee: false },
      { numero: 5, issue: 'REJETEE', motif: 'PROFIL_INVALIDE', candidats: [], versee: false },
    ],
  };

  function page(fixture: ComponentFixture<ImportsRsipa>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function bouton(fixture: ComponentFixture<ImportsRsipa>, texte: string): HTMLButtonElement | undefined {
    return [...page(fixture).querySelectorAll('button')].find((un) => un.textContent?.trim() === texte);
  }

  async function stable(fixture: ComponentFixture<ImportsRsipa>): Promise<void> {
    await fixture.whenStable();
    fixture.detectChanges();
  }

  async function monter(format: FormatRsipa | null = VIERGE): Promise<ComponentFixture<ImportsRsipa>> {
    const fixture = TestBed.createComponent(ImportsRsipa);
    fixture.detectChanges();
    const requete = http.expectOne(FORMAT);
    if (format) {
      requete.flush(format);
    } else {
      requete.flush('refus', { status: 503, statusText: 'Service Unavailable' });
    }
    await stable(fixture);
    return fixture;
  }

  async function choisir(fixture: ComponentFixture<ImportsRsipa>, fichier: File | null): Promise<void> {
    const champ = page(fixture).querySelector<HTMLInputElement>('#rsipa-fichier')!;
    const transfert = new DataTransfer();
    if (fichier) {
      transfert.items.add(fichier);
    }
    champ.files = transfert.files;
    champ.dispatchEvent(new Event('change'));
    // La lecture des octets est asynchrone : on attend que le bouton d'essai dise le fichier prêt, ou non.
    const pret = !!fichier && fichier.size <= 2 * 1024 * 1024;
    for (let tour = 0; tour < 100 && bouton(fixture, 'Essayer à blanc')!.disabled === pret; tour += 1) {
      await new Promise((fin) => setTimeout(fin, 10));
      await stable(fixture);
    }
    await stable(fixture);
  }

  async function essayer(fixture: ComponentFixture<ImportsRsipa>, rapport: RapportRsipa | null = RAPPORT): Promise<void> {
    bouton(fixture, 'Essayer à blanc')!.click();
    const requete = http.expectOne(ESSAIS);
    expect(requete.request.body).toEqual({ nom: 'export-rsipa.csv', contenu: btoa('NAM;DATE') });
    if (rapport) {
      requete.flush(rapport);
    } else {
      requete.flush({ detail: 'refus' }, { status: 422, statusText: 'Unprocessable Entity' });
    }
    await stable(fixture);
  }

  const EXPORT = new File(['NAM;DATE'], 'export-rsipa.csv', { type: 'text/csv' });

  beforeEach(() => {
    succes = jasmine.createSpy('succes');
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: Notifications, useValue: { succes } }],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('montre le format en vigueur : le gabarit d’hypothèse, à confirmer, et les colonnes non lues', async () => {
    const fixture = await monter();
    const texte = page(fixture).textContent ?? '';

    expect(texte).toContain('le gabarit d’hypothèse livré, à confirmer avec l’organisme');
    expect(texte).toContain('Gabarit d’hypothèse (version 0, à confirmer avec l’organisme)');
    expect(texte).toContain('Point-virgule');
    expect(texte).toContain('NO_USAGER_RSIPA');
    expect(texte).toContain('non lue');
    expect(bouton(fixture, 'Essayer à blanc')!.disabled).withContext('sans fichier').toBeTrue();
    expect(page(fixture).querySelector('#titre-versions-rsipa')).toBeNull();
  });

  it('un format illisible se dit; on ne peut pas le décrire', async () => {
    const fixture = await monter(null);

    expect(page(fixture).textContent).toContain('Le format ne peut pas être lu pour le moment.');
    expect(bouton(fixture, 'Décrire le format')).toBeUndefined();
  });

  it('essaie à blanc : chaque ligne dit son issue, son usager, son motif; l’ambiguë attend une décision', async () => {
    const fixture = await monter();
    await choisir(fixture, EXPORT);
    await essayer(fixture);

    const texte = page(fixture).textContent ?? '';
    expect(texte).toContain('Compte rendu de « export-rsipa.csv »');
    expect(texte).toContain('4 ligne(s) : 1 à verser, 1 déjà versée(s), 1 ambiguë(s), 1 rejetée(s).');
    const lignes = [...page(fixture).querySelectorAll('.lignes > li')].map((li) => li.textContent ?? '');
    expect(lignes[0]).toContain('À verser');
    expect(lignes[0]).toContain('Usager : Tremblay, Louise');
    expect(lignes[0]).toContain('Profil 7');
    expect(lignes[1]).toContain('Ambiguë : à trancher');
    expect(lignes[1]).toContain('Le NAM et l’identifiant RSIPA ne désignent pas le même usager.');
    expect(lignes[2]).toContain('Déjà versée');
    expect(lignes[3]).toContain('Le profil ISO-SMAF n’est pas un entier de 1 à 14.');
    const decision = page(fixture).querySelector<HTMLSelectElement>('#decision-3')!;
    expect(decision.labels?.[0]?.textContent).toContain('Usager pour la ligne 3');
    expect([...decision.options].map((option) => option.textContent?.trim())).toEqual(['Ne pas verser',
      jasmine.stringContaining('Tremblay, Louise'), jasmine.stringContaining('Gagnon, Marc')]);
  });

  it('verse la ligne sûre et la ligne tranchée, puis le dit', async () => {
    const fixture = await monter();
    await choisir(fixture, EXPORT);
    await essayer(fixture);
    const decision = page(fixture).querySelector<HTMLSelectElement>('#decision-3')!;
    decision.value = 'u-marc';
    decision.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    bouton(fixture, 'Verser aux dossiers')!.click();
    const requete = http.expectOne(VERSEMENTS);
    expect(requete.request.body).toEqual({ nom: 'export-rsipa.csv', contenu: btoa('NAM;DATE'),
      decisions: [{ ligne: 3, usager: 'u-marc' }] });
    requete.flush({ ...RAPPORT, comptes: { ...RAPPORT.comptes, versees: 2 },
      lignes: RAPPORT.lignes.map((ligne) => ({ ...ligne, versee: ligne.numero <= 3 })) });
    await stable(fixture);

    expect(succes).toHaveBeenCalledWith('2 évaluation(s) versée(s) aux dossiers.');
    expect(page(fixture).textContent).toContain('2 évaluation(s) versée(s) aux dossiers.');
    expect(page(fixture).querySelectorAll('.lignes .ts-badge--succes').length).toBeGreaterThanOrEqual(2);
    expect(page(fixture).querySelector('#decision-3')).withContext('plus rien à trancher').toBeNull();
    expect(bouton(fixture, 'Verser aux dossiers')).toBeUndefined();
  });

  it('rien à verser : le bouton reste désactivé tant qu’aucune ligne n’est tranchée; un refus garde l’écran', async () => {
    const fixture = await monter();
    await choisir(fixture, EXPORT);
    await essayer(fixture, { ...RAPPORT, comptes: { ...RAPPORT.comptes, aVerser: 0 },
      lignes: RAPPORT.lignes.slice(1) });
    expect(bouton(fixture, 'Verser aux dossiers')!.disabled).toBeTrue();

    const decision = page(fixture).querySelector<HTMLSelectElement>('#decision-3')!;
    decision.value = 'u-louise';
    decision.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(bouton(fixture, 'Verser aux dossiers')!.disabled).toBeFalse();
    bouton(fixture, 'Verser aux dossiers')!.click();
    http.expectOne(VERSEMENTS).flush({ detail: 'refus' }, { status: 422, statusText: 'Unprocessable Entity' });
    await stable(fixture);

    expect(succes).not.toHaveBeenCalled();
    expect(bouton(fixture, 'Verser aux dossiers')).withContext('toujours offert').toBeDefined();
  });

  it('un essai refusé ne montre aucun compte rendu; un nouveau fichier efface l’ancien', async () => {
    const fixture = await monter();
    await choisir(fixture, EXPORT);
    await essayer(fixture, null);
    expect(page(fixture).textContent).not.toContain('Compte rendu');

    await essayer(fixture);
    expect(page(fixture).textContent).toContain('Compte rendu');
    await choisir(fixture, null);
    expect(page(fixture).textContent).not.toContain('Compte rendu');
    expect(bouton(fixture, 'Essayer à blanc')!.disabled).toBeTrue();
  });

  it('un fichier de plus de 2 Mio est refusé avant d’être lu', async () => {
    const fixture = await monter();
    await choisir(fixture, new File([new Uint8Array(2 * 1024 * 1024 + 1)], 'gros.csv'));

    expect(page(fixture).querySelector('[role="alert"]')?.textContent).toContain('dépasse 2 Mio');
    expect(bouton(fixture, 'Essayer à blanc')!.disabled).toBeTrue();
  });

  it('décrit une version du format : exige l’essentiel, puis l’enregistre et l’annonce', async () => {
    const fixture = await monter();
    bouton(fixture, 'Décrire le format')!.click();
    fixture.detectChanges();
    await stable(fixture);
    expect(bouton(fixture, 'Décrire le format')).withContext('le formulaire le remplace').toBeUndefined();

    bouton(fixture, 'Enregistrer la version')!.click();
    await stable(fixture);
    expect(page(fixture).querySelector('#erreur-format-rsipa')?.textContent).toContain('Indiquez le système source');

    const motif = page(fixture).querySelector<HTMLTextAreaElement>('#format-motif')!;
    motif.value = 'Export réel';
    motif.dispatchEvent(new Event('input'));
    const separateur = page(fixture).querySelector<HTMLSelectElement>('#format-separateur')!;
    separateur.value = 'VIRGULE';
    separateur.dispatchEvent(new Event('change'));
    await stable(fixture);
    bouton(fixture, 'Enregistrer la version')!.click();
    const requete = http.expectOne((un) => un.url === FORMAT && un.method === 'POST');
    expect(requete.request.body.separateur).toBe('VIRGULE');
    expect(requete.request.body.motif).toBe('Export réel');
    const version: VersionDuFormat = { ...GABARIT, version: 1, gabarit: false, separateur: 'VIRGULE',
      motif: 'Export réel', declarePar: 'agent.accueil', declareLe: '2026-12-01T15:00:00Z' };
    requete.flush({ enVigueur: version, versions: [version], champs: CHAMPS });
    await stable(fixture);

    expect(succes).toHaveBeenCalledWith('Version 1 du format enregistrée.');
    const texte = page(fixture).textContent ?? '';
    expect(texte).toContain('Format en vigueur : Version 1');
    expect(texte).toContain('Version 1 — Export réel (par agent.accueil le');
    expect(texte).toContain('selon la version 1 du format');
  });

  it('une version sans identifiant fiable n’est pas envoyée; annuler ferme; un refus garde le formulaire', async () => {
    const fixture = await monter();
    bouton(fixture, 'Décrire le format')!.click();
    await stable(fixture);
    for (const [id, valeur] of [['#colonne-NAM', ''], ['#colonne-IDENTIFIANT_SOURCE', ''], ['#format-motif', 'm']]) {
      const champ = page(fixture).querySelector<HTMLInputElement>(id)!;
      champ.value = valeur;
      champ.dispatchEvent(new Event('input'));
    }
    await stable(fixture);
    bouton(fixture, 'Enregistrer la version')!.click();
    await stable(fixture);
    expect(page(fixture).querySelector('#erreur-format-rsipa')).not.toBeNull();

    const nam = page(fixture).querySelector<HTMLInputElement>('#colonne-NAM')!;
    nam.value = 'NAM';
    nam.dispatchEvent(new Event('input'));
    await stable(fixture);
    bouton(fixture, 'Enregistrer la version')!.click();
    http.expectOne((un) => un.url === FORMAT && un.method === 'POST')
      .flush({ detail: 'refus' }, { status: 422, statusText: 'Unprocessable Entity' });
    await stable(fixture);
    expect(bouton(fixture, 'Enregistrer la version')).withContext('le formulaire reste').toBeDefined();

    bouton(fixture, 'Annuler')!.click();
    await stable(fixture);
    expect(bouton(fixture, 'Enregistrer la version')).toBeUndefined();
    expect(bouton(fixture, 'Décrire le format')).toBeDefined();
  });
});
