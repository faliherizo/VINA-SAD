package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.protocole.PublierProtocole;
import ca.vinaitsolution.telesoin.application.protocole.RedigerProtocole;
import ca.vinaitsolution.telesoin.application.protocole.SimulerProtocole;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.ParametreSuivi;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Éditeur de protocoles — section 10.3 de l'avis, « créer ou modifier des protocoles sans
 * programmation ».
 *
 * <p>Vérifie les trois propriétés dont dépend l'autonomie de l'Établissement : la validation attrape
 * les incohérences à la saisie, une version publiée est réellement immuable, et la simulation dit ce
 * qu'une publication produirait sans rien écrire.
 */
@EssaiDIntegration
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:telesoin-protocoles;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@DisplayName("Éditeur de protocoles")
class EditeurProtocolesTest {

    @Autowired
    private RedigerProtocole redigerProtocole;

    @Autowired
    private PublierProtocole publierProtocole;

    @Autowired
    private SimulerProtocole simulerProtocole;

    private ContexteAutorisation pilote() {
        return new ContexteAutorisation("pilote.clinique",
                IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE));
    }

    private String creerUnBrouillon() {
        String code = "TEST-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        redigerProtocole.creer(pilote(), new RedigerProtocole.CommandeCreation(code, "Protocole d'essai"));
        return code;
    }

    private ParametreSuivi saturationQuotidienne() {
        return new ParametreSuivi(Parametre.SATURATION_OXYGENE, Duration.ofDays(1),
                Duration.ofHours(4), Seuil.auMoins(92));
    }

    @Nested
    @DisplayName("Rédaction et validation")
    class Redaction {

        @Test
        @DisplayName("un pilote crée et enregistre un protocole sans écrire de code")
        void creerEtEnregistrer() {
            String code = creerUnBrouillon();

            redigerProtocole.enregistrer(pilote(), new RedigerProtocole.CommandeRedaction(
                    code, "Suivi MPOC allégé", List.of(saturationQuotidienne()),
                    List.of(new RegleAlerte.HorsSeuil("SPO2-BAS", Parametre.SATURATION_OXYGENE,
                            NiveauAlerte.URGENTE)),
                    List.of()));

            var brouillon = redigerProtocole.consulter(pilote(), code);
            assertThat(brouillon.libelle()).isEqualTo("Suivi MPOC allégé");
            assertThat(brouillon.parametres()).hasSize(1);
            assertThat(brouillon.regles()).hasSize(1);
        }

        @Test
        @DisplayName("refuse une règle portant sur un paramètre non suivi")
        void refuseUneRegleOrpheline() {
            String code = creerUnBrouillon();

            // Une telle règle ne se déclencherait jamais, et son silence passerait pour une absence
            // de problème — le pire des défauts dans un système d'alerte.
            assertThatThrownBy(() -> redigerProtocole.enregistrer(pilote(),
                    new RedigerProtocole.CommandeRedaction(code, "Incohérent",
                            List.of(saturationQuotidienne()),
                            List.of(new RegleAlerte.HorsSeuil("POIDS-HAUT", Parametre.POIDS,
                                    NiveauAlerte.VIGILANCE)),
                            List.of())))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'est pas suivi par ce protocole");
        }

        @Test
        @DisplayName("refuse une tolérance qui ferait se chevaucher deux échéances")
        void refuseUneToleranceExcessive() {
            assertThatThrownBy(() -> new ParametreSuivi(Parametre.POIDS, Duration.ofDays(1),
                    Duration.ofHours(20), null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("chevaucheraient");
        }

        @Test
        @DisplayName("refuse deux règles de même code")
        void refuseDeuxReglesDeMemeCode() {
            String code = creerUnBrouillon();

            assertThatThrownBy(() -> redigerProtocole.enregistrer(pilote(),
                    new RedigerProtocole.CommandeRedaction(code, "Doublons",
                            List.of(saturationQuotidienne()),
                            List.of(new RegleAlerte.HorsSeuil("SPO2", Parametre.SATURATION_OXYGENE,
                                            NiveauAlerte.URGENTE),
                                    new RegleAlerte.HorsSeuil("SPO2", Parametre.SATURATION_OXYGENE,
                                            NiveauAlerte.VIGILANCE)),
                            List.of())))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("même code");
        }

        @Test
        @DisplayName("refuse un code de protocole mal formé")
        void refuseUnCodeMalForme() {
            assertThatThrownBy(() -> redigerProtocole.creer(pilote(),
                    new RedigerProtocole.CommandeCreation("protocole en minuscules", "Essai")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("majuscules");
        }

        @Test
        @DisplayName("réserve la rédaction au rôle de pilotage")
        void reserveAuPilotage() {
            ContexteAutorisation intervenant = new ContexteAutorisation("inf.tremblay",
                    IdentifiantEtablissement.capitaleNationale(), Set.of(),
                    EnumSet.of(Role.ROLE_TS_INTERVENANT));

            assertThatThrownBy(() -> redigerProtocole.creer(intervenant,
                    new RedigerProtocole.CommandeCreation("ESSAI-INTERDIT", "Essai")))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Publication")
    class Publication {

        @Test
        @DisplayName("la publication numérote les versions et les rend immuables")
        void publicationNumerotee() {
            String code = creerUnBrouillon();
            redigerProtocole.enregistrer(pilote(), new RedigerProtocole.CommandeRedaction(
                    code, "Version initiale", List.of(saturationQuotidienne()), List.of(), List.of()));

            assertThat(publierProtocole.executer(pilote(), code)).isEqualTo(1);

            // Le brouillon continue d'évoluer sans que la version publiée ne bouge.
            redigerProtocole.enregistrer(pilote(), new RedigerProtocole.CommandeRedaction(
                    code, "Libellé modifié après publication", List.of(saturationQuotidienne()),
                    List.of(), List.of()));

            assertThat(publierProtocole.versions(pilote(), code))
                    .filteredOn(version -> version.numeroVersion() == 1)
                    .singleElement()
                    .satisfies(version -> assertThat(version.libelle()).isEqualTo("Version initiale"));

            assertThat(publierProtocole.executer(pilote(), code)).isEqualTo(2);
        }

        @Test
        @DisplayName("refuse de publier un protocole qui ne suit aucun paramètre")
        void refusePublierUnProtocoleVide() {
            String code = creerUnBrouillon();

            // Un tel protocole ne produirait aucune occurrence attendue : le suivi serait
            // silencieux, ce qui est pire que pas de suivi du tout.
            assertThatThrownBy(() -> publierProtocole.executer(pilote(), code))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("au moins un paramètre");
        }
    }

    @Nested
    @DisplayName("Simulation avant publication")
    class Simulation {

        @Test
        @DisplayName("rejoue les règles sur l'historique sans produire d'alerte réelle")
        void simuleSansEcrire() {
            String code = creerUnBrouillon();
            redigerProtocole.enregistrer(pilote(), new RedigerProtocole.CommandeRedaction(
                    code, "Essai de simulation", List.of(saturationQuotidienne()),
                    List.of(new RegleAlerte.HorsSeuil("SPO2-BAS", Parametre.SATURATION_OXYGENE,
                            NiveauAlerte.URGENTE)),
                    List.of()));

            SimulerProtocole.Apercu apercu = simulerProtocole.executer(pilote(), code, Duration.ofDays(30));

            assertThat(apercu.codeProtocole()).isEqualTo(code);
            assertThat(apercu.joursSimules()).isEqualTo(30);
            // Aucun usager n'est encore suivi par ce protocole d'essai : la simulation le dit
            // explicitement plutôt que de renvoyer un zéro rassurant.
            assertThat(apercu.avertissement()).isNotNull();
        }

        @Test
        @DisplayName("avertit lorsque l'historique est trop maigre pour conclure")
        void avertitSurUnHistoriqueMaigre() {
            String code = creerUnBrouillon();
            redigerProtocole.enregistrer(pilote(), new RedigerProtocole.CommandeRedaction(
                    code, "Essai", List.of(saturationQuotidienne()), List.of(), List.of()));

            assertThat(simulerProtocole.executer(pilote(), code, Duration.ofDays(7)).avertissement())
                    .contains("simulation ne dit rien");
        }

        @Test
        @DisplayName("réserve la simulation au rôle de pilotage")
        void reserveAuPilotage() {
            ContexteAutorisation intervenant = new ContexteAutorisation("inf.tremblay",
                    IdentifiantEtablissement.capitaleNationale(), Set.of(),
                    EnumSet.of(Role.ROLE_TS_INTERVENANT));

            assertThatThrownBy(() -> simulerProtocole.executer(intervenant, "MPOC", null))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Test
    @DisplayName("la liste des brouillons est paginée et cloisonnée par établissement")
    void listePagineeEtCloisonnee() {
        creerUnBrouillon();

        assertThat(redigerProtocole.lister(pilote(), new Pagination(0, 5)).elements()).isNotEmpty();

        ContexteAutorisation abitibi = new ContexteAutorisation("pilote.abitibi",
                IdentifiantEtablissement.abitibiTemiscamingue(), Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE));

        assertThat(redigerProtocole.lister(abitibi, new Pagination(0, 5)).elements())
                .extracting(brouillon -> brouillon.etablissement().code())
                .allMatch("SQ-AT"::equals);
    }

    @Test
    @DisplayName("une variation sur fenêtre est éditable et publiable")
    void variationEditable() {
        String code = creerUnBrouillon();
        redigerProtocole.enregistrer(pilote(), new RedigerProtocole.CommandeRedaction(
                code, "Insuffisance cardiaque",
                List.of(new ParametreSuivi(Parametre.POIDS, Duration.ofDays(1), Duration.ofHours(6),
                        Seuil.entre(60, 82))),
                List.of(new RegleAlerte.VariationSurFenetre("POIDS-DELTA", Parametre.POIDS,
                        NiveauAlerte.URGENTE, new BigDecimal("2.0"), Duration.ofDays(3))),
                List.of()));

        assertThat(publierProtocole.executer(pilote(), code)).isEqualTo(1);
        assertThat(publierProtocole.versions(pilote(), code).getFirst().regles()).hasSize(1);
    }
}
