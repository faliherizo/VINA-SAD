package ca.vinaitsolution.telesoin.application.communication.echanges;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Adresse;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges.Accuse;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges.GesteDeReaction;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.FormatDePiece;
import ca.vinaitsolution.telesoin.domain.communication.echanges.MessageDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.NatureDuFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Participation;
import ca.vinaitsolution.telesoin.domain.communication.echanges.PieceDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Reaction;
import ca.vinaitsolution.telesoin.domain.communication.echanges.ReactionPosee;
import ca.vinaitsolution.telesoin.domain.communication.echanges.RoleDansLeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Suppression;
import ca.vinaitsolution.telesoin.domain.communication.echanges.VersionDuTexte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotEchanges} (ADR-0182), exécuté contre chaque implémentation — en mémoire et JDBC sur
 * PostgreSQL — pour qu'elles se substituent l'une à l'autre (LSP) : ce qui s'écrit se relit à l'identique; une
 * clôture, un archivage, une suppression et un accusé ne s'inscrivent qu'une fois; un fil d'équipe est unique; les
 * messages se rendent dans l'ordre d'envoi; rien ne franchit l'établissement.
 */
public abstract class ContratDuDepotDesEchanges {

    /** Au millième de seconde : la précision commune aux implémentations. */
    private static final Instant LE = Instant.parse("2027-03-10T14:00:00.123Z").truncatedTo(ChronoUnit.MILLIS);

    protected abstract DepotEchanges depot();

