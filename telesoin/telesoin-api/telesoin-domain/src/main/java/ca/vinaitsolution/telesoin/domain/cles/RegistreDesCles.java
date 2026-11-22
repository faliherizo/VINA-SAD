package ca.vinaitsolution.telesoin.domain.cles;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/** Registre du cycle de vie des clés maîtresses (Devis 16.10, ADR-0060, Liquibase 104), en ajout seul. */
public interface RegistreDesCles {

    void consigner(EvenementDeCle evenement);

    /** Les événements de la clé de l'établissement, du plus ancien au plus récent. */
    List<EvenementDeCle> historique(IdentifiantEtablissement etablissement);
}
