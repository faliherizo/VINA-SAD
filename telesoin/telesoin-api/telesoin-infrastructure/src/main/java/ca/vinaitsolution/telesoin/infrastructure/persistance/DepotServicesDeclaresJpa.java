package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotServicesDeclares;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ServicesRendusDesServicesDeclares.Rattachement;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Services déclarés par les partenaires, décisions et rattachements aux services rendus (critère 8.5; ADR-0081,
 * Liquibase 122; ADR-0135, Liquibase 182; ADR-0229), en ajout seul : une seconde décision, un second rattachement du
 * même service ou du même service rendu sont refusés par la base.
 */
@Repository
public class DepotServicesDeclaresJpa implements DepotServicesDeclares {

    private final ServicesDeclaresRepository services;
    private final DecisionsSurServicesDeclaresRepository decisions;
    private final RattachementsDeServicesDeclaresRepository rattachements;

    public DepotServicesDeclaresJpa(ServicesDeclaresRepository services,
                                    DecisionsSurServicesDeclaresRepository decisions,
                                    RattachementsDeServicesDeclaresRepository rattachements) {
        this.services = services;
        this.decisions = decisions;
        this.rattachements = rattachements;
    }

    @Override
    @Transactional
    public void declarer(ServiceDeclareParLePartenaire service) {
        services.saveAndFlush(ServiceDeclareJpa.de(service));
    }

    @Override
    @Transactional
    public void decider(ServiceDeclareParLePartenaire decide) {
        decisions.saveAndFlush(DecisionSurServiceDeclareJpa.de(decide));
    }

    @Override
    @Transactional
    public void rattacher(ServiceDeclareParLePartenaire reconnu, Rattachement rattachement) {
        rattachements.saveAndFlush(RattachementDeServiceDeclareJpa.de(reconnu, rattachement));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ServiceDeclareParLePartenaire> service(ContexteAutorisation contexte, UUID identifiant) {
        return services.service(contexte.etablissement().code(), identifiant).stream().findFirst()
                .map(lu -> lu.service().versDomaine(lu.decision()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceDeclareParLePartenaire> desMandats(ContexteAutorisation contexte, Collection<UUID> mandats) {
        if (mandats.isEmpty()) {
            return List.of();
        }
        return services.desMandats(contexte.etablissement().code(), mandats).stream()
                .map(lu -> lu.service().versDomaine(lu.decision())).toList();
    }
}
