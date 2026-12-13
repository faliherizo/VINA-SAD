package ca.vinaitsolution.telesoin.domain.usager;

/** Pourquoi une intervenante rejette une demande d'accès (US-650) : de 1 à 500 caractères, consigné avec elle. */
public record MotifDeRejet(String texte) {

    static final int LONGUEUR_MAXIMALE = 500;

    public MotifDeRejet {
        texte = texte == null ? "" : texte.strip();
        if (texte.isEmpty() || texte.length() > LONGUEUR_MAXIMALE) {
            throw DemandeDAccesInvalide.motifDeRejet();
        }
    }
}
