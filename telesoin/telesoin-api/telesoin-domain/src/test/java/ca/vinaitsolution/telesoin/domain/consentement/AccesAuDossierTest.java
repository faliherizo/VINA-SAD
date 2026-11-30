package ca.vinaitsolution.telesoin.domain.consentement;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Politique d'accès au dossier d'un usager.
 *
 * <p>C'est le point où se joue la protection des renseignements de santé : trois voies d'accès et
 * aucune autre, le refus étant le comportement par défaut. Chaque voie est éprouvée ici, ainsi que
 * les contournements auxquels on pourrait songer — un usager qui viserait le dossier d'un autre, un
 * proche dont le consentement est révoqué, un tiers d'un autre établissement.
 */
@DisplayName("Accès au dossier d'un usager")
class AccesAuDossierTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantUsager AUTRE_USAGER =
            IdentifiantUsager.de("22222222-2222-4222-8222-222222222222");
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private ContexteAutorisation contexte(String utilisateur, IdentifiantEtablissement etablissement,
                                          Role... roles) {
        return new ContexteAutorisation(utilisateur, etablissement, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.of(roles[0], roles));
    }

    private Consentement consentement(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                                      String beneficiaire, PorteeConsentement portee) {
        return Consentement.accorder(usager, etablissement,
                new Consentement.Beneficiaire(beneficiaire, TypesDeBeneficiaireDEssai.PROCHE_AIDANT, portee),
                MAINTENANT.minus(Duration.ofDays(30)), "inf.tremblay");
    }

    @Nested
    @DisplayName("L'usager lui-même")
    class LUsagerLuiMeme {

        @Test
        @DisplayName("accède à son propre dossier")
        void accedeASonDossier() {
            ContexteAutorisation contexte = contexte(USAGER.toString(), CAPITALE, Role.ROLE_TS_USAGER);

            assertThatCode(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.CONSULTER, List.of(), MAINTENANT))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("peut saisir ses propres mesures")
        void saisitSesMesures() {
            ContexteAutorisation contexte = contexte(USAGER.toString(), CAPITALE, Role.ROLE_TS_USAGER);

            assertThatCode(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.SAISIR_UNE_MESURE, List.of(), MAINTENANT))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("ne peut pas atteindre le dossier d'un autre usager")
        void nAccedePasAuDossierDUnAutre() {
            ContexteAutorisation contexte = contexte(USAGER.toString(), CAPITALE, Role.ROLE_TS_USAGER);

            assertThatThrownBy(() -> AccesAuDossier.exiger(contexte, AUTRE_USAGER,
                    AccesAuDossier.Action.CONSULTER, List.of(), MAINTENANT))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Le professionnel")
    class LeProfessionnel {

        @Test
        @DisplayName("consulte au titre de son rôle, sans consentement particulier")
        void consulteAuTitreDeSonRole() {
            ContexteAutorisation contexte = contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT);

            assertThatCode(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.CONSULTER, List.of(), MAINTENANT))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("le rôle de pilotage donne la consultation mais pas la saisie de mesures")
        void lePilotageNeSaisitPas() {
            ContexteAutorisation contexte = contexte("pilote.clinique", CAPITALE, Role.ROLE_TS_PILOTAGE);

            assertThatCode(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.CONSULTER, List.of(), MAINTENANT))
                    .doesNotThrowAnyException();

            assertThatThrownBy(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.SAISIR_UNE_MESURE, List.of(), MAINTENANT))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("le pilotage lit le fil et les appels, mais n'y écrit ni n'y entre")
        void lePilotageLitSansSoigner() {
            ContexteAutorisation pilote = contexte("dr.gagnon", CAPITALE, Role.ROLE_TS_PILOTAGE);

            assertThatCode(() -> AccesAuDossier.exiger(pilote, USAGER,
                    AccesAuDossier.Action.CONSULTER, List.of(), MAINTENANT))
                    .doesNotThrowAnyException();

            // Écrire à l'usager et entrer dans son appel vidéo sont des actes de soin : le
            // pilotage règle les protocoles, il n'a pas de relation clinique avec la personne.
            assertThatThrownBy(() -> AccesAuDossier.exiger(pilote, USAGER,
                    AccesAuDossier.Action.ECRIRE_UN_MESSAGE, List.of(), MAINTENANT))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> AccesAuDossier.exiger(pilote, USAGER,
                    AccesAuDossier.Action.PARTICIPER_A_UN_APPEL, List.of(), MAINTENANT))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("l'intervenante écrit et rejoint, au titre de son rôle")
        void lIntervenanteSoigne() {
            ContexteAutorisation intervenante =
                    contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT);

            for (AccesAuDossier.Action action : AccesAuDossier.Action.values()) {
                assertThatCode(() -> AccesAuDossier.exiger(intervenante, USAGER, action,
                        List.of(), MAINTENANT))
                        .as("action %s", action)
                        .doesNotThrowAnyException();
            }
        }

        @Test
        @DisplayName("un rôle sans rapport n'ouvre rien")
        void unRoleSansRapportNOuvreRien() {
            ContexteAutorisation contexte = contexte("magasinier", CAPITALE, Role.ROLE_TS_PARC);

            assertThatThrownBy(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.CONSULTER, List.of(), MAINTENANT))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Le tiers consenti")
    class LeTiersConsenti {

        @Test
        @DisplayName("consulte lorsque le consentement le prévoit")
        void consulteAvecConsentement() {
            ContexteAutorisation contexte = contexte("proche.roy", CAPITALE, Role.ROLE_TS_PROCHE);
            List<Consentement> consentements =
                    List.of(consentement(USAGER, CAPITALE, "proche.roy", PorteeConsentement.consultationSeule()));

            assertThatCode(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.CONSULTER, consentements, MAINTENANT))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("ne saisit pas si le consentement ne couvre que la consultation")
        void neSaisitPasHorsPortee() {
            ContexteAutorisation contexte = contexte("proche.roy", CAPITALE, Role.ROLE_TS_PROCHE);
            List<Consentement> consentements =
                    List.of(consentement(USAGER, CAPITALE, "proche.roy", PorteeConsentement.consultationSeule()));

            assertThatThrownBy(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.SAISIR_UNE_MESURE, consentements, MAINTENANT))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("écrit et rejoint un appel avec la seule portée de consultation")
        void leTiersEcritEtRejoint() {
            List<Consentement> consentements = List.of(consentement(USAGER, CAPITALE, "proche.aidant",
                    new PorteeConsentement(true, false, false)));
            ContexteAutorisation proche = contexte("proche.aidant", CAPITALE, Role.ROLE_TS_PROCHE);

            // La portée « saisie » vise les mesures. L'exiger ici priverait de parole le proche
            // aidant que l'usager a autorisé à suivre son dossier — précisément celui qui appelle
            // quand l'usager ne le peut pas.
            for (AccesAuDossier.Action action : List.of(AccesAuDossier.Action.ECRIRE_UN_MESSAGE,
                    AccesAuDossier.Action.PARTICIPER_A_UN_APPEL)) {
                assertThatCode(() -> AccesAuDossier.exiger(proche, USAGER, action, consentements,
                        MAINTENANT))
                        .as("action %s", action)
                        .doesNotThrowAnyException();
            }
        }

        @Test
        @DisplayName("perd l'accès dès la révocation, sans attendre l'expiration d'une session")
        void perdLAccesALaRevocation() {
            ContexteAutorisation contexte = contexte("proche.roy", CAPITALE, Role.ROLE_TS_PROCHE);
            Consentement consentement =
                    consentement(USAGER, CAPITALE, "proche.roy", PorteeConsentement.soutienComplet());
            consentement.revoquer("Retrait demandé par l'usager", MAINTENANT.minus(Duration.ofMinutes(1)));

            assertThatThrownBy(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.CONSULTER, List.of(consentement), MAINTENANT))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("le consentement d'un autre usager ne sert à rien")
        void leConsentementDUnAutreUsagerNeSertARien() {
            ContexteAutorisation contexte = contexte("proche.roy", CAPITALE, Role.ROLE_TS_PROCHE);
            List<Consentement> consentements = List.of(
                    consentement(AUTRE_USAGER, CAPITALE, "proche.roy", PorteeConsentement.soutienComplet()));

            assertThatThrownBy(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.CONSULTER, consentements, MAINTENANT))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un consentement d'un autre établissement n'ouvre rien — le cloisonnement tient aussi ici")
        void leCloisonnementTientAussiIci() {
            ContexteAutorisation contexte = contexte("proche.roy", ABITIBI, Role.ROLE_TS_PROCHE);
            List<Consentement> consentements = List.of(
                    consentement(USAGER, CAPITALE, "proche.roy", PorteeConsentement.soutienComplet()));

            assertThatThrownBy(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.CONSULTER, consentements, MAINTENANT))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un consentement au nom d'un autre bénéficiaire n'est pas transférable")
        void nEstPasTransferable() {
            ContexteAutorisation contexte = contexte("proche.gagnon", CAPITALE, Role.ROLE_TS_PROCHE);
            List<Consentement> consentements = List.of(
                    consentement(USAGER, CAPITALE, "proche.roy", PorteeConsentement.soutienComplet()));

            assertThatThrownBy(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.CONSULTER, consentements, MAINTENANT))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("le personnel d'un milieu de vie suit la même règle")
        void lePersonnelDeMilieuDeVieSuitLaMemeRegle() {
            ContexteAutorisation contexte = contexte("rpa.soleil", CAPITALE, Role.ROLE_TS_MILIEU_VIE);
            Consentement consentement = Consentement.accorder(USAGER, CAPITALE,
                    new Consentement.Beneficiaire("rpa.soleil", TypesDeBeneficiaireDEssai.PERSONNEL_MILIEU_VIE,
                            PorteeConsentement.soutienComplet()),
                    MAINTENANT.minus(Duration.ofDays(5)), "inf.tremblay");

            assertThatCode(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.SAISIR_UNE_MESURE, List.of(consentement), MAINTENANT))
                    .doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("Le professionnel qualifié par permission (FONC-T01)")
    class ParPermission {

        private ContexteAutorisation personnalise(Set<String> permissions, Set<String> dEquipe) {
            return new ContexteAutorisation("parc.roy", CAPITALE, Set.of(), Set.of(Role.ROLE_TS_PARC))
                    .avecPermissions(permissions).avecPortee(dEquipe);
        }

        @Test
        @DisplayName("un rôle personnalisé qui porte la consultation vaut titre professionnel à l'établissement")
        void permissionDEtablissement() {
            ContexteAutorisation contexte = personnalise(Set.of("dossier-sante.dossier.consulter",
                    "telesurveillance.interpretations.consulter"), Set.of());

            assertThatCode(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.CONSULTER, List.of(), MAINTENANT)).doesNotThrowAnyException();
            assertThatCode(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.LIRE_UNE_SYNTHESE, List.of(), MAINTENANT)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("tenue d'un rôle limité à l'équipe, la permission ne qualifie pas : la règle ignore l'équipe")
        void permissionDEquipe() {
            ContexteAutorisation contexte = personnalise(Set.of("dossier-sante.dossier.consulter"),
                    Set.of("dossier-sante.dossier.consulter"));

            assertThatThrownBy(() -> AccesAuDossier.exiger(contexte, USAGER,
                    AccesAuDossier.Action.CONSULTER, List.of(), MAINTENANT))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("Aucun titre");
        }

        @Test
        @DisplayName("résolues, les permissions décident seules : le rôle codé sans la permission ne suffit plus")
        void lesPermissionsResoluesDecident() {
            ContexteAutorisation sansLaPermission = new ContexteAutorisation("inf.roy", CAPITALE, Set.of(),
                    Set.of(Role.ROLE_TS_INTERVENANT)).avecPermissions(Set.of());

            for (AccesAuDossier.Action action : AccesAuDossier.Action.values()) {
                assertThatThrownBy(() -> AccesAuDossier.exiger(sansLaPermission, USAGER, action, List.of(),
                        MAINTENANT)).as("%s", action).isInstanceOf(AccesRefuse.class);
            }
        }

        @Test
        @DisplayName("un rôle personnalisé qui porte la seule permission d'un acte de soin l'accomplit, et rien d'autre")
        void actesDeSoin() {
            for (AccesAuDossier.Action acte : List.of(AccesAuDossier.Action.ECRIRE_UN_MESSAGE,
                    AccesAuDossier.Action.PARTICIPER_A_UN_APPEL, AccesAuDossier.Action.SAISIR_UNE_MESURE,
                    AccesAuDossier.Action.DEMANDER_UNE_SYNTHESE)) {
                ContexteAutorisation contexte = personnalise(Set.of(acte.permission()), Set.of());

                assertThatCode(() -> AccesAuDossier.exiger(contexte, USAGER, acte, List.of(), MAINTENANT))
                        .as("%s", acte).doesNotThrowAnyException();
                assertThatThrownBy(() -> AccesAuDossier.exiger(contexte, USAGER, AccesAuDossier.Action.CONSULTER,
                        List.of(), MAINTENANT)).as("%s ne vaut pas consultation", acte)
                        .isInstanceOf(AccesRefuse.class);
                assertThatThrownBy(() -> AccesAuDossier.exiger(
                        personnalise(Set.of(acte.permission()), Set.of(acte.permission())), USAGER, acte, List.of(),
                        MAINTENANT)).as("%s limité à l'équipe", acte).isInstanceOf(AccesRefuse.class);
            }
        }

        @Test
        @DisplayName("un proche consenti à tout ne demande pas de synthèse : l'acte n'est pas le sien")
        void procheSansDemande() {
            ContexteAutorisation proche = new ContexteAutorisation("louise.proche", CAPITALE, Set.of(),
                    Set.of(Role.ROLE_TS_PROCHE)).avecPermissions(Set.of("communication.messages.echanger"));
            List<Consentement> consentements = List.of(Consentement.accorder(USAGER, CAPITALE,
                    new Consentement.Beneficiaire("louise.proche", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                            PorteeConsentement.soutienComplet()),
                    MAINTENANT.minus(Duration.ofDays(1)), "inf.tremblay"));

            assertThatCode(() -> AccesAuDossier.exiger(proche, USAGER, AccesAuDossier.Action.ECRIRE_UN_MESSAGE,
                    consentements, MAINTENANT)).doesNotThrowAnyException();
            assertThatThrownBy(() -> AccesAuDossier.exiger(proche, USAGER, AccesAuDossier.Action.DEMANDER_UNE_SYNTHESE,
                    consentements, MAINTENANT)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("chaque action dit sa permission et ses rôles de départ")
        void permissionsDesActions() {
            org.assertj.core.api.Assertions.assertThat(AccesAuDossier.Action.CONSULTER.permission())
                    .isEqualTo("dossier-sante.dossier.consulter");
            org.assertj.core.api.Assertions.assertThat(AccesAuDossier.Action.LIRE_UNE_SYNTHESE.professionnels())
                    .containsExactlyInAnyOrder(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
            org.assertj.core.api.Assertions.assertThat(AccesAuDossier.Action.ECRIRE_UN_MESSAGE.permission())
                    .isEqualTo("communication.messages.ecrire-au-dossier");
            org.assertj.core.api.Assertions.assertThat(AccesAuDossier.Action.PARTICIPER_A_UN_APPEL.permission())
                    .isEqualTo("communication.appels.participer");
            org.assertj.core.api.Assertions.assertThat(AccesAuDossier.Action.SAISIR_UNE_MESURE.permission())
                    .isEqualTo("telesurveillance.mesures.saisir-pour-autrui");
            org.assertj.core.api.Assertions.assertThat(AccesAuDossier.Action.DEMANDER_UNE_SYNTHESE.permission())
                    .isEqualTo("telesurveillance.interpretations.demander");
            org.assertj.core.api.Assertions.assertThat(AccesAuDossier.Action.DEMANDER_UNE_SYNTHESE.professionnels())
                    .containsExactly(Role.ROLE_TS_INTERVENANT);
        }
    }

    @Test
    @DisplayName("un contexte sans aucun rôle est refusé — le défaut est le refus")
    void leDefautEstLeRefus() {
        ContexteAutorisation contexte = new ContexteAutorisation("inconnu", CAPITALE, Set.of(), Set.of());

        assertThatThrownBy(() -> AccesAuDossier.exiger(contexte, USAGER,
                AccesAuDossier.Action.CONSULTER, List.of(), MAINTENANT))
                .isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("Aucun titre");
    }

    @Test
    @DisplayName("un identifiant d'usager mal formé ne peut pas être construit")
    void identifiantMalForme() {
        assertThatThrownBy(() -> IdentifiantUsager.de("pas-un-uuid"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IdentifiantUsager((UUID) null))
                .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee.class);
    }
}
