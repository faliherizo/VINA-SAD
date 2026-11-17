package ca.vinaitsolution.telesoin.domain.education;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port de la bibliothèque de contenu éducatif et des remises. */
public interface DepotEducation {

    void publierFiche(FicheEducative fiche);

    /** Dernière version publiée d'une fiche. */
    Optional<FicheEducative> ficheCourante(ContexteAutorisation contexte, String code);

    Optional<FicheEducative> fiche(ContexteAutorisation contexte, String code, int numeroVersion);

    Page<FicheEducative> bibliotheque(ContexteAutorisation contexte, Pagination pagination);

    int prochainNumeroDeVersion(ContexteAutorisation contexte, String code);

    void enregistrerRemise(RemiseFiche remise);

    Optional<RemiseFiche> remise(ContexteAutorisation contexte, UUID identifiant);

    List<RemiseFiche> remisesDe(ContexteAutorisation contexte, IdentifiantUsager usager);
}
