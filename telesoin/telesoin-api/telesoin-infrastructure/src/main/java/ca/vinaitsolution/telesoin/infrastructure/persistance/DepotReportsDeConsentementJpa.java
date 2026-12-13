package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.consentement.DepotReportsDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.ReportDeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des reports de consentement à la fusion (US-647), cloisonné par établissement. */
@Repository
public class DepotReportsDeConsentementJpa implements DepotReportsDeConsentement {

    private final Repositories.ReportDeConsentementRepository repository;

    public DepotReportsDeConsentementJpa(Repositories.ReportDeConsentementRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void enregistrer(ReportDeConsentement report) {
        ReportDeConsentementJpa ligne = new ReportDeConsentementJpa();
        ligne.setIdentifiant(report.identifiant());
        ligne.setEtablissement(report.etablissement().code());
        ligne.setCause(report.cause());
        ligne.setConserveId(report.conserve().valeur());
        ligne.setOrigine(report.origine());
        ligne.setReporte(report.reporte().orElse(null));
        ligne.setReporteLe(report.reporteLe());
        ligne.setRetabliLe(report.retabliLe().orElse(null));
        ligne.setRetabli(report.retabli().orElse(null));
        repository.save(ligne);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReportDeConsentement> parCause(ContexteAutorisation contexte, UUID cause) {
        return repository.findByEtablissementAndCauseOrderByReporteLeAscIdentifiantAsc(contexte.etablissement().code(),
                cause).stream().map(DepotReportsDeConsentementJpa::versDomaine).toList();
    }

    private static ReportDeConsentement versDomaine(ReportDeConsentementJpa ligne) {
        return new ReportDeConsentement(ligne.getIdentifiant(), new IdentifiantEtablissement(ligne.getEtablissement()),
                ligne.getCause(), new IdentifiantUsager(ligne.getConserveId()), ligne.getOrigine(),
                Optional.ofNullable(ligne.getReporte()), ligne.getReporteLe(), Optional.ofNullable(ligne.getRetabliLe()),
                Optional.ofNullable(ligne.getRetabli()));
    }
}
