package ca.vinaitsolution.telesoin.application.planification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.RolesEnMemoire;
import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 5.3 — la permission d'un autre compte se lit sur ses rôles connus : ceux de son compte local, et
 * les rôles personnalisés attribués. Un compte que la plateforme ne connaît pas (fédéré) n'en a aucune.
 */
@DisplayName("Permissions connues des comptes (critère 5.3)")
class PermissionsConnuesDesComptesTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final String REALISER = AccesALaPlanification.REALISER;

    @Test
    @DisplayName("le rôle de départ d'un compte local donne la permission; un compte inconnu n'en a aucune")
    void selonLesRolesConnus() {
        RolesEnMemoire roles = new RolesEnMemoire();
        AtomicLong compteur = new AtomicLong();
        ChargementDesRoles chargement = new ChargementDesRoles(
                List.of(ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, "Intervenant", true, REALISER),
                        ModeleDeRole.de(Role.ROLE_TS_INSCRIPTION, "Inscription", true)),
                roles, () -> new UUID(7, compteur.incrementAndGet()), Clock.fixed(MAINTENANT, ZoneOffset.UTC));
        DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes()
                .avec(compte("inf.locale", Role.ROLE_TS_INTERVENANT))
                .avec(compte("agent.inscription", Role.ROLE_TS_INSCRIPTION));
        PermissionsConnuesDesComptes permissions = new PermissionsConnuesDesComptes(chargement, roles, comptes);
        ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(),
                Set.of(Role.ROLE_TS_PILOTAGE));

        assertThat(permissions.detient(pilote, "INF.LOCALE", REALISER)).isTrue();
        assertThat(permissions.detient(pilote, "agent.inscription", REALISER)).isFalse();
        assertThat(permissions.detient(pilote, "inf.federee", REALISER)).isFalse();
        assertThat(permissions.detient(pilote, compte("inf.lue", Role.ROLE_TS_INTERVENANT), REALISER))
                .as("un compte déjà lu se résout par ses propres rôles, sans relecture des comptes").isTrue();
        assertThat(permissions.detient(pilote, compte("agent.lu", Role.ROLE_TS_INSCRIPTION), REALISER)).isFalse();
    }

    private static CompteUtilisateur compte(String identifiant, Role role) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, ICI, identifiant,
                Set.of(role), "empreinte", false), MAINTENANT);
    }
}
