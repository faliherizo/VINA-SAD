package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Les plans de routes et les verrous du répartiteur (critères 6.2, 6.6; ADR-0062, Liquibase 106). */
public interface DepotRoutes {

    /** Ajoute une version; deux versions concurrentes ne prennent pas le même numéro. */
    void ajouter(VersionDePlan version);

    /** La dernière version du plan de l'équipe pour ce jour. */
    Optional<VersionDePlan> derniere(ContexteAutorisation contexte, IdentifiantEquipe equipe, LocalDate jour);

    /**
     * La route de cet intervenant ce jour-là, dans la dernière version du plan de son équipe (ADR-0104); s'il figure
     * aux plans de plusieurs équipes, celle de la version la plus récente.
     */
    Optional<PlanDeRoutes.Route> routeDe(ContexteAutorisation contexte, String intervenant, LocalDate jour);

    /** Verrouille l'intervention chez cet intervenant (ou la libère, intervenant absent), avec qui et quand. */
    void verrouiller(ContexteAutorisation contexte, UUID occurrence, Optional<String> intervenant, String par,
                     Instant le);

    /** Les verrous en vigueur sur ces interventions : occurrence → intervenant. */
    Map<UUID, String> verrous(ContexteAutorisation contexte, Collection<UUID> occurrences);
}
