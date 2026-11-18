package ca.vinaitsolution.telesoin.domain.partage;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Le calendrier de chaque établissement (DYN-05) : l'heure de la plateforme, lue dans le fuseau
 * horaire que l'établissement a fixé.
 *
 * <p>Un même instant tombe, selon l'établissement, sur deux jours civils différents : à 23 h 30 à
 * Vancouver, il est déjà le lendemain à Toronto. Une date d'effet, une échéance contractuelle ou la
 * date d'une attestation se lisent donc au calendrier de l'établissement concerné, jamais à celui du
 * serveur — sinon un module « activé le 1er mars » s'ouvrirait la veille au soir dans l'Ouest.
 */
@FunctionalInterface
public interface CalendrierDesEtablissements {

    /** L'horloge de la plateforme, au fuseau de l'établissement : même instant, son jour civil. */
    Clock horlogeDe(IdentifiantEtablissement etablissement);

    /** Aujourd'hui, au calendrier de l'établissement. */
    default LocalDate aujourdHui(IdentifiantEtablissement etablissement) {
        return LocalDate.now(horlogeDe(etablissement));
    }
}
