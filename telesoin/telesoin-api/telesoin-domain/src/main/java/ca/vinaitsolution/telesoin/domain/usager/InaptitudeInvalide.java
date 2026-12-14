package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le constat d'inaptitude porte son jour, qui n'est pas à venir, et une précision — régime de protection, évaluation, jugement — obligatoire et bornée (US-646).
 */
public class InaptitudeInvalide extends RegleMetierViolee {

    public InaptitudeInvalide() {
        super("refus.domaine.usager.inaptitude-invalide",
                "Une inaptitude se consigne avec le jour où elle a été constatée, au plus tard aujourd'hui, et sa précision (500 caractères au plus).");
    }
}
