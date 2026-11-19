package ca.vinaitsolution.telesoin.application.compte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.consentement.GererConsentements;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * « Mon compte » et le retrait d'un consentement par l'usager lui-même.
 *
 * <p>Ces deux cas d'utilisation portent une décision d'autorisation que rien d'autre ne porte, et
 * qui va dans un sens inhabituel : <strong>c'est l'usager qui décide contre l'équipe</strong>. Le
 * reste de la plateforme raisonne dans l'autre sens — l'équipe agit, l'usager consulte. Une règle
 * qui prend le contre-pied du reste est exactement celle qu'une refonte casse sans s'en apercevoir.
 */
@DisplayName("Mon compte et retrait de consentement")
class MonCompteEtRevocationTest {

    private static final IdentifiantEtablissement ETABLISSEMENT = new IdentifiantEtablissement("SQ-CN");
    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final Instant MAINTENANT = Instant.parse("2026-08-18T12:00:00Z");

    private DepotsEnMemoire.Consentements consentements;
    private OrganisationEnMemoire organisation;
    private ConsulterMonCompte consulterMonCompte;
    private GererConsentements gererConsentements;

    @BeforeEach
    void preparer() {
        Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
        consentements = new DepotsEnMemoire.Consentements();
        organisation = new OrganisationEnMemoire();
        ConsulterLesReferentiels referentiels = new ReferentielsDEssai().consultation();
        consulterMonCompte = new ConsulterMonCompte(consentements, organisation, referentiels, horloge);
        gererConsentements = new GererConsentements(consentements, referentiels, ca.vinaitsolution.telesoin.application.doubles.ConsentementsParFinaliteDEssai.toutAdmis(), horloge);
    }

    private ContexteAutorisation contexte(String utilisateur, Role... roles) {
        return new ContexteAutorisation(utilisateur, ETABLISSEMENT, Set.of(), Set.of(roles));
    }

    private UUID accorderUnAccesAuProche() {
        Consentement consentement = Consentement.accorder(USAGER, ETABLISSEMENT,
                new Consentement.Beneficiaire("proche.demonstration", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                        PorteeConsentement.soutienComplet()),
                MAINTENANT.minusSeconds(86_400), "inf.tremblay");
        consentements.enregistrer(consentement);
        return consentement.identifiant();
    }

    @Nested
    @DisplayName("Ce que la plateforme sait de moi")
    class VueDuCompte {

        @Test
        @DisplayName("décrit chaque habilitation par ce qu'elle permet, non par son code")
        void porteeEnLangageOrdinaire() {
            ConsulterMonCompte.MonCompte compte = consulterMonCompte.executer(
                    contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT));

            assertThat(compte.roles()).singleElement().satisfies(role -> {
                assertThat(role.libelle()).isEqualTo("Intervenant clinique");
                // Une habilitation excessive n'est repérable par son titulaire que si sa portée est
                // écrite en clair : lui montrer « ROLE_TS_INTERVENANT » ne lui apprend rien.
                assertThat(role.portee()).contains("alertes").doesNotContain("ROLE_");
            });
        }

        @Test
        @DisplayName("chaque rôle connu a une portée rédigée")
        void chaqueRoleEstDecrit() {
            ConsulterMonCompte.MonCompte compte = consulterMonCompte.executer(
                    new ContexteAutorisation("polyvalent", ETABLISSEMENT, Set.of(),
                            Set.of(Role.values())));

            assertThat(compte.roles()).hasSize(Role.values().length);
            assertThat(compte.roles()).allSatisfy(role ->
                    assertThat(role.portee()).isNotBlank().doesNotContain("ROLE_"));
        }

