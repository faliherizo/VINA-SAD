package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDate;
import java.util.List;

/**
 * Port étroit (US-650) : les fiches de l'établissement nées tel jour, parmi lesquelles une demande d'accès cherche
 * sa concordance. La date seule sert de clé : la comparaison des noms, normalisés, se fait au domaine, pour ne pas
 * dépendre de la collation de la base.
 */
@FunctionalInterface
public interface FichesParNaissance {

    List<Usager> neesLe(IdentifiantEtablissement etablissement, LocalDate dateDeNaissance);
}
