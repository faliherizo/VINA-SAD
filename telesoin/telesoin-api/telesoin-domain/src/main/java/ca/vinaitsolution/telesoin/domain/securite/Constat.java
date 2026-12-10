package ca.vinaitsolution.telesoin.domain.securite;

import java.time.Instant;

/** Ce que la détection a relevé, sous quel critère, et quand. */
public record Constat(SujetObserve sujet, Decompte decompte, CritereDeDetection critere, Instant releveA) {

    public Constat {
        if (sujet == null || decompte == null || critere == null || releveA == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.constat-porte-sujet-decompte-critere-instant",
                    "Un constat porte son sujet, son décompte, son critère et son instant.");
        }
    }
}
