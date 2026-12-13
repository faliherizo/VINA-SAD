package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.DepotFactures;
import ca.vinaitsolution.telesoin.domain.facturation.DepotTarifs;
import ca.vinaitsolution.telesoin.domain.facturation.FactureDePrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.RapprochementDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.Tarif;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tarifs, factures de prestataires, lignes et décisions (critère 9.1; ADR-0067, Liquibase 111 et 146; ADR-0229), en
 * ajout seul : un numéro de facture déjà reçu du prestataire, une seconde décision sur la même facture sont refusés par
 * la base.
 */
@Repository
public class DepotFacturationJpa implements DepotFactures, DepotTarifs {

    private final TarifsRepository tarifs;
    private final FacturesDePrestatairesRepository factures;
    private final LignesDeFacturesRepository lignes;
    private final DecisionsSurFacturesRepository decisions;

    public DepotFacturationJpa(TarifsRepository tarifs, FacturesDePrestatairesRepository factures,
                               LignesDeFacturesRepository lignes, DecisionsSurFacturesRepository decisions) {
        this.tarifs = tarifs;
        this.factures = factures;
        this.lignes = lignes;
        this.decisions = decisions;
    }

    @Override
    @Transactional
    public void ajouter(Tarif tarif) {
        tarifs.saveAndFlush(TarifJpa.de(tarif));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Tarif> duPartenaire(ContexteAutorisation contexte, UUID partenaire) {
        return tarifs.duPartenaire(contexte.etablissement().code(), partenaire).stream().map(TarifJpa::versDomaine)
                .toList();
    }

    @Override
    @Transactional
    public void enregistrer(FactureDePrestataire facture) {
        factures.saveAndFlush(FactureDePrestataireJpa.de(facture));
        lignes.saveAllAndFlush(facture.lignes().stream().map(rapprochee -> LigneDeFactureJpa.de(
                facture.identifiant(), facture.etablissement().code(), rapprochee)).toList());
    }

    @Override
    @Transactional
    public void decider(FactureDePrestataire decidee) {
        decisions.saveAndFlush(DecisionSurFactureJpa.de(decidee));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FactureDePrestataire> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return avecLeursLignes(factures.facture(contexte.etablissement().code(), identifiant)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FactureDePrestataire> recentes(ContexteAutorisation contexte, Optional<UUID> partenaire, int limite) {
        String etablissement = contexte.etablissement().code();
        return avecLeursLignes(partenaire
                .map(qui -> factures.recentesDuPrestataire(etablissement, qui, Limit.of(limite)))
                .orElseGet(() -> factures.recentes(etablissement, Limit.of(limite))));
    }

    /** Les factures lues, chacune avec ses lignes, lues ensemble dans l'ordre de leur rang. */
    private List<FactureDePrestataire> avecLeursLignes(List<FacturesDePrestatairesRepository.EnteteLue> entetes) {
        if (entetes.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<RapprochementDeFacture.LigneRapprochee>> parFacture = lignes
                .findByFactureInOrderByFactureAscRangAsc(entetes.stream().map(lue -> lue.facture().getId()).toList())
                .stream().collect(Collectors.groupingBy(LigneDeFactureJpa::facture,
                        Collectors.mapping(LigneDeFactureJpa::versDomaine, Collectors.toList())));
        return entetes.stream().map(lue -> lue.facture().versDomaine(parFacture.getOrDefault(lue.facture().getId(),
                List.of()), lue.decision())).toList();
    }
}
