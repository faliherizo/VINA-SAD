package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.charge.AttributionDeCas;
import ca.vinaitsolution.telesoin.domain.charge.DepotAttributionsDeCas;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des attributions de cas (critère 5.10, Liquibase 091; ADR-0229). Tout s'insère, rien ne se met à jour.
 * Le caractère exclusif du rôle se lit dans l'attribut de sa valeur de référentiel ({@link RolesExclusifsRepository}).
 */
@Repository
public class DepotAttributionsDeCasJpa implements DepotAttributionsDeCas {

    private final AttributionsDeCasRepository attributions;
    private final FinsDAttributionDeCasRepository fins;
    private final RolesExclusifsRepository roles;

    public DepotAttributionsDeCasJpa(AttributionsDeCasRepository attributions, FinsDAttributionDeCasRepository fins,
                                     RolesExclusifsRepository roles) {
        this.attributions = attributions;
        this.fins = fins;
        this.roles = roles;
    }

    @Override
    @Transactional
    public void attribuer(AttributionDeCas attribution) {
        attributions.save(AttributionDeCasJpa.de(attribution));
    }

    @Override
    @Transactional
    public void terminer(AttributionDeCas terminee) {
        fins.save(FinDAttributionDeCasJpa.de(UUID.randomUUID(), terminee, terminee.fin().orElseThrow()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AttributionDeCas> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return versDomaine(attributions.parIdentifiant(contexte.etablissement().code(), identifiant)).stream()
                .findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttributionDeCas> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return versDomaine(attributions.deLUsager(contexte.etablissement().code(), usager.valeur()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttributionDeCas> activesLe(ContexteAutorisation contexte, LocalDate jour) {
        return versDomaine(attributions.activesLe(contexte.etablissement().code(), jour));
    }

    private List<AttributionDeCas> versDomaine(List<AttributionsDeCasRepository.AttributionLue> lues) {
        if (lues.isEmpty()) {
            return List.of();
        }
        Set<UUID> exclusifs = new HashSet<>(roles.exclusifsParmi(lues.stream()
                .map(lue -> lue.attribution().role()).distinct().toList()));
        return lues.stream().map(lue -> lue.attribution().versDomaine(exclusifs.contains(lue.attribution().role()),
                Optional.ofNullable(lue.fin()).map(FinDAttributionDeCasJpa::versDomaine))).toList();
    }
}
