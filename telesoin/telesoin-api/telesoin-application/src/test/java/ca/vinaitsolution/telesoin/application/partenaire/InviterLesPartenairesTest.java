package ca.vinaitsolution.telesoin.application.partenaire;

import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.ICI;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.pilote;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.partenaire.CommandesDuRepertoire.CommandeFiche;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.CourrierDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotInvitationsAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.InvitationAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Invitations par courriel au portail partenaire (critère 8.6, ADR-0059) : qui est invité, quand, et ce que
 * l'invitation dit — rien de la demande.
 */
@DisplayName("Invitations au portail partenaire (critère 8.6)")
class InviterLesPartenairesTest {

    /** Le relais : accepte ou rejette, et garde ce qu'on lui a confié. */
    private static final class Courrier implements CourrierDesPartenaires {
        final List<InvitationAuPortail> confiees = new ArrayList<>();
        boolean disponible = true;
        boolean accepte = true;

        @Override
        public boolean estDisponible() {
            return disponible;
        }

        @Override
        public boolean inviter(InvitationAuPortail invitation) {
            confiees.add(invitation);
            return accepte;
        }
    }

    /** Fidèle au dépôt JDBC : en ajout seul, seuls les avis d'une invitation remise comptent comme signalés. */
    private static final class Invitations implements DepotInvitationsAuPortail {
        final List<InvitationAuPortail> consignees = new ArrayList<>();

        @Override
        public void consigner(InvitationAuPortail invitation) {
            consignees.add(invitation);
        }

        @Override
        public Set<InvitationAuPortail.CleDAvis> signales(IdentifiantEtablissement etablissement, UUID partenaire) {
            return consignees.stream().filter(InvitationAuPortail::remise)
                    .filter(i -> i.etablissement().equals(etablissement) && i.partenaire().equals(partenaire))
                    .flatMap(i -> i.avis().stream()).collect(Collectors.toCollection(HashSet::new));
        }
    }

    private final MondeDesPartenaires monde = new MondeDesPartenaires();
    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private final Courrier courrier = new Courrier();
    private final Invitations invitations = new Invitations();
    private final Set<IdentifiantEtablissement> offerts = new HashSet<>(Set.of(ICI));
    private InviterLesPartenaires inviter;
    private UUID eesad;

    @BeforeEach
    void preparer() {
        etablissements.enregistrer(Etablissement.inscrire(ICI, "CISSS de la Gaspésie", "exploitation",
                monde.maintenant()));
        inviter = new InviterLesPartenaires(monde.sources, new InviterLesPartenaires.Envoi(etablissements,
                contexte -> offerts.contains(contexte.etablissement()), courrier, invitations), monde.sourcesDesAvis);
        eesad = monde.partenaireAvecEntente("EÉSAD de la Côte", "EESAD");
        monde.rattacher(eesad, "eesad.julie");
        // L'entente finit dans vingt jours : cette fin prochaine est déjà un avis, que la première passe signale.
        assertThat(inviter.executer()).isEqualTo(1);
        assertThat(courrier.confiees.getFirst().avis()).extracting(InvitationAuPortail.CleDAvis::nature)
                .containsExactly(NatureDAvis.FIN_D_ENTENTE);
        courrier.confiees.clear();
    }

    @Test
    @DisplayName("une demande orientée vers le partenaire l'invite une fois, au courriel de sa fiche, sans rien en dire")
    void nouvelleDemande() {
        monde.orienter(monde.demande(monde.louise, monde.maintenant().plusSeconds(864_000)), eesad);

        assertThat(inviter.executer()).isEqualTo(1);

        InvitationAuPortail envoyee = courrier.confiees.getFirst();
        assertThat(envoyee.destinataire()).isEqualTo("accueil@eesad.ca");
        assertThat(envoyee.partenaire()).isEqualTo(eesad);
        assertThat(envoyee.avis()).extracting(InvitationAuPortail.CleDAvis::nature)
                .containsExactly(NatureDAvis.NOUVELLE_DEMANDE);
        assertThat(invitations.consignees.getLast().remise()).isTrue();

        assertThat(inviter.executer()).as("rien de nouveau : pas de seconde invitation").isZero();
        assertThat(courrier.confiees).hasSize(1);

        monde.avancer(java.time.Duration.ofHours(2));
        monde.orienter(monde.demande(monde.marc, monde.maintenant().plusSeconds(864_000)), eesad);
        assertThat(inviter.executer()).isEqualTo(1);
        assertThat(courrier.confiees.getLast().avis()).hasSize(1);
    }

