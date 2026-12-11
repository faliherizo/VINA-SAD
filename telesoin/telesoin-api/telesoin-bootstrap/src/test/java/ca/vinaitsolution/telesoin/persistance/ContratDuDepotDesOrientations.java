package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.demande.CommentaireDOrientation;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.DepotOrientations;
import ca.vinaitsolution.telesoin.domain.demande.Destinataire;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.StatutDOrientation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotOrientations} (critère 2.4; ADR-0047, ADR-0229), joué sur chaque SGBD : une orientation
 * se relit telle que proposée, vers une équipe ou un partenaire; elle ne reçoit qu'une réponse, la seconde est
 * refusée sans rien écrire; les listes se rangent et se bornent à la portée; les commentaires s'ajoutent dans
 * l'ordre; rien ne franchit l'établissement.
 */
public interface ContratDuDepotDesOrientations extends DemandesDuContratJpa {

    /** Le dépôt des orientations de l'application démarrée. */
    DepotOrientations depotDesOrientations();

    private DepotOrientations orientations() {
        return sousLaPortee(DepotOrientations.class, depotDesOrientations());
    }

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return DemandesDuContratJpa.dans(etablissement);
    }

    private static OrientationDeDemande vers(DemandeDeService demande, Destinataire destinataire, int minutes) {
        return OrientationDeDemande.proposer(UUID.randomUUID(), demande, destinataire, "Expertise en plaies",
                new OrientationDeDemande.Proposition("inf.roy", RECUE.plusSeconds(60L * minutes)));
    }

    private OrientationDeDemande proposee(DemandeDeService demande, Destinataire destinataire, int minutes) {
        OrientationDeDemande orientation = vers(demande, destinataire, minutes);
        orientations().proposer(orientation);
        return orientation;
    }

    /** Le commentaire ne nomme pas son établissement : il s'écrit sous la portée de celui de l'orientation. */
    private void commenter(IdentifiantEtablissement ici, CommentaireDOrientation commentaire) {
        sous(ici, () -> {
            depotDesOrientations().commenter(commentaire);
            return null;
        });
    }

    @Test
    @DisplayName("une orientation se relit telle que proposée; elle ne reçoit qu'une réponse")
    default void uneSeuleReponse() {
        Service s = service(etablissementNeuf());
        DemandeDeService demande = recue(s, Variante.de(s.reguliere(), new IdentifiantEquipe(UUID.randomUUID()), 1));
        OrientationDeDemande orientation = proposee(demande,
                new Destinataire.Equipe(new IdentifiantEquipe(UUID.randomUUID())), 120);

        assertThat(orientations().orientation(dans(s.etablissement()), orientation.identifiant())).contains(orientation);

        OrientationDeDemande refusee = orientation.repondre(new OrientationDeDemande.Reponse(StatutDOrientation.REFUSEE,
                "inf.allard", RECUE.plusSeconds(9_000), "Hors territoire"));
        OrientationDeDemande acceptee = orientation.repondre(new OrientationDeDemande.Reponse(
                StatutDOrientation.ACCEPTEE, "inf.allard", RECUE.plusSeconds(9_100), null));

        assertThat(orientations().repondre(refusee)).isTrue();
        assertThat(orientations().repondre(acceptee)).isFalse();
        assertThat(orientations().orientation(dans(s.etablissement()), orientation.identifiant())).contains(refusee);
    }

    @Test
    @DisplayName("les orientations d'une demande et d'un partenaire, les plus récentes d'abord; en attente, par portée")
    default void listes() {
        Service s = service(etablissementNeuf());
        DemandeDeService demande = recue(s, Variante.de(s.reguliere(), new IdentifiantEquipe(UUID.randomUUID()), 1));
        IdentifiantEquipe nord = new IdentifiantEquipe(UUID.randomUUID());
        IdentifiantEquipe sud = new IdentifiantEquipe(UUID.randomUUID());
        UUID partenaire = UUID.randomUUID();
        OrientationDeDemande versNord = proposee(demande, new Destinataire.Equipe(nord), 120);
        OrientationDeDemande versSud = proposee(demande, new Destinataire.Equipe(sud), 100);
        OrientationDeDemande versPartenaire = proposee(demande, new Destinataire.Partenaire(partenaire), 140);
        OrientationDeDemande repondue = proposee(demande, new Destinataire.Equipe(nord), 90);
        orientations().repondre(repondue.repondre(new OrientationDeDemande.Reponse(StatutDOrientation.ACCEPTEE,
                "inf.allard", RECUE.plusSeconds(9_000), null)));

        assertThat(orientations().deLaDemande(dans(s.etablissement()), demande.identifiant()))
                .extracting(OrientationDeDemande::identifiant).containsExactly(versPartenaire.identifiant(),
                        versNord.identifiant(), versSud.identifiant(), repondue.identifiant());
        assertThat(orientations().duPartenaire(dans(s.etablissement()), partenaire)).containsExactly(versPartenaire);
        assertThat(orientations().enAttente(dans(s.etablissement()), PorteeDeLecture.toutLEtablissement()))
                .extracting(OrientationDeDemande::identifiant)
                .containsExactly(versSud.identifiant(), versNord.identifiant());
        assertThat(orientations().enAttente(dans(s.etablissement()), PorteeDeLecture.equipes(Set.of(nord))))
                .containsExactly(versNord);
        assertThat(orientations().enAttente(dans(s.etablissement()), PorteeDeLecture.equipes(Set.of()))).isEmpty();
    }

    @Test
    @DisplayName("les commentaires s'ajoutent dans l'ordre où ils sont écrits; sans orientation visible, rien n'est écrit")
    default void commentaires() {
        Service s = service(etablissementNeuf());
        DemandeDeService demande = recue(s, Variante.de(s.reguliere(), new IdentifiantEquipe(UUID.randomUUID()), 1));
        OrientationDeDemande orientation = proposee(demande,
                new Destinataire.Equipe(new IdentifiantEquipe(UUID.randomUUID())), 120);
        Instant midi = RECUE.plusSeconds(10_000);
        CommentaireDOrientation second = new CommentaireDOrientation(UUID.randomUUID(), orientation.identifiant(),
                "inf.allard", midi.plusSeconds(60), "Je prends");
        CommentaireDOrientation premier = new CommentaireDOrientation(UUID.randomUUID(), orientation.identifiant(),
                "inf.roy", midi, " Pouvez-vous la prendre ? ");
        commenter(s.etablissement(), second);
        commenter(s.etablissement(), premier);
        commenter(s.etablissement(), new CommentaireDOrientation(UUID.randomUUID(), UUID.randomUUID(), "inf.roy",
                midi, "Orientation inconnue"));

        assertThat(orientations().commentaires(dans(s.etablissement()), List.of(orientation.identifiant())))
                .containsExactly(premier, second);
        assertThat(orientations().commentaires(dans(s.etablissement()), List.of())).isEmpty();
    }

    @Test
    @DisplayName("un autre établissement ne voit ni l'orientation, ni ses commentaires, et n'y répond pas")
    default void rienNeFranchitLEtablissement() {
        Service s = service(etablissementNeuf());
        DemandeDeService demande = recue(s, Variante.de(s.reguliere(), new IdentifiantEquipe(UUID.randomUUID()), 1));
        UUID partenaire = UUID.randomUUID();
        OrientationDeDemande orientation = proposee(demande, new Destinataire.Partenaire(partenaire), 120);
        commenter(s.etablissement(), new CommentaireDOrientation(UUID.randomUUID(), orientation.identifiant(),
                "inf.roy", RECUE.plusSeconds(10_000), "Urgent"));
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        commenter(ailleurs, new CommentaireDOrientation(UUID.randomUUID(), orientation.identifiant(), "intrus",
                RECUE.plusSeconds(10_100), "Intrusion"));

        assertThat(orientations().orientation(dans(ailleurs), orientation.identifiant())).isEmpty();
        assertThat(orientations().deLaDemande(dans(ailleurs), demande.identifiant())).isEmpty();
        assertThat(orientations().duPartenaire(dans(ailleurs), partenaire)).isEmpty();
        assertThat(orientations().commentaires(dans(ailleurs), List.of(orientation.identifiant()))).isEmpty();
        assertThat(orientations().commentaires(dans(s.etablissement()), List.of(orientation.identifiant())))
                .extracting(CommentaireDOrientation::auteur).containsExactly("inf.roy");
    }
}
