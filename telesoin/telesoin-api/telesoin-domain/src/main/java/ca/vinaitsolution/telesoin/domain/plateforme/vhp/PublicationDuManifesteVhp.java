package ca.vinaitsolution.telesoin.domain.plateforme.vhp;

/** Port : publie le manifeste du module SAD au catalogue de la plateforme VHP (US-639, écart G-2). */
@FunctionalInterface
public interface PublicationDuManifesteVhp {

    enum Resultat {
        ENREGISTRE,
        /** Le catalogue porte déjà une version plus récente : elle est gardée. */
        IGNORE_ANTERIEUR
    }

    /** @throws PublicationVhpImpossible si la plateforme ne répond pas, refuse, ou rend une réponse illisible */
    Resultat publier(ManifesteVhp manifeste);
}