        @Test
        @DisplayName("montre à l'usager qui a accès à son suivi, révocations comprises")
        void accesAccordes() {
            UUID accorde = accorderUnAccesAuProche();
            Consentement retire = Consentement.accorder(USAGER, ETABLISSEMENT,
                    new Consentement.Beneficiaire("rpa.demonstration", TypesDeBeneficiaireDEssai.PERSONNEL_MILIEU_VIE,
                            PorteeConsentement.consultationSeule()),
                    MAINTENANT.minusSeconds(200_000), "inf.tremblay");
            retire.revoquer("Déménagement", MAINTENANT.minusSeconds(100_000));
            consentements.enregistrer(retire);

            ConsulterMonCompte.MonCompte compte = consulterMonCompte.executer(
                    contexte(USAGER.toString(), Role.ROLE_TS_USAGER));

            assertThat(compte.estUnUsager()).isTrue();
            assertThat(compte.accesAccordes()).hasSize(2);
            assertThat(compte.accesAccordes())
                    .filteredOn(acces -> acces.identifiant().equals(accorde.toString()))
                    .singleElement()
                    .satisfies(acces -> {
                        assertThat(acces.actif()).isTrue();
                        assertThat(acces.saisie()).isTrue();
                    });
            // La trace de ce qui a été accordé puis retiré fait partie du dossier : c'est
            // précisément ce que l'usager vient vérifier quand il doute.
            assertThat(compte.accesAccordes())
                    .filteredOn(acces -> !acces.actif())
                    .singleElement()
                    .satisfies(acces -> {
                        assertThat(acces.revoqueA()).isNotNull();
                        // Le type se relit dans le référentiel de l'établissement : son identifiant
                        // et son libellé, jamais un code figé dans le programme.
                        assertThat(acces.typeBeneficiaire())
                                .isEqualTo(TypesDeBeneficiaireDEssai.PERSONNEL_MILIEU_VIE.valeur().toString());
                        assertThat(acces.libelleType()).isEqualTo("Personnel d'une RI ou d'une RPA");
                    });
        }

