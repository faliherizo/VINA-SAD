package ca.vinaitsolution.telesoin.application.piecejointe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link EntrepotDeDocuments} (ADR-0061), exécuté contre chaque implémentation — le double en
 * mémoire et l'adaptateur Azure Blob sur son bac à sable Azurite : même comportement observable, erreurs comprises.
 */
public abstract class ContratDeLEntrepotDeDocuments {

    protected abstract EntrepotDeDocuments entrepot();

    /** Un établissement que l'entrepôt n'a encore jamais vu. */
    protected abstract IdentifiantEtablissement nouvelEtablissement();

    private static IdentifiantUsager usager() {
        return new IdentifiantUsager(UUID.randomUUID());
    }

    @Test
    @DisplayName("un contenu déposé se relit à l'identique; un contenu absent est introuvable")
    void depotEtLecture() {
        EntrepotDeDocuments entrepot = entrepot();
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantUsager louise = usager();
        UUID piece = UUID.randomUUID();

        entrepot.deposer(ici, louise, piece, new byte[] {1, 2, 3});

        assertThat(entrepot.lire(ici, louise, piece)).containsExactly(1, 2, 3);
        assertThatThrownBy(() -> entrepot.lire(ici, louise, UUID.randomUUID()))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> entrepot.lire(nouvelEtablissement(), louise, piece))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("effacer un usager ne touche que ses contenus; effacer l'établissement efface le reste")
    void effacements() {
        EntrepotDeDocuments entrepot = entrepot();
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        IdentifiantUsager louise = usager();
        IdentifiantUsager marc = usager();
        UUID pieceDeMarc = UUID.randomUUID();
        UUID pieceAilleurs = UUID.randomUUID();
        entrepot.deposer(ici, louise, UUID.randomUUID(), new byte[] {1});
        entrepot.deposer(ici, louise, UUID.randomUUID(), new byte[] {2});
        entrepot.deposer(ici, marc, pieceDeMarc, new byte[] {3});
        entrepot.deposer(ailleurs, louise, pieceAilleurs, new byte[] {4});

        assertThat(entrepot.effacerLUsager(ici, louise)).isEqualTo(2);
        assertThat(entrepot.lire(ici, marc, pieceDeMarc)).containsExactly(3);
        assertThat(entrepot.effacerLEtablissement(ici)).isEqualTo(1);
        assertThatThrownBy(() -> entrepot.lire(ici, marc, pieceDeMarc)).isInstanceOf(RessourceIntrouvable.class);
        assertThat(entrepot.lire(ailleurs, louise, pieceAilleurs)).containsExactly(4);
    }

    @Test
    @DisplayName("effacer des pièces nommées ne touche qu'elles; une pièce déjà absente ne lève pas (ADR-0091)")
    void effacementDePieces() {
        EntrepotDeDocuments entrepot = entrepot();
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantUsager louise = usager();
        UUID visee = UUID.randomUUID();
        UUID gardee = UUID.randomUUID();
        entrepot.deposer(ici, louise, visee, new byte[] {1});
        entrepot.deposer(ici, louise, gardee, new byte[] {2});

        assertThat(entrepot.effacerDesPieces(ici, louise, java.util.Set.of(visee, UUID.randomUUID()))).isEqualTo(1);

        assertThatThrownBy(() -> entrepot.lire(ici, louise, visee)).isInstanceOf(RessourceIntrouvable.class);
        assertThat(entrepot.lire(ici, louise, gardee)).containsExactly(2);
        assertThat(entrepot.effacerDesPieces(ici, louise, java.util.Set.of(visee))).isZero();
        assertThat(entrepot.effacerDesPieces(nouvelEtablissement(), louise, java.util.Set.of(gardee))).isZero();
    }

    @Test
    @DisplayName("effacer là où rien n'a jamais été déposé ne lève pas, et ne compte rien")
    void rienAEffacer() {
        EntrepotDeDocuments entrepot = entrepot();
        IdentifiantEtablissement vierge = nouvelEtablissement();
        assertThat(entrepot.effacerLUsager(vierge, usager())).isZero();
        assertThat(entrepot.effacerLEtablissement(vierge)).isZero();
    }
}
