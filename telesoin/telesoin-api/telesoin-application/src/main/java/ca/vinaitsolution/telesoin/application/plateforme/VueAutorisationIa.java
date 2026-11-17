package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DecisionDeLOrganisme;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriquesDeLAutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.TermesDeLAutorisationIa;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Une autorisation d'utiliser l'IA telle que le registre la montre : ses termes, son état du jour, les
 * conditions qui s'appliquent ce jour-là, et chaque décision de l'organisme, dans l'ordre.
 */
public record VueAutorisationIa(UUID identifiant, String etat, String reference, LocalDate dateDeLEcrit,
                                LocalDate valideDu, LocalDate valideAu, String natureEtFinalites,
                                String typesDeDonnees, List<String> categories, String mesures, String tiers,
                                String lieuDeTraitement, String conditions, List<String> conditionsEnVigueur,
                                String inscritePar, Instant inscriteA, List<VueDecision> decisions) {

    /** Une restriction ou un retrait, avec l'écrit qui le fonde et la personne qui l'a saisi. */
    public record VueDecision(String nature, String reference, LocalDate dateDeLEcrit, LocalDate effectifDu,
                              String texte, String saisiePar, Instant saisieA) {
    }

    public static VueAutorisationIa de(AutorisationIa autorisation, LocalDate aujourdHui) {
        TermesDeLAutorisationIa termes = autorisation.termes();
        RubriquesDeLAutorisationIa rubriques = termes.rubriques();
        return new VueAutorisationIa(autorisation.identifiant(), autorisation.etatLe(aujourdHui).name(),
                termes.ecrit().reference(), termes.ecrit().date(), termes.periode().du(),
                termes.periode().fin().orElse(null), rubriques.natureEtFinalites(), rubriques.typesDeDonnees(),
                rubriques.categories().stream().map(Enum::name).toList(), rubriques.mesures(), rubriques.tiers(),
                rubriques.lieuDeTraitement(), termes.conditionsInitiales().orElse(null),
                autorisation.conditionsLe(aujourdHui), autorisation.inscription().auteur(),
                autorisation.inscription().a(),
                autorisation.decisions().stream().map(VueAutorisationIa::vue).toList());
    }

    private static VueDecision vue(DecisionDeLOrganisme decision) {
        return new VueDecision(decision.nature().name(), decision.ecrit().reference(), decision.ecrit().date(),
                decision.effectifDu(), decision.texte(), decision.saisie().auteur(), decision.saisie().a());
    }
}
