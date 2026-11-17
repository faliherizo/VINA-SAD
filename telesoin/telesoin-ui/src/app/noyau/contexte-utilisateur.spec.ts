import { TestBed } from '@angular/core/testing';

import { ContexteUtilisateur, Role, Utilisateur } from './contexte-utilisateur';

/**
 * Les habilitations telles que l'interface les lit.
 *
 * Cette classe ne protège rien — le serveur revérifie chaque appel. Elle décide seulement ce que
 * l'écran propose. Une erreur ici ne crée pas de faille : elle offre un bouton dont l'action sera
 * refusée, ce qui se lit comme une panne et non comme un refus.
 */
describe('ContexteUtilisateur', () => {
  let contexte: ContexteUtilisateur;

  const intervenante: Utilisateur = {
    identifiant: 'inf.tremblay',
    nomAffichage: 'Louise Tremblay',
    etablissement: 'SQ-CN',
    nomEtablissement: 'CIUSSS de la Capitale-Nationale',
    roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION'],
  };

  beforeEach(() => {
    TestBed.configureTestingModule({});
    contexte = TestBed.inject(ContexteUtilisateur);
  });

  it("part sans identité : aucun rôle, aucun établissement", () => {
    expect(contexte.estAuthentifie()).toBeFalse();
    expect(contexte.utilisateur()).toBeNull();
    expect(contexte.etablissement()).toBeNull();
    expect(contexte.possedeUnDes('ROLE_TS_INTERVENANT')).toBeFalse();
  });

  it("expose l'établissement de la personne connectée", () => {
    contexte.definir(intervenante);

    expect(contexte.estAuthentifie()).toBeTrue();
    expect(contexte.etablissement()).toBe('SQ-CN');
    expect(contexte.utilisateur()?.nomAffichage).toBe('Louise Tremblay');
  });

  it("reconnaît un rôle détenu et en refuse un autre", () => {
    contexte.definir(intervenante);

    expect(contexte.possedeUnDes('ROLE_TS_INTERVENANT')).toBeTrue();
    expect(contexte.possedeUnDes('ROLE_TS_PILOTAGE')).toBeFalse();
    expect(contexte.possedeUnDes('ROLE_TS_PILOTAGE', 'ROLE_TS_INSCRIPTION')).toBeTrue();
  });

  it("sans rôle exigé, l'écran est ouvert à toute personne connectée", () => {
    // Un écran sans exigence est un écran que le serveur ouvre à quiconque a une session ;
    // le refuser ici créerait un blocage que rien côté serveur ne justifie.
    contexte.definir(intervenante);
    expect(contexte.possedeUnDes()).toBeTrue();

    contexte.effacer();
    expect(contexte.possedeUnDes()).toBeTrue();
  });

  it("efface tout à la déconnexion", () => {
    contexte.definir(intervenante);
    contexte.effacer();

    expect(contexte.estAuthentifie()).toBeFalse();
    expect(contexte.etablissement()).toBeNull();
    expect(contexte.possedeUnDes('ROLE_TS_INTERVENANT')).toBeFalse();
  });

  it("un rôle d'exploitant ne confère pas les rôles d'établissement", () => {
    // Le super administrateur traverse les établissements, mais n'accède à aucune donnée de
    // santé : lui ouvrir les écrans cliniques donnerait des pages que le serveur refuse.
    const exploitant: Utilisateur = {
      identifiant: 'exploitation',
      nomAffichage: 'Exploitation de la plateforme',
      etablissement: 'SQ-CN',
      nomEtablissement: 'CIUSSS de la Capitale-Nationale',
      roles: ['ROLE_TS_SUPER_ADMIN'],
    };
    contexte.definir(exploitant);

    const clinique: readonly Role[] = ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE', 'ROLE_TS_USAGER'];
    expect(contexte.possedeUnDes(...clinique)).toBeFalse();
    expect(contexte.possedeUnDes('ROLE_TS_SUPER_ADMIN')).toBeTrue();
  });
});
