package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/** Les formats d'import des factures, leurs essais et leurs mises en vigueur, en ajout seul (ADR-0110). */
public interface DepotFormatsDeFacture {

    RegistreDesFormats registre(ContexteAutorisation contexte);

    void enregistrer(FormatDeFacture version);

    void consigner(IdentifiantEtablissement etablissement, EssaiDeFormat essai);

    void consigner(IdentifiantEtablissement etablissement, MiseEnVigueurDeFormat miseEnVigueur);
}
