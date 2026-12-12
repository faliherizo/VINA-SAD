package ca.vinaitsolution.telesoin.application.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ContratsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FinsDeContratEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Le registre des locataires, et qui a le droit d'y toucher.
 *
 * <p>C'est le seul cas d'utilisation qui traverse les établissements. Ce qui compte ici n'est donc
 * pas tant ce qu'il fait que <strong>ce qu'il refuse à tous les autres</strong> : une administration
 * d'établissement, une infirmière, un pilote clinique n'ont aucune raison de savoir quels autres
 * locataires existent.
 */
class GererLesEtablissementsTest {

    private static final Instant MAINTENANT = Instant.parse("2026-08-21T12:00:00Z");

    private final Registre registre = new Registre();
    private final GererLesEtablissements gerer =
            new GererLesEtablissements(registre, new FinsDeContratEnMemoire(), new ContratsEnMemoire(),
                    vise -> Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    private static ContexteAutorisation contexte(String utilisateur, Role... roles) {
        return new ContexteAutorisation(utilisateur, new IdentifiantEtablissement("SQ-CN"),
                Set.of(), Set.of(roles));
    }

    private static ContexteAutorisation exploitant() {
        return contexte("exploitation", Role.ROLE_TS_SUPER_ADMIN);
    }

    @Nested
    @DisplayName("Qui peut voir et toucher le registre")
    class Habilitations {

        @Test
        @DisplayName("l'exploitant inscrit, liste, suspend, réactive et renomme")
        void lExploitantGere() {
            gerer.inscrire(exploitant(), new GererLesEtablissements.Inscription("SQ-EST", "Estrie"));

            assertThat(gerer.lister(exploitant()))
                    .extracting(GererLesEtablissements.VueEtablissement::code)
                    .containsExactly("SQ-EST");

            gerer.suspendre(exploitant(), "SQ-EST");
            assertThat(gerer.lister(exploitant()).get(0).actif()).isFalse();

            gerer.reactiver(exploitant(), "SQ-EST");
            // Relu après la réactivation, et non seulement après le renommage : sans écriture, un
            // établissement « rouvert » à l'écran resterait suspendu en base, et ses sessions
            // continueraient d'être refusées sans que personne comprenne pourquoi.
            assertThat(gerer.lister(exploitant()).get(0).actif()).isTrue();

            gerer.renommer(exploitant(), "SQ-EST", "Santé Québec — Estrie");
            assertThat(gerer.lister(exploitant()).get(0).nom()).isEqualTo("Santé Québec — Estrie");
        }

        @Test
        @DisplayName("une administration d'établissement n'y accède pas — même pour lire")
        void lAdministrationLocaleEstRefusee() {
            /*
             * Elle administre les comptes de son établissement, ce qui n'implique aucun besoin de
             * savoir quels autres locataires existent. Lui ouvrir la liste lui apprendrait le nom
             * de tous les clients de la plateforme.
             */
            ContexteAutorisation administration = contexte("admin.capitale", Role.ROLE_TS_ADMINISTRATION);

            assertThatThrownBy(() -> gerer.lister(administration)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.inscrire(administration,
                    new GererLesEtablissements.Inscription("SQ-X", "X"))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.suspendre(administration, "SQ-CN"))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("aucun rôle clinique n'ouvre le registre")
        void lesRolesCliniquesSontRefuses() {
            for (Role role : List.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                    Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC, Role.ROLE_TS_USAGER)) {
                assertThatThrownBy(() -> gerer.lister(contexte("quelquun", role)))
                        .as("le rôle %s ne doit pas ouvrir le registre", role)
                        .isInstanceOf(AccesRefuse.class);
            }
        }
    }

    @Nested
    @DisplayName("Inscription")
    class InscriptionAuRegistre {

        @Test
        @DisplayName("le code est unique : deux locataires sous le même code se confondraient")
        void refuseUnCodeDejaPris() {
            gerer.inscrire(exploitant(), new GererLesEtablissements.Inscription("SQ-EST", "Estrie"));

            assertThatThrownBy(() -> gerer.inscrire(exploitant(),
                    new GererLesEtablissements.Inscription("SQ-EST", "Estrie bis")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà inscrit");
        }

        @Test
        @DisplayName("l'inscription retient qui l'a faite et quand")
        void conserveSonAuteur() {
            GererLesEtablissements.VueEtablissement inscrit = gerer.inscrire(exploitant(),
                    new GererLesEtablissements.Inscription("SQ-EST", "Estrie"));

            assertThat(inscrit.inscritPar()).isEqualTo("exploitation");
            assertThat(inscrit.inscritA()).isEqualTo(MAINTENANT);
            assertThat(inscrit.actif()).isTrue();
        }

        @Test
        @DisplayName("US-627 — l'établissement inscrit reçoit son paramétrage de base, une fois; un code refusé, aucun")
        void poseLeParametrageDeBase() {
            List<IdentifiantEtablissement> poses = new ArrayList<>();
            GererLesEtablissements avecBase = new GererLesEtablissements(registre, new FinsDeContratEnMemoire(),
                    new ContratsEnMemoire(), vise -> Clock.fixed(MAINTENANT, ZoneOffset.UTC), poses::add);

            avecBase.inscrire(exploitant(), new GererLesEtablissements.Inscription("SQ-EST", "Estrie", true));
            assertThatThrownBy(() -> avecBase.inscrire(exploitant(),
                    new GererLesEtablissements.Inscription("SQ-EST", "Estrie bis")))
                    .isInstanceOf(RegleMetierViolee.class);

            assertThat(poses).containsExactly(new IdentifiantEtablissement("SQ-EST"));
        }

        @Test
        @DisplayName("agir sur un établissement absent du registre est refusé")
        void refuseUnEtablissementInconnu() {
            assertThatThrownBy(() -> gerer.suspendre(exploitant(), "SQ-INEXISTANT"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Aucun établissement");
        }
    }

    /** Registre en mémoire — il ne filtre rien, puisqu'il est le registre des cloisons. */
    private static final class Registre implements DepotEtablissements {

        private final List<Etablissement> contenu = new ArrayList<>();

        @Override
        public List<Etablissement> tous() {
            return List.copyOf(contenu);
        }

        @Override
        public Optional<Etablissement> parIdentifiant(IdentifiantEtablissement identifiant) {
            return contenu.stream().filter(e -> e.identifiant().equals(identifiant)).findFirst();
        }

        @Override
        public void enregistrer(Etablissement etablissement) {
            contenu.removeIf(e -> e.identifiant().equals(etablissement.identifiant()));
            contenu.add(etablissement);
        }
    }
}
