package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import jakarta.servlet.FilterChain;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Établissement de l'identité et traduction vers le domaine.
 *
 * <p>Ce point est la couture entre le cadre technique et le métier. Ce qui est éprouvé ici n'est pas
 * la mécanique de Spring Security mais les décisions de sécurité : une identité incomplète
 * n'authentifie pas, un rôle inconnu n'accorde rien, et le contexte de sécurité ne fuit jamais d'une
 * requête à la suivante — un conteneur réutilisant ses fils d'exécution, cette dernière garantie est
 * la moins visible et la plus dangereuse à omettre.
 */
@DisplayName("Sécurité — identité et contexte")
class SecuriteTest {

    private final FiltreIdentite filtre = new FiltreIdentite(true);
    /** Rôles de départ réduits à un modèle : l'intervenant reçoit une permission, et une seule. */
    private final java.util.concurrent.atomic.AtomicInteger lecturesDesRoles = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.List<ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement> rolesEnBase =
            new java.util.ArrayList<>();
    private final FournisseurContexte fournisseur = new FournisseurContexte(
            new ca.vinaitsolution.telesoin.application.identite.ResoudreLesPermissions(
                    new ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles(
                            java.util.List.of(ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole.de(
                                    ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_INTERVENANT,
                                    "Intervenant", true, "telesurveillance.alertes.traiter")),
                            new ca.vinaitsolution.telesoin.domain.identite.DepotRolesDEtablissement() {
                                @Override
                                public java.util.List<ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement> roles(
                                        ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement etablissement) {
                                    lecturesDesRoles.incrementAndGet();
                                    return java.util.List.copyOf(rolesEnBase);
                                }

                                @Override
                                public void enregistrer(ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement roles,
                                                        ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion signature) {
                                    rolesEnBase.clear();
                                    rolesEnBase.addAll(roles.roles());
                                }

                                @Override
                                public java.util.List<ca.vinaitsolution.telesoin.domain.identite.VersionDeRole> versions(
                                        ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement etablissement,
                                        ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole role) {
                                    throw new UnsupportedOperationException();
                                }
                            },
                            java.util.UUID::randomUUID, java.time.Clock.systemUTC()),
                    new ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles() {
                        @Override
                        public java.util.Set<ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole> rolesDe(
                                ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement etablissement, String compte) {
                            return java.util.Set.of();
                        }

                        @Override
                        public java.util.Set<String> comptesAyant(
                                ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement etablissement,
                                ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole role) {
                            return java.util.Set.of();
                        }

                        @Override
                        public void attribuer(ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement etablissement,
                                              String compte, ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole role,
                                              ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion signature) {
                            throw new UnsupportedOperationException();
                        }

                        @Override
                        public void retirer(ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement etablissement,
                                            String compte, ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole role,
                                            ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion signature) {
                            throw new UnsupportedOperationException();
                        }

                        @Override
                        public java.util.List<ca.vinaitsolution.telesoin.domain.identite.MouvementDAttribution> mouvements(
                                ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement etablissement,
                                ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole role) {
                            throw new UnsupportedOperationException();
                        }
                    }));

    /**
     * Le même filtre, drapeau baissé.
     *
     * <p>C'est la configuration de production : les en-têtes n'y authentifient rien. Sans cet
     * essai, rien ne distinguerait « le drapeau est faux » de « le drapeau est ignoré », et la
     * porte que l'authentification vient de fermer pourrait se rouvrir sans bruit.
     */
    private final FiltreIdentite filtreDeProduction = new FiltreIdentite(false);

    @AfterEach
    void nettoyer() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequest requete(String utilisateur, String etablissement, String roles) {
        MockHttpServletRequest requete = new MockHttpServletRequest("GET", "/api/tableau-bord/alertes");
        if (utilisateur != null) {
            requete.addHeader("X-Telesoin-Utilisateur", utilisateur);
        }
        if (etablissement != null) {
            requete.addHeader("X-Telesoin-Etablissement", etablissement);
        }
        if (roles != null) {
            requete.addHeader("X-Telesoin-Roles", roles);
        }
        return requete;
    }

    /** Chaîne de filtres qui capture l'identité au moment où le traitement l'atteindrait. */
    private ContexteAutorisation traverser(MockHttpServletRequest requete) throws Exception {
        ContexteAutorisation[] capture = new ContexteAutorisation[1];
        FilterChain chaine = (req, res) -> {
            try {
                capture[0] = fournisseur.courant();
            } catch (AccesRefuse anonyme) {
                capture[0] = null;
            }
        };
        filtre.doFilter(requete, new MockHttpServletResponse(), chaine);
        return capture[0];
    }

