package ca.vinaitsolution.telesoin.application.communication;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * S'abonner en direct au dossier d'un usager : une lecture, décidée comme la lecture.
 *
 * <p>Ce qui est protégé : un sujet de diffusion se nomme par l'identifiant de l'usager, et rien
 * n'empêchait jusqu'ici d'écouter celui d'un usager d'un autre établissement, ou d'un usager dont
 * on n'a pas le titre d'accès.
 */
@DisplayName("Suivre un dossier en direct")
class SuivreUnDossierEnDirectTest {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement AILLEURS = new IdentifiantEtablissement("SQ-AT");
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private DepotsEnMemoire.Usagers usagers;
    private DepotsEnMemoire.Episodes episodes;
    private SuivreUnDossierEnDirect suivre;

    @BeforeEach
    void preparer() {
        usagers = new DepotsEnMemoire.Usagers();
        episodes = new DepotsEnMemoire.Episodes();
        suivre = new SuivreUnDossierEnDirect(usagers, episodes, PorteesDEssai.duDossier(
                new DepotsEnMemoire.Consentements(), Clock.fixed(MAINTENANT, ZoneOffset.UTC)));
    }

    private static ContexteAutorisation contexte(String qui, IdentifiantEtablissement ou, Role role) {
        return new ContexteAutorisation(qui, ou, Set.of(), EnumSet.of(role));
    }

    private IdentifiantUsager auRegistre(IdentifiantEtablissement ou) {
        Usager usager = Usager.inscrire(ou, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"),
                        "Tremblay", "Lucie", LocalDate.of(1948, 5, 31), null, null),
                SourceUsager.SAISIE_MANUELLE, MAINTENANT, "essai");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    @Test
    @DisplayName("l'équipe de l'établissement suit un usager inscrit au registre")
    void usagerAuRegistre() {
        IdentifiantUsager usager = auRegistre(CAPITALE);

        assertThatCode(() -> suivre.exigerLAbonnement(
                contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT), usager))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("un épisode ouvert suffit, même avant la fiche au registre")
    void usagerSuiviSansFiche() {
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(usager, CAPITALE, "MPOC-STD", 1, null),
                MAINTENANT, "pilote.clinique"));

        assertThatCode(() -> suivre.exigerLAbonnement(
                contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT), usager))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("le dossier d'un autre établissement est refusé, même au titre professionnel")
    void autreEtablissement() {
        IdentifiantUsager usager = auRegistre(AILLEURS);

        assertThatThrownBy(() -> suivre.exigerLAbonnement(
                contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT), usager))
                .isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("établissement");
    }

    @Test
    @DisplayName("sans titre d'accès au dossier, l'abonnement est refusé comme la lecture")
    void sansTitre() {
        IdentifiantUsager usager = auRegistre(CAPITALE);

        assertThatThrownBy(() -> suivre.exigerLAbonnement(
                contexte("proche.sans.titre", CAPITALE, Role.ROLE_TS_PROCHE), usager))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("l'usager suit son propre dossier, et non celui d'un autre")
    void usagerLuiMeme() {
        IdentifiantUsager lui = auRegistre(CAPITALE);
        IdentifiantUsager autre = auRegistre(CAPITALE);
        ContexteAutorisation usager = contexte(lui.toString(), CAPITALE, Role.ROLE_TS_USAGER);

        assertThatCode(() -> suivre.exigerLAbonnement(usager, lui)).doesNotThrowAnyException();
        assertThatThrownBy(() -> suivre.exigerLAbonnement(usager, autre)).isInstanceOf(AccesRefuse.class);
    }
}