        @Test
        @DisplayName("ne demande pas ses équipes pour un usager")
        void pasDEquipesPourUnUsager() {
            organisation.equipes.add(Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()),
                    ETABLISSEMENT, "CLSC-NORD", "Soutien à domicile", Set.of(USAGER.toString())));

            ConsulterMonCompte.MonCompte compte = consulterMonCompte.executer(
                    contexte(USAGER.toString(), Role.ROLE_TS_USAGER));

            // Une section toujours vide se lit comme une anomalie ; l'appel n'a donc pas lieu.
            assertThat(compte.equipes()).isEmpty();
            assertThat(organisation.appelsAEquipesDe).isZero();
        }

        @Test
        @DisplayName("montre ses équipes au professionnel")
        void equipesDuProfessionnel() {
            organisation.equipes.add(Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()),
                    ETABLISSEMENT, "CLSC-NORD", "Soutien à domicile", Set.of("inf.tremblay")));

            ConsulterMonCompte.MonCompte compte = consulterMonCompte.executer(
                    contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT));

            assertThat(compte.estUnProfessionnel()).isTrue();
            assertThat(compte.equipes()).singleElement().satisfies(equipe -> {
                assertThat(equipe.libelle()).isEqualTo("Soutien à domicile");
                assertThat(equipe.pointDeService()).isEqualTo("CLSC-NORD");
            });
        }

        @Test
        @DisplayName("ne rend pas la requête en erreur si l'identifiant n'est pas celui d'un usager")
        void roleUsagerSurUnIdentifiantNonConforme() {
            ConsulterMonCompte.MonCompte compte = consulterMonCompte.executer(
                    contexte("compte.mal.provisionne", Role.ROLE_TS_USAGER));

            // Un compte mal provisionné doit se voir, non faire tomber l'écran qui permettrait de
            // le constater.
            assertThat(compte.accesAccordes()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Retrait d'un consentement")
    class Revocation {

        @Test
        @DisplayName("l'usager retire lui-même l'accès qu'il a accordé")
        void lUsagerRevoqueSonPropreConsentement() {
            UUID identifiant = accorderUnAccesAuProche();

            gererConsentements.revoquer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER), identifiant,
                    "Je préfère garder cela pour moi");

            assertThat(consentements.contenu).singleElement()
                    .satisfies(consentement -> assertThat(consentement.estActifA(MAINTENANT)).isFalse());
        }

        @Test
        @DisplayName("l'équipe peut retirer un consentement qu'elle a recueilli")
        void lEquipeRevoque() {
            UUID identifiant = accorderUnAccesAuProche();

            assertThatCode(() -> gererConsentements.revoquer(
                    contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT), identifiant, "Fin de suivi"))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("un autre usager ne retire pas le consentement d'autrui")
        void unAutreUsagerEstRefuse() {
            UUID identifiant = accorderUnAccesAuProche();

            assertThatThrownBy(() -> gererConsentements.revoquer(
                    contexte("22222222-2222-4222-8222-222222222222", Role.ROLE_TS_USAGER),
                    identifiant, "Curiosité"))
                    .isInstanceOf(AccesRefuse.class);

            assertThat(consentements.contenu).singleElement()
                    .satisfies(consentement -> assertThat(consentement.estActifA(MAINTENANT)).isTrue());
        }

        @Test
        @DisplayName("le bénéficiaire ne retire pas de lui-même l'accès qu'on lui a donné")
        void leBeneficiaireEstRefuse() {
            UUID identifiant = accorderUnAccesAuProche();

            // Un bénéficiaire qui pourrait manipuler le consentement pourrait aussi bien s'en
            // octroyer un : le titre appartient à l'usager, pas à celui qui en profite.
            assertThatThrownBy(() -> gererConsentements.revoquer(
                    contexte("proche.demonstration", Role.ROLE_TS_PROCHE), identifiant, "Non merci"))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un retrait sans motif est accepté : l'usager n'a pas à se justifier")
        void motifFacultatif() {
            UUID identifiant = accorderUnAccesAuProche();

            // L'écran l'annonce en toutes lettres ; exiger un motif ferait de la justification une
            // condition du retrait, alors que le consentement se retire sans condition.
            assertThatCode(() -> gererConsentements.revoquer(
                    contexte(USAGER.toString(), Role.ROLE_TS_USAGER), identifiant, ""))
                    .doesNotThrowAnyException();

            assertThat(consentements.contenu).singleElement()
                    .satisfies(consentement -> assertThat(consentement.estActifA(MAINTENANT)).isFalse());
        }

        @Test
        @DisplayName("un consentement déjà retiré ne se retire pas deux fois")
        void retraitIdempotentRefuse() {
            UUID identifiant = accorderUnAccesAuProche();
            gererConsentements.revoquer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER),
                    identifiant, "Premier retrait");

            assertThatThrownBy(() -> gererConsentements.revoquer(
                    contexte(USAGER.toString(), Role.ROLE_TS_USAGER), identifiant, "Second retrait"))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    /** Dépôt d'organisation minimal, qui compte ses appels pour éprouver ce qui n'est pas demandé. */
    private static final class OrganisationEnMemoire implements DepotOrganisation {

        private final List<Equipe> equipes = new ArrayList<>();
        private int appelsAEquipesDe;

        @Override
        public void enregistrerTerritoire(Territoire territoire) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void enregistrerPointDeService(PointDeService pointDeService) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void enregistrerEquipe(Equipe equipe) {
            equipes.add(equipe);
        }

        @Override
        public List<Territoire> territoires(ContexteAutorisation contexte) {
            return List.of();
        }

        @Override
        public List<PointDeService> pointsDeService(ContexteAutorisation contexte, String codeTerritoire) {
            return List.of();
        }

        @Override
        public List<Equipe> equipes(ContexteAutorisation contexte, String codePointDeService) {
            return List.copyOf(equipes);
        }

        @Override
        public List<Equipe> equipesDe(ContexteAutorisation contexte, String identifiantUtilisateur) {
            appelsAEquipesDe += 1;
            return equipes.stream().filter(equipe -> equipe.compte(identifiantUtilisateur)).toList();
        }

        @Override
        public Optional<Equipe> equipe(ContexteAutorisation contexte, IdentifiantEquipe identifiant) {
            return equipes.stream().filter(equipe -> equipe.identifiant().equals(identifiant)).findFirst();
        }

        @Override
        public Optional<Territoire> territoire(ContexteAutorisation contexte, String code) {
            return Optional.empty();
        }

        @Override
        public Optional<PointDeService> pointDeService(ContexteAutorisation contexte, String code) {
            return Optional.empty();
        }
    }
}
