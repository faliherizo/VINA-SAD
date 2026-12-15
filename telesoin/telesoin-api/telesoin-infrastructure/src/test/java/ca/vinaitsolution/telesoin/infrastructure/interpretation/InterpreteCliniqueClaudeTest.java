package ca.vinaitsolution.telesoin.infrastructure.interpretation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.interpretation.DonneesAInterpreter;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpretationIndisponible;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.interpretation.PisteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.ServeurAnthropicLocal;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Aide à l'interprétation par Anthropic, éprouvée contre un serveur HTTP <strong>local</strong>.
 *
 * <p>Les garde-fous éprouvés : la personne n'est pas identifiée dans ce qui part; une lecture qui
 * enfreint les règles du domaine (une piste sans élément à vérifier, par exemple) est
 * <strong>refusée</strong> et non corrigée; toute défaillance distante devient
 * {@link InterpretationIndisponible}.
 */
@DisplayName("Aide à l'interprétation — adaptateur Anthropic contre un serveur local")
class InterpreteCliniqueClaudeTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final Instant FIN = Instant.parse("2026-08-20T12:00:00Z");

    private final ServeurAnthropicLocal serveur = new ServeurAnthropicLocal();

    @AfterEach
    void arreter() {
        serveur.close();
    }

    private static DonneesAInterpreter donnees() {
        return new DonneesAInterpreter(USAGER, IdentifiantEtablissement.capitaleNationale(), "MPOC",
                FIN.minus(Duration.ofDays(14)), FIN, null,
                new DonneesAInterpreter.ProfilSommaire(78, "F"),
                List.of(new DonneesAInterpreter.PointObserve("Saturation en oxygène",
                        new BigDecimal("88"), "%", FIN.minus(Duration.ofDays(1)), "≥ 92", true)),
                List.of(), List.of(), new DonneesAInterpreter.AdherenceObservee(28, 26, 1, 1), null);
    }

    @Test
    @DisplayName("traduit une lecture complète et n'envoie aucun identifiant direct")
    void lectureComplete() {
        serveur.repondreAvec("""
                {"niveau":"A_EVALUER","resume":"Saturation basse le 19 août.",
                 "resumePourLUsager":"Votre équipe va regarder vos dernières mesures.",
                 "observations":[{"sujet":"Saturation","constat":"88 %","appui":"19 août"}],
                 "pistes":[{"intitule":"Exacerbation possible","raisonnement":"Valeur basse",
                            "certitude":"FAIBLE","elementsAVerifier":["Toux"]}],
                 "recommandations":[{"libelle":"Appeler la personne","delaiEnHeures":0,
                                     "justification":"Valeur sous le seuil"}]}
                """);

        SyntheseClinique.Redaction redaction =
                new InterpreteCliniqueClaude(serveur.client(), "modele-d-essai").rediger(donnees());

        assertThat(redaction.niveau()).isEqualTo(NiveauDePreoccupation.A_EVALUER);
        assertThat(redaction.pistes()).singleElement().satisfies(piste ->
                assertThat(piste.certitude()).isEqualTo(PisteClinique.Certitude.FAIBLE));
        assertThat(redaction.recommandations()).singleElement().satisfies(recommandation ->
                assertThat(recommandation.delaiPropose())
                        .as("un délai nul est porté à une heure : « tout de suite » n'est pas un délai")
                        .isEqualTo(Duration.ofHours(1)));
        assertThat(redaction.signature()).contains("modele-d-essai");
        assertThat(serveur.derniereRequete())
                .contains(InterpreteCliniqueClaude.CONSIGNE.substring(0, 40))
                .doesNotContain(USAGER.valeur().toString());
    }

    @Test
    @DisplayName("des listes absentes de la réponse deviennent des listes vides")
    void listesAbsentes() {
        serveur.repondreAvec("""
                {"niveau":"RIEN_A_SIGNALER","resume":"Rien de particulier.",
                 "resumePourLUsager":"Vos mesures ne demandent rien de particulier."}
                """);

        SyntheseClinique.Redaction redaction =
                new InterpreteCliniqueClaude(serveur.client(), null).rediger(donnees());

        assertThat(redaction.observations()).isEmpty();
        assertThat(redaction.pistes()).isEmpty();
        assertThat(redaction.recommandations()).isEmpty();
    }

    @Test
    @DisplayName("une lecture qui enfreint les règles du domaine est refusée, non corrigée")
    void lectureNonConforme() {
        serveur.repondreAvec("""
                {"niveau":"A_SURVEILLER","resume":"Constat.","resumePourLUsager":"Constat simple.",
                 "observations":[{"sujet":"S","constat":"C","appui":"A"}],
                 "pistes":[{"intitule":"Diagnostic déguisé","raisonnement":"R","certitude":"ELEVEE",
                            "elementsAVerifier":[]}]}
                """);
        InterpreteCliniqueClaude interprete = new InterpreteCliniqueClaude(serveur.client(), "m");
        DonneesAInterpreter donnees = donnees();

        assertThatThrownBy(() -> interprete.rediger(donnees))
                .isInstanceOf(InterpretationIndisponible.class)
                .hasMessageContaining("ne respecte pas les règles");
    }

    @Test
    @DisplayName("du texte libre à la place de la structure (schéma ignoré par le serveur) : interprétation indisponible")
    void texteLibreAuLieuDeLaStructure() {
        // C'est ce que rend un moteur compatible qui ne sert pas la sortie structurée (Ollama,
        // US-651) : la lecture paresseuse de la trousse échouait hors de toute garde.
        serveur.repondreAvec("Désolé, je ne peux pas répondre à cette demande.");
        InterpreteCliniqueClaude interprete = new InterpreteCliniqueClaude(serveur.client(), "m");
        DonneesAInterpreter donnees = donnees();

        assertThatThrownBy(() -> interprete.rediger(donnees))
                .isInstanceOf(InterpretationIndisponible.class).hasMessageContaining("illisible")
                .hasNoCause().hasMessageNotContaining("Désolé");
    }

    @Test
    @DisplayName("erreur du service, réponse vide ou fournisseur injoignable : interprétation indisponible")
    void defaillancesDistantes() {
        DonneesAInterpreter donnees = donnees();
        InterpreteCliniqueClaude interprete = new InterpreteCliniqueClaude(serveur.client(), "m");

        serveur.echouerAvec(500, "api_error");
        assertThatThrownBy(() -> interprete.rediger(donnees))
                .isInstanceOf(InterpretationIndisponible.class).hasMessageContaining("n'a pas répondu");

        serveur.repondreAvec(null);
        assertThatThrownBy(() -> interprete.rediger(donnees))
                .isInstanceOf(InterpretationIndisponible.class)
                .hasMessageContaining("aucune lecture exploitable");

        serveur.close();
        assertThatThrownBy(() -> interprete.rediger(donnees))
                .isInstanceOf(InterpretationIndisponible.class).hasMessageContaining("impossible");
    }

    @Test
    @DisplayName("prend le modèle par défaut si aucun n'est configuré, se déclare hors du parc et fondé sur un modèle")
    void modeleParDefaut() {
        InterpreteCliniqueClaude interprete = new InterpreteCliniqueClaude(serveur.client(), "");

        assertThat(interprete.signature()).contains(InterpreteCliniqueClaude.MODELE);
        assertThat(interprete.transmetHorsDuParc()).isTrue();
        assertThat(interprete.estFondeSurUnModele()).as("soumis à l'autorisation d'IA (ADR-0020)").isTrue();
    }
}
