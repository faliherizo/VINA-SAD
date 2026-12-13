package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDeConsultation;
import ca.vinaitsolution.telesoin.domain.servicerendu.LienDeConsultation;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les liens entre occurrences et consultations consignées (critère 5.8; ADR-0076, Liquibase 118; ADR-0229), en ajout
 * seul : relier deux fois ne double rien.
 */
@Repository
public class DepotLiensDeConsultationJpa implements DepotLiensDeConsultation {

    private final LiensDeConsultationRepository liens;

    public DepotLiensDeConsultationJpa(LiensDeConsultationRepository liens) {
        this.liens = liens;
    }

    @Override
    @Transactional
    public void lier(LienDeConsultation lien) {
        liens.lier(lien);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LienDeConsultation> deLOccurrence(ContexteAutorisation contexte, UUID occurrence) {
        return liens.findByEtablissementAndOccurrenceOrderByRelieLeAscConsultationAsc(contexte.etablissement().code(),
                occurrence).stream().map(LienDeConsultationJpa::versDomaine).toList();
    }
}
