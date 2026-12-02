package ca.vinaitsolution.telesoin.application.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le geste « Afficher le NAM » (maquette E05, Q-E05-2; ADR-0181, note 3) : le NAM entier n'est rendu qu'à qui lit
 * la fiche, dans son établissement, et l'acte est un acte journalisé, clinique et admis sur un dossier archivé.
 */
@DisplayName("Afficher le NAM d'un usager (Q-E05-2)")
class AfficherLeNamTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement VOISIN = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-01-15T17:00:00Z");

    private AfficherLeNam affichage;
    private IdentifiantUsager louise;

    @BeforeEach
    void preparer() {
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null),
                SourceUsager.SAISIE_MANUELLE, MAINTENANT, "agent");
        usagers.enregistrer(usager);
        louise = usager.identifiant();
        affichage = new AfficherLeNam(usagers);
    }

    private static ContexteAutorisation en(IdentifiantEtablissement etablissement, Role role) {
        return new ContexteAutorisation("inf.tremblay", etablissement, Set.of(), Set.of(role));
    }

    @Test
    @DisplayName("qui lit la fiche reçoit le NAM tel qu'inscrit et sa présentation en trois groupes")
    void rendLeNam() {
        for (Role role : Set.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PILOTAGE)) {
            AfficherLeNam.VueNam vue = affichage.afficher(en(ICI, role), louise);

            assertThat(vue.nam()).isEqualTo("TREL48031212");
            assertThat(vue.namFormate()).isEqualTo("TREL-4803-1212");
        }
    }

    @Test
    @DisplayName("une permission personnalisée sur la fiche suffit, sans rôle")
    void permissionPersonnalisee() {
        ContexteAutorisation perso = new ContexteAutorisation("role.perso", ICI, Set.of(), Set.of(),
                Set.of("usager.fiches.consulter"));

        assertThat(affichage.afficher(perso, louise).nam()).isEqualTo("TREL48031212");
    }

    @Test
    @DisplayName("refus par défaut : sans la permission de la fiche, le NAM n'est pas rendu")
    void refusSansPermission() {
        assertThatThrownBy(() -> affichage.afficher(en(ICI, Role.ROLE_TS_ADMINISTRATION), louise))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("cloisonnement : l'usager d'un autre établissement est introuvable, comme un usager inconnu")
    void horsDeLEtablissement() {
        assertThatThrownBy(() -> affichage.afficher(en(VOISIN, Role.ROLE_TS_INTERVENANT), louise))
                .isInstanceOf(RessourceIntrouvable.class)
                .hasMessage("Aucune fiche pour cet usager.");
        assertThatThrownBy(() -> affichage.afficher(en(ICI, Role.ROLE_TS_INTERVENANT), new IdentifiantUsager(java.util.UUID.randomUUID())))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("le geste est journalisé, comme acte clinique, et reste permis sur un dossier archivé")
    void acteJournalise() throws NoSuchMethodException {
        Journalise annotation = AfficherLeNam.class
                .getMethod("afficher", ContexteAutorisation.class, IdentifiantUsager.class)
                .getAnnotation(Journalise.class);

        assertThat(annotation.value()).isEqualTo(ActeJournalise.CONSULTER_LE_NAM_D_UN_USAGER);
        assertThat(ActeJournalise.CONSULTER_LE_NAM_D_UN_USAGER.estClinique()).isTrue();
        assertThat(ca.vinaitsolution.telesoin.domain.conservation.LectureSeuleDesArchives
                .admet(ActeJournalise.CONSULTER_LE_NAM_D_UN_USAGER)).isTrue();
    }
}
