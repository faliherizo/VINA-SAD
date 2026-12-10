package ca.vinaitsolution.telesoin.application.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * À l'inscription d'une personne-ressource, la fiche propose les proches qui ont déjà un compte (US-603) : jamais un
 * intervenant ni un usager, jamais un compte désactivé, jamais à qui ne modifie pas les fiches.
 */
@DisplayName("Proches déjà connus de l'établissement")
class ProchesConnusTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-12-09T15:00:00Z");

    private DepotsEnMemoire.Comptes comptes;
    private ProchesConnus proches;
    private final ContexteAutorisation inscription = new ContexteAutorisation("ins.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INSCRIPTION)).avecPermissions(Set.of(ProchesConnus.MODIFIER_LES_FICHES));

    @BeforeEach
    void preparer() {
        CompteUtilisateur parti = compte("proche.parti", "Paul Gagnon", Role.ROLE_TS_PROCHE);
        parti.desactiver();
        comptes = new DepotsEnMemoire.Comptes()
                .avec(compte("proche.gagnon", "Lise Gagnon", Role.ROLE_TS_PROCHE))
                .avec(compte("proche.belanger", "Émile Bélanger", Role.ROLE_TS_PROCHE))
                .avec(compte("inf.gagnon", "Émilie Gagnon", Role.ROLE_TS_INTERVENANT))
                .avec(compte("usager.gagne", "Jean Gagné", Role.ROLE_TS_USAGER))
                .avec(parti);
        proches = new ProchesConnus(comptes);
    }

    @Test
    @DisplayName("trois lettres suffisent, accents et casse ignorés; seuls les proches actifs sont proposés, par nom")
    void recherche() {
        assertThat(proches.chercher(inscription, "GAG"))
                .containsExactly(new ProchesConnus.ProchePropose("proche.gagnon", "Lise Gagnon"));
        assertThat(proches.chercher(inscription, " belan "))
                .extracting(ProchesConnus.ProchePropose::identifiant).containsExactly("proche.belanger");
        assertThat(proches.chercher(inscription, "proche."))
                .extracting(ProchesConnus.ProchePropose::nom).containsExactly("Émile Bélanger", "Lise Gagnon");
    }

    @Test
    @DisplayName("en deçà de trois lettres, rien n'est proposé")
    void tropCourt() {
        assertThat(proches.chercher(inscription, "ga")).isEmpty();
        assertThat(proches.chercher(inscription, null)).isEmpty();
    }

    @Test
    @DisplayName("la liste s'arrête à dix propositions")
    void limitee() {
        IntStream.range(0, 12).forEach(rang -> comptes.avec(
                compte("proche.famille" + rang, "Famille %02d".formatted(rang), Role.ROLE_TS_PROCHE)));

        assertThat(proches.chercher(inscription, "famille")).hasSize(10)
                .first().extracting(ProchesConnus.ProchePropose::nom).isEqualTo("Famille 00");
    }

    @Test
    @DisplayName("qui ne modifie pas les fiches ne parcourt pas les comptes")
    void refusee() {
        ContexteAutorisation proche = new ContexteAutorisation("proche.gagnon", ICI, Set.of(),
                Set.of(Role.ROLE_TS_PROCHE));

        assertThatThrownBy(() -> proches.chercher(proche, "gag")).isInstanceOf(AccesRefuse.class);
    }

    private static CompteUtilisateur compte(String identifiant, String nom, Role role) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, ICI, nom,
                Set.of(role), "empreinte", false), MAINTENANT);
    }
}