    @Nested
    @DisplayName("Permissions résolues (DYN-04)")
    class Permissions {

        @Test
        @DisplayName("l'intervenant reçoit les permissions de son rôle de départ, lues une seule fois par requête")
        void resoluesUneFoisParRequete() throws Exception {
            org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(
                    new org.springframework.web.context.request.ServletRequestAttributes(
                            new MockHttpServletRequest()));
            try {
                MockHttpServletRequest requete = requete("inf.tremblay", "SQ-CN", "ROLE_TS_INTERVENANT");
                ContexteAutorisation[] contextes = new ContexteAutorisation[2];
                filtre.doFilter(requete, new MockHttpServletResponse(), (req, res) -> {
                    contextes[0] = fournisseur.courant();
                    contextes[1] = fournisseur.depuis(requete);
                });

                org.assertj.core.api.Assertions.assertThat(contextes[0].permissions())
                        .containsExactly("telesurveillance.alertes.traiter");
                org.assertj.core.api.Assertions.assertThat(contextes[1]).isSameAs(contextes[0]);
                org.assertj.core.api.Assertions.assertThat(lecturesDesRoles.get()).isEqualTo(1);
            } finally {
                org.springframework.web.context.request.RequestContextHolder.resetRequestAttributes();
            }
        }

        @Test
        @DisplayName("le super-administrateur n'a pas de rôle d'établissement : ses permissions ne sont pas résolues")
        void superAdministrateur() throws Exception {
            ContexteAutorisation contexte = traverser(requete("exploitation", "SQ-CN", "ROLE_TS_SUPER_ADMIN"));
            org.assertj.core.api.Assertions.assertThat(contexte.permissionsResolues()).isFalse();
            org.assertj.core.api.Assertions.assertThat(lecturesDesRoles.get()).isZero();
        }
    }

    @Nested
    @DisplayName("Établissement de l'identité")
    class Identite {

        @Test
        @DisplayName("authentifie une requête complète et transmet rôles et établissement au domaine")
        void authentifieUneRequeteComplete() throws Exception {
            ContexteAutorisation contexte = traverser(
                    requete("inf.tremblay", "SQ-CN", "ROLE_TS_INTERVENANT,ROLE_TS_INSCRIPTION"));

            assertThat(contexte).isNotNull();
            assertThat(contexte.identifiantUtilisateur()).isEqualTo("inf.tremblay");
            assertThat(contexte.etablissement()).isEqualTo(IdentifiantEtablissement.capitaleNationale());
            assertThat(contexte.roles())
                    .containsExactlyInAnyOrder(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION);
        }

        @Test
        @DisplayName("n'authentifie pas sans utilisateur ni sans établissement")
        void nAuthentifiePasSansIdentite() throws Exception {
            assertThat(traverser(requete(null, "SQ-CN", "ROLE_TS_INTERVENANT"))).isNull();
            assertThat(traverser(requete("inf.tremblay", null, "ROLE_TS_INTERVENANT"))).isNull();
            assertThat(traverser(requete("  ", "SQ-CN", "ROLE_TS_INTERVENANT"))).isNull();
        }

        @Test
        @DisplayName("n'authentifie pas sur un établissement mal formé plutôt que de l'accepter")
        void refuseUnEtablissementMalForme() throws Exception {
            assertThat(traverser(requete("inf.tremblay", "   ", "ROLE_TS_INTERVENANT"))).isNull();
        }

        @Test
        @DisplayName("ignore un rôle inconnu sans refuser l'identité — refus par défaut, sans bruit")
        void ignoreUnRoleInconnu() throws Exception {
            ContexteAutorisation contexte = traverser(
                    requete("inf.tremblay", "SQ-CN", "ROLE_INVENTE, ROLE_TS_INTERVENANT , "));

            assertThat(contexte.roles()).containsExactly(Role.ROLE_TS_INTERVENANT);
        }

