package ca.vinaitsolution.telesoin.domain.plateforme;

import java.time.LocalDate;

/**
 * Restriction ou retrait d'une autorisation par l'organisme (10.26.03), consigné au registre.
 *
 * <p>Une décision s'ajoute; elle ne remplace ni n'efface rien : l'autorisation telle qu'accordée
 * reste lisible, et l'on sait à partir de quand elle a changé, sur quel écrit, saisi par qui.
 *
 * @param texte conditions imposées (restriction) ou motif communiqué (retrait)
 */
public record DecisionDeLOrganisme(NatureDeLaDecisionIa nature, EcritDeLOrganisme ecrit, LocalDate effectifDu,
                                   String texte, TraceDeSaisie saisie) {

    public DecisionDeLOrganisme {
        if (nature == null || ecrit == null || effectifDu == null || saisie == null) {
            throw new AutorisationIaInvalide(
                    "Une décision de l'organisme porte sa nature, son écrit, sa date d'effet et sa saisie.");
        }
        if (texte == null || texte.isBlank()) {
            throw new AutorisationIaInvalide(nature == NatureDeLaDecisionIa.RESTRICTION
                    ? "Une restriction énonce les conditions imposées par l'organisme."
                    : "Un retrait énonce le motif communiqué par l'organisme.");
        }
        texte = RubriquesDeLAutorisationIa.borner(texte.strip(), "Le texte de la décision");
    }

    public boolean estEffectiveLe(LocalDate jour) {
        return !jour.isBefore(effectifDu);
    }
}
