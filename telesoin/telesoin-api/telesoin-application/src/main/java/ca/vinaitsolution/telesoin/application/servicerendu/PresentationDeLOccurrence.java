package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueOccurrence;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import java.util.List;
import java.util.Optional;

/**
 * Une occurrence telle que l'écran la montre (ADR-0043) : le prévu, le service rendu et ses versions, les
 * écarts, et ce que la personne peut y faire — les mécanismes qu'elle peut employer, proposer une
 * correction, en décider.
 */
final class PresentationDeLOccurrence {

    private final AccesAuxServicesRendus acces;
    private final MecanismesDeConfirmation mecanismes;

    PresentationDeLOccurrence(AccesAuxServicesRendus acces, MecanismesDeConfirmation mecanismes) {
        this.acces = acces;
        this.mecanismes = mecanismes;
    }

    VueOccurrence vue(ContexteAutorisation contexte, OccurrencePrevue prevue) {
        Optional<ServiceRendu> service = acces.sources().services().deLOccurrence(contexte, prevue.identifiant());
        ReglesDesServicesRendus regles = acces.regles(contexte);
        LectureDesServicesRendus lecture = LectureDesServicesRendus.pour(acces, contexte, List.of(prevue));
        List<ModeDeConfirmation> employables = prevue.annulee() ? List.of()
                : mecanismes.offerts(contexte, prevue, acces, regles);
        List<String> offerts = employables.stream().map(ModeDeConfirmation::name).toList();
        // Une correction se propose par un mécanisme sans preuve (ADR-0103).
        boolean peutProposer = service.isPresent() && employables.stream().anyMatch(mode -> !mode.exigeUnePreuve())
                && contexte.possedePermission("services-rendus.corrections.proposer", Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_PILOTAGE);
        boolean peutApprouver = service.flatMap(ServiceRendu::correctionEnAttente)
                .filter(attente -> !attente.signature().auteur().equals(contexte.identifiantUtilisateur()))
                .isPresent() && peutDecider(contexte, prevue);
        // Le partenaire voit le minimum nécessaire à sa confirmation : ni les intervenants de l'établissement, ni
        // le rapprochement avec ce qu'autorisent demandes et plans (critère 8.3, ADR-0047).
        boolean partenaire = AccesAuxServicesRendus.agitPourUnPartenaire(contexte);
        return new VueOccurrence(prevue.identifiant().toString(), prevue.jour(), lecture.local(prevue.periode().debut()),
                lecture.local(prevue.periode().fin()), lecture.usager(prevue), lecture.equipe(prevue),
                lecture.service(prevue.service()), prevue.lieu(), prevue.duree().toMinutes(), prevue.annulee(),
                partenaire ? List.of() : prevue.intervenants().stream().sorted().toList(), offerts, peutProposer,
                peutApprouver, service.map(lecture::service).orElse(null),
                partenaire ? List.of()
                        : LectureDesServicesRendus.ecarts(new Rapprochements(acces, contexte).de(prevue, service)),
                lecture.choix(regles), mecanismes.signatureSurPlace(contexte, employables)
                .map(offre -> new VueSignatureSurPlace(offre.fournisseur(), offre.origine())).orElse(null));
    }

    /** La permission d'approuver, et l'équipe de l'occurrence dans sa portée. */
    boolean peutDecider(ContexteAutorisation contexte, OccurrencePrevue prevue) {
        return contexte.possedePermission("services-rendus.corrections.approuver", Role.ROLE_TS_PILOTAGE)
                && acces.couvre(contexte, AccesAuxServicesRendus.APPROUVER, prevue.equipe());
    }
}
