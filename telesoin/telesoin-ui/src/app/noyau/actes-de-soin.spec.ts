import { TestBed } from '@angular/core/testing';

import { ActeDeSoin, PERMISSIONS_DES_ACTES, peutAccomplirAuDossier, peutAccomplirLActe } from './actes-de-soin';
import { ContexteUtilisateur, Role, Utilisateur } from './contexte-utilisateur';

/**
 * FONC-T01 : les actes de soin s'offrent par permission, comme le serveur les décide. L'écran ne
 * propose donc jamais ce que la requête refusera, ni ne cache ce qu'elle accepterait.
 */
describe('Actes de soin par permission', () => {
  let contexte: ContexteUtilisateur;
  const actes = Object.keys(PERMISSIONS_DES_ACTES) as ActeDeSoin[];

  function definir(roles: Role[], permissions?: string[]): void {
    const utilisateur: Utilisateur = {
      identifiant: 'compte',
      nomAffichage: 'Compte',
      etablissement: 'SQ-CN',
      nomEtablissement: 'CIUSSS de la Capitale-Nationale',
      roles,
      ...(permissions ? { permissions } : {}),
    };
    contexte.definir(utilisateur);
  }

  beforeEach(() => {
    contexte = TestBed.inject(ContexteUtilisateur);
  });

  it('reprend exactement les permissions déclarées au serveur', () => {
    expect(PERMISSIONS_DES_ACTES).toEqual({
      ecrireAuDossier: 'communication.messages.ecrire-au-dossier',
      participerAUnAppel: 'communication.appels.participer',
      saisirPourAutrui: 'telesurveillance.mesures.saisir-pour-autrui',
      demanderUneSynthese: 'telesurveillance.interpretations.demander',
    });
  });

  it("sans permissions résolues, l'intervenante seule accomplit les actes, comme au serveur", () => {
    definir(['ROLE_TS_INTERVENANT']);
    expect(actes.every((acte) => peutAccomplirLActe(contexte, acte))).toBeTrue();

    definir(['ROLE_TS_PILOTAGE']);
    expect(actes.some((acte) => peutAccomplirLActe(contexte, acte))).toBeFalse();
  });

  it('un rôle personnalisé qui porte la seule permission de cet acte se le voit offrir, et rien d’autre', () => {
    definir(['ROLE_TS_PARC'], ['communication.appels.participer']);

    expect(peutAccomplirLActe(contexte, 'participerAUnAppel')).toBeTrue();
    expect(peutAccomplirLActe(contexte, 'ecrireAuDossier')).toBeFalse();
    expect(peutAccomplirAuDossier(contexte, 'participerAUnAppel')).toBeTrue();
    expect(peutAccomplirAuDossier(contexte, 'ecrireAuDossier')).toBeFalse();
  });

  it("résolues, les permissions décident seules : l'intervenante privée de l'acte ne le voit plus", () => {
    definir(['ROLE_TS_INTERVENANT'], ['dossier-sante.dossier.consulter']);

    expect(peutAccomplirLActe(contexte, 'demanderUneSynthese')).toBeFalse();
    expect(peutAccomplirAuDossier(contexte, 'ecrireAuDossier')).toBeFalse();
  });

  it("l'usager, le proche et le milieu de vie écrivent et appellent à leur propre titre", () => {
    for (const role of ['ROLE_TS_USAGER', 'ROLE_TS_PROCHE', 'ROLE_TS_MILIEU_VIE'] as Role[]) {
      definir([role], ['communication.messages.echanger']);
      expect(peutAccomplirAuDossier(contexte, 'ecrireAuDossier')).withContext(role).toBeTrue();
      expect(peutAccomplirAuDossier(contexte, 'participerAUnAppel')).withContext(role).toBeTrue();
      expect(peutAccomplirLActe(contexte, 'demanderUneSynthese')).withContext(role).toBeFalse();
    }
  });
});
