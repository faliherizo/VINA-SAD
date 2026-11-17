package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotProvenanceQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Licence;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProvenanceQuestionnaire;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur de la provenance des questionnaires. */
@Repository
@Transactional
public class DepotProvenanceQuestionnairesJpa implements DepotProvenanceQuestionnaires {

    private final Repositories.ProvenanceQuestionnaireRepository repository;

    public DepotProvenanceQuestionnairesJpa(
            Repositories.ProvenanceQuestionnaireRepository repository) {
        this.repository = repository;
    }

    @Override
    public void enregistrer(ProvenanceQuestionnaire provenance) {
        ProvenanceQuestionnaireJpa.Cle cle = new ProvenanceQuestionnaireJpa.Cle(
                provenance.etablissement().code(), provenance.code());
        ProvenanceQuestionnaireJpa jpa = repository.findById(cle)
                .orElseGet(ProvenanceQuestionnaireJpa::new);
        jpa.setCle(cle);
        jpa.setLicence(provenance.licence().name());
        jpa.setSource(provenance.source());
        jpa.setReference(provenance.reference());
        jpa.setConfirmePar(provenance.confirmePar());
        jpa.setConfirmeA(provenance.confirmeA());
        repository.save(jpa);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProvenanceQuestionnaire> provenanceDe(ContexteAutorisation contexte,
                                                          String code) {
        return repository
                .findById(new ProvenanceQuestionnaireJpa.Cle(contexte.etablissement().code(), code))
                .map(DepotProvenanceQuestionnairesJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProvenanceQuestionnaire> toutes(ContexteAutorisation contexte) {
        return repository.findByCleEtablissementOrderByCleCodeAsc(contexte.etablissement().code())
                .stream().map(DepotProvenanceQuestionnairesJpa::versDomaine).toList();
    }

    private static ProvenanceQuestionnaire versDomaine(ProvenanceQuestionnaireJpa jpa) {
        return new ProvenanceQuestionnaire(
                jpa.getCle().getCode(),
                new IdentifiantEtablissement(jpa.getCle().getEtablissement()),
                Licence.valueOf(jpa.getLicence()),
                jpa.getSource(),
                jpa.getReference(),
                jpa.getConfirmePar(),
                jpa.getConfirmeA());
    }
}
