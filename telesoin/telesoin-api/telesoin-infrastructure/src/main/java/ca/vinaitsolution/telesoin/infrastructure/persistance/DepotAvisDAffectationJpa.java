package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.route.AvisDAffectation;
import ca.vinaitsolution.telesoin.domain.route.DepotAvisDAffectation;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Avis d'affectation et leur prise de connaissance (critère 6.5; ADR-0069, Liquibase 113; ADR-0229), en ajout seul. */
@Repository
public class DepotAvisDAffectationJpa implements DepotAvisDAffectation {

    private final AvisDAffectationRepository avis;

    public DepotAvisDAffectationJpa(AvisDAffectationRepository avis) {
        this.avis = avis;
    }

    @Override
    @Transactional
    public void ajouter(List<AvisDAffectation> nouveaux) {
        avis.saveAll(nouveaux.stream().map(AvisDAffectationJpa::de).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvisDAffectation> deLIntervenant(ContexteAutorisation contexte, String intervenant, Instant depuis) {
        return avis.deLIntervenant(contexte.etablissement().code(), intervenant, depuis).stream()
                .map(lu -> lu.avis().versDomaine(lu.prisLe())).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AvisDAffectation> avis(ContexteAutorisation contexte, UUID identifiant) {
        return avis.avis(contexte.etablissement().code(), identifiant).stream()
                .map(lu -> lu.avis().versDomaine(lu.prisLe())).findFirst();
    }

    /** Une seconde prise de connaissance ne s'inscrit pas : la première date fait foi. */
    @Override
    @Transactional
    public void prendreConnaissance(ContexteAutorisation contexte, UUID identifiant, Instant le) {
        avis.prendreConnaissance(contexte.etablissement().code(), identifiant, le);
    }
}
