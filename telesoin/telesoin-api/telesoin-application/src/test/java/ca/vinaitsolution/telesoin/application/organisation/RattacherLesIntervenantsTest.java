package ca.vinaitsolution.telesoin.application.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 1.3 — le port d'attache d'un intervenant, lu à côté de ses équipes. */
@DisplayName("Rattachement des intervenants (critère 1.3)")
class RattacherLesIntervenantsTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement VOISIN = IdentifiantEtablissement.abitibiTemiscamingue();

    private DepotsEnMemoire.Organisation organisation;
    private SocleOrganisationnelEnMemoire.Ports ports;
    private RattacherLesIntervenants rattacher;

    @BeforeEach
    void preparer() {
        organisation = new DepotsEnMemoire.Organisation();
        ports = new SocleOrganisationnelEnMemoire.Ports();
        rattacher = new RattacherLesIntervenants(organisation, ports);
        organisation.enregistrerTerritoire(new Territoire("HAUTE-GASPESIE", ICI, "La Haute-Gaspésie"));
        organisation.enregistrerPointDeService(new PointDeService("UNITE-1", ICI, "HAUTE-GASPESIE", "Unité 1", null));
        organisation.enregistrerPointDeService(new PointDeService("UNITE-2", ICI, "HAUTE-GASPESIE", "Unité 2", null)
                .desactive());
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()), ICI, "UNITE-1",
                "Équipe SAD", Set.of("inf.a", "inf.b")));
        Equipe dissoute = Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()), ICI, "UNITE-1", "Ancienne",
                Set.of("inf.a"));
        dissoute.desactiver();
        organisation.enregistrerEquipe(dissoute);
    }

    private static ContexteAutorisation en(IdentifiantEtablissement etablissement, Role role) {
        return new ContexteAutorisation("admin", etablissement, Set.of(), EnumSet.of(role));
    }

    @Test
    @DisplayName("les membres des équipes actives et les intervenants attachés se lisent ensemble")
    void lister() {
        rattacher.fixerLePortDAttache(en(ICI, Role.ROLE_TS_ADMINISTRATION), "inf.a", "unite-1");
        rattacher.fixerLePortDAttache(en(ICI, Role.ROLE_TS_PILOTAGE), "inf.c", "UNITE-1");

        assertThat(rattacher.lister(en(ICI, Role.ROLE_TS_ADMINISTRATION))).satisfiesExactly(
                a -> {
                    assertThat(a.identifiant()).isEqualTo("inf.a");
                    assertThat(a.equipes()).containsExactly("Équipe SAD");
                    assertThat(a.portDAttache()).isEqualTo(new RattacherLesIntervenants.VueUnite("UNITE-1", "Unité 1",
                            "HAUTE-GASPESIE", true));
                },
                b -> assertThat(b.portDAttache()).as("sans port d'attache : rien d'inventé").isNull(),
                c -> assertThat(c.equipes()).as("attaché sans équipe").isEmpty());
    }

    @Test
    @DisplayName("sans unité, le port d'attache se retire")
    void retirer() {
        rattacher.fixerLePortDAttache(en(ICI, Role.ROLE_TS_ADMINISTRATION), "inf.a", "UNITE-1");
        rattacher.fixerLePortDAttache(en(ICI, Role.ROLE_TS_ADMINISTRATION), "inf.a", " ");
        rattacher.fixerLePortDAttache(en(ICI, Role.ROLE_TS_ADMINISTRATION), "inf.b", null);

        assertThat(ports.tous(en(ICI, Role.ROLE_TS_ADMINISTRATION))).isEmpty();
    }

    @Test
    @DisplayName("une unité désactivée ne reçoit pas de nouvel intervenant, mais garde ceux qu'elle a")
    void uniteDesactivee() {
        ContexteAutorisation admin = en(ICI, Role.ROLE_TS_ADMINISTRATION);
        organisation.enregistrerPointDeService(new PointDeService("UNITE-2", ICI, "HAUTE-GASPESIE", "Unité 2", null));
        rattacher.fixerLePortDAttache(admin, "inf.b", "UNITE-2");
        organisation.enregistrerPointDeService(organisation.pointDeService(admin, "UNITE-2").orElseThrow().desactive());

        rattacher.fixerLePortDAttache(admin, "inf.b", "UNITE-2");
        assertThatThrownBy(() -> rattacher.fixerLePortDAttache(admin, "inf.a", "UNITE-2"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("désactivée");
        assertThatThrownBy(() -> rattacher.fixerLePortDAttache(admin, "inf.a", "INCONNUE"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'existe pas");
    }

    @Test
    @DisplayName("réservé à qui gère les rattachements; une unité d'un autre établissement n'existe pas ici")
    void droits() {
        assertThatThrownBy(() -> rattacher.lister(en(ICI, Role.ROLE_TS_INTERVENANT))).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> rattacher.fixerLePortDAttache(en(ICI, Role.ROLE_TS_INTERVENANT), "inf.a", "UNITE-1"))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> rattacher.fixerLePortDAttache(en(VOISIN, Role.ROLE_TS_ADMINISTRATION), "inf.a",
                "UNITE-1")).isInstanceOf(RegleMetierViolee.class);
        assertThat(rattacher.lister(en(VOISIN, Role.ROLE_TS_ADMINISTRATION))).isEmpty();
    }
}
