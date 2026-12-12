package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.CodeDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DureeDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.EmpreinteDeSecret;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantDeConnexionAttribue;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.InvitationEmise;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.OrigineDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.PreuveDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.ProcheInvite;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des invitations au portail de l'usager (US-642, ADR-0244), joué sur chaque SGBD : l'invitation se relit telle
 * qu'écrite, empreintes comprises, avec le proche et sa portée; la révocation s'écrit; la fiche les rend plus récentes
 * d'abord; rien ne franchit l'établissement; une même empreinte de jeton ne s'écrit pas deux fois.
 */
public interface ContratDesInvitationsAuPortailDeLUsager extends BaseDuContratJpa {

    SecureRandom ALEA = new SecureRandom();

    /** Le dépôt de l'application démarrée. */
    DepotInvitationsAuPortailDeLUsager depotDesInvitations();

    private DepotInvitationsAuPortailDeLUsager depot() {
        return sousLaPortee(DepotInvitationsAuPortailDeLUsager.class, depotDesInvitations());
    }

    private static ContexteAutorisation personnel(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("inf.julie", etablissement, Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    private static Instant maintenant() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private static InvitationEmise emettre(IdentifiantEtablissement ici, IdentifiantUsager usager,
                                           Optional<ProcheInvite> proche, Instant quand) {
        return InvitationAuPortailDeLUsager.emettre(new InvitationAuPortailDeLUsager.Destination(usager, ici, proche),
                new InvitationAuPortailDeLUsager.Emission("inf.julie", quand, DureeDeLInvitation.parDefaut()),
                nombre -> {
                    byte[] octets = new byte[nombre];
                    ALEA.nextBytes(octets);
                    return octets;
                });
    }

    @Test
    @DisplayName("l'invitation d'un proche se relit telle qu'écrite, empreintes, portée et type compris")
    default void relueTelleQuEcrite() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager rita = new IdentifiantUsager(UUID.randomUUID());
        ProcheInvite marc = new ProcheInvite("Marc Boucher", new PorteeConsentement(true, false, true),
                valeurDeReferentiel(ici, Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE, null));
        InvitationAuPortailDeLUsager ecrite = emettre(ici, rita, Optional.of(marc), maintenant()).invitation();

        depot().enregistrer(ecrite);
        InvitationAuPortailDeLUsager relue = depot().parIdentifiant(personnel(ici), ecrite.identifiant()).orElseThrow();

        assertThat(relue.nature()).isEqualTo(NatureDInvitation.PROCHE);
        assertThat(relue.usager()).isEqualTo(rita);
        assertThat(relue.proche()).contains(marc);
        assertThat(relue.secrets()).isEqualTo(ecrite.secrets());
        assertThat(relue.cycle()).isEqualTo(ecrite.cycle());
    }

    @Test
    @DisplayName("la révocation s'écrit; la fiche rend ses invitations, les plus récentes d'abord")
    default void revocationEtOrdre() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager rita = new IdentifiantUsager(UUID.randomUUID());
        Instant debut = maintenant();
        InvitationAuPortailDeLUsager ancienne = emettre(ici, rita, Optional.empty(), debut).invitation();
        depot().enregistrer(ancienne);
        ancienne.revoquer("inf.julie", debut.plusSeconds(30));
        depot().enregistrer(ancienne);
        InvitationAuPortailDeLUsager recente = emettre(ici, rita, Optional.empty(), debut.plusSeconds(60)).invitation();
        depot().enregistrer(recente);
        depot().enregistrer(emettre(ici, new IdentifiantUsager(UUID.randomUUID()), Optional.empty(), debut)
                .invitation());

        assertThat(depot().deLaFiche(personnel(ici), rita)).extracting(InvitationAuPortailDeLUsager::identifiant)
                .containsExactly(recente.identifiant(), ancienne.identifiant());
        assertThat(depot().parIdentifiant(personnel(ici), ancienne.identifiant()).orElseThrow()
                .etatA(debut.plusSeconds(90))).isEqualTo(EtatDeLInvitation.REVOQUEE);
        assertThat(depot().parIdentifiant(personnel(ici), ancienne.identifiant()).orElseThrow().cycle().revoqueePar())
                .isEqualTo("inf.julie");
    }

