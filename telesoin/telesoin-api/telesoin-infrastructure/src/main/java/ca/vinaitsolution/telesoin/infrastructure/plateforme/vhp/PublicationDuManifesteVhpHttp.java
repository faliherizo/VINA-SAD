package ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.plateforme.vhp.ManifesteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.PublicationDuManifesteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.PublicationVhpImpossible;

/**
 * Publie le manifeste auprès de {@code plateforme-api} : {@code PUT /api/v1/service/modules/{module}/manifeste}
 * (US-639, écart G-2).
 */
public final class PublicationDuManifesteVhpHttp implements PublicationDuManifesteVhp {

    public static final String PORTEE = "vhp.plateforme.manifeste";

    private final AppelsDeLaPlateformeVhp appels;

    /** @param appels sous la portée {@link #PORTEE} */
    public PublicationDuManifesteVhpHttp(AppelsDeLaPlateformeVhp appels) {
        this.appels = appels;
    }

    @Override
    public Resultat publier(ManifesteVhp manifeste) {
        String chemin = "/api/v1/service/modules/" + manifeste.identite().code() + "/manifeste";
        try {
            return resultat(appels.deposer(chemin, ManifesteVhpJson.de(manifeste)).path("resultat").asString());
        } catch (PlateformeVhpIndisponible panne) {
            throw new PublicationVhpImpossible(panne.getMessage(), panne);
        }
    }

    private static Resultat resultat(String annonce) {
        return switch (annonce) {
            case "ENREGISTRE" -> Resultat.ENREGISTRE;
            case "IGNORE_ANTERIEUR" -> Resultat.IGNORE_ANTERIEUR;
            default -> throw new PublicationVhpImpossible("Réponse hors contrat à la publication du manifeste.");
        };
    }
}
