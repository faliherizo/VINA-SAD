package ca.vinaitsolution.telesoin.application.securite;

import ca.vinaitsolution.telesoin.domain.securite.Constat;
import ca.vinaitsolution.telesoin.domain.securite.Detection;
import ca.vinaitsolution.telesoin.domain.securite.Qualification;
import java.time.Instant;
import java.util.Optional;

/**
 * Une détection, telle que la lit la personne qui la qualifie : la règle, le sujet, combien
 * d'occurrences entre quand et quand, sous quel seuil — puis, une fois qualifiée, la décision.
 *
 * @param decision {@code null} tant que la détection est à qualifier
 */
public record VueDetection(String identifiant, String etablissement, String regle, String sujet, int occurrences,
                           Instant premiere, Instant derniere, int seuil, long fenetreMinutes, Instant releveA,
                           String decision, String motif, String evenement, String qualifieePar) {

    public static VueDetection de(Detection detection) {
        Constat constat = detection.constat();
        Optional<Qualification> qualification = detection.qualificationEventuelle();
        return new VueDetection(detection.identifiant().toString(), detection.etablissement().code(),
                constat.sujet().regle().name(), constat.sujet().sujet(), constat.decompte().nombre(),
                constat.decompte().premiere(), constat.decompte().derniere(), constat.critere().seuil(),
                constat.critere().fenetre().toMinutes(), constat.releveA(),
                qualification.map(decision -> decision.decision().name()).orElse(null),
                qualification.map(Qualification::motif).orElse(null),
                qualification.flatMap(Qualification::evenementEventuel).map(Object::toString).orElse(null),
                qualification.map(decision -> decision.signature().auteur()).orElse(null));
    }
}
