package ca.vinaitsolution.telesoin.domain.consentement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * La représentation de l'usager dans l'accès au dossier (US-646, ADR-0263) : la portée « représentation », qui ne vaut
 * que pour un compte de proche; la première voie fermée à l'usager inapte ou sous le seuil d'âge; l'autorité parentale
 * au-delà du seuil, selon le réglage de l'établissement.
 */
@DisplayName("Représentation de l'usager dans l'accès au dossier")
class RepresentationAuDossierTest {

    private static final IdentifiantUsager USAGER = IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    private static final SeuilDAge QUATORZE = SeuilDAge.parDefaut();

    private static Consentement deRepresentation(String beneficiaire) {
        return Consentement.accorder(USAGER, CAPITALE, new Consentement.Beneficiaire(beneficiaire,
                TypesDeBeneficiaireDEssai.PROCHE_AIDANT, PorteeConsentement.deRepresentation()),
                MAINTENANT.minus(Duration.ofDays(3)), "inf.tremblay");
    }

    private static ContexteAutorisation contexte(String qui, Role role) {
        return new ContexteAutorisation(qui, CAPITALE, Set.of(), EnumSet.of(role));
    }

    @Nested
    @DisplayName("La portée « représentation »")
    class LaPortee {

        @Test
        @DisplayName("accorde tout ce que l'usager ferait lui-même")
        void accordeTout() {
            PorteeConsentement portee = PorteeConsentement.deRepresentation();

            assertThat(portee.consultationMesures()).isTrue();
            assertThat(portee.saisieMesures()).isTrue();
            assertThat(portee.receptionNotifications()).isTrue();
            assertThat(portee.representation()).isTrue();
            assertThat(PorteeConsentement.soutienComplet().representation()).isFalse();
        }

        @ParameterizedTest(name = "consultation {0}, saisie {1}, notifications {2} : refusée")
        @CsvSource({"false,true,true", "true,false,true", "true,true,false"})
        @DisplayName("ne se donne pas partielle")
        void neSeDonnePasPartielle(boolean consultation, boolean saisie, boolean notifications) {
            assertThatThrownBy(() -> new PorteeConsentement(consultation, saisie, notifications, true))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("représentation");
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(value = AccesAuDossier.Action.class, names = "DEMANDER_UNE_SYNTHESE", mode = EnumSource.Mode.EXCLUDE)
        @DisplayName("admet le représentant, par son compte de proche, à agir pour l'usager")
        void admetLeRepresentant(AccesAuDossier.Action action) {
            assertThat(AccesAuDossier.admet(contexte("tuteur.roy", Role.ROLE_TS_PROCHE), USAGER, action,
                    List.of(deRepresentation("tuteur.roy")), MAINTENANT)).isTrue();
        }

        @Test
        @DisplayName("ne fait pas demander de synthèse au représentant")
        void pasDeSynthese() {
            assertThat(AccesAuDossier.admet(contexte("tuteur.roy", Role.ROLE_TS_PROCHE), USAGER,
                    AccesAuDossier.Action.DEMANDER_UNE_SYNTHESE, List.of(deRepresentation("tuteur.roy")),
                    MAINTENANT)).isFalse();
        }

        @Test
        @DisplayName("ne vaut pas pour le personnel d'un milieu de vie")
        void pasPourLeMilieuDeVie() {
            assertThat(AccesAuDossier.admet(contexte("rpa.dube", Role.ROLE_TS_MILIEU_VIE), USAGER,
                    AccesAuDossier.Action.CONSULTER, List.of(deRepresentation("rpa.dube")), MAINTENANT)).isFalse();
        }

        @Test
        @DisplayName("cesse dès sa révocation")
        void cesseALaRevocation() {
            Consentement consentement = deRepresentation("tuteur.roy");
            consentement.revoquer("représentation terminée", MAINTENANT.minus(Duration.ofMinutes(1)));

            assertThat(AccesAuDossier.admet(contexte("tuteur.roy", Role.ROLE_TS_PROCHE), USAGER,
                    AccesAuDossier.Action.CONSULTER, List.of(consentement), MAINTENANT)).isFalse();
        }
    }

