import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { FormatsDeFactures } from './formats-de-factures';
import { DescriptionDeFormat, VueFormats, VueVersion } from './modele-de-format';

/** Formats d'import des factures (critère 9.1, ADR-0110) : décrire, essayer, mettre en vigueur, rétablir. */
describe('Formats des factures', () => {
  let fixture: ComponentFixture<FormatsDeFactures>;
  let http: HttpTestingController;
  const adresse = urlApi('/api/facturation/formats');
  const partenaire = { identifiant: 'p-1', fiche: { nom: 'EÉSAD de la Côte' } };
  const livre: DescriptionDeFormat = { encodage: 'UTF_8', separateur: 'POINT_VIRGULE', guillemets: false, entete: true,
    ignoreesDebut: 0, ignoreesFin: 0, ignoreesPrefixe: '', colonnes: [
      { champ: 'NAM', nom: 'nam', position: null }, { champ: 'DATE', nom: 'date', position: null },
      { champ: 'SERVICE', nom: 'service', position: null }, { champ: 'QUANTITE', nom: 'quantite', position: null },
      { champ: 'MONTANT', nom: 'montant', position: null }],
    date: 'AAAA-MM-JJ', decimale: 'POINT_OU_VIRGULE', milliers: 'AUCUN', dollarTolere: false, montant: 'DOLLARS',
    quantite: 'CELLE_DU_TARIF', unites: {}, services: {}, prestataires: {} };
  const version = (plus: Partial<VueVersion>): VueVersion => ({ identifiant: 'v-1', prestataire: 'p-1', numero: 1,
    nom: 'Minutes', description: { ...livre, unites: { H: 'HEURE' }, services: { A1: 'AIDE' },
      prestataires: { 'E-77': 'p-1', 'E-78': 'p-inconnu' } }, creePar: 'pil', creeLe: '2027-03-10T15:00:00Z',
    essayee: false, enVigueur: false, ...plus });
  const formats = (versions: VueVersion[]): VueFormats => ({ livre, versions, historique: [
    { prestataire: 'p-1', nom: 'Minutes', numero: 1, motif: 'Reçu', par: 'pil', le: '2027-03-10T15:00:00Z' },
    { motif: 'Retour', par: 'pil', le: '2027-03-09T15:00:00Z' }] });

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 5));
    fixture.detectChanges();
  }

  function saisir(selecteur: string, valeur: string, evenement = 'input'): void {
    const champ = racine().querySelector<HTMLInputElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(evenement));
    fixture.detectChanges();
  }

  function bouton(nom: string): HTMLButtonElement {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button'))
      .find((b) => (b.getAttribute('aria-label') ?? b.textContent ?? '').trim().startsWith(nom))!;
  }

  function cliquer(nom: string): void {
    bouton(nom).click();
    fixture.detectChanges();
  }

  async function deposer(contenu: BlobPart): Promise<void> {
    const transfert = new DataTransfer();
    transfert.items.add(new File([contenu], 'f.csv'));
    const champ = racine().querySelector<HTMLInputElement>('#essai-fichier')!;
    champ.files = transfert.files;
    // La lecture du fichier dure ce qu'elle dure : l'attendre elle-même, non un délai.
    const ecran = fixture.componentInstance as unknown as { lireLeFichier(fichiers: FileList | null): Promise<void> };
    const lecture = ecran.lireLeFichier.bind(ecran);
    let lu: Promise<void> | undefined;
    ecran.lireLeFichier = (fichiers) => (lu = lecture(fichiers));
    champ.dispatchEvent(new Event('change'));
    await lu;
    ecran.lireLeFichier = lecture;
    await stabiliser();
  }

  async function ouvrirLEcran(reponse: VueFormats): Promise<void> {
    http.expectOne(urlApi('/api/partenaires')).flush([partenaire]);
    await stabiliser();
    http.expectOne(adresse).flush(reponse);
    await stabiliser();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [FormatsDeFactures], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(FormatsDeFactures);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('sans format décrit, le livré fait foi; une version se décrit à partir de lui', async () => {
    await ouvrirLEcran({ livre, versions: [], historique: [] });
    expect(racine().textContent).toContain('Aucun format décrit');
    expect(racine().textContent).toContain('Aucun changement');
    expect(bouton('Enregistrer la version').disabled).toBeTrue();
    saisir('#format-nom', ' Minutes ');
    saisir('#format-portee', 'p-1', 'change');
    saisir('#format-separateur', 'BARRE_VERTICALE', 'change');
    saisir('#format-quantite', 'MINUTE', 'change');
    saisir('#format-ignoreesFin', '1');
    saisir('#format-prefixe', '#');
    saisir('#format-date', 'JJ/MM/AAAA');
    saisir('#format-colonne-NAM', '1');
    saisir('#format-colonne-UNITE', 'unité');
    saisir('#format-codes-services', 'A1 = AIDE');
    saisir('#format-codes-unites', 'H = heure');
    saisir('#format-codes-prestataires', 'E-77 = EÉSAD de la Côte');
    racine().querySelectorAll<HTMLInputElement>('input[type="checkbox"]').forEach((c) => c.click());
    cliquer('Enregistrer la version');
    const requete = http.expectOne({ url: adresse, method: 'POST' });
    expect(requete.request.body).toEqual({ nom: 'Minutes', prestataire: 'p-1', description: { ...livre,
      separateur: 'BARRE_VERTICALE', quantite: 'MINUTE', ignoreesFin: 1, ignoreesPrefixe: '#', date: 'JJ/MM/AAAA',
      entete: false, guillemets: true, dollarTolere: true, unites: { H: 'HEURE' }, services: { A1: 'AIDE' },
      prestataires: { 'E-77': 'p-1' }, colonnes: [{ champ: 'NAM', nom: null, position: 1 }, ...livre.colonnes.slice(1),
        { champ: 'UNITE', nom: 'unité', position: null }] } });
    requete.flush(version({}));
    await stabiliser();
    http.expectOne(adresse).flush(formats([version({})]));
    await stabiliser();
    expect(racine().textContent).toContain('Minutes, version 1 — EÉSAD de la Côte');
    expect(racine().textContent).toContain('À essayer');
    expect(bouton('Mettre en vigueur').disabled).toBeTrue();
  });

  it('une correspondance illisible est dite, rien n’est envoyé; un refus du serveur laisse la saisie', async () => {
    await ouvrirLEcran({ livre, versions: [], historique: [] });
    saisir('#format-nom', 'x');
    saisir('#format-codes-services', 'A1 =');
    saisir('#format-codes-unites', 'H = siècle');
    saisir('#format-codes-prestataires', 'E = Inconnu');
    cliquer('Enregistrer la version');
    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('A1 = ; H = siècle ; E = Inconnu');
    ['services', 'unites', 'prestataires'].forEach((table) => saisir(`#format-codes-${table}`, ''));
    cliquer('Enregistrer la version');
    http.expectOne({ url: adresse, method: 'POST' }).flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector<HTMLInputElement>('#format-nom')!.value).toBe('x');
    expect(racine().querySelector('[role="alert"]')).toBeNull();
  });

  it('essaie à blanc une version pour tous : le prestataire est demandé, le bilan et les lignes fautives sont dits', async () => {
    await ouvrirLEcran(formats([version({ prestataire: undefined })]));
    expect(racine().textContent).toContain('Minutes, version 1 — tous les prestataires');
    cliquer('Essayer à blanc');
    saisir('#essai-prestataire', 'p-1', 'change');
    await deposer(new Uint8Array(2 * 1024 * 1024 + 1));
    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('2 Mio');
    expect(bouton('Lancer l’essai').disabled).toBeTrue();
    await deposer('a|b');
    cliquer('Lancer l’essai');
    const requete = http.expectOne(`${adresse}/v-1/essais`);
    expect(requete.request.body).toEqual({ prestataire: 'p-1', fichier: btoa('a|b') });
    requete.flush({ reussi: false, lignesLues: 1, montantEnCents: 5250, servicesInconnus: ['REPAS'],
      erreurs: ['Ligne 2 : date illisible'], apercu: [{ numero: 1, nam: 'TREL48531216', jour: '2027-03-02', service: 'REPAS',
        quantite: '1.5', montantEnCents: 5250 }] });
    await stabiliser();
    http.expectOne(adresse).flush(formats([version({ prestataire: undefined })]));
    await stabiliser();
    expect(racine().textContent).toContain('Essai en échec : 1 ligne(s)');
    expect(racine().textContent).toContain('Ligne 2 : date illisible');
    expect(racine().textContent).toContain('REPAS');
    expect(racine().querySelector('tbody')!.textContent).toContain('52,50');
    cliquer('Lancer l’essai');
    http.expectOne(`${adresse}/v-1/essais`).flush({}, { status: 500, statusText: 'Erreur' });
    await stabiliser();
    expect(racine().querySelector('table')).toBeNull();
    cliquer('Essayer à blanc');
    expect(racine().querySelector('#essai-fichier')).toBeNull();
  });

  it('un essai réussi ouvre la mise en vigueur motivée; on revient ensuite au format hérité', async () => {
    await ouvrirLEcran(formats([version({})]));
    cliquer('Essayer à blanc');
    racine().querySelector<HTMLInputElement>('#essai-fichier')!.dispatchEvent(new Event('change'));
    await stabiliser();
    await deposer('x');
    cliquer('Lancer l’essai');
    const essai = http.expectOne(`${adresse}/v-1/essais`);
    expect(essai.request.body.prestataire).toBeNull();
    essai.flush({ reussi: true, lignesLues: 1, montantEnCents: 5250, servicesInconnus: [], erreurs: [], apercu: [] });
    await stabiliser();
    http.expectOne(adresse).flush(formats([version({ essayee: true })]));
    await stabiliser();
    expect(racine().textContent).toContain('Essai réussi : 1 ligne(s)');
    expect(racine().textContent).toContain('Essayée avec succès');
    cliquer('Mettre en vigueur');
    expect(bouton('Confirmer').disabled).toBeTrue();
    saisir('#changement-motif', ' Reçu ');
    cliquer('Confirmer');
    const activation = http.expectOne(`${adresse}/v-1/activation`);
    expect(activation.request.body).toEqual({ motif: 'Reçu' });
    activation.flush(formats([version({ essayee: true, enVigueur: true })]));
    await stabiliser();
    expect(racine().textContent).toContain('En vigueur');
    expect(racine().textContent).toContain('Minutes, version 1, mise en vigueur pour EÉSAD de la Côte');
    expect(racine().textContent).toContain('Retour au format hérité pour tous les prestataires');
    cliquer('Revenir au format hérité');
    saisir('#changement-motif', 'Retour');
    cliquer('Confirmer');
    const retour = http.expectOne(`${adresse}/retours`);
    expect(retour.request.body).toEqual({ prestataire: 'p-1', motif: 'Retour' });
    retour.flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector('#changement-motif')).not.toBeNull();
    cliquer('Annuler');
    expect(racine().querySelector('#changement-motif')).toBeNull();
  });

  it('reprend une version dans une nouvelle, ses correspondances nommées', async () => {
    await ouvrirLEcran(formats([version({ prestataire: 'p-inconnu' })]));
    expect(racine().textContent).toContain('version 1 — p-inconnu');
    cliquer('Reprendre dans une nouvelle version');
    expect(racine().querySelector<HTMLInputElement>('#format-nom')!.value).toBe('Minutes');
    expect(racine().querySelector<HTMLTextAreaElement>('#format-codes-unites')!.value).toBe('H = Heure');
    expect(racine().querySelector<HTMLTextAreaElement>('#format-codes-prestataires')!.value)
      .toBe('E-77 = EÉSAD de la Côte\nE-78 = p-inconnu');
  });

  it('un refus à l’ouverture laisse l’écran vide, sans saisie', async () => {
    http.expectOne(urlApi('/api/partenaires')).flush({}, { status: 403, statusText: 'Interdit' });
    await stabiliser();
    http.expectOne(adresse).flush({}, { status: 403, statusText: 'Interdit' });
    await stabiliser();
    expect(racine().querySelector('ts-editeur-de-format')).toBeNull();
  });
});
