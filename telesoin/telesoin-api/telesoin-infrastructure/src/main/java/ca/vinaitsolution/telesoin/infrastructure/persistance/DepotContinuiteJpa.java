package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.continuite.DepotContinuite;
import ca.vinaitsolution.telesoin.domain.continuite.ElementDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.Reprise;
import ca.vinaitsolution.telesoin.domain.continuite.SuspensionDesServices;
import ca.vinaitsolution.telesoin.domain.continuite.TransfertDeCharge;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des suspensions de services et des transferts de charge (critères 2.7, 5.11 et 5.12, Liquibase 090,
 * ADR-0044; ADR-0229). Tout s'ajoute : la base, sur PostgreSQL, refuse de réécrire ou d'effacer hors des destructions
 * consignées.
 */
@Repository
public class DepotContinuiteJpa implements DepotContinuite {

    private final SuspensionsDeServicesRepository suspensions;
    private final ReprisesDeServicesRepository reprises;
    private final OccurrencesSuspenduesRepository occurrences;
    private final TransfertsDeChargeRepository transferts;
    private final ElementsTransferesRepository elements;

    public DepotContinuiteJpa(SuspensionsDeServicesRepository suspensions, ReprisesDeServicesRepository reprises,
                              OccurrencesSuspenduesRepository occurrences, TransfertsDeChargeRepository transferts,
                              ElementsTransferesRepository elements) {
        this.suspensions = suspensions;
        this.reprises = reprises;
        this.occurrences = occurrences;
        this.transferts = transferts;
        this.elements = elements;
    }

    @Override
    @Transactional
    public void suspendre(SuspensionDesServices suspension) {
        suspensions.save(SuspensionDeServicesJpa.de(suspension));
        toucher(suspension, suspension.suspendues(), OccurrenceSuspendueJpa.SUSPENSION);
    }

    @Override
    @Transactional
    public void reprendre(SuspensionDesServices reprise) {
        reprises.save(RepriseDeServicesJpa.de(UUID.randomUUID(), reprise, reprise.reprise().orElseThrow()));
        toucher(reprise, reprise.reprises(), OccurrenceSuspendueJpa.REPRISE);
    }

    private void toucher(SuspensionDesServices suspension, List<UUID> touchees, String geste) {
        occurrences.saveAll(touchees.stream().map(occurrence -> OccurrenceSuspendueJpa.de(UUID.randomUUID(),
                suspension, occurrence, geste)).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SuspensionDesServices> suspension(ContexteAutorisation contexte, UUID identifiant) {
        return completerLesSuspensions(contexte, suspensions.parIdentifiant(contexte.etablissement().code(), identifiant)).stream()
                .findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SuspensionDesServices> suspensionsDe(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return completerLesSuspensions(contexte, suspensions.deLUsager(contexte.etablissement().code(), usager.valeur()));
    }

    private List<SuspensionDesServices> completerLesSuspensions(ContexteAutorisation contexte,
                                                                 List<SuspensionsDeServicesRepository.SuspensionLue> lues) {
        if (lues.isEmpty()) {
            return List.of();
        }
        Map<UUID, Map<String, List<UUID>>> touchees = new HashMap<>();
        occurrences.findByEtablissementAndSuspensionInOrderByIdentifiantAsc(contexte.etablissement().code(),
                lues.stream().map(lue -> lue.suspension().identifiant()).toList()).forEach(ligne -> touchees
                .computeIfAbsent(ligne.suspension(), cle -> new HashMap<>())
                .computeIfAbsent(ligne.geste(), cle -> new ArrayList<>()).add(ligne.occurrence()));
        return lues.stream().map(lue -> {
            Map<String, List<UUID>> siennes = touchees.getOrDefault(lue.suspension().identifiant(), Map.of());
            Optional<Reprise> reprise = Optional.ofNullable(lue.reprise()).map(RepriseDeServicesJpa::versDomaine);
            return lue.suspension().versDomaine(reprise,
                    siennes.getOrDefault(OccurrenceSuspendueJpa.SUSPENSION, List.of()),
                    siennes.getOrDefault(OccurrenceSuspendueJpa.REPRISE, List.of()));
        }).toList();
    }

    @Override
    @Transactional
    public void transferer(TransfertDeCharge transfert) {
        transferts.save(TransfertDeChargeJpa.de(transfert));
        elements.saveAll(IntStream.rangeClosed(1, transfert.elements().size())
                .mapToObj(rang -> ElementTransfereJpa.de(UUID.randomUUID(), transfert, rang)).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransfertDeCharge> transferts(ContexteAutorisation contexte, Optional<IdentifiantUsager> usager) {
        String etablissement = contexte.etablissement().code();
        return completerLesTransferts(contexte, usager.map(vise -> transferts.deLUsager(etablissement, vise.valeur()))
                .orElseGet(() -> transferts.findByEtablissementOrderByTransfereADescIdentifiantAsc(etablissement)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TransfertDeCharge> transfert(ContexteAutorisation contexte, UUID identifiant) {
        return completerLesTransferts(contexte, transferts.findByIdentifiantAndEtablissement(identifiant,
                contexte.etablissement().code()).stream().toList()).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> rendus(ContexteAutorisation contexte) {
        return Set.copyOf(transferts.rendus(contexte.etablissement().code()));
    }

    private List<TransfertDeCharge> completerLesTransferts(ContexteAutorisation contexte, List<TransfertDeChargeJpa> lus) {
        if (lus.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<ElementDeCharge>> parTransfert = new HashMap<>();
        elements.findByEtablissementAndTransfertInOrderByTransfertAscRangAsc(contexte.etablissement().code(),
                lus.stream().map(TransfertDeChargeJpa::identifiant).toList()).forEach(element -> parTransfert
                .computeIfAbsent(element.transfert(), cle -> new ArrayList<>()).add(element.versDomaine()));
        return lus.stream().map(lu -> lu.versDomaine(parTransfert.getOrDefault(lu.identifiant(), List.of()))).toList();
    }
}
