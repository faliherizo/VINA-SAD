package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/** Preuves des paquets produits, cloisonnées par établissement; ajout seul. */
public interface DepotPaquetsDeDonnees {

    void enregistrer(PaquetDeDonnees paquet);

    /** Les plus récents d'abord. */
    List<PaquetDeDonnees> lister(IdentifiantEtablissement etablissement);
}
