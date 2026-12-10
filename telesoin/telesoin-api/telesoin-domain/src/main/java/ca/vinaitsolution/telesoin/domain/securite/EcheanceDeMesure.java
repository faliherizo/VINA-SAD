package ca.vinaitsolution.telesoin.domain.securite;

import java.time.LocalDate;

/**
 * Date d'une mesure : celle où elle a été prise, ou celle où elle doit l'être (10.23.05 b vi — « la date
 * ou la période où les mesures ont été prises ou le délai d'exécution envisagé »).
 */
public record EcheanceDeMesure(EtatDeLaMesure etat, LocalDate date) {

    public EcheanceDeMesure {
        if (etat == null || date == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.rubrique-vi-dites-mesure-prise-envisagee-quelle",
                    "Rubrique vi) : dites si la mesure est prise ou envisagée, et à quelle date.");
        }
    }
}