        @Test
        @DisplayName("une identité sans rôle n'accorde rien")
        void identiteSansRole() throws Exception {
            ContexteAutorisation contexte = traverser(requete("inconnu", "SQ-CN", null));

            assertThat(contexte.roles()).isEmpty();
            assertThatThrownBy(() -> contexte.exigerUnDes(Role.ROLE_TS_INTERVENANT))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("une session déjà ouverte prime : un en-tête ne change pas d'identité")
        void uneSessionOuvertePrimeSurLesEntetes() throws Exception {
            /*
             * Sans cette priorité, une personne connectée par mot de passe pourrait se déclarer
             * d'un autre établissement — ou s'accorder un rôle — en ajoutant trois en-têtes à sa
             * requête, et le cloisonnement tomberait pour quiconque a un compte.
             */
            UtilisateurTelesoin connectee = new UtilisateurTelesoin("inf.tremblay",
                    IdentifiantEtablissement.capitaleNationale(), EnumSet.of(Role.ROLE_TS_INTERVENANT));
            SecurityContextHolder.getContext().setAuthentication(
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                            connectee, null, connectee.autorites()));

            ContexteAutorisation contexte = traverser(
                    requete("intrus", "SQ-AT", "ROLE_TS_ADMINISTRATION"));

            assertThat(contexte.identifiantUtilisateur()).isEqualTo("inf.tremblay");
            assertThat(contexte.etablissement()).isEqualTo(IdentifiantEtablissement.capitaleNationale());
            assertThat(contexte.roles()).containsExactly(Role.ROLE_TS_INTERVENANT);
        }

        @Test
        @DisplayName("une authentification non aboutie n'empêche pas l'identité de développement")
        void uneAuthentificationNonAboutieNePrimePas() throws Exception {
            // Un jeton présent mais non authentifié n'est pas une session : il ne doit pas bloquer
            // l'identité déclarée, faute de quoi la requête partirait anonyme sans raison.
            SecurityContextHolder.getContext().setAuthentication(
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                            "en.cours", "secret"));

            ContexteAutorisation contexte = traverser(requete("inf.tremblay", "SQ-CN", "ROLE_TS_INTERVENANT"));

            assertThat(contexte.identifiantUtilisateur()).isEqualTo("inf.tremblay");
        }

        @Test
        @DisplayName("vide le contexte de sécurité après la requête : aucune fuite entre requêtes")
        void videLeContexteApres() throws Exception {
            traverser(requete("inf.tremblay", "SQ-CN", "ROLE_TS_INTERVENANT"));

            assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        }
    }

    @Nested
    @DisplayName("Traduction vers le domaine")
    class Traduction {

        @Test
        @DisplayName("refuse de produire un contexte sans authentification")
        void refuseSansAuthentification() {
            assertThatThrownBy(fournisseur::courant)
                    .isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("Aucune identité authentifiée");
        }

        @Test
        @DisplayName("expose les rôles comme autorités Spring, une par rôle du domaine")
        void exposeLesAutorites() {
            UtilisateurTelesoin utilisateur = new UtilisateurTelesoin("inf.tremblay",
                    IdentifiantEtablissement.capitaleNationale(),
                    EnumSet.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PARC));

            assertThat(utilisateur.autorites())
                    .extracting(autorite -> autorite.getAuthority())
                    .containsExactlyInAnyOrder("ROLE_TS_INTERVENANT", "ROLE_TS_PARC");
        }

        @Test
        @DisplayName("un utilisateur sans rôle produit un contexte sans autorité")
        void utilisateurSansRole() {
            UtilisateurTelesoin utilisateur = new UtilisateurTelesoin("x",
                    IdentifiantEtablissement.capitaleNationale(), Set.of());

            assertThat(utilisateur.autorites()).isEmpty();
            assertThat(utilisateur.versContexteDuDomaine().roles()).isEmpty();
        }

        @Test
        @DisplayName("les rôles connus du domaine sont exposés pour l'outillage")
        void rolesConnus() {
            assertThat(UtilisateurTelesoin.rolesConnus())
                    .contains("ROLE_TS_INTERVENANT", "ROLE_TS_USAGER", "ROLE_TS_PROCHE");
        }
    }

    @Test
    @DisplayName("hors développement, aucun en-tête n'authentifie")
    void lesEntetesNAuthentifientPasEnProduction() throws Exception {
        MockHttpServletRequest requete = requete("inf.tremblay", "SQ-CN", "ROLE_TS_INTERVENANT");
        ContexteAutorisation[] capture = new ContexteAutorisation[1];

        FilterChain chaine = (req, rep) -> {
            try {
                capture[0] = fournisseur.courant();
            } catch (AccesRefuse anonyme) {
                capture[0] = null;
            }
        };
        filtreDeProduction.doFilter(requete, new MockHttpServletResponse(), chaine);

        // Le cloisonnement était rigoureux en base et ouvert à la porte : il suffisait de changer
        // un en-tête pour se déclarer d'un autre établissement. Cette porte est fermée.
        assertThat(capture[0]).isNull();
    }
}
