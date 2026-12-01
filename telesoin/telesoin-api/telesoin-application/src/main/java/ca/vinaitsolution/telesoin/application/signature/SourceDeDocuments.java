package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.signature.Declinaison;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import java.util.List;
import java.util.Optional;

/**
 * Port de lecture d'un type de document signable (ADR-0041) : chaque source rend ses documents —
 * versions de plan, fiches de formulaire — sous la forme d'un {@link DocumentSignable}, par les dépôts de
 * leur contexte, jamais par leurs tables.
 *
 * <p>Un type nouveau s'ajoute en ajoutant une source au registre ({@link SourcesDeDocuments}), jamais en
 * modifiant les cas d'utilisation de la signature. La source ne vérifie aucun droit : la signature
 * l'appelle après avoir vérifié la permission, l'usager et la portée d'équipe.
 */
public interface SourceDeDocuments {

    TypeDeDocument type();

    /** Le nom du type, tel qu'un écran le montre. */
    String libelle();

    /** Le document de cet identifiant, s'il existe pour cet usager dans l'établissement du contexte. */
    Optional<DocumentSignable> document(ContexteAutorisation contexte, IdentifiantUsager usager, String identifiant);

    /** Une déclinaison du type, telle que la matrice des signatures la propose (ADR-0173). */
    record DeclinaisonOfferte(Declinaison declinaison, String libelle, boolean estActive) {
    }

    /**
     * Les déclinaisons du type dans l'établissement — les types de plan pour une version de plan —, chacune pouvant
     * recevoir sa propre règle (addenda 1 Q18, ADR-0173). Un type sans déclinaison n'a que sa règle générale.
     */
    default List<DeclinaisonOfferte> declinaisons(IdentifiantEtablissement etablissement) {
        return List.of();
    }
}
