package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.AttenteDeLiaison;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsPreparees;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonPreparee;
import ca.vinaitsolution.telesoin.domain.identite.LocataireEntra;
import ca.vinaitsolution.telesoin.domain.identite.ObjetEntra;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port des liaisons préparées (ADR-0261), exécuté contre chaque implémentation — en mémoire, JPA sur
 * PostgreSQL et sur SQL Server — pour qu'elles se substituent l'une à l'autre (LSP) : relues à l'identique, closes sans
 * être effacées, une seule ouverte par compte; rien ne franchit l'établissement.
 */
public abstract class ContratDesLiaisonsPreparees {

    private static final Instant LE = Instant.parse("2026-12-13T14:00:00Z");
    private static final String EMETTEUR = "https://login.microsoftonline.com/5a9b0c1d-2e3f-4a5b-8c6d-7e8f9a0b1c2d/v2.0";

    protected abstract DepotLiaisonsPreparees depot();

    /** Un établissement neuf, où le dépôt n'a encore rien. */
    protected abstract IdentifiantEtablissement etablissement();

    private static LiaisonPreparee preparee(IdentifiantEtablissement ici, String compte, String objet, String sujet,
                                            long secondes) {
        return LiaisonPreparee.preparer(UUID.randomUUID(), compte, new AttenteDeLiaison(EMETTEUR,
                        new LocataireEntra("5a9b0c1d-2e3f-4a5b-8c6d-7e8f9a0b1c2d"), ObjetEntra.ouAucun(objet), sujet),
                new LiaisonPreparee.Preparation(ici, new SignatureDeVersion("adm.roy", LE.plusSeconds(secondes)),
                        Duration.ofDays(30)));
    }

    @Test
    @DisplayName("relues à l'identique, dans l'ordre de leur préparation; un autre établissement n'en voit rien")
    void relues() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantEtablissement ailleurs = etablissement();
        LiaisonPreparee premiere = preparee(ici, "inf.tremblay.at", "11111111-1111-4111-8111-111111111111", null, 0);
        LiaisonPreparee seconde = preparee(ici, "inf.cote.at", null, "sujet-cote", 60);
        LiaisonPreparee autre = preparee(ailleurs, "inf.tremblay.at", "11111111-1111-4111-8111-111111111111", null, 0);
        depot().enregistrer(premiere);
        depot().enregistrer(seconde);
        depot().enregistrer(autre);

        assertThat(depot().ouvertes(ici)).containsExactly(premiere, seconde);
        assertThat(depot().ouvertes(ailleurs)).containsExactly(autre);
    }

    @Test
    @DisplayName("close (consommée, révoquée ou échue), elle n'est plus ouverte; une autre peut alors être préparée")
    void closes() {
        IdentifiantEtablissement ici = etablissement();
        LiaisonPreparee consommee = preparee(ici, "inf.tremblay.at", "11111111-1111-4111-8111-111111111111", null, 0);
        LiaisonPreparee revoquee = preparee(ici, "inf.cote.at", "22222222-2222-4222-8222-222222222222", null, 0);
        depot().enregistrer(consommee);
        depot().enregistrer(revoquee);

        depot().enregistrer(consommee.consommer(LE.plusSeconds(120)));
        depot().enregistrer(revoquee.revoquer(new SignatureDeVersion("adm.roy", LE.plusSeconds(180))));
        assertThat(depot().ouvertes(ici)).isEmpty();

        LiaisonPreparee nouvelle = preparee(ici, "inf.cote.at", "22222222-2222-4222-8222-222222222222", null, 240);
        depot().enregistrer(nouvelle);
        assertThat(depot().ouvertes(ici)).containsExactly(nouvelle);
    }

    @Test
    @DisplayName("une seule liaison ouverte par compte : la seconde est refusée à l'écriture")
    void uneSeuleOuverteParCompte() {
        IdentifiantEtablissement ici = etablissement();
        LiaisonPreparee premiere = preparee(ici, "inf.tremblay.at", "11111111-1111-4111-8111-111111111111", null, 0);
        depot().enregistrer(premiere);

        assertThatThrownBy(() -> depot().enregistrer(
                preparee(ici, "inf.tremblay.at", "33333333-3333-4333-8333-333333333333", null, 60)))
                .isInstanceOf(RuntimeException.class);
        assertThat(depot().ouvertes(ici)).containsExactly(premiere);
    }
}
