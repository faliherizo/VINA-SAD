package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Les avis d'affectation des intervenants (critère 6.5, ADR-0069, Liquibase 113), dans l'établissement du contexte. */
public interface DepotAvisDAffectation {

    void ajouter(List<AvisDAffectation> avis);

    /** Les avis de cet intervenant émis depuis cet instant, du plus récent au plus ancien. */
    List<AvisDAffectation> deLIntervenant(ContexteAutorisation contexte, String intervenant, Instant depuis);

    Optional<AvisDAffectation> avis(ContexteAutorisation contexte, UUID identifiant);

    /** Inscrit la prise de connaissance de l'avis. */
    void prendreConnaissance(ContexteAutorisation contexte, UUID identifiant, Instant le);
}