    @Test
    @DisplayName("les invitations d'un établissement ne se lisent pas d'un autre")
    default void rienNeFranchitLEtablissement() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantUsager rita = new IdentifiantUsager(UUID.randomUUID());
        InvitationAuPortailDeLUsager invitation = emettre(ici, rita, Optional.empty(), maintenant()).invitation();
        depot().enregistrer(invitation);

        assertThat(depot().parIdentifiant(personnel(ailleurs), invitation.identifiant())).isEmpty();
        assertThat(depot().deLaFiche(personnel(ailleurs), rita)).isEmpty();
    }

    @Test
    @DisplayName("une même empreinte de jeton ne s'écrit pas deux fois")
    default void empreinteDuJetonUnique() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager rita = new IdentifiantUsager(UUID.randomUUID());
        InvitationAuPortailDeLUsager premiere = emettre(ici, rita, Optional.empty(), maintenant()).invitation();
        depot().enregistrer(premiere);
        InvitationAuPortailDeLUsager jumelle = InvitationAuPortailDeLUsager.reconstituer(UUID.randomUUID(),
                new InvitationAuPortailDeLUsager.Destination(rita, ici, Optional.empty()), premiere.secrets(),
                premiere.cycle());

        assertThatThrownBy(() -> depot().enregistrer(jumelle)).isInstanceOf(RuntimeException.class);
    }

    @Test
    @DisplayName("US-643 — retrouvée par l'empreinte de son jeton à l'activation, elle s'écrit consommée, origine, essais "
            + "et compte compris, se relit par ce compte; d'un autre établissement, rien")
    default void activation() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        Instant quand = maintenant();
        InvitationEmise emise = InvitationAuPortailDeLUsager.emettre(new InvitationAuPortailDeLUsager.Destination(
                        new IdentifiantUsager(UUID.randomUUID()), ici, Optional.empty()),
                new InvitationAuPortailDeLUsager.Emission("file.des.demandes", quand, DureeDeLInvitation.parDefaut()),
                OrigineDeLInvitation.DEMANDE_DE_L_USAGER, ContratDesInvitationsAuPortailDeLUsager::octets);
        depot().enregistrer(emise.invitation());
        EmpreinteDeSecret jeton = emise.jeton().empreinte();

        InvitationAuPortailDeLUsager trouvee = aLActivation(() -> depotDesInvitations().verrouilleePourLActivation(jeton))
                .orElseThrow();
        trouvee.tenterLActivation(new PreuveDeRemise(new CodeDeRemise("AAAAAAAA"), LocalDate.EPOCH),
                LocalDate.of(1948, 5, 31), quand);
        IdentifiantDeConnexionAttribue compte = IdentifiantDeConnexionAttribue.tirer(
                ContratDesInvitationsAuPortailDeLUsager::octets);
        trouvee.consommer(quand, compte, true);
        depot().enregistrer(trouvee);

        InvitationAuPortailDeLUsager relue = aLActivation(() -> depotDesInvitations().ayantOuvertLeCompte(
                compte.valeur())).orElseThrow();
        assertThat(relue.activation()).isEqualTo(new InvitationAuPortailDeLUsager.Activation(
                OrigineDeLInvitation.DEMANDE_DE_L_USAGER, 1, compte.valeur(), true));
        assertThat(relue.etatA(quand)).isEqualTo(EtatDeLInvitation.CONSOMMEE);
        assertThat(aLActivation(() -> depotDesInvitations().verrouilleePourLActivation(EmpreinteDeSecret.de("inconnu"))))
                .isEmpty();
        assertThat(sous(ailleurs, () -> depotDesInvitations().verrouilleePourLActivation(jeton))).isEmpty();
        assertThat(sous(ailleurs, () -> depotDesInvitations().ayantOuvertLeCompte(compte.valeur()))).isEmpty();
    }

    /** Comme le point d'activation : hors cloisonnement, pour le motif de l'authentification. */
    private <T> T aLActivation(java.util.function.Supplier<T> traitement) {
        return cloisonnement().contourner(MotifDeContournement.AUTHENTIFICATION, traitement);
    }

    private static byte[] octets(int nombre) {
        byte[] octets = new byte[nombre];
        ALEA.nextBytes(octets);
        return octets;
    }
}
