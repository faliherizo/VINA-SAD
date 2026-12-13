package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.CorrespondanceDeGroupe;
import ca.vinaitsolution.telesoin.domain.identite.DecisionSurProposition;
import ca.vinaitsolution.telesoin.domain.identite.DepotCorrespondancesDeGroupes;
import ca.vinaitsolution.telesoin.domain.identite.DepotPropositionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.PropositionDeRole;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports des groupes du fournisseur (ADR-0249), exécuté contre chaque implémentation — en mémoire, JPA sur
 * PostgreSQL et sur SQL Server — pour qu'elles se substituent l'une à l'autre (LSP) : relues à l'identique, retirées
 * sans être effacées, décidées une fois; rien ne franchit l'établissement.
 */
public abstract class ContratDesGroupesDuFournisseur {

    private static final Instant LE = Instant.parse("2026-12-13T14:00:00Z");

    protected abstract DepotCorrespondancesDeGroupes correspondances();

    protected abstract DepotPropositionsDeRoles propositions();

    /** Un établissement neuf, où les dépôts n'ont encore rien. */
    protected abstract IdentifiantEtablissement etablissement();

    private static CorrespondanceDeGroupe correspondance(IdentifiantEtablissement ici, String groupe, String libelle,
                                                         long secondes) {
        return new CorrespondanceDeGroupe(UUID.randomUUID(), ici, groupe, libelle, new IdentifiantRole(UUID.randomUUID()),
                new SignatureDeVersion("adm.roy", LE.plusSeconds(secondes)));
    }

    @Test
    @DisplayName("correspondances relues à l'identique, dans l'ordre de leur déclaration; retirées, elles ne sont plus en vigueur")
    void correspondancesRelues() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantEtablissement ailleurs = etablissement();
        CorrespondanceDeGroupe premiere = correspondance(ici, "a1a1a1a1-0000-4000-8000-000000000001", "SAD", 0);
        CorrespondanceDeGroupe seconde = correspondance(ici, "chefs@sante.exemple", null, 60);
        CorrespondanceDeGroupe autre = correspondance(ailleurs, "a1a1a1a1-0000-4000-8000-000000000001", "SAD", 0);
        correspondances().declarer(premiere);
        correspondances().declarer(seconde);
        correspondances().declarer(autre);

        assertThat(correspondances().enVigueur(ici)).containsExactly(premiere, seconde);

        correspondances().retirer(ailleurs, premiere.identifiant(), new SignatureDeVersion("intrus", LE));
        assertThat(correspondances().enVigueur(ici)).as("un autre établissement ne retire rien ici")
                .containsExactly(premiere, seconde);
        correspondances().retirer(ici, premiere.identifiant(), new SignatureDeVersion("adm.roy", LE.plusSeconds(120)));
        correspondances().retirer(ici, premiere.identifiant(), new SignatureDeVersion("adm.roy", LE.plusSeconds(180)));
        assertThat(correspondances().enVigueur(ici)).containsExactly(seconde);
        assertThat(correspondances().enVigueur(ailleurs)).containsExactly(autre);
    }

    @Test
    @DisplayName("propositions relues à l'identique; décidée, une proposition n'attend plus mais se relit avec sa décision")
    void propositionsRelues() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantEtablissement ailleurs = etablissement();
        PropositionDeRole premiere = PropositionDeRole.proposer(UUID.randomUUID(), ici, "inf.tremblay",
                new IdentifiantRole(UUID.randomUUID()), "a1a1a1a1-0000-4000-8000-000000000001", LE);
        PropositionDeRole seconde = PropositionDeRole.proposer(UUID.randomUUID(), ici, "inf.cote",
                new IdentifiantRole(UUID.randomUUID()), "a1a1a1a1-0000-4000-8000-000000000001", LE.plusSeconds(60));
        propositions().enregistrer(premiere);
        propositions().enregistrer(seconde);

        assertThat(propositions().enAttente(ici)).containsExactly(premiere, seconde);
        assertThat(propositions().enAttente(ailleurs)).isEmpty();
        assertThat(propositions().parIdentifiant(ailleurs, premiere.identifiant())).isEmpty();

        PropositionDeRole confirmee = premiere.decider(DecisionSurProposition.CONFIRMEE,
                new SignatureDeVersion("adm.roy", LE.plusSeconds(120)));
        propositions().enregistrer(confirmee);

        assertThat(propositions().enAttente(ici)).containsExactly(seconde);
        assertThat(propositions().parIdentifiant(ici, premiere.identifiant())).contains(confirmee);
    }
}
