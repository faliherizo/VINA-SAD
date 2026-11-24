package ca.vinaitsolution.telesoin.domain.antivirus;

import java.util.Objects;

/**
 * Le verdict de l'analyseur antivirus et ce qu'il en dit : la signature reconnue d'une menace, ou la raison pour
 * laquelle le fichier n'a pas été analysé. Le détail est borné; il ne reprend jamais le contenu.
 */
public record Analyse(EtatDAnalyse etat, String detail) {

    static final int DETAIL_MAXIMAL = 500;

    public Analyse {
        Objects.requireNonNull(etat, "etat");
        detail = detail == null || detail.isBlank() ? null : detail.strip();
        if (detail != null && detail.length() > DETAIL_MAXIMAL) {
            detail = detail.substring(0, DETAIL_MAXIMAL);
        }
    }

    /** Le fichier n'a pas été analysé, pour cette raison (aucun analyseur, service indisponible, délai, taille). */
    public static Analyse nonAnalysee(String raison) {
        return new Analyse(EtatDAnalyse.NON_ANALYSE, raison);
    }

    public boolean estUneMenace() {
        return etat == EtatDAnalyse.MENACE;
    }

    public boolean estNonAnalysee() {
        return etat == EtatDAnalyse.NON_ANALYSE;
    }
}
