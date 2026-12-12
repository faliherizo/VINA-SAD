package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Un changement de situation signalé par un système source autorisé (critère 5.4, ADR-0063) : une hospitalisation,
 * un hébergement, un décès ou un retour à domicile, rapproché d'un usager par son identifiant source. C'est une alerte
 * à l'équipe, non une décision : la suspension est proposée, jamais faite d'office. Il se décide une seule fois —
 * suspendre (la suspension est nommée) ou écarter, avec un motif —, et reste au dossier avec le message qui l'a dit.
 *
 * <p>La source peut l'annuler (ADT^A11, A12, A13, A52, A53) : rien n'est alors repris ni levé d'office. Décidé ou non, il redevient à
 * traiter jusqu'à ce que l'équipe prenne acte de l'annulation, avec un motif (US-465).
 */
public record ChangementDeSituation(UUID identifiant, IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                                    NatureDeSituation nature, Instant survenue, Signalement signalement,
                                    Optional<Decision> decision, Optional<Annulation> annulation) {

    public static final int MOTIF_MAXIMUM = 500;

    /**
     * D'où vient l'alerte : le message au journal, sa source (MSH-3), l'instant où elle est arrivée et l'épisode dont
     * elle parle : l'événement qui l'a dite (A01, A03…) et le séjour (PV1-19), s'ils sont connus.
     */
    public record Signalement(UUID message, String source, Instant le, String evenement, String sejour) {

        public Signalement(UUID message, String source, Instant le) {
            this(message, source, le, "", "");
        }

        public Signalement {
            evenement = evenement == null ? "" : evenement;
            sejour = sejour == null ? "" : sejour.strip();
            if (message == null || source == null || source.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.interfacage.changement-situation-nomme-message-source-qui-ont",
                        "Un changement de situation nomme le message et la source qui l'ont dit.");
            }
        }
    }

    /** L'issue retenue par l'équipe. */
    public enum Issue {
        SUSPENDU,
        ECARTE
    }

    /** La décision : l'issue, la suspension faite s'il y a lieu, le motif, qui et quand. */
    public record Decision(Issue issue, Optional<UUID> suspension, String motif, String par, Instant le) {

        public Decision {
            if (issue == null || par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.interfacage.decision-issue-auteur-instant",
                        "Une décision a une issue, un auteur et un instant.");
            }
            suspension = suspension == null ? Optional.empty() : suspension;
            motif = motif == null ? "" : motif.strip();
            if (issue == Issue.SUSPENDU && suspension.isEmpty()) {
                throw new RegleMetierViolee("refus.domaine.interfacage.suspendre-nomme-suspension-faite",
                        "Suspendre nomme la suspension faite.");
            }
            if (issue == Issue.ECARTE && motif.isEmpty()) {
                throw new RegleMetierViolee("refus.domaine.interfacage.ecarter-changement-situation-exige-motif",
                        "Écarter un changement de situation exige un motif.");
            }
            if (motif.length() > MOTIF_MAXIMUM) {
                throw new RegleMetierViolee("refus.domaine.interfacage.motif-tient-500-caracteres",
                        "Le motif tient en 500 caractères.");
            }
        }
    }

    /** L'annulation par la source : le message qui l'a dite, sa source, l'instant, et la prise en acte de l'équipe. */
    public record Annulation(UUID message, String source, Instant le, Optional<PriseEnActe> acte) {

        public Annulation {
            if (message == null || source == null || source.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.interfacage.annulation-nomme-message-source-qui-ont-dite",
                        "Une annulation nomme le message et la source qui l'ont dite.");
            }
            acte = acte == null ? Optional.empty() : acte;
        }
    }

    /** L'équipe a pris acte de l'annulation : ce qu'elle en a conclu, qui et quand. */
    public record PriseEnActe(String motif, String par, Instant le) {

        public PriseEnActe {
            motif = motif == null ? "" : motif.strip();
            if (motif.isEmpty() || motif.length() > MOTIF_MAXIMUM) {
                throw new RegleMetierViolee("refus.domaine.interfacage.prendre-acte-annulation-exige-motif-500-caracteres",
                        "Prendre acte d'une annulation exige un motif de 500 caractères au plus.");
            }
            if (par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.interfacage.prise-acte-auteur-instant",
                        "Une prise en acte a un auteur et un instant.");
            }
        }
    }

    public ChangementDeSituation(UUID identifiant, IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                                 NatureDeSituation nature, Instant survenue, Signalement signalement,
                                 Optional<Decision> decision) {
        this(identifiant, etablissement, usager, nature, survenue, signalement, decision, Optional.empty());
    }

    public ChangementDeSituation {
        if (identifiant == null || etablissement == null || usager == null || nature == null || survenue == null
                || signalement == null) {
            throw new RegleMetierViolee("refus.domaine.interfacage.changement-situation-vise-usager-nature-date-source",
                    "Un changement de situation vise un usager, a une nature, une date et une "
                    + "source.");
        }
        decision = decision == null ? Optional.empty() : decision;
        annulation = annulation == null ? Optional.empty() : annulation;
    }

    /** Attend l'équipe : pas encore décidé, ou annulé par la source sans que l'équipe en ait pris acte. */
    public boolean estADecider() {
        return annulation.map(dite -> dite.acte().isEmpty()).orElse(decision.isEmpty());
    }

    /**
     * Dit-il déjà cette situation pour ce séjour, sans avoir été annulé ? Un transfert (A02) d'une unité de soins à
     * une autre ne signale pas une seconde hospitalisation (ADR-0232). Un séjour non nommé ne couvre rien : mieux vaut
     * une alerte de trop qu'un changement manqué.
     */
    public boolean ditDeja(NatureDeSituation situation, String sejour) {
        return annulation.isEmpty() && nature == situation && !sejour.isBlank()
                && sejour.strip().equals(signalement.sejour());
    }

    /** Le changement décidé; une seconde décision est refusée. */
    public ChangementDeSituation decider(Decision retenue) {
        if (decision.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.interfacage.changement-situation-deja-ete-traite",
                    "Ce changement de situation a déjà été traité.");
        }
        if (annulation.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.interfacage.changement-situation-ete-annule-source-prenez-acte",
                    "Ce changement de situation a été annulé par la source : prenez-en acte.");
        }
        return new ChangementDeSituation(identifiant, etablissement, usager, nature, survenue, signalement,
                Optional.of(retenue));
    }

    /** Le changement annulé par la source; sa décision, s'il en a une, demeure. */
    public ChangementDeSituation annuler(UUID message, String source, Instant le) {
        if (annulation.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.interfacage.changement-situation-deja-ete-annule-source",
                    "Ce changement de situation a déjà été annulé par la source.");
        }
        return avec(new Annulation(message, source, le, Optional.empty()));
    }

    /** L'annulation dont l'équipe prend acte, une seule fois. */
    public ChangementDeSituation prendreActe(PriseEnActe acte) {
        Annulation dite = annulation.filter(recue -> recue.acte().isEmpty()).orElseThrow(() ->
                new RegleMetierViolee("refus.domaine.interfacage.aucune-annulation-changement-attend-etre-prise-acte",
                        "Aucune annulation de ce changement n'attend d'être prise en acte."));
        return avec(new Annulation(dite.message(), dite.source(), dite.le(), Optional.of(acte)));
    }

    private ChangementDeSituation avec(Annulation dite) {
        return new ChangementDeSituation(identifiant, etablissement, usager, nature, survenue, signalement, decision,
                Optional.of(dite));
    }
}
