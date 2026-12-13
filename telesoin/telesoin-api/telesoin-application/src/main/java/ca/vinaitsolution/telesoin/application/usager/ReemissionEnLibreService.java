package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * La réémission en libre-service (US-645, DYN-05, ADR-0244) : l'établissement permet-il que la demande d'un usager qui
 * a déjà son compte — le « mot de passe oublié » — reçoive un nouveau lien d'elle-même, par la concordance automatique ?
 * Désactivée par défaut : la demande attend alors une intervenante.
 */
@FunctionalInterface
public interface ReemissionEnLibreService {

    boolean permise(IdentifiantEtablissement etablissement);
}
