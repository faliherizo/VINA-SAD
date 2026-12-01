package ca.vinaitsolution.telesoin.application.securite;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.securite.DecisionDeQualification;
import ca.vinaitsolution.telesoin.domain.securite.DepotDetections;
import ca.vinaitsolution.telesoin.domain.securite.DepotEvenementsDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.Detection;
import ca.vinaitsolution.telesoin.domain.securite.EvenementDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.Ouverture;
import ca.vinaitsolution.telesoin.domain.securite.Qualification;
import ca.vinaitsolution.telesoin.domain.securite.Signature;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * FONC-S08 (Contrat 10.23.05 a) — une personne de l'exploitation qualifie chaque détection : elle
 * l'ouvre en événement, ou l'écarte en disant pourquoi.
 *
 * <p>Ouverte, la détection devient un événement dont la prise de connaissance est l'instant du constat,
 * non celui de la qualification : la plateforme savait dès qu'elle a relevé les traces, et le délai de
 * signalement mesuré doit compter aussi le temps mis à les lire.
 */
public class QualifierLesDetections {

    private final DepotDetections detections;
    private final DepotEvenementsDeSecurite evenements;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public QualifierLesDetections(DepotDetections detections, DepotEvenementsDeSecurite evenements, Clock horloge,
                                  Supplier<UUID> identifiants) {
        this.detections = detections;
        this.evenements = evenements;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /**
     * @param titre intitulé de l'événement, exigé pour l'ouvrir
     */
    public record DemandeDeQualification(DecisionDeQualification decision, String motif, String titre) {
    }

    public List<VueDetection> aQualifier(ContexteAutorisation contexte) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return detections.aQualifier().stream().map(VueDetection::de).toList();
    }

    @Journalise(ActeJournalise.QUALIFIER_UNE_DETECTION_DE_SECURITE)
    public VueDetection qualifier(ContexteAutorisation contexte, @EtablissementVise String code, UUID detection,
                                  DemandeDeQualification demande) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        Detection courante = detections.de(new IdentifiantEtablissement(code), detection)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.securite.aucune-detection-etablissement",
                        "Aucune détection « {{detection}} » pour l'établissement « {{code}} ».",
                        ParametreDeRefus.texte("detection", String.valueOf(detection)),
                        ParametreDeRefus.texte("code", String.valueOf(code))));
        Signature signature = new Signature(contexte.identifiantUtilisateur(), horloge.instant());
        Optional<EvenementDeSecurite> ouvert = demande.decision() == DecisionDeQualification.OUVERTE
                ? Optional.of(EvenementDeSecurite.ouvrir(identifiants.get(), courante.etablissement(),
                        new Ouverture(demande.titre(), courante.constat().releveA(), detection, signature)))
                : Optional.empty();
        Qualification qualification = new Qualification(demande.decision(), demande.motif(),
                ouvert.map(EvenementDeSecurite::identifiant).orElse(null), signature);
        Detection qualifiee = courante.qualifier(qualification);
        ouvert.ifPresent(evenements::ouvrir);
        detections.qualifier(detection, qualification);
        return VueDetection.de(qualifiee);
    }
}