    @Test
    @DisplayName("US-617 : une pièce partagée sur un mandat en cours invite le partenaire, une fois")
    void modificationDeLEtablissement() {
        var orientation = monde.orienter(monde.demande(monde.louise, null), eesad);
        monde.portail.repondre(MondeDesPartenaires.duPartenaire("eesad.julie"), orientation.identifiant().toString(),
                "ACCEPTEE", null);
        var mandat = monde.mandats.duPartenaire(pilote(), eesad).getFirst();
        inviter.executer();
        courrier.confiees.clear();
        monde.avancer(java.time.Duration.ofMinutes(5));
        monde.partagesDePieces.ajouter(new ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece(
                new UUID(0x617, 1), ICI, mandat.identifiant(), eesad, mandat.usager(), new UUID(0x617, 2),
                "inf.gagnon", monde.maintenant(), java.util.Optional.empty()));

        assertThat(inviter.executer()).isEqualTo(1);
        assertThat(courrier.confiees.getFirst().avis()).extracting(InvitationAuPortail.CleDAvis::nature)
                .containsExactly(NatureDAvis.PIECE_PARTAGEE);
        assertThat(inviter.executer()).as("déjà signalée").isZero();
    }

    @Test
    @DisplayName("une invitation rejetée est consignée non remise, et ses avis restent à signaler")
    void rejetee() {
        monde.orienter(monde.demande(monde.louise, monde.maintenant().plusSeconds(864_000)), eesad);
        courrier.accepte = false;

        assertThat(inviter.executer()).isZero();
        assertThat(invitations.consignees.getLast().remise()).isFalse();

        courrier.accepte = true;
        assertThat(inviter.executer()).isEqualTo(1);
        assertThat(courrier.confiees).hasSize(2);
    }

    @Test
    @DisplayName("sans avis, sans compte de portail actif, sans courriel ou suspendu : pas d'invitation")
    void pasDInvitation() {
        assertThat(inviter.executer()).as("aucun avis").isZero();

        UUID sansCompte = monde.partenaireAvecEntente("Popote roulante", "EESAD");
        monde.orienter(monde.demande(monde.louise, monde.maintenant().plusSeconds(864_000)), sansCompte);
        UUID sansCourriel = UUID.fromString(monde.repertoire.inscrire(pilote(), sansCourriel()).partenaire()
                .identifiant());
        monde.rattacher(sansCourriel, "popote.paul");
        monde.orienter(monde.demande(monde.louise, monde.maintenant().plusSeconds(864_000)), sansCourriel);
        monde.orienter(monde.demande(monde.marc, monde.maintenant().plusSeconds(864_000)), eesad);
        monde.repertoire.modifier(pilote(), eesad.toString(), monde.fiche("EÉSAD de la Côte", "EESAD", "SUSPENDU",
                "Litige"));

        assertThat(inviter.executer()).isZero();
        assertThat(courrier.confiees).isEmpty();
        assertThat(invitations.consignees).hasSize(1);
    }

    @Test
    @DisplayName("ni portail non offert, ni établissement en préparation, ni relais absent n'invitent")
    void horsService() {
        monde.orienter(monde.demande(monde.louise, monde.maintenant().plusSeconds(864_000)), eesad);

        courrier.disponible = false;
        assertThat(inviter.executer()).isZero();
        courrier.disponible = true;

        offerts.clear();
        assertThat(inviter.executer()).isZero();
        offerts.add(ICI);

        etablissements.enregistrer(Etablissement.preparer(ICI, "CISSS de la Gaspésie", "exploitation",
                monde.maintenant()));
        assertThat(inviter.executer()).isZero();
        assertThat(courrier.confiees).isEmpty();
        assertThat(invitations.consignees).hasSize(1);
    }

    private CommandeFiche sansCourriel() {
        CommandeFiche modele = monde.fiche("Popote roulante du quartier", "EESAD", null, null);
        return new CommandeFiche(modele.nom(), modele.type(), modele.adresse(), modele.telephone(), null,
                modele.territoires(), modele.services(), modele.capacite(), modele.responsables(), null, null);
    }
}
