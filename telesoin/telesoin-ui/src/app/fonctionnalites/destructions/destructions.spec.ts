import { HttpHeaders, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Destructions } from './destructions';
import { VueInstructionDeDestruction } from './modeles-destruction';

export const INSTRUCTION_A_EXECUTER: VueInstructionDeDestruction = {
  identifiant: 'i-1', etablissement: 'SQ-CN', portee: 'USAGER', usager: 'u-42', donneePar: 'ESSAI Marie Côté, PRP',
  recueLe: '2026-11-10', echeance: '2026-11-24', finDuContrat: null, consigneePar: 'exploitation',
  consigneeA: '2026-11-10T14:00:00Z', situation: 'A_EXECUTER', joursRestants: 7, execution: null,
};

export const INSTRUCTION_EXECUTEE: VueInstructionDeDestruction = {
  ...INSTRUCTION_A_EXECUTER, identifiant: 'i-2', situation: 'EXECUTEE_DANS_LE_DELAI',
  execution: {
    executeePar: 'exploitation', debut: '2026-11-17T15:00:00Z', fin: '2026-11-17T15:00:02Z', lignesEffacees: 1234,
    conserverJusquAu: '2029-11-17', methode: 'Suppression logique (instruction SQL DELETE)',
    operations: [{ table: 'mesure', lignes: 1233, empreinte: 'ab'.repeat(32), restantes: 0 }],
    conservations: [{ table: 'journal_utilisation', motif: 'Journal scellé par chaînage d’empreintes.' }],
  },
};

