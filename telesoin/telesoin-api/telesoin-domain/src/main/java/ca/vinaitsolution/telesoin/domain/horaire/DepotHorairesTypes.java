package ca.vinaitsolution.telesoin.domain.horaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Port des versions d'horaire type, toujours lues dans l'établissement du contexte. Les versions
 * s'ajoutent, ne se modifient ni ne se suppriment (ADR-0033).
 */
public interface DepotHorairesTypes {

    /** Ajoute une version; refusée si ce numéro de version existe déjà pour l'intervenant. */
    void ajouter(HoraireType version);

    /** Toutes les versions de l'intervenant, par numéro croissant. */
    List<HoraireType> versionsDe(ContexteAutorisation contexte, String intervenant);

    /** Les versions de plusieurs intervenants d'un coup, pour la vue d'une équipe. */
    Map<String, List<HoraireType>> versionsDe(ContexteAutorisation contexte, Collection<String> intervenants);
}
