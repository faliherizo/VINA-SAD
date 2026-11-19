package ca.vinaitsolution.telesoin.application.bdd.conservation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.conservation.EpurerSelonLeCalendrier.VueEpuration;
import ca.vinaitsolution.telesoin.application.conservation.GererLeCalendrierDeConservation.NouvelleRegle;
import ca.vinaitsolution.telesoin.application.conservation.GererLesGelsDeConservation.Motifs;
import ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.conservation.SituationDeLEpuration;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Étapes de « Épurer selon le calendrier de conservation » (lot TI 9, CE-01 à CE-10), sur le monde en
 * mémoire de la conservation : vrais cas d'utilisation, vrai moteur de destruction, doubles des ports.
 */
public class EtapesDeLEpurationSelonLeCalendrier {

    private final MondeDeLaConservation monde = new MondeDeLaConservation();
    private UUID usager;
    private UUID gel;
    private VueEpuration epuration;
    private RuntimeException refus;

    @Etantdonné("la règle du dossier de l'établissement à {int} mois après l'inscription")
    public void regle(int mois) {
        monde.calendrier.consigner(MondeDeLaConservation.administration("admin.a"), new NouvelleRegle(
                MondeDeLaConservation.DOSSIER.id().valeur(), mois, false, PointDeDepart.INSCRIPTION,
                LocalDate.of(2020, 1, 1), "Calendrier approuvé, règle 100-12"));
    }

    @Etantdonné("un usager inscrit le {string} dans l'établissement")
    public void usager(String jour) {
        usager = monde.inscrire(LocalDate.parse(jour));
    }

    @Etantdonné("{string} a proposé une épuration")
    public void aPropose(String qui) {
        epuration = monde.epurer.proposer(MondeDeLaConservation.administration(qui));
    }

    @Etantdonné("{string} a gelé l'usager")
    public void aGele(String qui) {
        gel = monde.gelsDeConservation.gelerLUsager(MondeDeLaConservation.administration(qui),
                new IdentifiantUsager(usager), new Motifs("Plainte en cours", "Commissaire aux plaintes, 2026-17"));
    }

    @Quand("{string} propose une épuration")
    public void propose(String qui) {
        tenter(() -> epuration = monde.epurer.proposer(MondeDeLaConservation.administration(qui)));
    }

    @Quand("{string} approuve la proposition")
    public void approuve(String qui) {
        approuverComme(MondeDeLaConservation.administration(qui));
    }

    @Quand("une intervenante approuve la proposition")
    public void intervenanteApprouve() {
        approuverComme(MondeDeLaConservation.intervenante());
    }

    @Quand("{string} refuse la proposition pour le motif {string}")
    public void refuse(String qui, String motif) {
        tenter(() -> epuration = monde.epurer.refuser(MondeDeLaConservation.administration(qui),
                epuration.identifiant(), motif));
    }

    @Quand("l'ordonnanceur passe")
    public void ordonnanceur() {
        assertThat(monde.epurer.proposerPourLOrdonnanceur()).isOne();
    }

    @Quand("{string} lève le gel sans nommer d'autorité")
    public void leveSansAutorite(String qui) {
        tenter(() -> monde.gelsDeConservation.lever(MondeDeLaConservation.administration(qui), gel,
                new Motifs("Plainte close", null)));
    }

    @Alors("la demande est refusée avec le message {string}")
    public void refusee(String message) {
        assertThat(refus).as("un refus était attendu").isNotNull();
        assertThat(refus.getMessage()).contains(message);
    }

    @Alors("le geste est refusé faute de droit")
    public void accesRefuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("une proposition attend une décision avec {int} élément")
    public void enAttente(int elements) {
        assertThat(monde.propositions).singleElement().satisfies(proposition -> {
            assertThat(proposition.situation()).isEqualTo(SituationDeLEpuration.EN_ATTENTE);
            assertThat(proposition.elements()).hasSize(elements);
        });
    }

    @Alors("le rapport compte {int} détruit et {int} épargné")
    public void rapport(int detruits, int epargnes) {
        assertThat(epuration.rapport().detruits()).isEqualTo(detruits);
        assertThat(epuration.rapport().epargnes()).isEqualTo(epargnes);
    }

    @Alors("l'usager existe encore")
    public void existe() {
        assertThat(monde.present(usager)).isTrue();
    }

    @Alors("l'usager n'existe plus")
    public void nExistePlus() {
        assertThat(monde.present(usager)).isFalse();
    }

    @Alors("une instruction de destruction est inscrite au registre")
    public void instruction() {
        assertThat(monde.instructions).hasSize(1);
        assertThat(monde.effacements).hasSize(1);
    }

    @Alors("la proposition est refusée")
    public void refuseeSituation() {
        assertThat(epuration.situation()).isEqualTo("REFUSEE");
    }

    private void approuverComme(ContexteAutorisation contexte) {
        tenter(() -> epuration = monde.epurer.approuver(contexte, epuration.identifiant(), null));
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }
}
