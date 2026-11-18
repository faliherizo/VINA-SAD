package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Port de lecture : les comptes sous lesquels une session peut encore agir (FONC-S06, FONC-S07).
 *
 * <p>Une session HTTP garde, côté serveur, l'identité déposée à son ouverture; rien ne l'oblige à
 * savoir que le compte a disparu depuis. Ce port est la question que chaque requête d'une session
 * pose avant d'être servie, et celle que la destruction pose, dans sa transaction, avant d'inscrire
 * que les sessions des comptes effacés sont refusées : la même question des deux côtés, pour que
 * l'attestation ne dise pas autre chose que ce que fait la porte.
 *
 * <p>Sans contexte d'autorisation, comme {@code DepotComptes#parIdentifiantDeConnexion} : il précède
 * précisément l'établissement du contexte de la requête. Il ne rend qu'un oui ou un non, rien du
 * compte.
 */
public interface ComptesEnVigueur {

    /**
     * Un compte agit-il encore sous cette identité dans cet établissement ?
     *
     * @param identite identité métier portée par la session (l'UUID du dossier, pour un usager)
     */
    boolean enVigueur(String identite, IdentifiantEtablissement etablissement);

    /** Reste-t-il au moins un compte dans cet établissement ? */
    boolean auMoinsUnDans(IdentifiantEtablissement etablissement);
}
