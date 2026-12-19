package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.plateforme.MoteursDIa;
import ca.vinaitsolution.telesoin.domain.assistance.AssistantConversationnel;
import ca.vinaitsolution.telesoin.domain.assistance.GuideDeLApplication;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDeMoteurIa;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DecisionDeLOrganisme;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.LieuDeTraitement;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurHorsDuCanada;
import ca.vinaitsolution.telesoin.domain.plateforme.RegistreDesAutorisationsIa;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Devis 20.3 (ADR-0027) — le verrou de souveraineté au démarrage : configurer un moteur distant
 * l'<em>offre</em> aux établissements, à côté des règles locales qui servent par défaut; il ne démarre
 * pas sans fournisseur ni lieu de traitement déclarés, ni hors du Canada.
 */
@DisplayName("Verrou de souveraineté des moteurs d'IA, au démarrage (Devis 20.3)")
class VerrouDeSouveraineteTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final CalendrierDesEtablissements CALENDRIER =
            vise -> Clock.fixed(Instant.parse("2027-03-16T15:00:00Z"), ZoneOffset.UTC);

    private static final DepotChoixDesMoteursIa AUCUN_CHOIX = new DepotChoixDesMoteursIa() {
        @Override
        public ChoixDesMoteursIa de(IdentifiantEtablissement etablissement) {
            return ChoixDesMoteursIa.aucun(etablissement);
        }

        @Override
        public void ajouter(IdentifiantEtablissement etablissement, ChoixDeMoteurIa choix) {
            throw new UnsupportedOperationException("la configuration n'inscrit aucun choix");
        }
    };

    private static final DepotAutorisationsIa REGISTRE_VIDE = new DepotAutorisationsIa() {
        @Override
        public RegistreDesAutorisationsIa de(IdentifiantEtablissement etablissement) {
            return RegistreDesAutorisationsIa.vide(etablissement);
        }

        @Override
        public void inscrire(IdentifiantEtablissement etablissement, AutorisationIa autorisation) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void ajouterDecision(UUID autorisation, DecisionDeLOrganisme decision) {
            throw new UnsupportedOperationException();
        }
    };

    @Nested
    @DisplayName("assistant du domicile")
    class Assistant {

        private final ConfigurationAssistant configuration = new ConfigurationAssistant();
        private final ObjectMapper lecteur = JsonMapper.builderWithJackson2Defaults().build();

        private MoteursDIa<AssistantConversationnel> offerts(String moteur, String fournisseur, String pays,
                                                              String region) {
            AssistantConversationnel configure = configuration.assistantConversationnel(moteur, "mistral-essai",
                    "clef-d-essai", "https://essai.invalid/v1/chat/completions", fournisseur, true, lecteur);
            return configuration.moteursDeLAssistant(configure, moteur, fournisseur, pays, region, AUCUN_CHOIX,
                    REGISTRE_VIDE, CALENDRIER);
        }

        @Test
        @DisplayName("sans moteur distant, seules les règles locales sont offertes, et elles servent")
        void localSeul() {
            MoteursDIa<AssistantConversationnel> moteurs = offerts("local", "", "", "");

            assertThat(moteurs.offerts()).singleElement().satisfies(moteur -> {
                assertThat(moteur.cle()).isEqualTo("assistant-local");
                assertThat(moteur.fournisseur()).isEqualTo(DeclarationDesMoteursIa.PLATEFORME);
                assertThat(moteur.lieu()).isEqualTo(LieuDeTraitement.dansLaPlateforme());
                assertThat(moteur.fondeSurUnModele()).isFalse();
            });
            assertThat(moteurs.offreUnChoix()).isFalse();
        }

        @Test
        @DisplayName("un moteur distant au Canada est offert, mais les règles locales servent tant qu'il n'est pas retenu")
        void distantOffertNonImpose() {
            MoteursDIa<AssistantConversationnel> moteurs = offerts("ouvert", "Fournisseur d'essai (fictif)", "ca",
                    "Région d'essai (fictive)");

            assertThat(moteurs.offerts()).extracting(MoteurDIa::cle).containsExactly("assistant-local", "assistant-ouvert");
            MoteurDIa distant = moteurs.offerts().getLast();
            assertThat(distant.fournisseur()).isEqualTo("Fournisseur d'essai (fictif)");
            assertThat(distant.lieu()).isEqualTo(new LieuDeTraitement("CA", "Région d'essai (fictive)"));
            assertThat(distant.fondeSurUnModele()).isTrue();
            assertThat(moteurs.retenuPour(GIM).cle()).isEqualTo("assistant-local");
        }

        @Test
        @DisplayName("le moteur Anthropic nomme son fournisseur sans qu'on le déclare, mais pas son lieu")
        void anthropic() {
            AssistantConversationnel claude = configuration.assistantConversationnel("anthropic", "claude-haiku-4-5",
                    "clef-d-essai", "", "", true, lecteur);

            assertThatThrownBy(() -> configuration.moteursDeLAssistant(claude, "anthropic", "", "", "",
                    AUCUN_CHOIX, REGISTRE_VIDE, CALENDRIER))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("telesoin.assistant.hebergement.pays")
                    .hasMessageContaining("Devis 20.3");
            assertThat(configuration.moteursDeLAssistant(claude, "anthropic", "", "CA", "Région déclarée",
                    AUCUN_CHOIX, REGISTRE_VIDE, CALENDRIER).offerts().getLast().fournisseur()).isEqualTo("Anthropic");
        }

        @Test
        @DisplayName("hors du Canada, ou sans fournisseur déclaré, la plateforme ne démarre pas")
        void refus() {
            assertThatThrownBy(() -> offerts("ouvert", "Fournisseur d'essai (fictif)", "US", "Virginie"))
                    .isInstanceOf(MoteurHorsDuCanada.class).hasMessageContaining("(US, Virginie)");
            assertThatThrownBy(() -> offerts("ouvert", " ", "CA", "Québec"))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("telesoin.assistant.fournisseur");
            assertThatThrownBy(() -> offerts("ouvert", "F", "CA", " "))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("hebergement.region");
            assertThatThrownBy(() -> offerts("ouvert", "F", null, "Québec"))
                    .isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> offerts("ouvert", null, "CA", "Québec"))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    @Nested
    @DisplayName("guide de l'application")
    class Guide {

        private final ConfigurationGuide configuration = new ConfigurationGuide();

        private GuideDeLApplication guide(String moteur) {
            return configuration.guideDeLApplication(moteur, "mistral-essai", "", "https://essai.invalid/v1",
                    "Fournisseur d'essai (fictif)", true, JsonMapper.builderWithJackson2Defaults().build());
        }

        @Test
        @DisplayName("le guide local seul, ou le guide distant offert à côté, sous son lieu déclaré")
        void offre() {
            assertThat(configuration.moteursDuGuide(guide("local"), "", "", "", AUCUN_CHOIX, REGISTRE_VIDE,
                    CALENDRIER).offerts()).extracting(MoteurDIa::cle).containsExactly("guide-local");

            MoteursDIa<GuideDeLApplication> moteurs = configuration.moteursDuGuide(guide("ouvert"),
                    "Fournisseur d'essai (fictif)", "CA", "Région d'essai (fictive)", AUCUN_CHOIX, REGISTRE_VIDE,
                    CALENDRIER);
            assertThat(moteurs.offerts()).extracting(MoteurDIa::cle).containsExactly("guide-local", "guide-ouvert");
            assertThat(moteurs.retenuPour(GIM).cle()).isEqualTo("guide-local");
            assertThatThrownBy(() -> configuration.moteursDuGuide(guide("ouvert"), "F", "FR", "Paris", AUCUN_CHOIX,
                    REGISTRE_VIDE, CALENDRIER)).isInstanceOf(MoteurHorsDuCanada.class);
        }
    }

    @Nested
    @DisplayName("aide à l'interprétation")
    class Interpretation {

        private final ConfigurationAideALInterpretation configuration = new ConfigurationAideALInterpretation();

        @Test
        @DisplayName("les règles locales seules, ou le rédacteur Anthropic offert à côté, sous son lieu déclaré")
        void offre() {
            InterpreteClinique local = configuration.interpreteClinique("local", "m", "");
            assertThat(configuration.moteursDeLInterpretation(local, "", "", AUCUN_CHOIX, REGISTRE_VIDE, CALENDRIER)
                    .offerts()).extracting(MoteurDIa::cle).containsExactly("interpretation-local");

            InterpreteClinique claude = configuration.interpreteClinique("anthropic", "modele-choisi", "clef-d-essai");
            MoteursDIa<InterpreteClinique> moteurs = configuration.moteursDeLInterpretation(claude, "CA",
                    "Région déclarée", AUCUN_CHOIX, REGISTRE_VIDE, CALENDRIER);
            assertThat(moteurs.offerts()).extracting(MoteurDIa::cle)
                    .containsExactly("interpretation-local", "interpretation-anthropic");
            assertThat(moteurs.offerts().getLast().fournisseur()).isEqualTo("Anthropic");
            assertThat(moteurs.offerts().getLast().fondeSurUnModele()).isTrue();
            assertThat(moteurs.retenuPour(GIM).cle()).as("rien n'est imposé par la configuration")
                    .isEqualTo("interpretation-local");
            assertThatThrownBy(() -> configuration.moteursDeLInterpretation(claude, "", "", AUCUN_CHOIX,
                    REGISTRE_VIDE, CALENDRIER)).isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("telesoin.interpretation.hebergement.pays");
        }
    }
}
