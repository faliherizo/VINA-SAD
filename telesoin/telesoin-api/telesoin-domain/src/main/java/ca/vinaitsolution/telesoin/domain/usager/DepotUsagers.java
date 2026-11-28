package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.InscriptionsDesUsagers;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Port du registre des usagers.
 *
 * <p>Le registre répond aussi à la question étroite de l'inscription (C-2026-006) : une fiche lue dans
 * l'établissement du contexte, et nulle part ailleurs, prouve que l'usager y est inscrit.
 */
public interface DepotUsagers extends InscriptionsDesUsagers {

    void enregistrer(Usager usager);

    @Override
    default boolean estInscrit(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return parIdentifiant(contexte, usager).isPresent();
    }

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
     * La même recherche, restreinte à ces usagers ou hors d'eux — les dossiers archivés, que les listes courantes
     * écartent et que le filtre « archivés » montre seuls (ADR-0092).
     */
    Page<Usager> rechercher(ContexteAutorisation contexte, String terme, Pagination pagination,
                            Restriction restriction);

    /**
     * @param usagers les usagers visés
     * @param parmi   vrai : parmi eux seulement; faux : hors d'eux
     */
    record Restriction(Set<IdentifiantUsager> usagers, boolean parmi) {

        public Restriction {
            usagers = Set.copyOf(usagers);
        }

        public static Restriction parmi(Set<IdentifiantUsager> usagers) {
            return new Restriction(usagers, true);
        }

        public static Restriction hors(Set<IdentifiantUsager> usagers) {
            return new Restriction(usagers, false);
        }

        /** Vrai si cet usager est retenu par la restriction. */
        public boolean retient(IdentifiantUsager usager) {
            return usagers.contains(usager) == parmi;
        }
    }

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
