package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.MoteursDIa;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.LieuDeTraitement;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa;
import ca.vinaitsolution.telesoin.infrastructure.interpretation.InterpreteCliniqueClaude;
import ca.vinaitsolution.telesoin.infrastructure.interpretation.InterpreteCliniqueLocal;
import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Choix du rédacteur d'aide à l'interprétation — décision d'architecture AD-30.
 *
 * <p>Le rédacteur <strong>local est le défaut</strong>, et ce n'est pas une précaution technique :
 * il ne transmet aucun renseignement de santé hors du parc informatique de l'établissement. Passer
 * au rédacteur distant est une décision d'établissement, prise explicitement dans la configuration,
 * jamais atteinte par inadvertance.
 *
 * <p>Si la configuration désigne le rédacteur distant sans clef d'accès, le démarrage échoue. Le
 * repli silencieux sur le rédacteur local serait pire : l'écran afficherait des lectures signées
 * « règles locales » là où l'établissement croit avoir activé un modèle, et personne ne s'en
 * apercevrait avant la première revue de qualité.
 */
@Configuration
public class ConfigurationAideALInterpretation {

    /** Une lecture clinique n'est pas une page web : mieux vaut attendre que rendre trop vite. */
    private static final Duration DELAI_MAXIMAL = Duration.ofMinutes(5);

    /** Clé du système au registre des usages (libellés « ia.systeme.interpretation.* »). */
    private static final String SYSTEME = "interpretation";

    /** Seul rédacteur distant connu. */
    private static final String ANTHROPIC = "anthropic";

    @Bean
    public InterpreteClinique interpreteClinique(
            @Value("${telesoin.interpretation.redacteur:local}") String redacteur,
            @Value("${telesoin.interpretation.modele:claude-opus-5}") String modele,
            @Value("${telesoin.interpretation.cle-api:}") String cleApi) {

        if (!"anthropic".equalsIgnoreCase(redacteur.strip())) {
            return new InterpreteCliniqueLocal();
        }
        if (cleApi == null || cleApi.isBlank()) {
            throw new IllegalStateException(
                    "telesoin.interpretation.redacteur=anthropic exige une clef d'accès "
                            + "(variable ANTHROPIC_API_KEY). Aucun repli silencieux : une lecture "
                            + "signée par un rédacteur que l'établissement n'a pas choisi serait "
                            + "invérifiable.");
        }
        AnthropicClient client = AnthropicOkHttpClient.builder()
                .apiKey(cleApi)
                .timeout(DELAI_MAXIMAL)
                .build();
        return new InterpreteCliniqueClaude(client, modele);
    }

    /**
     * Les rédacteurs offerts (ADR-0027) : les règles locales, toujours, en premier — elles rédigent tant
     * qu'un établissement n'a pas retenu un modèle —, puis le rédacteur configuré s'il est distant.
     */
    @Bean
    public MoteursDIa<InterpreteClinique> moteursDeLInterpretation(
            InterpreteClinique interpreteClinique,
            @Value("${telesoin.interpretation.hebergement.pays:}") String pays,
            @Value("${telesoin.interpretation.hebergement.region:}") String region,
            DepotChoixDesMoteursIa choix, DepotAutorisationsIa autorisations,
            CalendrierDesEtablissements calendrier) {
        List<MoteursDIa.Offert<InterpreteClinique>> offerts = new ArrayList<>();
        offerts.add(new MoteursDIa.Offert<>(new InterpreteCliniqueLocal(), interprete -> DeclarationDesMoteursIa
                .integre(SYSTEME, interprete.signature(), interprete.estFondeSurUnModele(),
                        interprete.transmetHorsDuParc())));
        if (!(interpreteClinique instanceof InterpreteCliniqueLocal)) {
            LieuDeTraitement lieu = DeclarationDesMoteursIa.lieuDeclare("telesoin.interpretation", ANTHROPIC, pays,
                    region);
            String cle = DeclarationDesMoteursIa.cleDistante(SYSTEME, ANTHROPIC);
            offerts.add(new MoteursDIa.Offert<>(interpreteClinique, interprete -> new MoteurDIa(cle,
                    interprete.signature(), "Anthropic", lieu, interprete.estFondeSurUnModele(),
                    interprete.transmetHorsDuParc())));
        }
        return new MoteursDIa<>(SYSTEME, offerts, choix, autorisations, calendrier);
    }
}
