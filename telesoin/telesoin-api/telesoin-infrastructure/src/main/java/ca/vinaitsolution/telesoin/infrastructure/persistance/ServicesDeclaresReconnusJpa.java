package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.FaitsDuPrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.ServicesDeclaresReconnus;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les services déclarés hors plan et reconnus (critère 8.5, ADR-0119, Liquibase 122; ADR-0229) : le service est celui
 * du mandat sous lequel le prestataire les a déclarés. Un service rattaché au service rendu d'une occurrence (ADR-0135,
 * Liquibase 182) n'y figure plus : le service rendu le compte déjà, une seule fois.
 */
@Repository
public class ServicesDeclaresReconnusJpa implements ServicesDeclaresReconnus {

    private final ServicesDeclaresRepository services;

    public ServicesDeclaresReconnusJpa(ServicesDeclaresRepository services) {
        this.services = services;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FaitsDuPrestataire.Realise> duPrestataire(ContexteAutorisation contexte, UUID partenaire, LocalDate du,
                                                          LocalDate au) {
        return services.reconnus(contexte.etablissement().code(), partenaire, du, au).stream()
                .map(reconnu -> new FaitsDuPrestataire.Realise(new IdentifiantUsager(reconnu.usager()),
                        new IdentifiantValeur(reconnu.service()), reconnu.rendu(),
                        Duration.ofMinutes(reconnu.dureeMinutes()), FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE))
                .toList();
    }
}
