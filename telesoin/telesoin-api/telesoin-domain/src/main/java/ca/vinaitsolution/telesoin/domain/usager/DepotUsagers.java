package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Port du registre des usagers. */
public interface DepotUsagers {

    void enregistrer(Usager usager);

    Optional<Usager> parIdentifiant(ContexteAutorisation contexte, IdentifiantUsager identifiant);

    /**
     * Retrouve une fiche par son numéro d'assurance maladie.
     *
     * <p>C'est la clé de rapprochement : avant de créer une fiche, on cherche celle qui existe
     * peut-être déjà. Sans cette recherche, un import répété produirait autant de fiches que
     * d'exécutions, et les mesures d'une même personne se répartiraient entre elles.
     */
    Optional<Usager> parNam(ContexteAutorisation contexte, NumeroAssuranceMaladie nam);

    /** Recherche par nom, prénom ou numéro d'assurance maladie, paginée. */
    Page<Usager> rechercher(ContexteAutorisation contexte, String terme, Pagination pagination);

    /**
     * Fiches correspondant à une liste d'identifiants, en une seule interrogation.
     *
     * <p>Sert à nommer les lignes d'une liste déjà constituée — une page de cohorte, une file de
     * tâches. Une lecture par ligne produirait vingt-cinq allers-retours pour afficher un écran,
     * et la cohorte cible en compte quatre cents.
     *
     * <p>Les identifiants sans fiche sont simplement absents du résultat : un épisode de suivi peut
     * précéder le registre, et refuser d'afficher sa ligne parce que le nom manque cacherait un
     * suivi réel.
     */
    List<Usager> parIdentifiants(ContexteAutorisation contexte,
                                 Collection<IdentifiantUsager> identifiants);
}
