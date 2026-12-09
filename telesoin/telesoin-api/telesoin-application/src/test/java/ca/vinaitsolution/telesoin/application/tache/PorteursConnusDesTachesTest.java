package ca.vinaitsolution.telesoin.application.tache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.RolesEnMemoire;
import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.planification.PermissionsConnuesDesComptes;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Une tâche se confie à qui la traitera : une personne de l'établissement qui gère les tâches. L'usager et son
 * proche ont un compte, mais jamais cette permission — ils ne sont ni acceptés ni proposés (ADR-0203).
 */
@DisplayName("Porteurs admissibles des tâches")
class PorteursConnusDesTachesTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-12-09T15:00:00Z");
    private static final String GERER = PorteursConnusDesTaches.GERER;

    private DepotsEnMemoire.Comptes comptes;
    private PorteursConnusDesTaches porteurs;
    private final ContexteAutorisation intervenante = new ContexteAutorisation("inf.tremblay", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT)).avecPermissions(Set.of(GERER));

    @BeforeEach
    void preparer() {
        RolesEnMemoire roles = new RolesEnMemoire();
        AtomicLong compteur = new AtomicLong();
        ChargementDesRoles chargement = new ChargementDesRoles(
                List.of(ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, "Intervenant", true, GERER),
                        ModeleDeRole.de(Role.ROLE_TS_USAGER, "Usager", true),
                        ModeleDeRole.de(Role.ROLE_TS_PROCHE, "Proche", true)),
                roles, () -> new UUID(7, compteur.incrementAndGet()), Clock.fixed(MAINTENANT, ZoneOffset.UTC));
        CompteUtilisateur partie = compte("inf.partie", "Hélène Partie", Role.ROLE_TS_INTERVENANT);
        partie.desactiver();
        comptes = new DepotsEnMemoire.Comptes()
                .avec(compte("inf.gagnon", "Émilie Gagnon", Role.ROLE_TS_INTERVENANT))
                .avec(compte("inf.gaudet", "Marc Gaudet", Role.ROLE_TS_INTERVENANT))
                .avec(compte("usager.gagne", "Jean Gagné", Role.ROLE_TS_USAGER))
                .avec(compte("proche.gagnon", "Lise Gagnon", Role.ROLE_TS_PROCHE))
                .avec(partie);
        porteurs = new PorteursConnusDesTaches(comptes, new PermissionsConnuesDesComptes(chargement, roles, comptes));
    }

    @Test
    @DisplayName("l'intervenante active est admissible; l'usager, le proche, l'inactive et l'inconnu ne le sont pas")
    void admissibles() {
        assertThat(porteurs.peutRecevoir(intervenante, " INF.GAGNON ")).isTrue();
        assertThat(porteurs.peutRecevoir(intervenante, "usager.gagne")).isFalse();
        assertThat(porteurs.peutRecevoir(intervenante, "proche.gagnon")).isFalse();
        assertThat(porteurs.peutRecevoir(intervenante, "inf.partie")).isFalse();
        assertThat(porteurs.peutRecevoir(intervenante, "inconnu")).isFalse();
        assertThat(porteurs.peutRecevoir(intervenante, null)).isFalse();
    }

    @Test
    @DisplayName("trois lettres suffisent, accents et casse ignorés; seuls les admissibles sont proposés, par nom")
    void recherche() {
        assertThat(porteurs.chercher(intervenante, "GAG"))
                .containsExactly(new PorteursConnusDesTaches.PorteurPropose("inf.gagnon", "Émilie Gagnon"));
        assertThat(porteurs.chercher(intervenante, " emil "))
                .extracting(PorteursConnusDesTaches.PorteurPropose::identifiant).containsExactly("inf.gagnon");
        assertThat(porteurs.chercher(intervenante, "inf."))
                .extracting(PorteursConnusDesTaches.PorteurPropose::nom)
                .containsExactly("Émilie Gagnon", "Marc Gaudet");
    }

    @Test
    @DisplayName("en deçà de trois lettres, rien n'est proposé")
    void tropCourt() {
        assertThat(porteurs.chercher(intervenante, "ga")).isEmpty();
        assertThat(porteurs.chercher(intervenante, null)).isEmpty();
    }

    @Test
    @DisplayName("la liste s'arrête à dix propositions")
    void limitee() {
        IntStream.range(0, 12).forEach(rang -> comptes.avec(
                compte("inf.equipe" + rang, "Équipe %02d".formatted(rang), Role.ROLE_TS_INTERVENANT)));

        assertThat(porteurs.chercher(intervenante, "equipe")).hasSize(10)
                .first().extracting(PorteursConnusDesTaches.PorteurPropose::nom).isEqualTo("Équipe 00");
    }

    @Test
    @DisplayName("qui ne gère pas les tâches ne parcourt pas les comptes")
    void refusee() {
        ContexteAutorisation usager = new ContexteAutorisation("usager.gagne", ICI, Set.of(),
                Set.of(Role.ROLE_TS_USAGER));

        assertThatThrownBy(() -> porteurs.chercher(usager, "gag")).isInstanceOf(AccesRefuse.class);
    }

    private static CompteUtilisateur compte(String identifiant, String nom, Role role) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, ICI, nom,
                Set.of(role), "empreinte", false), MAINTENANT);
    }
}
