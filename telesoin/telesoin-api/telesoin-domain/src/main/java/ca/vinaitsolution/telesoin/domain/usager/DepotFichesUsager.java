package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Port des fiches SAD des usagers (ADR-0026), toujours lues dans l'établissement du contexte. */
public interface DepotFichesUsager {

    /** La fiche de l'usager; absente s'il n'en a jamais eu. */
    Optional<FicheUsager> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);

    /** Les fiches de ces usagers, en une interrogation; un usager sans fiche est absent. */
    List<FicheUsager> deCes(ContexteAutorisation contexte, Collection<IdentifiantUsager> usagers);

    /**
     * Enregistre une révision : la fiche et la modification qui la décrit, ensemble ou pas du tout.
     *
     * @throws ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee si la fiche a été révisée
     *         entre-temps (la version en base n'est plus celle que la révision suppose)
     */
    void enregistrer(FicheUsager.Revision revision);

    /** L'usager qui porte déjà ce numéro de dossier dans l'établissement, s'il en est un. */
    Optional<IdentifiantUsager> porteurDuNumeroDeDossier(ContexteAutorisation contexte, String numeroDeDossier);

    /** L'usager qui porte déjà cet identifiant source dans l'établissement, s'il en est un. */
    Optional<IdentifiantUsager> porteurDeLIdentifiant(ContexteAutorisation contexte, IdentifiantSource identifiant);

    /** Usagers qui répondent à tous les critères donnés, par nom puis prénom, paginés. */
    Page<IdentifiantUsager> rechercher(ContexteAutorisation contexte, CriteresDeRecherche criteres,
                                       Pagination pagination);
}