/** Destruction des renseignements, côté établissement (FONC-S06, FONC-S07) : lecture et document. */
describe('Écran de la destruction des renseignements (établissement)', () => {
  let fixture: ComponentFixture<Destructions>;
  let http: HttpTestingController;
  let ecran: Record<string, (...args: never[]) => unknown>;
  const liste = urlApi('/api/destructions');

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent?.replace(/\s+/g, ' ') ?? '';
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [Destructions], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Destructions);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('dit qu’aucune instruction n’existe, et survit à un échec de lecture', async () => {
    http.expectOne(liste).flush(null, { status: 500, statusText: 'Erreur' });
    await stabiliser();

    expect(texte()).toContain('Aucune instruction de destruction.');
  });

  it('nomme les pièces jointes d’une destruction de pièces (ADR-0091), sans viser l’usager entier', async () => {
    http.expectOne(liste).flush([
      { ...INSTRUCTION_EXECUTEE, identifiant: 'i-6', portee: 'PIECES_JOINTES', pieces: ['p-1', 'p-2'] },
      { ...INSTRUCTION_EXECUTEE, identifiant: 'i-7', portee: 'PIECES_JOINTES' },
    ]);
    await stabiliser();

    const instructions = (fixture.nativeElement as HTMLElement).querySelectorAll('li.instruction');
    expect(instructions[0].textContent).toContain('2 pièce(s) jointe(s) de l’usager u-42, et elles seules');
    expect(instructions[0].textContent).not.toContain('en cours de contrat');
    expect(instructions[1].textContent).toContain('0 pièce(s) jointe(s)');
  });

  it('montre chaque instruction, son échéance et, une fois exécutée, le journal d’effacement', async () => {
    http.expectOne(liste).flush([
      INSTRUCTION_A_EXECUTER,
      { ...INSTRUCTION_A_EXECUTER, identifiant: 'i-3', joursRestants: 0 },
      { ...INSTRUCTION_A_EXECUTER, identifiant: 'i-4', situation: 'ECHEANCE_DEPASSEE', joursRestants: -2 },
      INSTRUCTION_EXECUTEE,
      { ...INSTRUCTION_EXECUTEE, identifiant: 'i-5', situation: 'EXECUTEE_HORS_DELAI', portee: 'ETABLISSEMENT', usager: null },
    ]);
    await stabiliser();

    const instructions = (fixture.nativeElement as HTMLElement).querySelectorAll('li.instruction');
    expect(instructions[0].textContent).toContain('Usager u-42');
    expect(instructions[0].textContent).toContain('À exécuter — 7 jour(s) restant(s)');
    expect(instructions[0].querySelector('.ts-badge')!.classList).toContain('ts-badge--vigilance');
    expect(instructions[0].querySelector('button')).toBeNull();
    expect(instructions[1].textContent).toContain('échéance aujourd’hui');
    expect(instructions[2].textContent).toContain('Échéance dépassée de 2 jour(s)');
    expect(instructions[2].querySelector('.ts-badge')!.classList).toContain('ts-badge--critique');
    expect(instructions[3].textContent).toContain('Exécutée dans le délai');
    expect(instructions[3].querySelector('.ts-badge')!.classList).toContain('ts-badge--succes');
    // En français canadien (ADR-0121) : espace fine insécable entre les milliers.
    expect(instructions[3].textContent?.replace(/\s/g, ' ')).toContain('1 234 ligne(s) effacée(s) dans 1 table(s)');
    expect(instructions[3].textContent).toContain('conservé jusqu’au 2029-11-17');
    expect(instructions[3].textContent).toContain('ab'.repeat(32));
    expect(instructions[3].textContent).toContain('journal_utilisation : Journal scellé');
    expect(instructions[4].textContent).toContain('Tout l’établissement (fin du contrat');
    expect(instructions[4].querySelector('.ts-badge')!.classList).toContain('ts-badge--urgente');
  });

  it('télécharge le document d’une instruction exécutée sous son nom, et l’annonce', async () => {
    http.expectOne(liste).flush([INSTRUCTION_EXECUTEE]);
    await stabiliser();
    spyOn(URL, 'createObjectURL').and.returnValue('blob:attestation');
    const revoquer = spyOn(URL, 'revokeObjectURL');
    const cliquer = spyOn(HTMLAnchorElement.prototype, 'click');

    const telechargement = ecran['telecharger'](INSTRUCTION_EXECUTEE as never) as Promise<void>;
    const requete = http.expectOne(urlApi('/api/destructions/i-2/attestation'));
    expect(requete.request.responseType).toBe('blob');
    requete.flush(new Blob(['%PDF']), {
      headers: new HttpHeaders({ 'Content-Disposition': 'attachment; filename="attestation-destruction-i-2.pdf"' }),
    });
    await telechargement;
    fixture.detectChanges();

    expect((cliquer.calls.mostRecent().object as HTMLAnchorElement).download).toBe('attestation-destruction-i-2.pdf');
    expect(revoquer).toHaveBeenCalledWith('blob:attestation');
    expect(texte()).toContain('Document téléchargé : attestation-destruction-i-2.pdf.');
  });

  it('un téléchargement refusé n’annonce rien; sans nom fourni, un nom par défaut', async () => {
    http.expectOne(liste).flush([INSTRUCTION_EXECUTEE]);
    await stabiliser();
    spyOn(URL, 'createObjectURL').and.returnValue('blob:attestation');
    spyOn(URL, 'revokeObjectURL');
    const cliquer = spyOn(HTMLAnchorElement.prototype, 'click');

    const refuse = ecran['telecharger'](INSTRUCTION_EXECUTEE as never) as Promise<void>;
    http.expectOne(urlApi('/api/destructions/i-2/attestation')).flush(new Blob(), { status: 422, statusText: 'Refusé' });
    await refuse;
    expect((ecran['annonce'] as unknown as () => string)()).toBe('');

    const sansNom = ecran['telecharger'](INSTRUCTION_EXECUTEE as never) as Promise<void>;
    http.expectOne(urlApi('/api/destructions/i-2/attestation')).flush(new Blob(['%PDF']));
    await sansNom;
    expect((cliquer.calls.mostRecent().object as HTMLAnchorElement).download).toBe('attestation-destruction.pdf');
  });
});
