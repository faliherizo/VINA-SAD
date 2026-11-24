package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.CleDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.LecteurDeClePublique;
import java.time.Clock;

/**
 * Lit la clé publique OpenPGP que l'administration colle à l'écran (ADR-0083) : la frontière où un texte reçu
 * devient une clé, ou un refus qui dit quoi corriger.
 */
public class LecteurDeClePubliqueOpenPgp implements LecteurDeClePublique {

    private final Clock horloge;

    public LecteurDeClePubliqueOpenPgp(Clock horloge) {
        this.horloge = horloge;
    }

    @Override
    public CleDuDestinataire lire(String armure) {
        return CleOpenPgp.lire(armure, horloge.instant()).commeCleDuDestinataire(armure);
    }
}
