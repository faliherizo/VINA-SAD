package ca.vinaitsolution.telesoin.application.journal;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.JournalChaineEnMemoire;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Témoins externes du journal (Devis 16.14, ADR-0115)")
class AncrageDuJournalApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ContexteAutorisation ADMINISTRATION =
            new ContexteAutorisation("admin", ICI, Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION));

    private final JournalChaineEnMemoire.Chaine chaine = new JournalChaineEnMemoire.Chaine(ICI);
    private final JournalChaineEnMemoire.Coffre coffre = new JournalChaineEnMemoire.Coffre();
    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private final AncrerLeJournal ancrer =
            new AncrerLeJournal(coffre, chaine, vise -> TeteDeChaine.origine(), etablissements);
    private final VerifierLesAncragesDuJournal verifier =
            new VerifierLesAncragesDuJournal(coffre, chaine, vise -> TeteDeChaine.origine());

    private void inscrire(IdentifiantEtablissement code) {
        etablissements.enregistrer(Etablissement.inscrire(code, "Établissement", "essai", Instant.EPOCH));
    }

    @Test
    @DisplayName("un établissement sans entrée scellée n'a pas de témoin; les autres en ont un")
    void unParEtablissement() {
        inscrire(ICI);
        inscrire(new IdentifiantEtablissement("VIDE"));
        chaine.sceller(1);

        assertThat(ancrer.ancrerPourLOrdonnanceur()).isEqualTo(new AncrerLeJournal.Bilan(1, 0));
    }

    @Test
    @DisplayName("sans témoin encore déposé, la confrontation le dit au lieu de conclure à la concordance")
    void aucunTemoin() {
        chaine.sceller(1);

        assertThat(verifier.executer(ADMINISTRATION).etat()).isEqualTo(VerifierLesAncragesDuJournal.Etat.AUCUN_TEMOIN);
    }

    @Test
    @DisplayName("une chaîne de plusieurs lots est confrontée jusqu'à son dernier témoin")
    void plusieursLots() {
        inscrire(ICI);
        chaine.sceller(VerifierLesAncragesDuJournal.TAILLE_DU_LOT + 2);
        ancrer.ancrerPourLOrdonnanceur();
        chaine.tronquer(1);

        var vue = verifier.executer(ADMINISTRATION);

        assertThat(vue.dernierRang()).isEqualTo(VerifierLesAncragesDuJournal.TAILLE_DU_LOT + 2);
        assertThat(vue.temoinsDeTete()).isOne();
        assertThat(vue.ecarts()).singleElement().extracting(VerifierLesAncragesDuJournal.VueEcart::rang)
                .isEqualTo(VerifierLesAncragesDuJournal.TAILLE_DU_LOT + 2L);
    }
}
