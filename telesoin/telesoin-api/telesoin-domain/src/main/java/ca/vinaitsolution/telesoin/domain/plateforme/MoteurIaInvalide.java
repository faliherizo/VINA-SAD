package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** La déclaration d'un moteur d'IA, ou le choix qu'en fait un établissement, est incomplète ou incohérente. */
public class MoteurIaInvalide extends RegleMetierViolee {
    public MoteurIaInvalide(String message) {
        super(message);
    }
}
