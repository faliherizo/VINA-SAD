package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.consentement.DepotReportsDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.ReportDeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Les consentements à des tiers à la fusion de deux dossiers, et à son annulation (critère 19.7, US-647, ADR-0028) :
 * reportés au dossier conservé, où l'usager les gère et les révoque désormais; rendus au dossier versé à
 * l'annulation, sauf ceux qu'il a révoqués entre-temps. La règle de chaque décision est au domaine
 * ({@link ReportDeConsentement}).
 */
public class ConsentementsALaFusion {

    static final String MOTIF_DU_REPORT = "Reporté au dossier conservé par la fusion des dossiers";
    static final String MOTIF_DE_L_ANNULATION = "Fusion des dossiers annulée : rendu au dossier versé";

    private final DepotConsentements consentements;
    private final DepotReportsDeConsentement reports;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public ConsentementsALaFusion(DepotConsentements consentements, DepotReportsDeConsentement reports, Clock horloge,
                                  Supplier<UUID> identifiants) {
        this.consentements = consentements;
        this.reports = reports;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /** Reporte au dossier conservé les consentements actifs du dossier versé; rend leur nombre. */
    public int reporter(ContexteAutorisation contexte, UUID cause, IdentifiantUsager verse,
                        IdentifiantUsager conserve) {
        Instant maintenant = horloge.instant();
        List<Consentement> duConserve = consentements.deLUsager(contexte, conserve);
        List<Consentement> actifs = consentements.deLUsager(contexte, verse).stream()
                .filter(consentement -> consentement.estActifA(maintenant)).toList();
        actifs.forEach(origine -> reporter(contexte, cause, origine, new Destination(conserve, duConserve),
                maintenant));
        return actifs.size();
    }

    /** Rend au dossier versé les consentements reportés par cette fusion. Idempotente. */
    public void retablir(ContexteAutorisation contexte, UUID cause) {
        Instant maintenant = horloge.instant();
        reports.parCause(contexte, cause).stream().filter(report -> !report.estRetabli())
                .forEach(report -> retablir(contexte, report, maintenant));
    }

    /** Le nombre de consentements que cette fusion a reportés. */
    public int reportes(ContexteAutorisation contexte, UUID cause) {
        return reports.parCause(contexte, cause).size();
    }

    private record Destination(IdentifiantUsager dossier, List<Consentement> consentements) {
    }

    private void reporter(ContexteAutorisation contexte, UUID cause, Consentement origine, Destination conserve,
                          Instant maintenant) {
        Optional<UUID> reporte = Optional.empty();
        if (ReportDeConsentement.aAccorderAuConserve(origine, conserve.consentements(), maintenant)) {
            reporte = Optional.of(accorder(contexte, origine, conserve.dossier(), maintenant));
        }
        origine.revoquer(MOTIF_DU_REPORT, maintenant);
        consentements.enregistrer(origine);
        reports.enregistrer(new ReportDeConsentement(identifiants.get(), contexte.etablissement(), cause,
                conserve.dossier(), origine.identifiant(), reporte, maintenant, Optional.empty(), Optional.empty()));
    }

    private void retablir(ContexteAutorisation contexte, ReportDeConsentement report, Instant maintenant) {
        Optional<Consentement> origine = consentements.parIdentifiant(contexte, report.origine());
        List<Consentement> duConserve = consentements.deLUsager(contexte, report.conserve());
        Optional<UUID> rendu = origine.filter(lu -> ReportDeConsentement.aRetablir(lu, duConserve, maintenant))
                .map(lu -> accorder(contexte, lu, lu.usager(), maintenant));
        report.reporte().flatMap(reporte -> duConserve.stream()
                        .filter(consentement -> consentement.identifiant().equals(reporte)).findFirst())
                .filter(reporte -> reporte.estActifA(maintenant)).ifPresent(reporte -> {
                    reporte.revoquer(MOTIF_DE_L_ANNULATION, maintenant);
                    consentements.enregistrer(reporte);
                });
        reports.enregistrer(report.clore(maintenant, rendu));
    }

    private UUID accorder(ContexteAutorisation contexte, Consentement modele, IdentifiantUsager dossier,
                          Instant maintenant) {
        Consentement accorde = Consentement.accorder(dossier, contexte.etablissement(),
                new Consentement.Beneficiaire(modele.beneficiaire(), modele.typeBeneficiaire(), modele.portee()),
                maintenant, contexte.identifiantUtilisateur());
        consentements.enregistrer(accorde);
        return accorde.identifiant();
    }
}
