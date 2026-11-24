import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { Notifications } from '../noyau/notifications';
import { PanneauDeSignature } from './panneau-de-signature';
import { VueDeLaVerification, VueDuDocument } from './service-signatures';

/** Le panneau « Signature » d'un document (critère 4.8, ADR-0041). */
describe('PanneauDeSignature', () => {
  let fixture: ComponentFixture<PanneauDeSignature>;
  let serveur: HttpTestingController;
  let notifications: Notifications;
  let panneau: { motif: string; refusOuvert: () => boolean };

  const adresse = urlApi('/api/signatures/usagers/u1/documents/version-de-plan/p-v2');
  const aSigner: VueDuDocument = {
    type: 'version-de-plan', libelleDuType: 'Version de plan', document: 'p-v2', titre: 'PTI — version 2',
    auteur: 'inf', etat: 'A_SIGNER', empreinte: null, integre: null,
    regle: { version: 1, enVigueurLe: '2026-11-01', signatureRequise: true, cosignataire: { code: 'P', libelle: 'Pilotage' },
      approbateur: null, publication: null },
    actes: [], actions: ['SIGNER'], fuseau: 'America/Toronto',
  };
  const aCosigner: VueDuDocument = {
    ...aSigner, etat: 'EN_ATTENTE_DE_COSIGNATURE', empreinte: 'ab'.repeat(32), integre: true, actions: ['COSIGNER'],
    actes: [{ etape: 'SIGNATURE', issue: 'ACCORDEE', identifiant: 'inf', nom: 'Julie', qualite: { code: 'I', libelle: 'Intervenant' },
      profession: 'Infirmière', le: '2026-11-19T15:00:00Z', leLocal: '2026-11-19 10:00', motif: null }],
  };
  const refuse: VueDuDocument = {
    ...aCosigner, etat: 'REFUSE', actions: [], integre: false,
    actes: [...aCosigner.actes, { etape: 'COSIGNATURE', issue: 'REFUSEE', identifiant: 'p', nom: 'Marc',
      qualite: { code: 'P', libelle: 'Pilotage' }, profession: null, le: '2026-11-19T16:00:00Z', leLocal: '2026-11-19 11:00',
      motif: 'Imprécis' }],
  };

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  function bouton(libelle: string): HTMLButtonElement {
    const trouve = [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')]
      .find((candidat) => candidat.textContent?.trim().startsWith(libelle));
    if (!trouve) {
      throw new Error(`Bouton absent : ${libelle}`);
    }
    return trouve;
  }

  async function creer(lu: VueDuDocument | null): Promise<void> {
    TestBed.configureTestingModule({ imports: [PanneauDeSignature],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    serveur = TestBed.inject(HttpTestingController);
    notifications = TestBed.inject(Notifications);
    spyOn(notifications, 'succes');
    fixture = TestBed.createComponent(PanneauDeSignature);
    fixture.componentRef.setInput('usager', 'u1');
    fixture.componentRef.setInput('type', 'version-de-plan');
    fixture.componentRef.setInput('document', 'p-v2');
    panneau = fixture.componentInstance as never;
    fixture.detectChanges();
    expect(texte()).toContain('Lecture de l’état de signature');
    const requete = serveur.expectOne(adresse);
    if (lu) {
      requete.flush(lu);
    } else {
      requete.error(new ProgressEvent('panne'));
    }
    await stabiliser();
  }

  afterEach(() => serveur.verify());

  it('montre l’état à signer et signe', async () => {
    await creer(aSigner);
    expect(texte()).toContain('À signer');
    expect(texte()).toContain('cosignature par le rôle « Pilotage »');
    bouton('Signer le document').click();
    serveur.expectOne(`${adresse}/signature`).flush(aCosigner);
    await stabiliser();
    expect(texte()).toContain('Signature faite par Julie (Intervenant, Infirmière), le 2026-11-19 10:00');
    expect(texte()).toContain('Empreinte SHA-256');
    expect(notifications.succes).toHaveBeenCalledWith('Document signé : son contenu est figé.');
  });

  it('un acte abandonné ne change rien', async () => {
    await creer(aSigner);
    bouton('Signer le document').click();
    serveur.expectOne(`${adresse}/signature`).flush({}, { status: 409, statusText: 'Conflit' });
    await stabiliser();
    expect(texte()).toContain('À signer');
    expect(notifications.succes).not.toHaveBeenCalled();
  });

  it('cosigne, ou refuse avec un motif exigé', async () => {
    await creer(aCosigner);
    bouton('Refuser la cosignature').click();
    fixture.detectChanges();
    expect(panneau.refusOuvert()).toBeTrue();
    bouton('Confirmer le refus').click();
    await stabiliser();
    expect(texte()).toContain('Indiquez le motif du refus');
    panneau.motif = ' Imprécis ';
    bouton('Confirmer le refus').click();
    const requete = serveur.expectOne(`${adresse}/refus`);
    expect(requete.request.body).toEqual({ etape: 'COSIGNATURE', motif: 'Imprécis' });
    requete.flush(refuse);
    await stabiliser();
    expect(texte()).toContain('Refusé — à corriger par ajout');
    expect(texte()).toContain('Cosignature refusée par Marc (Pilotage), le 2026-11-19 11:00 (heure de l’établissement) — motif : Imprécis');
    expect(texte()).toContain('n’a plus l’empreinte signée');
    expect(panneau.refusOuvert()).toBeFalse();
  });

  it('annule un refus, approuve', async () => {
    await creer({ ...aCosigner, etat: 'EN_ATTENTE_D_APPROBATION', actions: ['APPROUVER'] });
    bouton('Refuser l’approbation').click();
    fixture.detectChanges();
    bouton('Annuler').click();
    fixture.detectChanges();
    expect(panneau.refusOuvert()).toBeFalse();
    bouton('Approuver').click();
    serveur.expectOne(`${adresse}/approbation`).flush({ ...aCosigner, etat: 'SIGNE', actions: [] });
    await stabiliser();
    expect(texte()).toContain('Signé');
  });

  it('cosigne directement', async () => {
    await creer(aCosigner);
    bouton('Cosigner').click();
    serveur.expectOne(`${adresse}/cosignature`).flush({ ...aCosigner, etat: 'SIGNE', actions: [] });
    await stabiliser();
    expect(notifications.succes).toHaveBeenCalledWith('Document cosigné.');
  });

  it('sans action ouverte, aucun bouton; lecture en panne : le dit', async () => {
    await creer({ ...aSigner, etat: 'NON_SIGNE', regle: null, actions: [] });
    expect(texte()).toContain('Non signé');
    expect(texte()).toContain('Aucune règle');
    expect((fixture.nativeElement as HTMLElement).querySelectorAll('button').length).toBe(0);
    serveur.verify();
    TestBed.resetTestingModule();
    await creer(null);
    expect(texte()).toContain('n’a pas pu être lu');
  });

  describe('vérification de la signature (ADR-0093)', () => {
    const verifiee: VueDeLaVerification = {
      empreinteSignee: 'ab'.repeat(32), empreinteRecalculee: 'ab'.repeat(32), contenuIntegre: true, fuseau: 'America/Toronto',
      sceaux: [
        { etape: 'SIGNATURE', nom: 'Julie', fournisseur: 'vinasign', scelleLe: '2026-11-19T15:00:00Z',
          scelleLeLocal: '2026-11-19 10:00', horodate: true, valide: true, signataire: 'CN=Cachet VinaSign',
          horodatage: '2026-11-19T15:00:01Z', horodatageLocal: '2026-11-19 10:00', niveau: 'CAdES-B-T' },
        { etape: 'COSIGNATURE', nom: 'Marc', fournisseur: 'interne', scelleLe: '2026-11-19T16:00:00Z',
          scelleLeLocal: '2026-11-19 11:00', horodate: false, valide: true, signataire: null, horodatage: null,
          horodatageLocal: null, niveau: null },
        { etape: 'APPROBATION', nom: 'Ève', fournisseur: null, scelleLe: null, scelleLeLocal: null, horodate: false,
          valide: false, signataire: null, horodatage: null, horodatageLocal: null, niveau: null },
      ],
    };

    it('un document signé se vérifie : contenu intact, verdict de chaque sceau en clair', async () => {
      await creer(aCosigner);
      bouton('Vérifier la signature').click();
      fixture.detectChanges();
      expect(bouton('Vérifier la signature').disabled).toBeTrue();
      serveur.expectOne(`${adresse}/verification`).flush(verifiee);
      await stabiliser();
      expect(texte()).toContain('Contenu intact : l’empreinte recalculée est celle qui a été signée.');
      expect(texte()).toContain(`Empreinte recalculée : ${'ab'.repeat(32)}`);
      expect(texte()).toContain('Signature par Julie — sceau valide (VinaSign), apposé le 2026-11-19 10:00; '
        + 'horodaté par une autorité tierce le 2026-11-19 10:00; certificat : CN=Cachet VinaSign; niveau CAdES-B-T');
      expect(texte()).toContain('Cosignature par Marc — sceau valide (signature authentifiée de Télésoin), apposé le 2026-11-19 11:00');
      expect(texte()).toContain('Approbation par Ève — aucun sceau électronique');
      expect(texte()).toContain('Signature vérifiée : contenu intact.');
      expect(bouton('Vérifier la signature').disabled).toBeFalse();
    });

    it('un contenu modifié rend les sceaux invalides; un fournisseur inconnu est nommé par son code', async () => {
      await creer(aCosigner);
      bouton('Vérifier la signature').click();
      serveur.expectOne(`${adresse}/verification`).flush({ ...verifiee, contenuIntegre: false,
        empreinteRecalculee: 'cd'.repeat(32), sceaux: [{ ...verifiee.sceaux[0], fournisseur: 'autre', valide: false,
          horodatageLocal: null, signataire: null, niveau: null }] });
      await stabiliser();
      expect(texte()).toContain('Contenu modifié');
      expect(texte()).toContain('Signature par Julie — sceau invalide (autre) : il ne couvre pas ce contenu');
      expect(texte()).toContain('le contenu a changé depuis la signature');
    });

    it('fournisseur injoignable : le panneau le dit, sans verdict inventé', async () => {
      await creer(aCosigner);
      bouton('Vérifier la signature').click();
      serveur.expectOne(`${adresse}/verification`).flush({}, { status: 503, statusText: 'Indisponible' });
      await stabiliser();
      expect(texte()).toContain('La vérification n’a pas abouti');
      expect(texte()).not.toContain('Contenu intact');
    });

    it('un nouvel acte efface la vérification précédente', async () => {
      await creer({ ...aCosigner, actions: ['COSIGNER'] });
      bouton('Vérifier la signature').click();
      serveur.expectOne(`${adresse}/verification`).flush(verifiee);
      await stabiliser();
      bouton('Cosigner').click();
      serveur.expectOne(`${adresse}/cosignature`).flush({ ...aCosigner, etat: 'SIGNE', actions: [] });
      await stabiliser();
      expect(texte()).not.toContain('Vérification de la signature');
    });
  });
});
