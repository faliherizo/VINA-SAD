package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import java.util.Optional;

/**
 * Port de lecture d'un type de document signable (ADR-0041) : chaque contexte qui tient des documents
 * cliniques — plans, formulaires — rend les siens sous la forme d'un {@link DocumentSignable}, sans que
 * la signature lise ses entités ni ses tables.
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
}