    @Nested
    @DisplayName("La première voie : l'usager agissant lui-même")
    class LaPremiereVoie {

        @Test
        @DisplayName("est ouverte à l'usager apte qui a atteint le seuil")
        void ouverte() {
            assertThatCode(() -> AccesAuDossier.exigerQueLUsagerAgisseLuiMeme(new SituationDeLUsager(14, QUATORZE,
                    false))).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("est fermée à l'usager inapte, quel que soit son âge")
        void fermeeALInapte() {
            assertThatThrownBy(() -> AccesAuDossier.exigerQueLUsagerAgisseLuiMeme(new SituationDeLUsager(9, QUATORZE,
                    true))).isInstanceOf(UsagerInapte.class);
        }

        @Test
        @DisplayName("est fermée sous le seuil, en nommant le seuil")
        void fermeeSousLeSeuil() {
            assertThatThrownBy(() -> AccesAuDossier.exigerQueLUsagerAgisseLuiMeme(new SituationDeLUsager(13, QUATORZE,
                    false))).isInstanceOf(UsagerSousLeSeuilDAge.class).hasMessageContaining("14 ans");
        }
    }

    @Nested
    @DisplayName("L'autorité parentale au seuil d'âge")
    class LAutoriteParentale {

        @ParameterizedTest(name = "âge {0}, liée à la minorité {1}, accès maintenu {2} : {3}")
        @CsvSource({
            "13, true, false, true",
            "14, true, false, false",
            "14, true, true, true",
            "14, false, false, true",
            "40, false, false, true"})
        @DisplayName("ne représente plus l'usager au seuil, sauf si l'établissement maintient l'accès")
        void decision(int age, boolean lieeALaMinorite, boolean accesMaintenu, boolean represente) {
            SituationDeLUsager situation = new SituationDeLUsager(age, QUATORZE, false);

            assertThat(AccesAuDossier.laQualiteRepresente(situation, lieeALaMinorite, accesMaintenu))
                    .isEqualTo(represente);
        }

        @Test
        @DisplayName("se refuse en le disant")
        void refus() {
            SituationDeLUsager situation = new SituationDeLUsager(15, QUATORZE, false);

            assertThatThrownBy(() -> AccesAuDossier.exigerQueLaQualiteRepresente(situation, true, false))
                    .isInstanceOf(RepresentationParentaleApresLeSeuil.class);
            assertThatCode(() -> AccesAuDossier.exigerQueLaQualiteRepresente(situation, true, true))
                    .doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("Le seuil et l'âge")
    class LeSeuil {

        @ParameterizedTest(name = "{0} ans : refusé")
        @CsvSource({"9", "19"})
        @DisplayName("va de 10 à 18 ans")
        void bornes(int ans) {
            assertThatThrownBy(() -> new SeuilDAge(ans)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("vaut 14 ans par défaut (CCQ art. 14)")
        void parDefaut() {
            assertThat(SeuilDAge.parDefaut().ans()).isEqualTo(14);
            assertThat(new SeuilDAge(10).ans()).isEqualTo(10);
            assertThat(new SeuilDAge(18).ans()).isEqualTo(18);
        }

        @Test
        @DisplayName("se franchit le jour de l'anniversaire, pas la veille")
        void anniversaire() {
            LocalDate naissance = LocalDate.of(2013, 3, 10);

            assertThat(SituationDeLUsager.de(naissance, LocalDate.of(2027, 3, 9), QUATORZE, false).sousLeSeuil())
                    .isTrue();
            assertThat(SituationDeLUsager.de(naissance, LocalDate.of(2027, 3, 10), QUATORZE, false).sousLeSeuil())
                    .isFalse();
        }

        @Test
        @DisplayName("ne donne jamais d'âge négatif à une date de naissance à venir")
        void ageNonNegatif() {
            assertThat(SituationDeLUsager.de(LocalDate.of(2030, 1, 1), LocalDate.of(2027, 1, 1), QUATORZE, true).age())
                    .isZero();
        }

        @Test
        @DisplayName("exige son seuil")
        void exigeLeSeuil() {
            assertThatThrownBy(() -> new SituationDeLUsager(10, null, false)).isInstanceOf(NullPointerException.class);
        }
    }
}
