package ca.vinaitsolution.telesoin.domain.tenant;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/** Port des contacts de l'organisme, par établissement (DYN-SA-01, US-548). */
public interface DepotContacts {

    /** Les contacts déclarés, aucun si l'exploitation n'en a pas encore saisi. */
    ContactsDeLEtablissement de(IdentifiantEtablissement etablissement);

    /** Remplace la liste entière de l'établissement. */
    void enregistrer(ContactsDeLEtablissement contacts);
}
