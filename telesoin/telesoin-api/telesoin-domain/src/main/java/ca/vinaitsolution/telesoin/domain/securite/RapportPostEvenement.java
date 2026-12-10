package ca.vinaitsolution.telesoin.domain.securite;

/**
 * Rapport post-événement communiqué à l'organisme (10.23.05 c) : les causes, les actions entreprises et
 * les mesures mises en place pour éviter la récurrence. Toutes trois exigées : un rapport sans mesure
 * de prévention ne répond pas à la question que pose le contrat.
 */
public record RapportPostEvenement(String causes, String actions, String mesuresDePrevention, Signature signature) {

    public RapportPostEvenement {
        causes = Textes.exiger(causes, "c) i) la ou les causes");
        actions = Textes.exiger(actions, "c) ii) les actions entreprises");
        mesuresDePrevention = Textes.exiger(mesuresDePrevention, "c) iii) les mesures contre la récurrence");
        if (signature == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.rapport-post-evenement-signe",
                    "Le rapport post-événement est signé.");
        }
    }
}
