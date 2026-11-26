package ca.vinaitsolution.telesoin.application.journal;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.journal.AncrageDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncrages;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.NatureDAncrage;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link CoffreDesAncrages} (Devis 16.14, ADR-0115, ADR-0134), exécuté contre chaque implémentation
 * configurée : le double en mémoire, le coffre S3 sur MinIO à verrou COMPLIANCE et le coffre Azure Blob sur Azurite.
 * Même comportement observable : un témoin déposé se relit, redéposé il ne se double pas, et un établissement ne voit
 * jamais les témoins d'un autre — pas même celui dont le code prolonge le sien.
 *
 * <p>L'indestructibilité, elle, ne s'observe pas par le port (il n'offre ni retrait ni remplacement) : chaque
 * adaptateur l'éprouve contre son stockage dans ses propres essais.
 */
public abstract class ContratDuCoffreDesAncrages {

    private static final String EMPREINTE = "ab".repeat(32);

    protected abstract CoffreDesAncrages coffre();

    /** Un établissement dont le coffre n'a encore reçu aucun témoin. */
    protected abstract IdentifiantEtablissement nouvelEtablissement();

    private static AncrageDuJournal temoin(IdentifiantEtablissement etablissement, NatureDAncrage nature, long rang) {
        return new AncrageDuJournal(etablissement, nature, new TeteDeChaine(rang, new Empreinte(EMPREINTE)));
    }

    @Test
    @DisplayName("contrat : un coffre branché se dit configuré, et ne rend rien pour un établissement sans témoin")
    void configureEtVide() {
        assertThat(coffre().estConfigure()).isTrue();
        assertThat(coffre().deposes(nouvelEtablissement())).isEmpty();
    }

    @Test
    @DisplayName("contrat : un témoin déposé se relit; redéposé, il ne se double pas")
    void depotIdempotent() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        AncrageDuJournal tete = temoin(ici, NatureDAncrage.TETE, 42);

        coffre().deposer(tete);
        coffre().deposer(tete);

        assertThat(coffre().deposes(ici)).containsExactly(tete);
    }

    @Test
    @DisplayName("contrat : les deux natures et plusieurs rangs se relisent tous")
    void naturesEtRangs() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        AncrageDuJournal premier = temoin(ici, NatureDAncrage.TETE, 1);
        AncrageDuJournal second = temoin(ici, NatureDAncrage.TETE, 2);
        AncrageDuJournal epuration = temoin(ici, NatureDAncrage.EPURATION, 1);

        coffre().deposer(premier);
        coffre().deposer(epuration);
        coffre().deposer(second);

        assertThat(coffre().deposes(ici)).containsExactlyInAnyOrder(premier, second, epuration);
    }

    @Test
    @DisplayName("contrat : un établissement ne voit pas les témoins d'un autre, même si son code prolonge le sien")
    void cloisonnement() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement prolonge = new IdentifiantEtablissement(ici.code() + "0");
        AncrageDuJournal leSien = temoin(ici, NatureDAncrage.TETE, 3);
        AncrageDuJournal lAutre = temoin(prolonge, NatureDAncrage.TETE, 4);

        coffre().deposer(leSien);
        coffre().deposer(lAutre);

        assertThat(coffre().deposes(ici)).containsExactly(leSien);
        assertThat(coffre().deposes(prolonge)).containsExactly(lAutre);
    }
}