    /** Un établissement neuf, où le dépôt n'a encore rien. */
    protected abstract IdentifiantEtablissement etablissement();

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.contrat", etablissement, Set.of(), Set.of());
    }

    private static Fil.Creation creation(IdentifiantEtablissement ici, String par) {
        return new Fil.Creation(ici, par, LE, UUID::randomUUID);
    }

    private static MessageDEchange envoyer(Fil fil, String auteur, String texte, Instant le, Adresse adresse,
                                           List<PieceDEchange> pieces, List<MessageDEchange> lisibles) {
        return MessageDEchange.envoyer(new MessageDEchange.Identite(UUID.randomUUID(), fil.identifiant(),
                fil.etablissement(), auteur, le), fil, new MessageDEchange.Contenu(texte, adresse, pieces), lisibles);
    }

    @Test
    @DisplayName("un groupe transverse se relit avec ses participations; ajouter, clore une fois, archiver une fois")
    void groupeTransverse() {
        IdentifiantEtablissement ici = etablissement();
        Fil fil = Fil.transverse(creation(ici, "inf.gagnon"), "Comité des plaies");
        UUID partenaire = UUID.randomUUID();
        Participation julie = fil.inviter(new Fil.Invitation("eesad.julie", RoleDansLeFil.MEMBRE,
                Optional.of(partenaire), "inf.gagnon"), UUID.randomUUID(), LE.plusSeconds(1));
        depot().creer(fil);
        Participation roy = Participation.ouverte(UUID.randomUUID(), "inf.roy", RoleDansLeFil.MEMBRE,
                LE.plusSeconds(2));
        depot().ajouter(fil.identifiant(), ici, roy);
        depot().clore(fil.identifiant(), ici, roy.close(LE.plusSeconds(3)));
        depot().clore(fil.identifiant(), ici, roy.close(LE.plusSeconds(9)));
        fil.archiver("inf.gagnon", LE.plusSeconds(4));
        depot().archiver(fil, "inf.gagnon");

        Fil relu = depot().fil(dans(ici), fil.identifiant()).orElseThrow();
        assertThat(relu.etat()).isEqualTo(fil.etat());
        assertThat(relu.archiveLe()).contains(LE.plusSeconds(4));
        assertThat(relu.participations()).containsExactlyInAnyOrder(fil.participations().get(0), julie,
                roy.close(LE.plusSeconds(3)));
        assertThat(depot().fil(dans(etablissement()), fil.identifiant())).as("autre établissement").isEmpty();
        assertThat(depot().filsDe(dans(ici), "inf.roy")).extracting(Fil::identifiant).containsExactly(fil.identifiant());
        assertThat(depot().filsDe(dans(ici), "inf.tiers")).isEmpty();
    }

    @Test
    @DisplayName("un fil d'équipe est unique pour son équipe; il ne compte pas parmi les fils d'un compte")
    void filDEquipe() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
        Fil premier = Fil.dEquipe(creation(ici, "systeme"), equipe, "SAD Est");
        depot().creer(premier);
        depot().creer(Fil.dEquipe(creation(ici, "systeme"), equipe, "SAD Est, en double"));

        assertThat(depot().filDEquipe(dans(ici), equipe)).get().extracting(Fil::identifiant)
                .isEqualTo(premier.identifiant());
        assertThat(depot().filDEquipe(dans(ici), equipe).orElseThrow().nature()).isEqualTo(NatureDuFil.EQUIPE);
        assertThat(depot().filDEquipe(dans(ici), new IdentifiantEquipe(UUID.randomUUID()))).isEmpty();
        assertThat(depot().filsDe(dans(ici), "systeme")).isEmpty();
    }

    @Test
    @DisplayName("un message se relit avec son adresse, ses versions, ses pièces et sa suppression, dans l'ordre d'envoi")
    void messages() {
        IdentifiantEtablissement ici = etablissement();
        Fil fil = Fil.aDeux(creation(ici, "inf.roy"), "inf.gagnon");
        depot().creer(fil);
        PieceDEchange piece = new PieceDEchange(UUID.randomUUID(), "plaie.jpg", FormatDePiece.JPEG, 2048,
                "a".repeat(64), EtatDAnalyse.NON_ANALYSE);
        MessageDEchange premier = envoyer(fil, "inf.gagnon", "Une photo?", LE.plusSeconds(10),
                Adresse.PUBLIQUE, List.of(), List.of());
        MessageDEchange second = envoyer(fil, "inf.roy", "Voici la photo", LE.plusSeconds(20),
                new Adresse(Optional.of("inf.gagnon"), Optional.of(premier.identifiant())), List.of(piece),
                List.of(premier));
        depot().envoyer(second);
        depot().envoyer(premier);
        VersionDuTexte version = second.modifier("inf.roy", "Voici la photo de la plaie", LE.plusSeconds(30));
        depot().modifier(second, version);
        Suppression suppression = premier.supprimer("inf.gagnon", false, LE.plusSeconds(40));
        depot().supprimer(premier, suppression);
        depot().supprimer(premier, new Suppression("inf.gagnon", LE.plusSeconds(50)));

        List<MessageDEchange> relus = depot().messages(dans(ici), fil.identifiant());
        assertThat(relus).extracting(MessageDEchange::identifiant)
                .containsExactly(premier.identifiant(), second.identifiant());
        MessageDEchange relu = relus.get(1);
        assertThat(relu.identite()).isEqualTo(second.identite());
        assertThat(relu.adresse()).isEqualTo(second.adresse());
        assertThat(relu.versions()).containsExactlyElementsOf(second.versions());
        assertThat(relu.pieces()).containsExactly(piece);
        assertThat(relus.get(0).suppression()).contains(suppression);
        assertThat(relus.get(0).pieces()).isEmpty();
        assertThat(depot().message(dans(ici), second.identifiant())).get()
                .extracting(MessageDEchange::texte).isEqualTo("Voici la photo de la plaie");
        assertThat(depot().message(dans(etablissement()), second.identifiant())).isEmpty();
        assertThat(depot().messages(dans(etablissement()), fil.identifiant())).isEmpty();
    }

    @Test
    @DisplayName("un accusé s'inscrit une fois; une réaction tient tant que son dernier geste la pose")
    void accusesEtReactions() {
        IdentifiantEtablissement ici = etablissement();
        Fil fil = Fil.aDeux(creation(ici, "inf.roy"), "inf.gagnon");
        depot().creer(fil);
        MessageDEchange message = envoyer(fil, "inf.roy", "Bonjour", LE.plusSeconds(1), Adresse.PUBLIQUE, List.of(),
                List.of());
        depot().envoyer(message);
        Accuse recu = new Accuse(ici, fil.identifiant(), message.identifiant(), "inf.gagnon", false, LE.plusSeconds(2));
        depot().accuser(recu);
        depot().accuser(new Accuse(ici, fil.identifiant(), message.identifiant(), "inf.gagnon", false,
                LE.plusSeconds(3)));
        Accuse lu = new Accuse(ici, fil.identifiant(), message.identifiant(), "inf.gagnon", true, LE.plusSeconds(4));
        depot().accuser(lu);
        ReactionPosee merci = new ReactionPosee(message.identifiant(), "inf.gagnon", Reaction.MERCI);
        ReactionPosee pouce = new ReactionPosee(message.identifiant(), "inf.gagnon", Reaction.POUCE);
        depot().reagir(new GesteDeReaction(UUID.randomUUID(), ici, fil.identifiant(), merci, true, LE.plusSeconds(5)));
        depot().reagir(new GesteDeReaction(UUID.randomUUID(), ici, fil.identifiant(), pouce, true, LE.plusSeconds(6)));
        depot().reagir(new GesteDeReaction(UUID.randomUUID(), ici, fil.identifiant(), merci, false, LE.plusSeconds(7)));

        assertThat(depot().accuses(dans(ici), Set.of(fil.identifiant()))).containsExactlyInAnyOrder(recu, lu);
        assertThat(depot().reactions(dans(ici), Set.of(fil.identifiant()))).containsExactly(pouce);
        assertThat(depot().accuses(dans(etablissement()), Set.of(fil.identifiant()))).isEmpty();
        assertThat(depot().reactions(dans(ici), Set.of(UUID.randomUUID()))).isEmpty();
    }
}
