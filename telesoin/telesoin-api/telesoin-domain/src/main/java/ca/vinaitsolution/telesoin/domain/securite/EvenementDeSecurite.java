package ca.vinaitsolution.telesoin.domain.securite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Événement de sécurité impliquant des renseignements personnels ou de santé (Contrat 10.23.05).
 *
 * <p>Immuable et en ajout seul : rien ne se modifie ni ne s'efface. Le signalement est consigné une
 * fois, tel que l'organisme l'a reçu; ce qui s'apprend ensuite s'ajoute, daté et signé. C'est ce qui
 * permet de répondre après coup à « que saviez-vous, et quand l'avez-vous dit ? ».
 */
public final class EvenementDeSecurite {

    private final UUID identifiant;
    private final IdentifiantEtablissement etablissement;
    private final Ouverture ouverture;
    private final SuitesDeLEvenement suites;

    public EvenementDeSecurite(UUID identifiant, IdentifiantEtablissement etablissement, Ouverture ouverture,
                               SuitesDeLEvenement suites) {
        if (identifiant == null || etablissement == null || ouverture == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.evenement-porte-identifiant-etablissement-ouverture",
                    "Un événement porte son identifiant, son établissement et son ouverture.");
        }
        this.identifiant = identifiant;
        this.etablissement = etablissement;
        this.ouverture = ouverture;
        this.suites = suites == null ? SuitesDeLEvenement.aucune() : suites;
    }

    public static EvenementDeSecurite ouvrir(UUID identifiant, IdentifiantEtablissement etablissement,
                                             Ouverture ouverture) {
        return new EvenementDeSecurite(identifiant, etablissement, ouverture, SuitesDeLEvenement.aucune());
    }

    public UUID identifiant() {
        return identifiant;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public Ouverture ouverture() {
        return ouverture;
    }

    public SuitesDeLEvenement suites() {
        return suites;
    }

    public EtapeDeLEvenement etape() {
        if (suites.rapport() != null) {
            return EtapeDeLEvenement.RAPPORT_PRODUIT;
        }
        return suites.signalement() == null ? EtapeDeLEvenement.A_SIGNALER : EtapeDeLEvenement.SIGNALE;
    }

    /** Écart entre la prise de connaissance et le signalement, une fois signalé. */
    public Optional<Duration> delaiDeSignalement() {
        return suites.signalementEventuel()
                .map(signalement -> Duration.between(ouverture.priseDeConnaissance(), signalement.signature().a()));
    }

    /**
     * Écart à mesurer contre l'exigence « immédiat » : le délai de signalement s'il a eu lieu, sinon le
     * temps écoulé depuis la prise de connaissance — un événement non signalé voit son écart grandir.
     */
    public Duration ecartDeSignalement(Instant maintenant) {
        return delaiDeSignalement().orElseGet(() -> Duration.between(ouverture.priseDeConnaissance(), maintenant));
    }

    public <T extends InscriptionAuRegistre> List<T> inscriptions(Class<T> nature) {
        return suites.inscriptions().stream().filter(nature::isInstance).map(nature::cast).toList();
    }

    public EvenementDeSecurite signaler(Signalement signalement) {
        Objects.requireNonNull(signalement, "signalement");
        if (suites.signalement() != null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.evenement-signale-apprend-ensuite-ajoute-complement-10",
                    "Cet événement est déjà signalé : ce qui s'apprend ensuite s'ajoute en complément "
                    + "(10.23.05 b, « au fur et à mesure »).");
        }
        return new EvenementDeSecurite(identifiant, etablissement, ouverture,
                new SuitesDeLEvenement(signalement, suites.inscriptions(), suites.rapport()));
    }

    public EvenementDeSecurite inscrire(InscriptionAuRegistre inscription) {
        Objects.requireNonNull(inscription, "inscription");
        if (inscription instanceof Complement && suites.signalement() == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.complement-precise-signalement-signalez-abord-evenement",
                    "Un complément précise un signalement : signalez d'abord l'événement.");
        }
        if (inscription instanceof CompteRenduDeMesure compteRendu && !mesureInscrite(compteRendu.mesure())) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.compte-rendu-vise-mesure-inscrite-evenement",
                    "Le compte rendu vise une mesure qui n'est pas inscrite à cet événement.");
        }
        List<InscriptionAuRegistre> suivantes = new ArrayList<>(suites.inscriptions());
        suivantes.add(inscription);
        return new EvenementDeSecurite(identifiant, etablissement, ouverture,
                new SuitesDeLEvenement(suites.signalement(), suivantes, suites.rapport()));
    }

    /** Le rapport conclut l'enquête sur un événement signalé; il n'y en a qu'un. */
    public EvenementDeSecurite rapporter(RapportPostEvenement rapport) {
        Objects.requireNonNull(rapport, "rapport");
        if (suites.signalement() == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.signalez-evenement-avant-produire-rapport-post-evenement",
                    "Signalez l'événement avant d'en produire le rapport post-événement.");
        }
        if (suites.rapport() != null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.rapport-post-evenement-produit-information-nouvelle-ajoute",
                    "Le rapport post-événement est déjà produit : une information nouvelle s'ajoute en "
                    + "complément.");
        }
        return new EvenementDeSecurite(identifiant, etablissement, ouverture,
                new SuitesDeLEvenement(suites.signalement(), suites.inscriptions(), rapport));
    }

    private boolean mesureInscrite(UUID mesure) {
        return inscriptions(MesureDeSecurite.class).stream().anyMatch(inscrite -> inscrite.identifiant().equals(mesure));
    }
}
