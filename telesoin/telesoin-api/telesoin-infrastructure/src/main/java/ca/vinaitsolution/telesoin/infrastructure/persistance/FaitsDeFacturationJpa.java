package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.DepotTarifs;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDeFacturation;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDuPrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.ServicesConnus;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ce qu'il faut pour rapprocher une facture de prestataire (critère 9.1, ADR-0067, Liquibase 111), lu en HQL portable
 * ({@link FaitsDeFacturationRepository}; ADR-0229, ADR-0259) : les usagers par NAM, les services par code (ou code
 * externe), les services couverts par les ententes et leurs tarifs, les mandats du prestataire, les services réalisés
 * dans la période — la version en vigueur, première ou correction approuvée, et qui les a rendus (US-616) —, et les
 * lignes déjà facturées par ce prestataire. Le jour d'un service réalisé est celui de son début, en UTC.
 */
@Repository
public class FaitsDeFacturationJpa implements FaitsDeFacturation, ServicesConnus {

    /** Les issues d'une version qui disent le service réalisé, au moins en partie. */
    private static final Set<NatureDeRealisation> REALISEES = Set.of(NatureDeRealisation.REALISE,
            NatureDeRealisation.PARTIELLEMENT_REALISE);

    /** Les mécanismes où l'auteur de la confirmation est la personne qui a rendu le service. */
    private static final Set<ModeDeConfirmation> PAR_CELUI_QUI_REND = Set.of(ModeDeConfirmation.PAR_L_INTERVENANT,
            ModeDeConfirmation.PAR_LE_PARTENAIRE, ModeDeConfirmation.SIGNATURE_DE_L_USAGER,
            ModeDeConfirmation.GEOLOCALISATION);

    private final FaitsDeFacturationRepository faits;
    private final DepotTarifs tarifs;

    public FaitsDeFacturationJpa(FaitsDeFacturationRepository faits, DepotTarifs tarifs) {
        this.faits = faits;
        this.tarifs = tarifs;
    }

    @Override
    @Transactional(readOnly = true)
    public FaitsDuPrestataire faits(ContexteAutorisation contexte, UUID partenaire, LocalDate du, LocalDate au,
                                    Set<String> nams) {
        FaitsDeFacturationRepository.Prestataire prestataire = new FaitsDeFacturationRepository.Prestataire(
                contexte.etablissement().code(), partenaire, du.atStartOfDay(ZoneOffset.UTC).toInstant(),
                au.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant());
        Map<String, IdentifiantUsager> usagers = nams.isEmpty() ? Map.of()
                : faits.usagers(prestataire.etablissement(), nams).stream().collect(Collectors.toMap(
                        FaitsDeFacturationRepository.UsagerLu::nam, lu -> new IdentifiantUsager(lu.identifiant())));
        return new FaitsDuPrestataire(usagers, services(prestataire.etablissement()), couvertures(prestataire),
                tarifs.duPartenaire(contexte, partenaire), autorisations(prestataire),
                realises(prestataire, usagers.values()), dejaFactures(prestataire));
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> codes(ContexteAutorisation contexte) {
        return Set.copyOf(services(contexte.etablissement().code()).keySet());
    }

    /** Les services offerts, par code et par code externe. */
    private Map<String, IdentifiantValeur> services(String etablissement) {
        Map<String, IdentifiantValeur> services = new HashMap<>();
        for (FaitsDeFacturationRepository.ServiceLu service : faits.services(etablissement)) {
            IdentifiantValeur id = new IdentifiantValeur(service.identifiant());
            services.put(service.code(), id);
            Optional.ofNullable(service.codeExterne()).ifPresent(externe -> services.put(externe, id));
        }
        return services;
    }

    private List<FaitsDuPrestataire.Couverture> couvertures(FaitsDeFacturationRepository.Prestataire prestataire) {
        return faits.couvertures(prestataire).stream().map(lue -> new FaitsDuPrestataire.Couverture(
                new IdentifiantValeur(lue.service()), lue.debut(), Optional.ofNullable(lue.fin()))).toList();
    }

    private List<FaitsDuPrestataire.Autorisation> autorisations(FaitsDeFacturationRepository.Prestataire prestataire) {
        return faits.autorisations(prestataire).stream().map(lue -> new FaitsDuPrestataire.Autorisation(
                new IdentifiantUsager(lue.usager()), new IdentifiantValeur(lue.service()), lue.confieLe(),
                Optional.ofNullable(lue.termineLe()))).toList();
    }

    private List<FaitsDuPrestataire.Realise> realises(FaitsDeFacturationRepository.Prestataire prestataire,
                                                      Collection<IdentifiantUsager> usagers) {
        if (usagers.isEmpty()) {
            return List.of();
        }
        return faits.realises(prestataire, usagers.stream().map(IdentifiantUsager::valeur).toList(), REALISEES,
                PAR_CELUI_QUI_REND).stream().map(lu -> new FaitsDuPrestataire.Realise(
                new IdentifiantUsager(lu.usager()), new IdentifiantValeur(lu.service()),
                LocalDate.ofInstant(lu.debut(), ZoneOffset.UTC), Duration.ofMinutes(lu.dureeMinutes()),
                lu.parLePrestataire() ? FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE
                        : FaitsDuPrestataire.RenduPar.UN_AUTRE)).toList();
    }

    /** Les lignes déjà facturées par ce prestataire, en {@code NAM|jour|service}. */
    private Set<String> dejaFactures(FaitsDeFacturationRepository.Prestataire prestataire) {
        return faits.dejaFactures(prestataire).stream()
                .map(lue -> lue.nam() + "|" + lue.jour() + "|" + lue.service()).collect(Collectors.toSet());
    }
}
